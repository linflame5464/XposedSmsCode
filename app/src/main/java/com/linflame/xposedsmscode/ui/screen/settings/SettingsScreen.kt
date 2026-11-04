package com.linflame.xposedsmscode.ui.screen.settings

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Source
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.linflame.xposedsmscode.BuildConfig
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.common.constant.PrefConst
import com.linflame.xposedsmscode.common.utils.PreferenceRules
import com.linflame.xposedsmscode.common.utils.SystemAppModule
import com.linflame.xposedsmscode.data.db.entity.ApkVersion
import com.linflame.xposedsmscode.data.http.ApiConst
import com.linflame.xposedsmscode.data.repository.DataRepository
import com.linflame.xposedsmscode.ui.UiMode
import com.linflame.xposedsmscode.ui.component.settings.SettingsEntry
import com.linflame.xposedsmscode.ui.component.settings.SettingsGroup
import com.linflame.xposedsmscode.ui.component.settings.SettingsScaffold
import com.linflame.xposedsmscode.ui.compose.StyleDialog
import com.linflame.xposedsmscode.ui.compose.StyleTextButton
import com.linflame.xposedsmscode.ui.compose.SelectionRow
import com.linflame.xposedsmscode.ui.compose.rememberPreferenceRevision
import com.linflame.xposedsmscode.ui.screen.common.AppUpdateDialog
import com.linflame.xposedsmscode.ui.screen.common.UpdateCheckResult
import com.linflame.xposedsmscode.ui.screen.common.plainReleaseNotes
import com.linflame.xposedsmscode.ui.screen.theme.ThemeActivity
import com.linflame.xposedsmscode.ui.theme.ThemePreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(
    context: Context,
    prefs: SharedPreferences,
    bottomInnerPadding: Dp,
) {
    val revision = rememberPreferenceRevision(prefs)
    var showLanguage by rememberSaveable { mutableStateOf(false) }
    var updateState by remember { mutableStateOf<UpdateCheckResult?>(null) }
    val scope = rememberCoroutineScope()

    val uiMode = remember(revision) { ThemePreferences.uiMode(prefs) }
    val hideIcon = remember(revision) { prefs.getBoolean(PrefConst.KEY_HIDE_LAUNCHER_ICON, false) }
    val hideRecents = remember(revision) { prefs.getBoolean(PrefConst.KEY_HIDE_FROM_RECENTS, false) }
    val currentLanguage = AppCompatDelegate.getApplicationLocales().toLanguageTags()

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

    fun setUiMode(mode: UiMode) {
        prefs.edit().putString(PrefConst.KEY_UI_STYLE, mode.value).apply()
    }

    SettingsScaffold(
        title = stringResource(R.string.tab_settings),
        bottomInnerPadding = bottomInnerPadding,
        groups = listOf(
            SettingsGroup(
                entries = listOf(
                    SettingsEntry.Dropdown(
                        title = stringResource(R.string.settings_ui_mode),
                        summary = stringResource(R.string.settings_ui_mode_summary),
                        icon = Icons.Rounded.Settings,
                        items = UiMode.entries.map { it.name },
                        selectedIndex = if (uiMode == UiMode.Material) 1 else 0,
                        onSelected = { index ->
                            setUiMode(if (index == 0) UiMode.Miuix else UiMode.Material)
                        },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.settings_theme),
                        summary = stringResource(R.string.settings_theme_summary),
                        icon = Icons.Rounded.Palette,
                        onClick = { ThemeActivity.start(context) },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.language_title),
                        summary = languageLabel(currentLanguage),
                        icon = Icons.Rounded.Language,
                        onClick = { showLanguage = true },
                    ),
                )
            ),
            SettingsGroup(
                entries = listOf(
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
                )
            ),
            SettingsGroup(
                entries = listOf(
                    SettingsEntry.Link(
                        title = stringResource(R.string.update_title),
                        summary = stringResource(R.string.update_summary, BuildConfig.VERSION_NAME),
                        icon = Icons.Rounded.SystemUpdate,
                        onClick = {
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    runCatching { DataRepository.getLatestVersion().blockingFirst() }
                                }
                                updateState = result.fold(
                                    { latest ->
                                        val hasUpdate = ApkVersion(BuildConfig.VERSION_NAME, "")
                                            .compareTo(ApkVersion(latest.versionName, "")) < 0
                                        UpdateCheckResult(
                                            latest.versionName,
                                            plainReleaseNotes(latest.versionInfo),
                                            hasUpdate,
                                            downloadUrl = latest.downloadUrl,
                                        )
                                    },
                                    {
                                        UpdateCheckResult(
                                            "",
                                            "",
                                            false,
                                            it.localizedMessage ?: ""
                                        )
                                    }
                                )
                            }
                        },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.source_title),
                        summary = stringResource(R.string.source_summary),
                        icon = Icons.Rounded.Source,
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(ApiConst.GITLAB_PROJECT_URL))
                                )
                            }
                        },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.donation_title),
                        summary = stringResource(R.string.donation_summary),
                        icon = Icons.Rounded.Favorite,
                        onClick = { SponsorActivity.start(context) },
                    ),
                )
            ),
        )
    )

    if (showLanguage) {
        val tags = listOf(
            "" to R.string.language_system,
            "en" to R.string.language_en,
            "zh-CN" to R.string.language_zh_cn,
            "zh-TW" to R.string.language_zh_tw,
        )
        StyleDialog(
            onDismissRequest = { showLanguage = false },
            title = { Text(stringResource(R.string.language_dialog_title)) },
            text = {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tags.forEach { (tag, label) ->
                        SelectionRow(
                            stringResource(label),
                            currentLanguage == tag,
                            "language_option_${tag.ifEmpty { "system" }}"
                        ) {
                            showLanguage = false
                            AppCompatDelegate.setApplicationLocales(
                                if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList()
                                else LocaleListCompat.forLanguageTags(tag)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                StyleTextButton(onClick = { showLanguage = false }) {
                    Text(stringResource(R.string.close))
                }
            },
        )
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

    updateState?.let { state ->
        AppUpdateDialog(context, state) { updateState = null }
    }
}

@Composable
private fun languageLabel(tag: String): String = when {
    tag.isEmpty() -> stringResource(R.string.language_system)
    tag.startsWith("zh-TW") || tag.startsWith("zh-Hant") -> stringResource(R.string.language_zh_tw)
    tag.startsWith("zh") -> stringResource(R.string.language_zh_cn)
    else -> stringResource(R.string.language_en)
}

/**
 * 通过启用/禁用启动器别名来隐藏或显示桌面图标。
 */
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
