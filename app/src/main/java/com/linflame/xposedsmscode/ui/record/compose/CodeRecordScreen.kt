package com.linflame.xposedsmscode.ui.record.compose

import android.annotation.SuppressLint
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.SnackbarDuration as M3SnackbarDuration
import androidx.compose.material3.SnackbarHostState as M3SnackbarHostState
import androidx.compose.material3.SnackbarResult as M3SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.referentialEqualityPolicy
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.core.util.AppCatalog
import com.linflame.xposedsmscode.core.util.AppIconRuleStore
import com.linflame.xposedsmscode.core.util.ClipboardUtils
import com.linflame.xposedsmscode.core.prefs.PrefSyncUtils
import com.linflame.xposedsmscode.core.sim.SimCardDataBinder
import com.linflame.xposedsmscode.core.sim.SimSlotUtils
import com.linflame.xposedsmscode.core.sms.SmsCodeUtils
import com.linflame.xposedsmscode.core.log.XLog
import com.linflame.xposedsmscode.data.db.DBManager
import com.linflame.xposedsmscode.data.db.entity.SmsMsg
import com.linflame.xposedsmscode.ui.component.material.ListSearchField
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import com.linflame.xposedsmscode.ui.compose.StyleDialog
import com.linflame.xposedsmscode.ui.compose.StyleTextButton
import com.linflame.xposedsmscode.ui.compose.StyleTextField
import com.linflame.xposedsmscode.ui.compose.rememberPreferenceRevision
import com.linflame.xposedsmscode.ui.navigation.LocalPageEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import top.yukonga.miuix.kmp.basic.SnackbarDuration as MiuixSnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState as MiuixSnackbarHostState
import top.yukonga.miuix.kmp.basic.SnackbarResult as MiuixSnackbarResult

internal data class SimFilterOption(
    /** 筛选项按展示名称分组，号码和卡槽映射保留在 RecordSnapshot 中。 */
    val key: String,
    val label: String,
)

