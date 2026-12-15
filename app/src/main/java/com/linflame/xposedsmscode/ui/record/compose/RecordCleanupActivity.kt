package com.linflame.xposedsmscode.ui.record.compose

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.ui.component.settings.SettingsEntry
import com.linflame.xposedsmscode.ui.component.settings.SettingsGroup
import com.linflame.xposedsmscode.ui.component.settings.SettingsScaffold
import com.linflame.xposedsmscode.ui.compose.StyleDialog
import com.linflame.xposedsmscode.ui.compose.StyleTextButton
import com.linflame.xposedsmscode.ui.compose.StyleTextField
import com.linflame.xposedsmscode.ui.compose.StyledActivity
import com.linflame.xposedsmscode.ui.compose.rememberPreferenceRevision
import java.util.Calendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class RecordCleanupActivity : StyledActivity() {

    companion object {
        @JvmStatic
        fun start(context: Context) {
            if (context is com.linflame.xposedsmscode.ui.MainActivity &&
                context.navigate(com.linflame.xposedsmscode.ui.navigation.Route.RecordCleanup)) return
            if (context is ComposeCodeRecordActivity && context.openCleanup()) return
            context.startActivity(Intent(context, RecordCleanupActivity::class.java))
        }
    }

    @Composable
    override fun Content() = RecordCleanupScreen { finish() }
}

@Composable
fun RecordCleanupScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val strings = androidx.compose.ui.platform.LocalResources.current
    val prefs = remember {
        context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
    }
    val revision = rememberPreferenceRevision(prefs, PrefConst.KEY_RECORD_AUTO_CLEAR_ENABLED, PrefConst.KEY_RECORD_AUTO_CLEAR_DAYS)
    var showDaysDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val loader = rememberRecordLoader()
    var daysText by remember { mutableStateOf("") }
    val autoEnabled = remember(revision) { prefs.getBoolean(PrefConst.KEY_RECORD_AUTO_CLEAR_ENABLED, false) }
    val days = remember(revision) {
        prefs.getInt(PrefConst.KEY_RECORD_AUTO_CLEAR_DAYS, 30).takeIf { it > 0 } ?: 30
    }

    fun clearBefore(cutoff: Long) {
        scope.launch {
            try {
                val count = loader.clearBefore(context.applicationContext, cutoff)
                Toast.makeText(context, strings.getString(R.string.record_cleanup_done, count), Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Toast.makeText(context, R.string.delete_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    SettingsScaffold(
        title = stringResource(R.string.record_cleanup_title),
        onBack = onBack,
        bottomInnerPadding = 32.dp,
        groups = listOf(
            SettingsGroup(
                entries = listOf(
                    SettingsEntry.Switch(
                        title = stringResource(R.string.record_cleanup_auto),
                        summary = stringResource(R.string.record_cleanup_auto_summary),
                        icon = Icons.Rounded.Schedule,
                        checked = autoEnabled,
                        onCheckedChange = { enabled ->
                            prefs.edit()
                                .putBoolean(PrefConst.KEY_RECORD_AUTO_CLEAR_ENABLED, enabled)
                                .putInt(PrefConst.KEY_RECORD_AUTO_CLEAR_DAYS, days)
                                .apply()
                            if (enabled) {
                                clearBefore(System.currentTimeMillis() - days * 86_400_000L)
                            }
                        },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.record_cleanup_days),
                        summary = stringResource(R.string.record_cleanup_days_summary, days),
                        icon = Icons.Rounded.CalendarMonth,
                        enabled = autoEnabled,
                        onClick = {
                            daysText = days.toString()
                            showDaysDialog = true
                        },
                    ),
                )
            ),
            SettingsGroup(
                title = stringResource(R.string.record_cleanup_manual),
                entries = listOf(
                    SettingsEntry.Link(
                        title = stringResource(R.string.record_cleanup_3),
                        icon = Icons.Rounded.DeleteSweep,
                        onClick = {
                            clearBefore(System.currentTimeMillis() - 3L * 24 * 60 * 60 * 1000)
                        },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.record_cleanup_7),
                        icon = Icons.Rounded.DeleteSweep,
                        onClick = {
                            clearBefore(System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000)
                        },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.record_cleanup_15),
                        icon = Icons.Rounded.DeleteSweep,
                        onClick = {
                            clearBefore(System.currentTimeMillis() - 15L * 24 * 60 * 60 * 1000)
                        },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.record_cleanup_date),
                        icon = Icons.Rounded.CalendarMonth,
                        onClick = {
                            val now = Calendar.getInstance()
                            DatePickerDialog(
                                context,
                                { _, year, month, day ->
                                    val selected = Calendar.getInstance().apply {
                                        set(year, month, day, 0, 0, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }
                                    clearBefore(selected.timeInMillis)
                                },
                                now.get(Calendar.YEAR),
                                now.get(Calendar.MONTH),
                                now.get(Calendar.DAY_OF_MONTH),
                            ).apply {
                                setTitle(strings.getString(R.string.record_cleanup_date_title))
                            }.show()
                        },
                    ),
                )
            ),
        ),
    )

    if (showDaysDialog) {
        StyleDialog(
            onDismissRequest = { showDaysDialog = false },
            title = { Text(stringResource(R.string.record_cleanup_days)) },
            text = {
                StyleTextField(
                    value = daysText,
                    onValueChange = { daysText = it.filter(Char::isDigit) },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                    ),
                    label = { Text(stringResource(R.string.record_cleanup_days)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                StyleTextButton(onClick = {
                    val parsed = daysText.toIntOrNull()
                    if (parsed == null || parsed <= 0) {
                        Toast.makeText(
                            context,
                            R.string.record_cleanup_invalid_days,
                            Toast.LENGTH_SHORT,
                        ).show()
                    } else {
                        prefs.edit()
                            .putInt(PrefConst.KEY_RECORD_AUTO_CLEAR_DAYS, parsed)
                            .apply()
                        showDaysDialog = false
                    }
                }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                StyleTextButton(onClick = { showDaysDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
