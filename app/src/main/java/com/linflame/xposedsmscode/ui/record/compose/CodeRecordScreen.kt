package com.linflame.xposedsmscode.ui.record.compose

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.material3.SnackbarDuration as M3SnackbarDuration
import androidx.compose.material3.SnackbarHostState as M3SnackbarHostState
import androidx.compose.material3.SnackbarResult as M3SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.common.utils.ClipboardUtils
import com.linflame.xposedsmscode.common.utils.XLog
import com.linflame.xposedsmscode.data.db.DBManager
import com.linflame.xposedsmscode.data.db.entity.SmsMsg
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.SnackbarDuration as MiuixSnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState as MiuixSnackbarHostState
import top.yukonga.miuix.kmp.basic.SnackbarResult as MiuixSnackbarResult

/** 记录页的不可变 UI 状态，Material 3 / MIUIX 两套皮肤共用。 */
internal data class CodeRecordUiState(
    val records: List<SmsMsg> = emptyList(),
    val editing: Boolean = false,
    val selectedIds: Set<Long> = emptySet(),
    val isRefreshing: Boolean = true,
    val detail: SmsMsg? = null
) {
    val allSelected: Boolean
        get() = records.isNotEmpty() && records.all { it.id?.let(selectedIds::contains) == true }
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
    val onCopySms: (SmsMsg) -> Unit
)

@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun CodeRecordScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val style = LocalUiMode.current
    val scope = rememberCoroutineScope()

    val m3Snackbar = remember { M3SnackbarHostState() }
    val miuixSnackbar = remember { MiuixSnackbarHostState() }

    var records by remember { mutableStateOf<List<SmsMsg>>(emptyList()) }
    var isRefreshing by remember { mutableStateOf(true) }
    var editing by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var detail by remember { mutableStateOf<SmsMsg?>(null) }
    var refreshToken by remember { mutableIntStateOf(0) }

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
        if (records.isNotEmpty()) {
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
        editing = true
        record.id?.let { selectedIds = selectedIds + it }
    }

    fun toggleSelectAll() {
        selectedIds = if (records.isNotEmpty() && records.all { it.id?.let(selectedIds::contains) == true }) {
            emptySet()
        } else {
            records.mapNotNull { it.id }.toSet()
        }
    }

    fun deleteSelected() {
        val ids = selectedIds
        val items = records.filter { it.id?.let(ids::contains) == true }
        if (items.isEmpty()) {
            exitEdit()
            return
        }
        records = records.filterNot { it.id?.let(ids::contains) == true }
        editing = false
        selectedIds = emptySet()
        scope.launch {
            try {
                withContext(Dispatchers.IO) { DBManager.get(context).removeSmsMsgList(items) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                records = (records + items).distinctBy { it.id }.sortedByDescending { it.date }
                notify(context.getString(R.string.delete_failed))
                return@launch
            }
            val undo = notify(
                context.getString(R.string.some_items_removed, items.size),
                context.getString(R.string.revoke)
            )
            if (undo) {
                withContext(Dispatchers.IO) {
                    DBManager.get(context).addSmsMsgList(items)
                }
                records = (records + items).sortedByDescending { it.date }
            }
        }
    }

    androidx.compose.runtime.LaunchedEffect(refreshToken) {
        isRefreshing = true
        records = try {
            withContext(Dispatchers.IO) {
                DBManager.get(context).queryAllSmsMsg()
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            XLog.e("Failed to load SMS code records", t)
            emptyList()
        } finally {
            isRefreshing = false
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refresh()
    }

    BackHandler(enabled = editing) {
        exitEdit()
    }

    val state = CodeRecordUiState(
        records = records,
        editing = editing,
        selectedIds = selectedIds,
        isRefreshing = isRefreshing,
        detail = detail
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
        onShowDetails = { detail = it },
        onDismissDetails = { detail = null },
        onCopyCode = { copyCode(it) },
        onCopySms = { copySms(it) }
    )

    when (style) {
        UiMode.Material -> Material3CodeRecordScaffold(
            state = state,
            actions = actions,
            snackbarHostState = m3Snackbar
        )

        UiMode.Miuix -> MiuixCodeRecordScaffold(
            state = state,
            actions = actions,
            snackbarHostState = miuixSnackbar
        )
    }
}

@Composable
internal fun SmsAppIcon(record: SmsMsg, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(initialValue = null, record.company) {
        value = withContext(Dispatchers.IO) {
            AppIconResolver.loadIcon(context, record.company)
                ?.toBitmap(96, 96)
                ?.asImageBitmap()
        }
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer),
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

internal fun SmsMsg.senderLabel(): String {
    val company = company?.trim().orEmpty()
    return if (company.isNotEmpty()) company else sender.orEmpty()
}

internal fun SmsMsg.codeLabel(): String = smsCode?.takeIf { it.isNotBlank() } ?: "—"

internal fun SmsMsg.hasBody(): Boolean = !body.isNullOrBlank()