/** 记录页的不可变 UI 状态，Material 3 / MIUIX 两套皮肤共用。 */
internal data class CodeRecordUiState(
    val records: List<SmsMsg> = emptyList(),
    val appOptions: List<String> = emptyList(),
    val simOptions: List<SimFilterOption> = emptyList(),
    val searchQuery: String = "",
    val selectedCompany: String? = null,
    val selectedSimKey: String? = null,
    val favoritesOnly: Boolean = false,
    val editing: Boolean = false,
    val selectedIds: Set<Long> = emptySet(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val detail: SmsMsg? = null
) {
    val allSelected: Boolean
        get() = records.isNotEmpty() && records.all { it.id?.let(selectedIds::contains) == true }
}

@Composable
internal fun CodeRecordUiState.recordSubtitle(): String = when {
    // Reserve the subtitle line in both app bars without reporting a false zero count.
    isLoading -> "\u200B"
    editing -> stringResource(R.string.edit_smscode_records)
    else -> pluralStringResource(R.plurals.record_count, records.size, records.size)
}

/** 两套皮肤共用的交互回调。 */
internal class CodeRecordActions(
    val onBack: () -> Unit,
    val onRefresh: () -> Unit,
    val onEnterEdit: () -> Unit,
    val onExitEdit: () -> Unit,
    val onToggleSelectAll: () -> Unit,
    val onDelete: () -> Unit,
    val onItemClick: (SmsMsg) -> Unit,
    val onItemLongClick: (SmsMsg) -> Unit,
    val onShowDetails: (SmsMsg) -> Unit,
    val onDismissDetails: () -> Unit,
    val onCopyCode: (SmsMsg) -> Unit,
    val onCopySms: (SmsMsg) -> Unit,
    val onSearchChange: (String) -> Unit,
    val onCompanyFilterChange: (String?) -> Unit,
    val onSimFilterChange: (String?) -> Unit,
    val onAssignSim: () -> Unit,
    val onRematch: () -> Unit,
    val onCleanup: () -> Unit,
    val onToggleFavoritesView: () -> Unit,
)

@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun CodeRecordScreen(
    onBack: () -> Unit,
    onEditingChange: (Boolean) -> Unit = {},
    isActive: Boolean = true,
) {
    val context = LocalContext.current
    val style = LocalUiMode.current
    val scope = rememberCoroutineScope()

    val m3Snackbar = remember { M3SnackbarHostState() }
    val miuixSnackbar = remember { MiuixSnackbarHostState() }

    val loader = rememberRecordLoader()
    var snapshot by remember { mutableStateOf(RecordSnapshot()) }
    var records by remember { mutableStateOf<List<SmsMsg>>(emptyList(), referentialEqualityPolicy()) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(editing, searching, style) {
        onEditingChange(editing || (style == UiMode.Miuix && searching))
    }
    DisposableEffect(Unit) { onDispose { onEditingChange(false) } }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var detailId by remember { mutableStateOf<Long?>(null) }
    var refreshToken by remember { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCompany by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSimKey by rememberSaveable { mutableStateOf<String?>(null) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var assignDialog by remember { mutableStateOf(false) }
    var rematchIds by remember { mutableStateOf<Set<Long>?>(null) }
    var actionRecord by remember { mutableStateOf<SmsMsg?>(null) }
    var editRecord by remember { mutableStateOf<SmsMsg?>(null) }
    var editIconPicker by remember { mutableStateOf(false) }
    var draftCompany by remember { mutableStateOf<String?>(null) }
    var draftIconLabel by remember { mutableStateOf<String?>(null) }
    var draftIconPackage by remember { mutableStateOf<String?>(null) }
    var draftSimSlot by remember { mutableStateOf<Int?>(null) }
    val prefs = remember {
        context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
    }
    val preferenceRevision = rememberPreferenceRevision(
        prefs, PrefConst.KEY_SIM_SLOT1_REMARK, PrefConst.KEY_SIM_SLOT2_REMARK,
        PrefConst.KEY_SIM_SLOT1_NUMBER, PrefConst.KEY_SIM_SLOT2_NUMBER,
        PrefConst.KEY_SIM_SLOT1_PREFIX, PrefConst.KEY_SIM_SLOT2_PREFIX,
    )

    // 判断「非本机SIM卡」需要读当前卡槽号码，所以进页面时主动申请电话权限。
    var simPermissionGranted by remember {
        mutableStateOf(com.linflame.xposedsmscode.core.sim.SimCardReader.hasPermission(context))
    }
    val simPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        simPermissionGranted = com.linflame.xposedsmscode.core.sim.SimCardReader.hasPermission(context)
    }
    val pageReady = LocalPageEntry.current.contentReady
    LaunchedEffect(pageReady) {
        if (pageReady && !simPermissionGranted) {
            simPermissionLauncher.launch(
                arrayOf(
                    android.Manifest.permission.READ_PHONE_STATE,
                    android.Manifest.permission.READ_PHONE_NUMBERS,
                )
            )
        }
    }

    val visibleRecords = remember(snapshot, records, searchQuery, selectedCompany, selectedSimKey, favoritesOnly) {
        val tokens = searchQuery.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty() && !favoritesOnly && selectedCompany == null && selectedSimKey == null) {
            return@remember records
        }
        records.filter { record ->
            (!favoritesOnly || record.isFavorite()) &&
                (selectedCompany == null || record.senderLabel() == selectedCompany) &&
                (selectedSimKey == null || snapshot.simLabel(record) == selectedSimKey) &&
                tokens.all { token ->
                    record.senderLabel().contains(token, true) || record.company.orEmpty().contains(token, true) ||
                        record.sender.orEmpty().contains(token, true) || record.smsCode.orEmpty().contains(token, true) ||
                        record.body.orEmpty().contains(token, true)
                }
        }
    }

    suspend fun notify(message: String, actionLabel: String? = null): Boolean =
        when (style) {
            UiMode.Material -> m3Snackbar.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = if (actionLabel != null) M3SnackbarDuration.Long else M3SnackbarDuration.Short
            ) == M3SnackbarResult.ActionPerformed

            UiMode.Miuix -> miuixSnackbar.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = if (actionLabel != null) MiuixSnackbarDuration.Long else MiuixSnackbarDuration.Short
            ) == MiuixSnackbarResult.ActionPerformed
        }

    fun refresh() {
        isRefreshing = true
        refreshToken++
    }

    fun exitEdit() {
        editing = false
        selectedIds = emptySet()
    }

    fun enterEdit() {
        if (visibleRecords.isNotEmpty()) {
            editing = true
        }
    }

    fun toggleSelection(record: SmsMsg) {
        val id = record.id ?: return
        selectedIds = if (selectedIds.contains(id)) selectedIds - id else selectedIds + id
        editing = true
    }

    fun copyCode(record: SmsMsg) {
        val code = record.smsCode.orEmpty()
        ClipboardUtils.copyToClipboard(context, code)
        scope.launch { notify(context.getString(R.string.prompt_sms_code_copied, code)) }
    }

    fun copySms(record: SmsMsg) {
        ClipboardUtils.copyToClipboard(context, record.body.orEmpty())
        scope.launch { notify(context.getString(R.string.prompt_sms_copied)) }
    }

    fun onItemClick(record: SmsMsg) {
        if (editing) toggleSelection(record) else copyCode(record)
    }

    fun onItemLongClick(record: SmsMsg) {
        if (editing) {
            toggleSelection(record)
        } else {
            actionRecord = record
        }
    }

    fun toggleFavorite(record: SmsMsg) {
        val target = !record.isFavorite()
        record.setFavorite(target)
        records = records.map { if (it.id == record.id) record else it }
        scope.launch {
            try {
                withContext(Dispatchers.IO) { DBManager.get(context).updateFavorite(record) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                record.setFavorite(!target)
                records = records.map { if (it.id == record.id) record else it }
                refresh()
                notify(context.getString(R.string.operation_failed))
                return@launch
            }
            refresh()
            notify(
                context.getString(
                    if (target) R.string.favorite_added else R.string.favorite_removed
                )
            )
        }
    }

    fun deleteItems(items: List<SmsMsg>, protectedCount: Int = 0) {
        val ids = items.mapNotNullTo(HashSet()) { it.id }
        records = records.filterNot { it.id in ids }
        scope.launch {
            try {
                withContext(Dispatchers.IO) { DBManager.get(context).removeSmsMsgList(items) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                records = (records + items).distinctBy { it.id }.sortedByDescending { it.date }
                refresh()
                notify(context.getString(R.string.delete_failed))
                return@launch
            }
            refreshToken++
            if (protectedCount > 0) notify(context.getString(R.string.favorite_protected))
            val undo = notify(
                context.getString(R.string.some_items_removed, items.size),
                context.getString(R.string.revoke),
            )
            if (undo) {
                try {
                    withContext(Dispatchers.IO) { DBManager.get(context).addSmsMsgList(items) }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    notify(context.getString(R.string.operation_failed))
                }
                refresh()
            }
        }
    }

    fun toggleSelectAll() {
        selectedIds = if (visibleRecords.isNotEmpty() &&
            visibleRecords.all { it.id?.let(selectedIds::contains) == true }
        ) {
            emptySet()
        } else {
            visibleRecords.mapNotNull { it.id }.toSet()
        }
    }

    fun deleteSelected() {
        val ids = selectedIds
        val selected = records.filter { it.id?.let(ids::contains) == true }
        val items = selected.filterNot { it.isFavorite() }
        if (items.isEmpty()) {
            if (selected.any { it.isFavorite() }) {
                scope.launch { notify(context.getString(R.string.favorite_protected)) }
            }
            exitEdit()
            return
        }
        exitEdit()
        deleteItems(items, selected.size - items.size)
    }

    // A single effect owns route activation, activity resume and explicit refreshes.
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val visible = pageReady && isActive && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    LaunchedEffect(visible, refreshToken, preferenceRevision, simPermissionGranted) {
        if (!visible) return@LaunchedEffect
        try {
            val result = loader.load(context)
            snapshot = result
            records = result.rows
            if (selectedIds.isNotEmpty()) selectedIds = selectedIds.intersect(records.mapNotNull { it.id }.toSet())
            if (detailId != null && records.none { it.id == detailId }) detailId = null
            if (selectedCompany !in result.companies) selectedCompany = null
            if (result.sims.none { it.key == selectedSimKey }) selectedSimKey = null
        } catch (t: Exception) {
            if (t is CancellationException) throw t
            XLog.e("Failed to load SMS code records", t)
            scope.launch { notify(context.getString(R.string.record_load_failed)) }
        } finally {
            isRefreshing = false
        }
        // A permission prompt or pause can cancel the first read. Don't show an empty list in between.
        isLoading = false
    }

    BackHandler(enabled = editing) {
        exitEdit()
    }

    val state = CodeRecordUiState(
        records = visibleRecords,
        appOptions = snapshot.companies,
        simOptions = snapshot.sims,
        searchQuery = searchQuery,
        selectedCompany = selectedCompany,
        selectedSimKey = selectedSimKey,
        favoritesOnly = favoritesOnly,
        editing = editing,
        selectedIds = selectedIds,
        isLoading = isLoading,
        isRefreshing = isRefreshing,
        detail = detailId?.let { id -> records.firstOrNull { it.id == id } }
    )
    val actions = CodeRecordActions(
        onBack = { if (editing) exitEdit() else onBack() },
        onRefresh = { refresh() },
        onEnterEdit = { enterEdit() },
        onExitEdit = { exitEdit() },
        onToggleSelectAll = { toggleSelectAll() },
        onDelete = { deleteSelected() },
        onItemClick = { onItemClick(it) },
        onItemLongClick = { onItemLongClick(it) },
        onShowDetails = { detailId = it.id },
        onDismissDetails = { detailId = null },
        onCopyCode = { copyCode(it) },
        onCopySms = { copySms(it) },
        onSearchChange = { searchQuery = it },
        onCompanyFilterChange = { selectedCompany = it },
        onSimFilterChange = { selectedSimKey = it },
        onAssignSim = { assignDialog = true },
        onRematch = {
            // Freeze this selection before opening the preview, including active list filters.
            rematchIds = if (editing) selectedIds.toSet() else visibleRecords.mapNotNullTo(linkedSetOf()) { it.id }
        },
        onCleanup = { RecordCleanupActivity.start(context) },
        onToggleFavoritesView = { favoritesOnly = !favoritesOnly },
    )

    CompositionLocalProvider(LocalRecordSimLabels provides snapshot.labels) {
        when (style) {
            UiMode.Material -> Material3CodeRecordScaffold(
                state = state,
                actions = actions,
                snackbarHostState = m3Snackbar
            )

            UiMode.Miuix -> MiuixCodeRecordScaffold(
                state = state,
                actions = actions,
                searching = searching,
                onSearchingChange = { searching = it },
                snackbarHostState = miuixSnackbar
            )
        }
    }

    rematchIds?.let { ids ->
        RematchDialog(ids = ids, onApplied = {
            exitEdit()
            refreshToken++
        }) { rematchIds = null }
    }

    fun assignSelected(slot: Int?) {
        val targets = visibleRecords.filter { it.id != null && selectedIds.contains(it.id) }
        assignDialog = false
        exitEdit()
        scope.launch {
            withContext(Dispatchers.IO) { SimCardDataBinder.assign(context, targets, slot) }
            refresh()
        }
    }

    if (assignDialog) {
        StyleDialog(
            onDismissRequest = { assignDialog = false },
            title = { Text(stringResource(R.string.record_assign_sim_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 1).forEach { slot ->
                        val label = SimSlotUtils.label(context, slot)
                        StyleTextButton(
                            onClick = { assignSelected(slot) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(label)
                        }
                    }
                    StyleTextButton(
                        onClick = { assignSelected(null) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.record_assign_clear))
                    }
                }
            },
            confirmButton = {
                StyleTextButton(onClick = { assignDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    actionRecord?.let { record ->
        StyleDialog(
            onDismissRequest = { actionRecord = null },
            title = { Text(record.senderLabel()) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StyleTextButton(
                        onClick = {
                            actionRecord = null
                            record.id?.let { rematchIds = setOf(it) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.rematch_one)) }
                    StyleTextButton(
                        onClick = {
                            actionRecord = null
                            deleteItems(listOf(record))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.action_delete))
                    }
                    StyleTextButton(
                        onClick = {
                            actionRecord = null
                            toggleFavorite(record)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            stringResource(
                                if (record.isFavorite()) R.string.favorite_remove
                                else R.string.favorite_add
                            )
                        )
                    }
                    StyleTextButton(
                        onClick = {
                            actionRecord = null
                            editing = true
                            record.id?.let { selectedIds = selectedIds + it }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.record_multi_select))
                    }
                    StyleTextButton(
                        onClick = {
                            actionRecord = null
                            editRecord = record
                            draftCompany = record.company
                            draftIconPackage = record.iconPackage
                            draftIconLabel = record.iconPackage?.let {
                                appLabel(context, it)
                            } ?: record.company
                            draftSimSlot = record.simSlot
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.record_edit_title))
                    }
                }
            },
            confirmButton = {
                StyleTextButton(onClick = { actionRecord = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (!editIconPicker) editRecord?.let { record ->
        StyleDialog(
            onDismissRequest = { editRecord = null },
            title = { Text(stringResource(R.string.record_edit_title)) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = record.senderLabel(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    StyleTextButton(
                        onClick = { editIconPicker = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            context.getString(
                                R.string.record_edit_icon,
                                draftIconLabel ?: context.getString(R.string.record_edit_icon_default),
                            )
                        )
                    }
                    Text(
                        text = stringResource(R.string.record_edit_sim),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    listOf(0, 1).forEach { slot ->
                        StyleTextButton(
                            onClick = { draftSimSlot = slot },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                (if (draftSimSlot == slot) "✓ " else "") +
                                    SimSlotUtils.label(context, slot)
                            )
                        }
                    }
                    StyleTextButton(
                        onClick = { draftSimSlot = null },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            (if (draftSimSlot == null) "✓ " else "") +
                                context.getString(R.string.record_assign_clear)
                        )
                    }
                }
            },
            confirmButton = {
                StyleTextButton(onClick = {
                    val target = editRecord ?: return@StyleTextButton
                    // 归类依据是短信原文解析出的应用名，而不是发送号码。
                    val sourceName = SmsCodeUtils.parseCompany(target.body).trim()
                        .ifBlank { target.company.orEmpty().trim() }
                    val company = draftCompany
                    val icon = draftIconPackage
                    val slot = draftSimSlot
                    if (draftIconPackage != null ||
                        (!draftCompany.isNullOrBlank() && draftCompany != sourceName)
                    ) {
                        AppIconRuleStore.save(
                            prefs,
                            sourceName,
                            draftIconPackage,
                            draftCompany.orEmpty(),
                        )
                    } else {
                        AppIconRuleStore.remove(prefs, sourceName)
                    }
                    PrefSyncUtils.broadcastPreferences(context)
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            val db = DBManager.get(context)
                            // Re-read current rows rather than applying changes to detached UI copies.
                            val live = db.queryAllSmsMsg()
                            val current = live.firstOrNull { it.id == target.id } ?: return@withContext
                            val targets = if (sourceName.isEmpty()) listOf(current) else live.filter { record ->
                                SmsCodeUtils.parseCompany(record.body).trim()
                                    .ifBlank { record.company.orEmpty().trim() } == sourceName
                            }.ifEmpty { listOf(current) }
                            // 同一应用可能由不同 SIM 卡接收，电话归属只改当前记录。
                            SimCardDataBinder.assign(context, listOf(current), slot)
                            targets.forEach { record ->
                                record.id?.let { id ->
                                    db.updateSmsMsgAppearance(id, company, icon)
                                    record.company = company
                                    record.iconPackage = icon
                                }
                            }
                        }
                        AppIconResolver.bumpIconRevision()
                        editRecord = null
                        refresh()
                    }
                }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                StyleTextButton(onClick = { editRecord = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (editIconPicker) {
        AppIconPickerDialog(
            currentPackage = draftIconPackage,
            seedQuery = draftCompany.orEmpty(),
            onDismiss = { editIconPicker = false },
            onClear = {
                draftIconPackage = null
                val reparsed = SmsCodeUtils.parseCompany(editRecord?.body.orEmpty())
                draftCompany = reparsed.ifBlank { draftCompany }
                draftIconLabel = draftCompany
                editIconPicker = false
            },
            onSelected = { packageName, label ->
                draftIconPackage = packageName
                draftCompany = label
                draftIconLabel = label
                editIconPicker = false
            },
        )
    }
}

@Composable
internal fun CodeRecordFilterBar(
    state: CodeRecordUiState,
    actions: CodeRecordActions,
) {
    var appExpanded by remember { mutableStateOf(false) }
    var simExpanded by remember { mutableStateOf(false) }
    val selectedSimLabel = state.selectedSimKey?.let { key ->
        state.simOptions.firstOrNull { it.key == key }?.label
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    ) {
        ListSearchField(state.searchQuery, actions.onSearchChange, stringResource(R.string.record_search_label))
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.weight(1f)) {
                StyleTextButton(
                    onClick = { appExpanded = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = state.selectedCompany
                            ?: stringResource(R.string.record_filter_all_apps),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        Icons.Rounded.ArrowDropDown,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(
                    expanded = appExpanded,
                    onDismissRequest = { appExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.record_filter_all_apps)) },
                        leadingIcon = if (state.selectedCompany == null) {
                            { Icon(Icons.Rounded.Check, contentDescription = null) }
                        } else {
                            null
                        },
                        onClick = {
                            actions.onCompanyFilterChange(null)
                            appExpanded = false
                        },
                    )
                    state.appOptions.forEach { company ->
                        DropdownMenuItem(
                            text = { Text(company) },
                            leadingIcon = if (state.selectedCompany == company) {
                                { Icon(Icons.Rounded.Check, contentDescription = null) }
                            } else {
                                null
                            },
                            onClick = {
                                actions.onCompanyFilterChange(company)
                                appExpanded = false
                            },
                        )
                    }
                }
            }
            Box(Modifier.weight(1f)) {
                StyleTextButton(
                    onClick = { simExpanded = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = selectedSimLabel
                            ?: stringResource(R.string.record_filter_all_sims),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        Icons.Rounded.ArrowDropDown,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(
                    expanded = simExpanded,
                    onDismissRequest = { simExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.record_filter_all_sims)) },
                        leadingIcon = if (state.selectedSimKey == null) {
                            { Icon(Icons.Rounded.Check, contentDescription = null) }
                        } else {
                            null
                        },
                        onClick = {
                            actions.onSimFilterChange(null)
                            simExpanded = false
                        },
                    )
                    state.simOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            leadingIcon = if (state.selectedSimKey == option.key) {
                                { Icon(Icons.Rounded.Check, contentDescription = null) }
                            } else {
                                null
                            },
                            onClick = {
                                actions.onSimFilterChange(option.key)
                                simExpanded = false
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SmsAppIcon(record: SmsMsg, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val context = LocalContext.current
    val iconRevision = AppIconResolver.iconRevision
    val icon by produceState<ImageBitmap?>(
        initialValue = null,
        record.iconPackage,
        record.company,
        iconRevision,
    ) {
        value = withContext(Dispatchers.IO) {
            withTimeoutOrNull(5_000) {
                val packageName = record.iconPackage
                if (!packageName.isNullOrBlank()) {
                    AppIconResolver.loadPackageIcon(context, packageName)
                } else {
                    AppIconResolver.loadIcon(context, record.company)
                }
            }
        }
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Image(
                bitmap = icon!!,
                contentDescription = record.company ?: record.sender,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Sms,
                contentDescription = record.company ?: record.sender,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

private fun appLabel(context: Context, packageName: String): String = runCatching {
    val manager = context.packageManager
    manager.getApplicationLabel(manager.getApplicationInfo(packageName, 0)).toString()
}.getOrDefault(packageName)

private data class AppIconChoice(
    val packageName: String,
    val label: String,
)

private fun appNameScore(query: String, label: String, packageName: String): Double {
    val q = normalizeAppName(query)
    if (q.isEmpty()) return 0.0
    val l = normalizeAppName(label)
    if (l.isEmpty()) return 0.0
    if (l == q) return 1.0
    if (l.contains(q) || q.contains(l)) return 0.95
    if (normalizeAppName(packageName).contains(q)) return 0.9

    val lcs = longestCommonSubsequence(q, l)
    val ratio = lcs.toDouble() / maxOf(q.length, l.length)
    val qPairs = q.windowed(2, 1).toSet()
    val lPairs = l.windowed(2, 1).toSet()
    val common = qPairs.intersect(lPairs).size
    val dice = if (qPairs.isEmpty() || lPairs.isEmpty()) 0.0
    else 2.0 * common / (qPairs.size + lPairs.size)
    return maxOf(ratio, dice) * 0.9
}

private fun normalizeAppName(value: String?): String =
    value.orEmpty().lowercase().filter { it.isLetterOrDigit() }

private fun longestCommonSubsequence(a: String, b: String): Int {
    if (a.isEmpty() || b.isEmpty()) return 0
    var previous = IntArray(b.length + 1)
    var current = IntArray(b.length + 1)
    for (i in 1..a.length) {
        for (j in 1..b.length) {
            current[j] = if (a[i - 1] == b[j - 1]) {
                previous[j - 1] + 1
            } else {
                maxOf(previous[j], current[j - 1])
            }
        }
        val swap = previous
        previous = current
        current = swap
        current.fill(0)
    }
    return previous[b.length]
}

@Composable
private fun AppIconPickerDialog(
    currentPackage: String?,
    seedQuery: String,
    onDismiss: () -> Unit,
    onClear: () -> Unit,
    onSelected: (String, String) -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var showXposed by rememberSaveable { mutableStateOf(false) }
    val catalog by produceState(initialValue = emptyList<AppCatalog.Entry>()) {
        value = withContext(Dispatchers.IO) { AppCatalog.load(context) }
    }
    val apps = remember(catalog, showXposed) {
        catalog.asSequence()
            .filter {
                it.hasCode &&
                        (it.isLaunchable || (showXposed && it.isXposedModule)) &&
                        (showXposed || !it.isXposedModule)
            }
            .map { AppIconChoice(it.packageName, it.label.trim()) }
            .filter { it.label.isNotEmpty() }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
            .toList()
    }
    val filteredApps = remember(apps, query, seedQuery) {
        val typed = query.trim()
        val effective = if (typed.isNotEmpty()) typed else seedQuery.trim()
        val base = if (typed.isEmpty()) {
            apps
        } else {
            apps.filter {
                it.label.contains(typed, ignoreCase = true) ||
                    it.packageName.contains(typed, ignoreCase = true) ||
                    appNameScore(effective, it.label, it.packageName) >= 0.3
            }
        }
        val scored = base.map { app ->
            app to appNameScore(effective, app.label, app.packageName)
        }
        val top = scored
            .filter { it.second > 0.0 }
            .sortedWith(compareByDescending<Pair<AppIconChoice, Double>> { it.second }
                .thenBy { it.first.label.lowercase() })
            .take(20)
            .map { it.first }
        val topPackages = top.mapTo(HashSet()) { it.packageName }
        when {
            typed.isNotEmpty() -> top + base
                .filterNot { it.packageName in topPackages }
                .filter {
                    it.label.contains(typed, ignoreCase = true) ||
                        it.packageName.contains(typed, ignoreCase = true)
                }
                .sortedBy { it.label.lowercase() }

            effective.isNotEmpty() -> top
            else -> base.sortedBy { it.label.lowercase() }
        }
    }

    StyleDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.record_edit_icon_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StyleTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.record_edit_icon_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                StyleTextButton(onClick = onClear, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.record_edit_icon_default))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.show_xposed_modules),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = showXposed, onCheckedChange = { showXposed = it })
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        val selected = app.packageName == currentPackage
                        val rowColor = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else if (LocalUiMode.current == UiMode.Miuix) {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        } else {
                            // MD3 弹窗本身是 surfaceContainerHigh，选中行需要再亮/暗一档才看得出背景条。
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(rowColor)
                                .clickable { onSelected(app.packageName, app.label) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppChoiceIcon(app.packageName)
                            Spacer(Modifier.size(12.dp))
                            Text(
                                text = (if (app.packageName == currentPackage) "✓ " else "") + app.label,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            StyleTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun AppChoiceIcon(packageName: String) {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(initialValue = null, packageName) {
        value = withContext(Dispatchers.IO) {
            withTimeoutOrNull(5_000) {
                AppIconResolver.loadPackageIcon(context, packageName)
            }
        }
    }
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Image(
                bitmap = icon!!,
                contentDescription = packageName,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Sms,
                contentDescription = packageName,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

internal fun SmsMsg.senderLabel(): String {
    val company = company?.trim().orEmpty()
    return if (company.isNotEmpty()) company else sender.orEmpty()
}

internal fun SmsMsg.codeLabel(): String = smsCode?.takeIf { it.isNotBlank() } ?: "—"

internal fun SmsMsg.hasBody(): Boolean = !body.isNullOrBlank()
