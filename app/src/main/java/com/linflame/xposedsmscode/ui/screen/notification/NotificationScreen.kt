package com.linflame.xposedsmscode.ui.screen.notification

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CancelScheduleSend
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.core.constant.NotificationConst
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.core.util.AppNotificationAccess
import com.linflame.xposedsmscode.core.prefs.PrefSyncUtils
import com.linflame.xposedsmscode.core.prefs.PreferenceRules
import com.linflame.xposedsmscode.ui.component.settings.SettingsEntry
import com.linflame.xposedsmscode.ui.component.settings.SettingsGroup
import com.linflame.xposedsmscode.ui.component.settings.SettingsScaffold
import com.linflame.xposedsmscode.ui.compose.rememberPreferenceRevision
import com.linflame.xposedsmscode.ui.screen.common.AppChoiceDialog

@Composable
fun NotificationScreen(
    context: Context,
    prefs: SharedPreferences,
    onBack: () -> Unit,
    onOpenHome: () -> Unit,
) {
    val revision = rememberPreferenceRevision(
        prefs,
        PrefConst.KEY_SHOW_CODE_NOTIFICATION, PrefConst.KEY_SHOW_TOAST, PrefConst.KEY_NOTIFY_FROM_APP,
        PrefConst.KEY_AUTO_CANCEL_CODE_NOTIFICATION, PrefConst.KEY_NOTIFICATION_RETENTION_TIME,
    )
    var showRetention by rememberSaveable { mutableStateOf(false) }
    var access by remember(context) { mutableStateOf(AppNotificationAccess.read(context)) }
    var batteryOptimized by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        access = AppNotificationAccess.read(context)
        if (granted && access == AppNotificationAccess.READY &&
            prefs.getBoolean(PrefConst.KEY_SHOW_CODE_NOTIFICATION, true) &&
            prefs.getBoolean(PrefConst.KEY_NOTIFY_FROM_APP, false) &&
            !isIgnoringBatteryOptimizations(context)
        ) {
            requestBatteryOptimization(context)
        }
        if (!granted) {
            Toast.makeText(context, R.string.notification_permission_denied, Toast.LENGTH_SHORT).show()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        access = AppNotificationAccess.read(context)
        batteryOptimized = isIgnoringBatteryOptimizations(context)
    }

    val showNotification = remember(revision) { prefs.getBoolean(PrefConst.KEY_SHOW_CODE_NOTIFICATION, true) }
    // Toast 也是一种“识别后的提示”，统一放在通知页
    val showToast = remember(revision) { prefs.getBoolean(PrefConst.KEY_SHOW_TOAST, true) }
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

    val alerts = buildList {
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
                title = stringResource(R.string.pref_toast_title),
                summary = stringResource(R.string.pref_toast_summary),
                icon = Icons.Rounded.Campaign,
                checked = showToast,
                onCheckedChange = { setBoolean(PrefConst.KEY_SHOW_TOAST, it) },
            )
        )
    }
    val delivery = buildList {
        add(
            SettingsEntry.Switch(
                title = stringResource(R.string.notification_from_app_title),
                summary = stringResource(R.string.notification_from_app_summary),
                icon = Icons.Rounded.NotificationsActive,
                checked = notifyFromApp,
                onCheckedChange = { value ->
                    setBoolean(PrefConst.KEY_NOTIFY_FROM_APP, value)
                    access = AppNotificationAccess.read(context)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        value && showNotification && access == AppNotificationAccess.NEEDS_PERMISSION
                    ) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else if (value && showNotification && access == AppNotificationAccess.READY &&
                        !isIgnoringBatteryOptimizations(context)
                    ) {
                        requestBatteryOptimization(context)
                    }
                },
            )
        )
        if (notifyFromApp && showNotification && access != AppNotificationAccess.READY) {
            val reason = when (access) {
                AppNotificationAccess.NEEDS_PERMISSION -> R.string.notification_permission_summary
                AppNotificationAccess.APP_DISABLED -> R.string.notification_app_disabled
                AppNotificationAccess.CHANNEL_DISABLED -> R.string.notification_channel_disabled
                else -> R.string.notification_status_unknown
            }
            add(SettingsEntry.Link(
                title = stringResource(R.string.notification_permission_title),
                summary = stringResource(reason),
                icon = Icons.Rounded.WarningAmber,
                onClick = { openNotificationSettings(context, access) },
            ))
        }
        if (notifyFromApp && showNotification && access == AppNotificationAccess.READY && !batteryOptimized) {
            add(
                SettingsEntry.Link(
                    title = stringResource(R.string.notification_battery_title),
                    summary = stringResource(R.string.notification_battery_summary),
                    icon = Icons.Rounded.BatterySaver,
                    onClick = { requestBatteryOptimization(context) },
                )
            )
        }
        if (notifyFromApp && showNotification && access == AppNotificationAccess.READY && !isSystemApp(context)) {
            add(
                SettingsEntry.Link(
                    title = stringResource(R.string.notification_system_app_title),
                    summary = stringResource(R.string.notification_system_app_summary),
                    icon = Icons.Rounded.Security,
                    onClick = onOpenHome,
                )
            )
        }
    }
    val expiry = buildList {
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
        onBack = onBack,
        bottomInnerPadding = 32.dp,
        groups = listOf(
            SettingsGroup(entries = alerts),
            SettingsGroup(entries = delivery),
            SettingsGroup(entries = expiry),
        ),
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

private fun openNotificationSettings(context: Context, access: AppNotificationAccess) {
    val app = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    val channel = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .putExtra(Settings.EXTRA_CHANNEL_ID, NotificationConst.CHANNEL_ID_SMSCODE_NOTIFICATION)
    val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    val choices = if (access == AppNotificationAccess.CHANNEL_DISABLED) listOf(channel, app, details) else listOf(app, details)
    for (intent in choices) {
        if (runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
    }
    Toast.makeText(context, R.string.operation_failed, Toast.LENGTH_SHORT).show()
}

private fun isIgnoringBatteryOptimizations(context: Context): Boolean =
    (context.getSystemService(PowerManager::class.java))
        ?.isIgnoringBatteryOptimizations(context.packageName) == true

private fun isSystemApp(context: Context): Boolean {
    val flags = context.applicationInfo.flags
    return flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
}

private fun requestBatteryOptimization(context: Context) {
    val packageUri = Uri.parse("package:" + context.packageName)
    val request = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(request) }.onFailure {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
