package com.linflame.xposedsmscode.ui.screen.data

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.common.constant.PrefConst
import com.linflame.xposedsmscode.common.utils.AppIconRuleStore
import com.linflame.xposedsmscode.common.utils.LogExporter
import com.linflame.xposedsmscode.common.utils.PrefSyncUtils
import com.linflame.xposedsmscode.common.utils.PreferenceRules
import com.linflame.xposedsmscode.common.utils.SimCardDataBinder
import com.linflame.xposedsmscode.feature.backup.AllDataBackup
import com.linflame.xposedsmscode.feature.backup.BackupScope
import com.linflame.xposedsmscode.feature.backup.CodeRecordsBackup
import com.linflame.xposedsmscode.feature.backup.SettingsBackup
import com.linflame.xposedsmscode.ui.component.settings.SettingsEntry
import com.linflame.xposedsmscode.ui.component.settings.SettingsGroup
import com.linflame.xposedsmscode.ui.component.settings.SettingsScaffold
import com.linflame.xposedsmscode.ui.compose.PrivacyNoticeDialog
import com.linflame.xposedsmscode.ui.compose.StyleDialog
import com.linflame.xposedsmscode.ui.compose.StyleTextButton
import com.linflame.xposedsmscode.ui.compose.rememberPreferenceRevision
import com.linflame.xposedsmscode.ui.record.compose.ComposeCodeRecordActivity
import com.linflame.xposedsmscode.ui.screen.notification.hasNotificationPermission
import com.linflame.xposedsmscode.ui.screen.settings.SimCardManagementActivity
import com.linflame.xposedsmscode.ui.screen.settings.WebDavSettingsActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


