package com.linflame.xposedsmscode.ui.screen.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.linflame.xposedsmscode.BuildConfig
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.core.log.LogExporter
import com.linflame.xposedsmscode.data.db.entity.ApkVersion
import com.linflame.xposedsmscode.data.repository.DataRepository
import com.linflame.xposedsmscode.ui.UiMode
import com.linflame.xposedsmscode.ui.component.settings.SettingsActionRow
import com.linflame.xposedsmscode.ui.component.settings.SettingsEntry
import com.linflame.xposedsmscode.ui.component.settings.SettingsGroup
import com.linflame.xposedsmscode.ui.component.settings.SettingsScaffold
import com.linflame.xposedsmscode.ui.compose.SelectionRow
import com.linflame.xposedsmscode.ui.compose.StyleDialog
import com.linflame.xposedsmscode.ui.compose.StyleTextButton
import com.linflame.xposedsmscode.ui.compose.rememberPreferenceRevision
import com.linflame.xposedsmscode.ui.screen.common.AppUpdateDialog
import com.linflame.xposedsmscode.ui.screen.common.UpdateCheckResult
import com.linflame.xposedsmscode.ui.screen.common.localizedReleaseNotes
import com.linflame.xposedsmscode.ui.screen.common.plainReleaseNotes
import com.linflame.xposedsmscode.ui.screen.theme.ThemeActivity
import com.linflame.xposedsmscode.ui.component.settings.PageAction
import com.linflame.xposedsmscode.ui.theme.ThemePreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    context: Context,
    prefs: SharedPreferences,
    bottomInnerPadding: Dp,
    onAbout: () -> Unit,
) {
    val revision = rememberPreferenceRevision(prefs, PrefConst.KEY_UI_STYLE, PrefConst.KEY_UPDATE_CHANNEL)
    var showLanguage by rememberSaveable { mutableStateOf(false) }
    var updateState by remember { mutableStateOf<UpdateCheckResult?>(null) }
    val scope = rememberCoroutineScope()

    // ---- 模块日志：点击导出（自选路径，默认 Download）、长按清空（二次确认） ----
    var logBusy by remember { mutableStateOf(false) }
    var pendingLogText by remember { mutableStateOf<String?>(null) }
    var confirmClearLog by rememberSaveable { mutableStateOf(false) }

    fun notify(text: String) {
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }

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
        if (logBusy) return
        scope.launch {
            logBusy = true
            val text = withContext(Dispatchers.IO) {
                runCatching { LogExporter.fetchText(context) }.getOrNull()
            }
            logBusy = false
            if (text.isNullOrBlank()) {
                notify(context.getString(R.string.log_empty))
            } else {
                pickLogSaveTarget(text)
            }
        }
    }

    fun clearLog() {
        if (logBusy) return
        scope.launch {
            logBusy = true
            val ok = withContext(Dispatchers.IO) {
                runCatching { LogExporter.clear(context) }.getOrDefault(false)
            }
            logBusy = false
            notify(
                context.getString(if (ok) R.string.log_clear_done else R.string.operation_failed)
            )
        }
    }

    val uiMode = remember(revision) { ThemePreferences.uiMode(prefs) }
    val currentLanguage = AppCompatDelegate.getApplicationLocales().toLanguageTags()
    val updateChannel = remember(revision) {
        prefs.getString(PrefConst.KEY_UPDATE_CHANNEL, PrefConst.UPDATE_CHANNEL_DEFAULT)
            ?: PrefConst.UPDATE_CHANNEL_DEFAULT
    }

    // KernelSU 的 MIUIX 设置页用纯文字偏好项，Material 分段列表显示前置图标。
    fun materialIcon(icon: ImageVector) = icon.takeIf { uiMode == UiMode.Material }

    fun setUiMode(mode: UiMode) {
        prefs.edit().putString(PrefConst.KEY_UI_STYLE, mode.value).apply()
    }

    SettingsScaffold(
        title = stringResource(R.string.tab_settings),
        actions = { PageAction(Icons.Filled.Palette, R.string.settings_theme) { ThemeActivity.start(context) } },
        bottomInnerPadding = bottomInnerPadding,
        groups = listOf(
            SettingsGroup(
                entries = listOf(
                    SettingsEntry.Dropdown(
                        title = stringResource(R.string.settings_ui_mode),
                        summary = stringResource(R.string.settings_ui_mode_summary),
                        icon = materialIcon(Icons.Filled.DisplaySettings),
                        items = UiMode.entries.map { it.name },
                        selectedIndex = UiMode.entries.indexOf(uiMode),
                        onSelected = { index ->
                            setUiMode(UiMode.entries[index])
                        },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.settings_theme),
                        summary = stringResource(R.string.settings_theme_summary),
                        icon = materialIcon(Icons.Filled.Palette),
                        onClick = { ThemeActivity.start(context) },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.language_title),
                        summary = languageLabel(currentLanguage),
                        icon = materialIcon(Icons.Filled.Language),
                        onClick = { showLanguage = true },
                    ),
                )
            ),
            SettingsGroup(
                entries = listOf(
                    SettingsEntry.Link(
                        title = stringResource(R.string.update_title),
                        summary = stringResource(R.string.update_summary, BuildConfig.VERSION_NAME),
                        icon = materialIcon(Icons.Filled.SystemUpdate),
                        onClick = {
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    runCatching { DataRepository.getLatestVersion(context).blockingFirst() }
                                }
                                updateState = result.fold(
                                    { latest ->
                                        val hasUpdate = ApkVersion(BuildConfig.VERSION_NAME, "")
                                            .compareTo(ApkVersion(latest.versionName, "")) < 0
                                        UpdateCheckResult(
                                            latest.versionName,
                                            plainReleaseNotes(localizedReleaseNotes(context, latest.versionInfo)),
                                            hasUpdate,
                                            downloadUrl = latest.downloadUrl,
                                            releasePageUrl = DataRepository.getLatestReleasePageUrl(context),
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
                    SettingsEntry.Dropdown(
                        title = stringResource(R.string.update_channel_title),
                        summary = stringResource(R.string.update_channel_summary),
                        icon = materialIcon(Icons.Filled.SwapHoriz),
                        items = listOf("GitLab", "GitHub"),
                        selectedIndex = if (updateChannel == PrefConst.UPDATE_CHANNEL_GITHUB) 1 else 0,
                        onSelected = { index ->
                            prefs.edit().putString(
                                PrefConst.KEY_UPDATE_CHANNEL,
                                if (index == 1) PrefConst.UPDATE_CHANNEL_GITHUB
                                else PrefConst.UPDATE_CHANNEL_GITLAB,
                            ).apply()
                        },
                    ),
                )
            ),
            SettingsGroup(
                entries = listOf(
                    SettingsEntry.Link(
                        title = stringResource(R.string.donation_title),
                        summary = stringResource(R.string.donation_summary),
                        icon = materialIcon(Icons.Filled.Favorite),
                        onClick = { SponsorActivity.start(context) },
                    ),
                    SettingsEntry.Custom {
                        SettingsActionRow(
                            icon = materialIcon(Icons.Filled.BugReport),
                            title = stringResource(R.string.log_title),
                            summary = stringResource(R.string.log_summary),
                            onClick = { exportLog() },
                            onLongClick = { confirmClearLog = true },
                        )
                    },
                    SettingsEntry.Link(
                        title = stringResource(R.string.about_title),
                        summary = stringResource(R.string.about_summary),
                        icon = materialIcon(Icons.Filled.Info),
                        onClick = onAbout,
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

    if (confirmClearLog) {
        ClearLogDialog(
            onDismiss = { confirmClearLog = false },
            onConfirm = {
                confirmClearLog = false
                clearLog()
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
