package com.linflame.xposedsmscode.ui.record.compose

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.core.sim.SimCardDataBinder
import com.linflame.xposedsmscode.core.sim.SimSlotUtils
import com.linflame.xposedsmscode.core.util.AppIconRuleStore
import com.linflame.xposedsmscode.data.db.DBManager
import com.linflame.xposedsmscode.data.db.entity.SmsMsg
import com.linflame.xposedsmscode.feature.record.RecordCleaner
import java.lang.ref.WeakReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

// Use the same identity as labelForRecord: a stored number takes precedence over the slot.
private fun SmsMsg.simKey(): String = simNumber?.trim().orEmpty().ifEmpty { "slot:$simSlot" }

internal val LocalRecordSimLabels = compositionLocalOf<Map<String, String>> { emptyMap() }

@Composable
internal fun rememberRecordSimLabel(record: SmsMsg): String = LocalRecordSimLabels.current[record.simKey()].orEmpty()

@Composable
internal fun rememberRecordLoader(): RecordLoader {
    val activity = LocalActivity.current as ComponentActivity
    return remember(activity) { ViewModelProvider(activity)[RecordLoader::class.java] }
}

// SmsMsg.equals compares only ids. A new result must also invalidate filters on in-place edits.
internal class RecordSnapshot(
    val rows: List<SmsMsg> = emptyList(),
    val labels: Map<String, String> = emptyMap(),
    val companies: List<String> = emptyList(),
) {
    val sims = labels.values.distinct().sorted().map { SimFilterOption(it, it) }
    fun simLabel(record: SmsMsg) = labels[record.simKey()]
}

internal class RecordLoader : ViewModel() {
    private val mutex = Mutex()
    // Never save SMS data in a Bundle, or retain messages after the screen releases them.
    private var previous = WeakReference<RecordSnapshot>(null)
    private var appliedRules: String? = null

    // Returning from cleanup must never refresh the list halfway through a deletion.
    suspend fun clearBefore(context: Context, cutoff: Long): Int = mutex.withLock {
        withContext(Dispatchers.IO) { RecordCleaner.clearBefore(context, cutoff) }
    }

    suspend fun load(context: Context): RecordSnapshot = withContext(Dispatchers.IO) {
        mutex.withLock {
            val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
            val db = DBManager.get(context)
            // Always verify against the database, including after restore, cleanup or a new SMS.
            var rows = db.queryAllSmsMsg()
            val old = previous.get()
            val rules = prefs.getString(PrefConst.KEY_APP_ICON_RULES, "").orEmpty()
            val sameAppearance = old != null && old.rows.size == rows.size && rows.indices.all { i ->
                val a = old.rows[i]
                val b = rows[i]
                a.id == b.id && a.body == b.body && a.sender == b.sender &&
                    a.company == b.company && a.iconPackage == b.iconPackage
            }
            val applyRules = rules.isNotEmpty() && rules != "{}" && (!sameAppearance || appliedRules != rules)
            if (applyRules) AppIconRuleStore.applyToRecords(context)
            val missingNumbers = (0..1).any { slot ->
                SimCardDataBinder.fullNumber(context, slot).isNotEmpty() &&
                    rows.any { it.simSlot == slot && it.simNumber.isNullOrBlank() }
            }
            val bound = missingNumbers && SimCardDataBinder.bindExisting(context) > 0
            val days = prefs.getInt(PrefConst.KEY_RECORD_AUTO_CLEAR_DAYS, 0)
            val cutoff = System.currentTimeMillis() - days * 86_400_000L
            val cleaned = days > 0 && prefs.getBoolean(PrefConst.KEY_RECORD_AUTO_CLEAR_ENABLED, false) &&
                rows.any { !it.isFavorite && it.date < cutoff } && RecordCleaner.cleanupScheduled(context) > 0
            if (cleaned || bound || applyRules) rows = db.queryAllSmsMsg()

            val labels = mutableMapOf<String, String>()
            val copies = rows.map { row ->
                labels.getOrPut(row.simKey()) { SimSlotUtils.labelForRecord(context, row) }
                // Detach from greenDAO's identity scope so subsequent updates cannot mutate this snapshot.
                SmsMsg(row.id, row.sender, row.body, row.date, row.company, row.smsCode,
                    row.simSlot, row.subId, row.simNumber, row.isFavorite, row.iconPackage)
            }
            val companies = if (sameAppearance && !applyRules && !cleaned) old.companies
                else copies.map { it.senderLabel() }.filter { it.isNotBlank() }.distinct().sorted()
            RecordSnapshot(copies, labels, companies).also {
                previous = WeakReference(it)
                appliedRules = rules
            }
        }
    }
}
