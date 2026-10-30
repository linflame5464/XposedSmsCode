package com.linflame.xposedsmscode.ui.screen.notification

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CancelScheduleSend
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.common.constant.PrefConst
import com.linflame.xposedsmscode.common.utils.PrefSyncUtils
import com.linflame.xposedsmscode.common.utils.PreferenceRules
import com.linflame.xposedsmscode.ui.component.settings.SettingsEntry
import com.linflame.xposedsmscode.ui.component.settings.SettingsGroup
import com.linflame.xposedsmscode.ui.component.settings.SettingsScaffold
import com.linflame.xposedsmscode.ui.compose.rememberPreferenceRevision
import com.linflame.xposedsmscode.ui.screen.common.AppChoiceDialog

@Composable
fun NotificationScreen(
    context: Context,
    prefs: SharedPreferences,
    bottomInnerPadding: Dp,
) {
    val revision = rememberPreferenceRevision(prefs)
    var showRetention by rememberSaveable { mutableStateOf(false) }
    var permissionGranted by remember { mutableStateOf(hasNotificationPermission(context)) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionGranted = granted
        if (!granted) {
            PreferenceRules.setBoolean(prefs, PrefConst.KEY_NOTIFY_FROM_APP, false)
            PrefSyncUtils.broadcastPreferences(context)
            Toast.makeText(context, R.string.notification_permission_denied, Toast.LENGTH_SHORT).show()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        permissionGranted = hasNotificationPermission(context)
    }

    val showNotification = remember(revision) { prefs.getBoolean(PrefConst.KEY_SHOW_CODE_NOTIFICATION, true) }
    val notifyFromApp = remember(revision) { prefs.getBoolean(PrefConst.KEY_NOTIFY_FROM_APP, false) }
    val autoCancel = remember(revision) { prefs.getBoolean(PrefConst.KEY_AUTO_CANCEL_CODE_NOTIFICATION, false) }
    val retention = remember(revision) {
        prefs.getString(PrefConst.KEY_NOTIFICATION_RETENTION_TIME, PrefConst.NOTIFICATION_RETENTION_TIME_DEFAULT)
            ?: PrefConst.NOTIFICATION_RETENTION_TIME_DEFAULT
    }

    fun setBoolean(key: String, value: Boolean) {
        PreferenceRules.setBoolean(prefs, key, value)
        PrefSyncUtils.broadcastPreferences(context)
    }

    val entries = buildList {
        add(
            SettingsEntry.Switch(
                title = stringResource(R.string.notification_show_title),
                summary = stringResource(R.string.notification_show_summary),
                icon = Icons.Rounded.Notifications,
                checked = showNotification,
                onCheckedChange = { setBoolean(PrefConst.KEY_SHOW_CODE_NOTIFICATION, it) },
            )
        )
        add(
            SettingsEntry.Switch(
                title = stringResource(R.string.notification_from_app_title),
                summary = stringResource(R.string.notification_from_app_summary),
                icon = Icons.Rounded.NotificationsActive,
                checked = notifyFromApp,
                onCheckedChange = { value ->
                    setBoolean(PrefConst.KEY_NOTIFY_FROM_APP, value)
                    if (value && !hasNotificationPermission(context)) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
            )
        )
        if (showNotification && notifyFromApp && !permissionGranted) {
            add(
                SettingsEntry.Link(
                    title = stringResource(R.string.notification_permission_title),
                    summary = stringResource(R.string.notification_permission_summary),
                    icon = Icons.Rounded.WarningAmber,
                    onClick = { permission.launch(Manifest.permission.POST_NOTIFICATIONS) },
                )
            )
        }
        add(
            SettingsEntry.Switch(
                title = stringResource(R.string.notification_auto_cancel_title),
                summary = stringResource(R.string.notification_auto_cancel_summary),
                icon = Icons.Rounded.CancelScheduleSend,
                checked = autoCancel,
                onCheckedChange = { setBoolean(PrefConst.KEY_AUTO_CANCEL_CODE_NOTIFICATION, it) },
            )
        )
        add(
            SettingsEntry.Link(
                title = stringResource(R.string.retention_title),
                summary = stringResource(R.string.retention_summary, retention.toIntOrNull() ?: 0),
                icon = Icons.Rounded.Schedule,
                value = retention + "s",
                onClick = { showRetention = true },
            )
        )
    }

    SettingsScaffold(
        title = stringResource(R.string.tab_notifications),
        bottomInnerPadding = bottomInnerPadding,
        groups = listOf(SettingsGroup(entries = entries)),
    )

    if (showRetention) {
        AppChoiceDialog(
            title = context.getString(R.string.retention_dialog_title),
            options = listOf(
                context.getString(R.string.retention_5s) to "5",
                context.getString(R.string.retention_10s) to "10",
                context.getString(R.string.retention_30s) to "30",
                context.getString(R.string.retention_1m) to "60",
                context.getString(R.string.retention_5m) to "300",
            ),
            current = retention,
            onDismiss = { showRetention = false },
            onSelect = {
                prefs.edit().putString(PrefConst.KEY_NOTIFICATION_RETENTION_TIME, it).apply()
                PrefSyncUtils.broadcastPreferences(context)
                showRetention = false
            },
        )
    }
}

/** Android 13+ 的运行时通知权限；由 Xposed 电话进程发出的通知不受此限制。 */
fun hasNotificationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
