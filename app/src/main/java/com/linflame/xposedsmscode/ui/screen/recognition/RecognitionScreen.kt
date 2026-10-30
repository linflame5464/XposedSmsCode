package com.linflame.xposedsmscode.ui.screen.recognition

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.common.constant.PrefConst
import com.linflame.xposedsmscode.common.utils.ModuleUtils
import com.linflame.xposedsmscode.common.utils.PrefSyncUtils
import com.linflame.xposedsmscode.common.utils.PreferenceRules
import com.linflame.xposedsmscode.ui.component.ModuleStatusCard
import com.linflame.xposedsmscode.ui.component.settings.SettingsEntry
import com.linflame.xposedsmscode.ui.component.settings.SettingsGroup
import com.linflame.xposedsmscode.ui.component.settings.SettingsScaffold
import com.linflame.xposedsmscode.ui.compose.rememberPreferenceRevision
import com.linflame.xposedsmscode.ui.rule.CodeRulesActivity
import com.linflame.xposedsmscode.ui.screen.common.AppParserTestDialog
import com.linflame.xposedsmscode.ui.screen.common.AppTextInputDialog
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Sms

@Composable
fun RecognitionScreen(
    context: Context,
    prefs: SharedPreferences,
    bottomInnerPadding: Dp,
) {
    val revision = rememberPreferenceRevision(prefs)
    var showKeywords by rememberSaveable { mutableStateOf(false) }
    var showParser by rememberSaveable { mutableStateOf(false) }

    val statusPrefs = remember(context) { context.getSharedPreferences("module_status", Context.MODE_PRIVATE) }
    val statusRevision = rememberPreferenceRevision(statusPrefs)
    val active = remember(statusRevision) { ModuleUtils.isModuleEnabled(context) }
    val apiVersion = remember(statusRevision) { ModuleUtils.getApiVersion(context) }

    val enabled = remember(revision) { prefs.getBoolean(PrefConst.KEY_ENABLE, true) }
    val dedup = remember(revision) { prefs.getBoolean(PrefConst.KEY_DEDUPLICATE_SMS, false) }
    val toast = remember(revision) { prefs.getBoolean(PrefConst.KEY_SHOW_TOAST, true) }
    val keywords = remember(revision) {
        prefs.getString(PrefConst.KEY_SMSCODE_KEYWORDS, PrefConst.SMSCODE_KEYWORDS_DEFAULT)
            ?: PrefConst.SMSCODE_KEYWORDS_DEFAULT
    }

    SettingsScaffold(
        title = stringResource(R.string.tab_recognition),
        bottomInnerPadding = bottomInnerPadding,
        header = {
            ModuleStatusCard(
                title = stringResource(if (active) R.string.module_active else R.string.module_inactive),
                summary = if (active) {
                    context.getString(R.string.module_api_version, apiVersion)
                } else {
                    context.getString(R.string.module_inactive_hint)
                },
                active = active,
            )
        },
        groups = listOf(
            SettingsGroup(
                entries = listOf(
                    SettingsEntry.Switch(
                        title = stringResource(R.string.pref_enable_title),
                        summary = stringResource(R.string.pref_enable_summary),
                        icon = Icons.Rounded.Sms,
                        checked = enabled,
                        onCheckedChange = { value ->
                            PreferenceRules.setBoolean(prefs, PrefConst.KEY_ENABLE, value)
                            PrefSyncUtils.broadcastPreferences(context)
                        },
                    ),
                    SettingsEntry.Switch(
                        title = stringResource(R.string.pref_dedup_title),
                        summary = stringResource(R.string.pref_dedup_summary),
                        icon = Icons.Rounded.FilterAlt,
                        checked = dedup,
                        onCheckedChange = { value ->
                            PreferenceRules.setBoolean(prefs, PrefConst.KEY_DEDUPLICATE_SMS, value)
                            PrefSyncUtils.broadcastPreferences(context)
                        },
                    ),
                    SettingsEntry.Switch(
                        title = stringResource(R.string.pref_toast_title),
                        summary = stringResource(R.string.pref_toast_summary),
                        icon = Icons.Rounded.NotificationsActive,
                        checked = toast,
                        onCheckedChange = { value ->
                            PreferenceRules.setBoolean(prefs, PrefConst.KEY_SHOW_TOAST, value)
                            PrefSyncUtils.broadcastPreferences(context)
                        },
                    ),
                )
            ),
            SettingsGroup(
                entries = listOf(
                    SettingsEntry.Link(
                        title = stringResource(R.string.keywords_title),
                        summary = stringResource(R.string.keywords_summary),
                        icon = Icons.Rounded.AutoAwesome,
                        onClick = { showKeywords = true },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.rules_title),
                        summary = stringResource(R.string.rules_summary),
                        icon = Icons.Rounded.Rule,
                        onClick = { CodeRulesActivity.startToMe(context) },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.parser_title),
                        summary = stringResource(R.string.parser_summary),
                        icon = Icons.Rounded.Science,
                        onClick = { showParser = true },
                    ),
                )
            ),
        )
    )

    if (showKeywords) {
        AppTextInputDialog(
            title = context.getString(R.string.keywords_dialog_title),
            initial = keywords,
            onDismiss = { showKeywords = false },
            onConfirm = {
                prefs.edit().putString(PrefConst.KEY_SMSCODE_KEYWORDS, it).apply()
                PrefSyncUtils.broadcastPreferences(context)
                showKeywords = false
            },
        )
    }
    if (showParser) {
        AppParserTestDialog(context) { showParser = false }
    }
}