@Composable
fun DataScreen(
    context: Context,
    prefs: SharedPreferences,
    bottomInnerPadding: Dp,
) {
    val revision = rememberPreferenceRevision(prefs)
    val scope = rememberCoroutineScope()
    var showPrivacy by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val recordsEnabled = remember(revision) { prefs.getBoolean(PrefConst.KEY_ENABLE_CODE_RECORDS, true) }

    fun notify(text: String) {
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }

    fun runBackup(successMessage: () -> String, operation: () -> Boolean) {
        if (busy) return
        scope.launch {
            busy = true
            val success = withContext(Dispatchers.IO) { runCatching(operation).getOrDefault(false) }
            busy = false
            notify(if (success) successMessage() else context.getString(R.string.operation_failed))
        }
    }

    var pendingScope by remember { mutableStateOf(BackupScope.ALL) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var backupMenu by remember { mutableStateOf(false) }
    var restoreMenu by remember { mutableStateOf(false) }

    // ---- 模块日志：点击导出（自选路径，默认 Download）、长按清空（二次确认） ----
    var pendingLogText by remember { mutableStateOf<String?>(null) }
    var confirmClearLog by remember { mutableStateOf(false) }

    val logSaveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val text = pendingLogText
        pendingLogText = null
        if (result.resultCode != Activity.RESULT_OK || text == null) {
            return@rememberLauncherForActivityResult
        }
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching { LogExporter.writeTo(context, uri, text) }.getOrDefault(false)
            }
            notify(
                if (saved) context.getString(R.string.operation_success)
                else context.getString(R.string.operation_failed)
            )
        }
    }

    fun pickLogSaveTarget(text: String) {
        pendingLogText = text
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "text/plain"
            putExtra(Intent.EXTRA_TITLE, "XposedSmsCode-log-$stamp.txt")
            putExtra(
                android.provider.DocumentsContract.EXTRA_INITIAL_URI,
                LogExporter.defaultDownloadUri()
            )
        }
        runCatching { logSaveLauncher.launch(intent) }
            .onFailure { notify(context.getString(R.string.operation_failed)) }
    }

    fun exportLog() {
        if (busy) return
        scope.launch {
            busy = true
            val text = withContext(Dispatchers.IO) {
                runCatching { LogExporter.fetchText(context) }.getOrNull()
            }
            busy = false
            if (text.isNullOrBlank()) {
                notify(context.getString(R.string.log_empty))
            } else {
                pickLogSaveTarget(text)
            }
        }
    }

    fun clearLog() {
        if (busy) return
        scope.launch {
            busy = true
            val ok = withContext(Dispatchers.IO) {
                runCatching { LogExporter.clear(context) }.getOrDefault(false)
            }
            busy = false
            notify(
                context.getString(if (ok) R.string.log_clear_done else R.string.operation_failed)
            )
        }
    }

    fun performImport(uri: Uri, permissionRequested: Boolean, notificationGranted: Boolean) {
        runBackup(
            successMessage = {
                when {
                    permissionRequested && !notificationGranted -> {
                        PreferenceRules.setBoolean(prefs, PrefConst.KEY_NOTIFY_FROM_APP, false)
                        PrefSyncUtils.broadcastPreferences(context)
                        context.getString(R.string.import_notification_permission_denied)
                    }
                    permissionRequested ->
                        context.getString(R.string.import_notification_permission_granted)
                    else -> context.getString(R.string.operation_success)
                }
            },
            operation = {
                val success = when (pendingScope) {
                    BackupScope.SETTINGS -> SettingsBackup.importSettings(context, uri) >= 0
                    BackupScope.RECORDS -> CodeRecordsBackup.importRecords(context, uri) >= 0
                    BackupScope.ALL -> AllDataBackup.importAll(context, uri) >= 0
                }
                if (success && pendingScope != BackupScope.RECORDS) {
                    PrefSyncUtils.broadcastPreferences(context)
                    applyLauncherIconVisibility(context)
                    AppIconRuleStore.applyToRecords(context)
                    SimCardDataBinder.bindExisting(context)
                }
                success
            }
        )
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runBackup({ context.getString(R.string.operation_success) }) {
            when (pendingScope) {
                BackupScope.SETTINGS -> SettingsBackup.exportSettings(context, uri)
                BackupScope.RECORDS -> CodeRecordsBackup.exportRecords(context, uri)
                BackupScope.ALL -> AllDataBackup.exportAll(context, uri)
            }
        }
    }

    val importNotificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val uri = pendingImportUri
        pendingImportUri = null
        if (uri != null) {
            performImport(uri, permissionRequested = true, notificationGranted = granted)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val needsPermission = pendingScope != BackupScope.RECORDS &&
                prefs.getBoolean(PrefConst.KEY_SHOW_CODE_NOTIFICATION, true) &&
                prefs.getBoolean(PrefConst.KEY_NOTIFY_FROM_APP, false) &&
                !hasNotificationPermission(context)
        if (needsPermission) {
            // 先申请通知权限，等系统对话框关闭后再导入，避免和应用列表权限弹窗冲突。
            pendingImportUri = uri
            importNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            performImport(uri, permissionRequested = false, notificationGranted = true)
        }
    }

    fun startBackup(scope: BackupScope) {
        pendingScope = scope
        backupMenu = false
        val name = when (scope) {
            BackupScope.SETTINGS -> "xposedsmscode-settings.json"
            BackupScope.RECORDS -> "xposedsmscode-records.json"
            BackupScope.ALL -> "xposedsmscode-all.json"
        }
        exportLauncher.launch(name)
    }

    fun startRestore(scope: BackupScope) {
        pendingScope = scope
        restoreMenu = false
        importLauncher.launch(arrayOf("application/json", "*/*"))
    }

    SettingsScaffold(
        title = stringResource(R.string.tab_data),
        bottomInnerPadding = bottomInnerPadding,
        header = if (busy) {
            {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        } else null,
        groups = listOf(
            SettingsGroup(
                entries = listOf(
                    SettingsEntry.Switch(
                        title = stringResource(R.string.records_enable_title),
                        summary = stringResource(R.string.records_enable_summary),
                        icon = Icons.Rounded.Storage,
                        checked = recordsEnabled,
                        onCheckedChange = { value ->
                            PreferenceRules.setBoolean(prefs, PrefConst.KEY_ENABLE_CODE_RECORDS, value)
                            PrefSyncUtils.broadcastPreferences(context)
                        },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.records_history_title),
                        summary = stringResource(R.string.records_history_summary),
                        icon = Icons.Rounded.History,
                        onClick = { ComposeCodeRecordActivity.start(context) },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.sim_management_title),
                        summary = stringResource(R.string.sim_management_summary),
                        icon = Icons.Rounded.Phone,
                        onClick = { SimCardManagementActivity.start(context) },
                    ),
                )
            ),
            SettingsGroup(
                entries = listOf(
                    SettingsEntry.Custom {
                        BackupEntryRow(
                            icon = Icons.Rounded.Save,
                            title = stringResource(R.string.backup_data_title),
                            summary = stringResource(R.string.backup_data_summary),
                            onClick = {
                                restoreMenu = false
                                backupMenu = true
                            },
                        )
                    },
                    SettingsEntry.Custom {
                        BackupEntryRow(
                            icon = Icons.Rounded.Restore,
                            title = stringResource(R.string.restore_data_title),
                            summary = stringResource(R.string.restore_data_summary),
                            onClick = {
                                backupMenu = false
                                restoreMenu = true
                            },
                        )
                    },
                    SettingsEntry.Link(
                        title = stringResource(R.string.webdav_title),
                        summary = stringResource(R.string.webdav_summary),
                        icon = Icons.Rounded.Cloud,
                        onClick = { WebDavSettingsActivity.start(context) },
                    ),
                )
            ),
            SettingsGroup(
                entries = listOf(
                    SettingsEntry.Custom {
                        BackupEntryRow(
                            icon = Icons.Rounded.BugReport,
                            title = stringResource(R.string.log_title),
                            summary = stringResource(R.string.log_summary),
                            onClick = { exportLog() },
                            onLongClick = { confirmClearLog = true },
                        )
                    },
                    SettingsEntry.Link(
                        title = stringResource(R.string.privacy_entry_title),
                        summary = stringResource(R.string.privacy_entry_summary),
                        icon = Icons.Rounded.PrivacyTip,
                        onClick = { showPrivacy = true },
                    ),
                )
            ),
        )
    )

    if (backupMenu) {
        BackupScopeDialog(
            title = stringResource(R.string.backup_data_title),
            description = stringResource(R.string.backup_data_summary),
            onDismiss = { backupMenu = false },
            onSelected = { startBackup(it) },
        )
    }
    if (restoreMenu) {
        BackupScopeDialog(
            title = stringResource(R.string.restore_data_title),
            description = stringResource(R.string.restore_data_summary),
            onDismiss = { restoreMenu = false },
            onSelected = { startRestore(it) },
        )
    }

    if (showPrivacy) {
        PrivacyNoticeDialog(context) { showPrivacy = false }
    }

    if (confirmClearLog) {
        ClearLogDialog(
            onDismiss = { confirmClearLog = false },
            onConfirm = {
                confirmClearLog = false
                clearLog()
            },
        )
    }
}

