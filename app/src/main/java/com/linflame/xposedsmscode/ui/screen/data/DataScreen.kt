package com.linflame.xposedsmscode.ui.screen.data

import android.Manifest
import android.net.Uri
import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.core.util.AppIconRuleStore
import com.linflame.xposedsmscode.core.prefs.PrefSyncUtils
import com.linflame.xposedsmscode.core.prefs.PreferenceRules
import com.linflame.xposedsmscode.core.sim.SimCardDataBinder
import com.linflame.xposedsmscode.feature.backup.AllDataBackup
import com.linflame.xposedsmscode.feature.backup.BackupScope
import com.linflame.xposedsmscode.feature.backup.CodeRecordsBackup
import com.linflame.xposedsmscode.feature.backup.SettingsBackup
import com.linflame.xposedsmscode.feature.backup.WebDavSyncScheduler
import com.linflame.xposedsmscode.ui.component.settings.SettingsEntry
import com.linflame.xposedsmscode.ui.component.settings.SettingsActionRow
import com.linflame.xposedsmscode.ui.component.settings.SettingsGroup
import com.linflame.xposedsmscode.ui.component.settings.SettingsScaffold
import com.linflame.xposedsmscode.ui.component.material.ExpressiveSwitch
import com.linflame.xposedsmscode.ui.component.settings.PageAction
import com.linflame.xposedsmscode.ui.record.compose.RecordCleanupActivity
import androidx.compose.material.icons.rounded.AutoDelete
import com.linflame.xposedsmscode.ui.compose.StyleDialog
import com.linflame.xposedsmscode.ui.compose.StyleTextButton
import com.linflame.xposedsmscode.ui.compose.rememberPreferenceRevision
import com.linflame.xposedsmscode.ui.record.compose.ComposeCodeRecordActivity
import com.linflame.xposedsmscode.ui.screen.notification.hasNotificationPermission
import com.linflame.xposedsmscode.ui.screen.settings.SimCardManagementActivity
import com.linflame.xposedsmscode.ui.screen.settings.WebDavSettingsActivity
import com.linflame.xposedsmscode.ui.util.applyLauncherIconVisibility
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


@Composable
fun DataScreen(
    context: Context,
    prefs: SharedPreferences,
    bottomInnerPadding: Dp,
) {
    val revision = rememberPreferenceRevision(prefs, PrefConst.KEY_ENABLE_CODE_RECORDS)
    val scope = rememberCoroutineScope()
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

    // Both the document picker and permission prompt can outlive this Activity.
    // Keep their request state, not the running coroutine's busy flag.
    var pendingScope by rememberSaveable { mutableStateOf(BackupScope.ALL) }
    var pendingImportUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var menu by rememberSaveable { mutableStateOf<BackupMenu?>(null) }
    var includeWebDav by rememberSaveable { mutableStateOf(false) }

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
                    // Imported WebDAV settings may enable or change scheduled sync.
                    WebDavSyncScheduler.schedule(context, force = true)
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
                BackupScope.SETTINGS -> SettingsBackup.exportSettings(context, uri, includeWebDav)
                BackupScope.RECORDS -> CodeRecordsBackup.exportRecords(context, uri)
                BackupScope.ALL -> AllDataBackup.exportAll(context, uri, includeWebDav)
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
        menu = null
        val name = when (scope) {
            BackupScope.SETTINGS -> "xposedsmscode-settings.json"
            BackupScope.RECORDS -> "xposedsmscode-records.json"
            BackupScope.ALL -> "xposedsmscode-all.json"
        }
        exportLauncher.launch(name)
    }

    fun startRestore(scope: BackupScope) {
        pendingScope = scope
        menu = null
        importLauncher.launch(arrayOf("application/json", "*/*"))
    }

    SettingsScaffold(
        title = stringResource(R.string.tab_data),
        actions = {
            PageAction(Icons.Rounded.History, R.string.records_history_title) { ComposeCodeRecordActivity.start(context) }
        },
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
                        title = stringResource(R.string.record_clear_codes_title),
                        summary = stringResource(R.string.record_cleanup_options_summary),
                        icon = Icons.Rounded.AutoDelete,
                        onClick = { RecordCleanupActivity.start(context) },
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
                        SettingsActionRow(
                            icon = Icons.Rounded.Save,
                            title = stringResource(R.string.backup_data_title),
                            summary = stringResource(R.string.backup_data_summary),
                            onClick = {
                                if (!busy) {
                                    includeWebDav = false
                                    menu = BackupMenu.EXPORT
                                }
                            },
                        )
                    },
                    SettingsEntry.Custom {
                        SettingsActionRow(
                            icon = Icons.Rounded.Restore,
                            title = stringResource(R.string.restore_data_title),
                            summary = stringResource(R.string.restore_data_summary),
                            onClick = { if (!busy) menu = BackupMenu.IMPORT },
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
        )
    )

    if (menu == BackupMenu.EXPORT) {
        BackupScopeDialog(
            title = stringResource(R.string.backup_data_title),
            description = stringResource(R.string.backup_data_summary),
            onDismiss = { menu = null },
            onSelected = { startBackup(it) },
            includeWebDav = includeWebDav,
            onIncludeWebDavChange = { includeWebDav = it },
        )
    }
    if (menu == BackupMenu.IMPORT) {
        BackupScopeDialog(
            title = stringResource(R.string.restore_data_title),
            description = stringResource(R.string.restore_data_summary),
            onDismiss = { menu = null },
            onSelected = { startRestore(it) },
        )
    }
}

private enum class BackupMenu { EXPORT, IMPORT }

@Composable
private fun BackupScopeDialog(
    title: String,
    description: String,
    onDismiss: () -> Unit,
    onSelected: (BackupScope) -> Unit,
    includeWebDav: Boolean = false,
    onIncludeWebDavChange: ((Boolean) -> Unit)? = null,
) {
    val webDavLabel = stringResource(R.string.backup_include_webdav)
    StyleDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, modifier = Modifier.weight(1f))
                if (onIncludeWebDavChange != null) {
                    Text(
                        text = webDavLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                    ExpressiveSwitch(
                        checked = includeWebDav,
                        onCheckedChange = onIncludeWebDavChange,
                        modifier = Modifier.semantics { contentDescription = webDavLabel },
                    )
                }
            }
        },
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
