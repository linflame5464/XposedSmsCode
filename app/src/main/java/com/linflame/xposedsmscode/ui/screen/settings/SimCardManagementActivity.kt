package com.linflame.xposedsmscode.ui.screen.settings

import com.linflame.xposedsmscode.ui.compose.styleSecondaryColor

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.core.prefs.PrefSyncUtils
import com.linflame.xposedsmscode.core.sim.SimCardDataBinder
import com.linflame.xposedsmscode.core.sim.SimCardReader
import com.linflame.xposedsmscode.core.sim.SimCardConfigStore
import com.linflame.xposedsmscode.core.sim.SimSlotUtils
import com.linflame.xposedsmscode.ui.component.settings.SettingsEntry
import com.linflame.xposedsmscode.ui.component.settings.SettingsGroup
import com.linflame.xposedsmscode.ui.component.settings.SettingsScaffold
import com.linflame.xposedsmscode.ui.compose.StyleDialog
import com.linflame.xposedsmscode.ui.compose.StyleIconButton
import com.linflame.xposedsmscode.ui.compose.StyleTextButton
import com.linflame.xposedsmscode.ui.compose.StyleTextField
import com.linflame.xposedsmscode.ui.compose.StyledActivity
import com.linflame.xposedsmscode.ui.compose.rememberPreferenceRevision
import com.linflame.xposedsmscode.ui.navigation.LocalPageEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SimCardManagementActivity : StyledActivity() {

    companion object {
        @JvmStatic
        fun start(context: Context) {
            if (context is com.linflame.xposedsmscode.ui.MainActivity &&
                context.navigate(com.linflame.xposedsmscode.ui.navigation.Route.SimCards)) return
            context.startActivity(Intent(context, SimCardManagementActivity::class.java))
        }
    }

    @Composable
    override fun Content() = SimCardManagementScreen { finish() }
}

