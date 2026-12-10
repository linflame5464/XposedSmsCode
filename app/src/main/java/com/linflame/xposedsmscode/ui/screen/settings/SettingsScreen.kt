package com.linflame.xposedsmscode.ui.screen.settings

import android.content.Context
import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.PrivacyTip
import com.linflame.xposedsmscode.core.log.LogExporter
import com.linflame.xposedsmscode.ui.component.settings.SettingsActionRow
import com.linflame.xposedsmscode.ui.compose.PrivacyNoticeDialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.core.os.LocaleListCompat
import com.linflame.xposedsmscode.BuildConfig
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.core.constant.PrefConst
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
import com.linflame.xposedsmscode.ui.screen.common.localizedReleaseNotes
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

    // ---- 模块日志：点击导出（自选路径，默认 Download）、长按清空（二次确认） ----
    var logBusy by remember { mutableStateOf(false) }
    var pendingLogText by remember { mutableStateOf<String?>(null) }
    var confirmClearLog by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }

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
                                            plainReleaseNotes(localizedReleaseNotes(context, latest.versionInfo)),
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
                    SettingsEntry.Custom {
                        SettingsActionRow(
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