@Composable
private fun ClearLogDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    StyleDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.log_clear_title)) },
        text = { Text(stringResource(R.string.log_clear_message)) },
        confirmButton = {
            StyleTextButton(onClick = onConfirm) {
                Text(stringResource(R.string.clear))
            }
        },
        dismissButton = {
            StyleTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BackupEntryRow(
    icon: ImageVector,
    title: String,
    summary: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick ?: onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BackupScopeDialog(
    title: String,
    description: String,
    onDismiss: () -> Unit,
    onSelected: (BackupScope) -> Unit,
) {
    StyleDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                StyleTextButton(
                    onClick = { onSelected(BackupScope.SETTINGS) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.backup_scope_settings))
                }
                StyleTextButton(
                    onClick = { onSelected(BackupScope.RECORDS) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.backup_scope_records))
                }
                StyleTextButton(
                    onClick = { onSelected(BackupScope.ALL) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.backup_scope_all))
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

private fun applyLauncherIconVisibility(context: Context) {
    runCatching {
        val visible = !context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(PrefConst.KEY_HIDE_LAUNCHER_ICON, false)
        val alias = android.content.ComponentName(context.packageName, context.packageName + ".HomeActivityAlias")
        context.packageManager.setComponentEnabledSetting(
            alias,
            if (visible) android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            android.content.pm.PackageManager.DONT_KILL_APP
        )
    }
}