@Composable
fun SimCardManagementScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val strings = androidx.compose.ui.platform.LocalResources.current
    val prefs = remember {
        context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
    }
    val revision = rememberPreferenceRevision(
        prefs,
        PrefConst.KEY_SIM_SLOT1_REMARK, PrefConst.KEY_SIM_SLOT2_REMARK,
        PrefConst.KEY_SIM_SLOT1_PREFIX, PrefConst.KEY_SIM_SLOT2_PREFIX,
        PrefConst.KEY_SIM_SLOT1_NUMBER, PrefConst.KEY_SIM_SLOT2_NUMBER,
    )
    val scope = rememberCoroutineScope()
    var editingSlot by remember { mutableStateOf<Int?>(null) }
    var expandedSlot by remember { mutableStateOf<Int?>(null) }
    var prefixDraft by remember { mutableStateOf("") }
    var numberDraft by remember { mutableStateOf("") }
    var remarkDraft by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    // null 表示还未读取；空列表才表示已读取但没有插卡。
    var slots by remember { mutableStateOf<List<Int>?>(null) }
    val activeSlots = slots.orEmpty()
    var permissionGranted by remember { mutableStateOf(SimCardReader.hasPermission(context)) }
    var refreshing by remember { mutableStateOf(false) }
    // 每次刷新自增，用来让行内的号码缓存重新读取
    var refreshToken by remember { mutableIntStateOf(0) }

    suspend fun refreshSlots() {
        permissionGranted = SimCardReader.hasPermission(context)
        slots = if (permissionGranted) withContext(Dispatchers.IO) {
            SimCardReader.read(context).map { it.slot }.distinct().sorted()
        } else null
    }

    /**
     * 把系统里读到的号码写进配置（卡槽 + ICCID 两份），返回读到号码的卡数量。
     * 供「读取本机号码」按钮和下拉刷新共用。
     */
    fun applySystemNumbers(): Int {
        val cards = SimCardReader.read(context)
        val withNumber = cards.filter { !it.number.isNullOrBlank() }
        if (withNumber.isEmpty()) return 0
        val editor = prefs.edit()
        withNumber.forEach { card ->
            val (prefix, local) = SimSlotUtils.splitPrefix(card.number)
            SimSlotUtils.prefixKey(card.slot)?.let { editor.putString(it, prefix) }
            SimSlotUtils.numberKey(card.slot)?.let { editor.putString(it, local) }
        }
        editor.apply()
        // 同时按「卡」（ICCID）存一份：换槽/换卡后号码跟着卡走
        withNumber.forEach { card ->
            val (prefix, local) = SimSlotUtils.splitPrefix(card.number)
            SimCardConfigStore.saveForSlot(
                context, prefs, card.slot, prefix, local,
                SimSlotUtils.remark(context, card.slot),
            )
        }
        PrefSyncUtils.broadcastPreferences(context)
        SimCardDataBinder.bindExisting(context)
        return withNumber.size
    }

    // 和其它设置页一致：下拉刷新。
    // 除了卡槽状态，号码也重新从系统读一次，否则界面上的号码不会变。
    fun refresh() {
        if (refreshing) return
        refreshing = true
        scope.launch {
            try {
                val count = withContext(Dispatchers.IO) { applySystemNumbers() }
                refreshSlots()
                refreshToken++
                com.linflame.xposedsmscode.core.log.XLog.i(
                    "SIM refresh: system numbers=%d, active slots=%s",
                    count, slots.orEmpty(),
                )
                delay(500)
            } finally {
                refreshing = false
            }
        }
    }

    // 进来就先确保有电话权限，否则无法判断哪些槽位插了卡
    val autoPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        scope.launch { refreshSlots() }
    }

    // A system dialog can pause the activity mid-transition. Only defer the prompt, not an allowed read.
    val canStart = permissionGranted || LocalPageEntry.current.contentReady
    LaunchedEffect(canStart) {
        if (!canStart) return@LaunchedEffect
        if (!SimCardReader.hasPermission(context)) {
            autoPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_PHONE_STATE,
                    Manifest.permission.READ_PHONE_NUMBERS,
                )
            )
        } else {
            refreshSlots()
        }
    }

    fun openEditor(slot: Int) {
        prefixDraft = SimSlotUtils.prefix(context, slot)
        numberDraft = SimSlotUtils.number(context, slot)
        remarkDraft = SimSlotUtils.remark(context, slot)
        editingSlot = slot
    }

    fun saveNumbers() {
        scope.launch {
            if (!permissionGranted) refreshSlots()
            val count = withContext(Dispatchers.IO) { applySystemNumbers() }
            message = strings.getString(
                if (count > 0) R.string.sim_number_found else R.string.sim_number_unavailable
            )
            refreshToken++
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.all { it }) saveNumbers()
        else message = strings.getString(R.string.sim_number_permission_denied)
    }

    fun requestNumbers() {
        val permissions = arrayOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_PHONE_NUMBERS,
        )
        if (permissions.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        ) {
            saveNumbers()
        } else {
            permissionLauncher.launch(permissions)
        }
    }

    SettingsScaffold(
        title = stringResource(R.string.sim_management_title),
        onBack = onBack,
        bottomInnerPadding = 32.dp,
        isLoading = permissionGranted && slots == null,
        isRefreshing = refreshing,
        onRefresh = { refresh() },
        actions = {
            StyleIconButton(onClick = { requestNumbers() }) {
                Icon(
                    Icons.Rounded.Phone,
                    contentDescription = stringResource(R.string.sim_get_number_title),
                )
            }
        },
        groups = listOf(
            SettingsGroup(
                entries = when {
                    !permissionGranted -> listOf(
                        SettingsEntry.Custom {
                            Text(
                                text = stringResource(R.string.sim_permission_required),
                                style = MaterialTheme.typography.bodyMedium,
                                color = styleSecondaryColor(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                            )
                        }
                    )
                    activeSlots.isEmpty() -> listOf(
                        SettingsEntry.Custom {
                            Text(
                                text = stringResource(R.string.sim_empty_state),
                                style = MaterialTheme.typography.bodyMedium,
                                color = styleSecondaryColor(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                            )
                        }
                    )
                    else -> activeSlots.map { slot ->
                        SettingsEntry.Custom {
                            SimCardRow(
                                context = context,
                                revision = revision,
                                token = refreshToken,
                                slot = slot,
                                expandedSlot = expandedSlot,
                                onExpandedChange = { expandedSlot = it },
                                onEdit = { openEditor(slot) },
                            )
                        }
                    }
                },
            ),
        ),
    )

    editingSlot?.let { slot ->
        val slotTitle = if (slot == 0) R.string.sim_slot_1 else R.string.sim_slot_2
        StyleDialog(
            onDismissRequest = { editingSlot = null },
            title = { Text(stringResource(R.string.sim_edit_title, stringResource(slotTitle))) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StyleTextField(
                        value = prefixDraft,
                        onValueChange = { prefixDraft = it },
                        label = { Text(stringResource(R.string.sim_prefix_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    StyleTextField(
                        value = numberDraft,
                        onValueChange = { numberDraft = it },
                        label = { Text(stringResource(R.string.sim_number_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    StyleTextField(
                        value = remarkDraft,
                        onValueChange = { remarkDraft = it },
                        label = { Text(stringResource(R.string.sim_slot_remark_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                StyleTextButton(onClick = {
                    val editor = prefs.edit()
                    SimSlotUtils.prefixKey(slot)?.let { editor.putString(it, prefixDraft.trim()) }
                    SimSlotUtils.numberKey(slot)?.let { editor.putString(it, numberDraft.trim()) }
                    SimSlotUtils.remarkKey(slot)?.let { editor.putString(it, remarkDraft.trim()) }
                    editor.apply()
                    // 同时按「卡」（ICCID）存一份：换槽/换卡后号码跟着卡走
                    SimCardConfigStore.saveForSlot(
                        context, prefs, slot,
                        prefixDraft.trim(), numberDraft.trim(), remarkDraft.trim(),
                    )
                    PrefSyncUtils.broadcastPreferences(context)
                    SimCardDataBinder.bindExisting(context, listOf(slot))
                    editingSlot = null
                }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                StyleTextButton(onClick = { editingSlot = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    message?.let { text ->
        StyleDialog(
            onDismissRequest = { message = null },
            title = { Text(stringResource(R.string.sim_number_title)) },
            text = { Text(text) },
            confirmButton = {
                StyleTextButton(onClick = { message = null }) {
                    Text(stringResource(R.string.confirm))
                }
            },
        )
    }
}

@Composable
private fun SimCardRow(
    context: Context,
    revision: Int,
    token: Int,
    slot: Int,
    expandedSlot: Int?,
    onExpandedChange: (Int?) -> Unit,
    onEdit: () -> Unit,
) {
    val remark = remember(revision, token, slot) { SimSlotUtils.remark(context, slot) }
    val prefix = remember(revision, token, slot) { SimSlotUtils.prefix(context, slot) }
    val number = remember(revision, token, slot) { SimSlotUtils.number(context, slot) }
    val expanded = expandedSlot == slot
    val title = if (slot == 0) stringResource(R.string.sim_slot_1) else stringResource(R.string.sim_slot_2)
    val displayNumber = number.ifEmpty { stringResource(R.string.sim_number_empty) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Icon(
            Icons.Rounded.Phone,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (expanded && number.isNotEmpty()) prefix + number else displayNumber,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = styleSecondaryColor(),
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    modifier = Modifier.clickable(enabled = number.isNotEmpty()) {
                        onExpandedChange(if (expanded) null else slot)
                    },
                )
            }
            if (remark.isNotEmpty()) {
                Text(
                    text = remark,
                    style = MaterialTheme.typography.bodySmall,
                    color = styleSecondaryColor(),
                )
            }
        }
    }
}
