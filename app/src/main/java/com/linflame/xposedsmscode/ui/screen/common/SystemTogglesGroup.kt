package com.linflame.xposedsmscode.ui.screen.common

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.common.constant.PrefConst
import com.linflame.xposedsmscode.common.utils.PreferenceRules
import com.linflame.xposedsmscode.common.utils.SystemAppModule
import com.linflame.xposedsmscode.ui.component.settings.SettingsEntry
import com.linflame.xposedsmscode.ui.compose.StyleDialog
import com.linflame.xposedsmscode.ui.compose.StyleTextButton
import com.linflame.xposedsmscode.ui.compose.rememberPreferenceRevision
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 外观与本应用本身相关的三个开关：固化系统应用、隐藏最近任务、隐藏桌面图标。
 * 主页把它们和总开关放在同一个单元里，顺序为固化 → 隐藏最近任务 → 隐藏图标。
 */
@Composable
fun rememberSystemToggleEntries(context: Context, prefs: SharedPreferences): List<SettingsEntry> {
    val revision = rememberPreferenceRevision(prefs)
    val scope = rememberCoroutineScope()

    val hideIcon = remember(revision) { prefs.getBoolean(PrefConst.KEY_HIDE_LAUNCHER_ICON, false) }
    val hideRecents = remember(revision) { prefs.getBoolean(PrefConst.KEY_HIDE_FROM_RECENTS, false) }

    var systemStatus by remember { mutableStateOf<SystemAppModule.Status?>(null) }
    var systemBusy by remember { mutableStateOf(false) }
    var systemError by remember { mutableStateOf<String?>(null) }
    var systemRebootPrompt by remember { mutableStateOf<Boolean?>(null) }
    var systemNeedMeta by remember { mutableStateOf(false) }

    suspend fun refreshSystemStatus() {
        systemStatus = withContext(Dispatchers.IO) { SystemAppModule.queryStatus(context) }
    }

    LaunchedEffect(Unit) { refreshSystemStatus() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        scope.launch { refreshSystemStatus() }
    }

    val systemInstalled = systemStatus?.installed == true
    val systemRootAvailable = systemStatus?.rootAvailable == true
    val systemSummary = when {
        systemBusy -> stringResource(
            if (systemInstalled) R.string.system_app_removing else R.string.system_app_installing
        )
        systemStatus == null -> stringResource(R.string.system_app_checking)
        !systemRootAvailable -> stringResource(R.string.system_app_summary)
        systemInstalled && systemStatus?.metaModuleAvailable == false ->
            stringResource(R.string.system_app_meta_missing)
        systemInstalled -> stringResource(
            if (systemStatus?.active == true) R.string.system_app_active
            else R.string.system_app_installed
        )
        else -> stringResource(R.string.system_app_summary)
    }

    fun changeSystemModule(enable: Boolean) {
        if (systemBusy) return
        systemBusy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                if (enable) SystemAppModule.install(context)
                else SystemAppModule.uninstall()
            }
            systemBusy = false
            result.fold(
                onSuccess = {
                    refreshSystemStatus()
                    systemRebootPrompt = enable
                },
                onFailure = { throwable ->
                    systemError = context.getString(
                        if (enable) R.string.system_app_install_failed
                        else R.string.system_app_remove_failed,
                        throwable.localizedMessage ?: "unknown",
                    )
                },
            )
        }
    }

    systemError?.let { message ->
        StyleDialog(
            onDismissRequest = { systemError = null },
            title = { Text(stringResource(R.string.notice)) },
            text = { Text(message) },
            confirmButton = {
                StyleTextButton(onClick = { systemError = null }) {
                    Text(stringResource(R.string.confirm))
                }
            },
        )
    }

    if (systemNeedMeta) {
        StyleDialog(
            onDismissRequest = { systemNeedMeta = false },
            title = { Text(stringResource(R.string.system_app_meta_title)) },
            text = { Text(stringResource(R.string.system_app_meta_summary)) },
            confirmButton = {
                StyleTextButton(onClick = {
                    systemNeedMeta = false
                    changeSystemModule(true)
                }) {
                    Text(stringResource(R.string.system_app_meta_continue))
                }
            },
            dismissButton = {
                StyleTextButton(onClick = { systemNeedMeta = false }) {
                    Text(stringResource(R.string.system_app_meta_cancel))
                }
            },
        )
    }

    systemRebootPrompt?.let { enabled ->
        StyleDialog(
            onDismissRequest = { systemRebootPrompt = null },
            title = { Text(stringResource(R.string.system_app_reboot_title)) },
            text = {
                Text(
                    stringResource(
                        if (enabled) R.string.system_app_reboot_install
                        else R.string.system_app_reboot_remove
                    )
                )
            },
            confirmButton = {
                StyleTextButton(
                    onClick = {
                        systemRebootPrompt = null
                        scope.launch(Dispatchers.IO) { SystemAppModule.reboot() }
                    }
                ) {
                    Text(stringResource(R.string.system_app_reboot_now))
                }
            },
            dismissButton = {
                StyleTextButton(onClick = { systemRebootPrompt = null }) {
                    Text(stringResource(R.string.system_app_later))
                }
            },
        )
    }

    return listOf(
        SettingsEntry.Switch(
            title = stringResource(R.string.system_app_title),
            summary = systemSummary,
            icon = Icons.Rounded.Tune,
            checked = systemInstalled,
            enabled = systemStatus != null && systemRootAvailable && !systemBusy,
            onCheckedChange = { enable ->
                if (enable && systemStatus?.metaModuleAvailable == false) {
                    systemNeedMeta = true
                } else {
                    changeSystemModule(enable)
                }
            },
        ),
        SettingsEntry.Switch(
            title = stringResource(R.string.hide_recents_title),
            summary = stringResource(R.string.hide_recents_summary),
            icon = Icons.Rounded.VisibilityOff,
            checked = hideRecents,
            onCheckedChange = { value ->
                PreferenceRules.setBoolean(prefs, PrefConst.KEY_HIDE_FROM_RECENTS, value)
                (context as? com.linflame.xposedsmscode.ui.compose.StyledActivity)
                    ?.setTaskExcludedFromRecents(value)
            },
        ),
        SettingsEntry.Switch(
            title = stringResource(R.string.hide_icon_title),
            summary = stringResource(R.string.hide_icon_summary),
            icon = if (hideIcon) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
            checked = hideIcon,
            onCheckedChange = { value ->
                PreferenceRules.setBoolean(prefs, PrefConst.KEY_HIDE_LAUNCHER_ICON, value)
                setLauncherIconVisible(context, !value)
            },
        ),
    )
}

private fun setLauncherIconVisible(context: Context, visible: Boolean) {
    try {
        val alias = android.content.ComponentName(
            context.packageName, context.packageName + ".HomeActivityAlias"
        )
        context.packageManager.setComponentEnabledSetting(
            alias,
            if (visible) android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            android.content.pm.PackageManager.DONT_KILL_APP
        )
    } catch (_: Throwable) {
    }
}
