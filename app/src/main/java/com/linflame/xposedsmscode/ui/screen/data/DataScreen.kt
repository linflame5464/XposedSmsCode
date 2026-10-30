package com.linflame.xposedsmscode.ui.screen.data

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.common.constant.PrefConst
import com.linflame.xposedsmscode.common.utils.PrefSyncUtils
import com.linflame.xposedsmscode.common.utils.PreferenceRules
import com.linflame.xposedsmscode.feature.backup.CodeRecordsBackup
import com.linflame.xposedsmscode.feature.backup.SettingsBackup
import com.linflame.xposedsmscode.ui.component.settings.SettingsEntry
import com.linflame.xposedsmscode.ui.component.settings.SettingsGroup
import com.linflame.xposedsmscode.ui.component.settings.SettingsScaffold
import com.linflame.xposedsmscode.ui.compose.PrivacyNoticeDialog
import com.linflame.xposedsmscode.ui.compose.rememberPreferenceRevision
import com.linflame.xposedsmscode.ui.record.compose.ComposeCodeRecordActivity
import com.linflame.xposedsmscode.ui.screen.notification.hasNotificationPermission
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val verboseLog = remember(revision) { prefs.getBoolean(PrefConst.KEY_VERBOSE_LOG_MODE, false) }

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

    val importNotificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            PreferenceRules.setBoolean(prefs, PrefConst.KEY_NOTIFY_FROM_APP, false)
            PrefSyncUtils.broadcastPreferences(context)
            notify(context.getString(R.string.import_notification_permission_denied))
        } else {
            notify(context.getString(R.string.import_notification_permission_granted))
        }
    }
    val exportSettings = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runBackup({ context.getString(R.string.operation_success) }) {
            SettingsBackup.exportSettings(context, uri)
        }
    }
    val importSettings = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runBackup(
            successMessage = {
                val needsPermission = prefs.getBoolean(PrefConst.KEY_SHOW_CODE_NOTIFICATION, true) &&
                        prefs.getBoolean(PrefConst.KEY_NOTIFY_FROM_APP, false) &&
                        !hasNotificationPermission(context)
                if (needsPermission) {
                    importNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    context.getString(R.string.import_request_notification_permission)
                } else {
                    context.getString(R.string.operation_success)
                }
            },
            operation = {
                (SettingsBackup.importSettings(context, uri) >= 0).also {
                    if (it) {
                        PrefSyncUtils.broadcastPreferences(context)
                        applyLauncherIconVisibility(context)
                    }
                }
            }
        )
    }
    val exportRecords = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runBackup({ context.getString(R.string.operation_success) }) {
            CodeRecordsBackup.exportRecords(context, uri)
        }
    }
    val importRecords = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runBackup({ context.getString(R.string.operation_success) }) {
            CodeRecordsBackup.importRecords(context, uri) >= 0
        }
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
                )
            ),
            SettingsGroup(
                entries = listOf(
                    SettingsEntry.Link(
                        title = stringResource(R.string.export_settings_title),
                        summary = stringResource(R.string.export_settings_summary),
                        icon = Icons.Rounded.Save,
                        onClick = { exportSettings.launch("xposedsmscode-settings.json") },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.import_settings_title),
                        summary = stringResource(R.string.import_settings_summary),
                        icon = Icons.Rounded.Restore,
                        onClick = { importSettings.launch(arrayOf("application/json", "*/*")) },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.export_records_title),
                        summary = stringResource(R.string.export_records_summary),
                        icon = Icons.Rounded.FileDownload,
                        onClick = { exportRecords.launch("xposedsmscode-records.json") },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.import_records_title),
                        summary = stringResource(R.string.import_records_summary),
                        icon = Icons.Rounded.FileUpload,
                        onClick = { importRecords.launch(arrayOf("application/json", "*/*")) },
                    ),
                )
            ),
            SettingsGroup(
                entries = listOf(
                    SettingsEntry.Switch(
                        title = stringResource(R.string.verbose_log_title),
                        summary = stringResource(R.string.verbose_log_summary),
                        icon = Icons.Rounded.BugReport,
                        checked = verboseLog,
                        onCheckedChange = { value ->
                            PreferenceRules.setBoolean(prefs, PrefConst.KEY_VERBOSE_LOG_MODE, value)
                            PrefSyncUtils.broadcastPreferences(context)
                        },
                    ),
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

    if (showPrivacy) {
        PrivacyNoticeDialog(context) { showPrivacy = false }
    }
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
