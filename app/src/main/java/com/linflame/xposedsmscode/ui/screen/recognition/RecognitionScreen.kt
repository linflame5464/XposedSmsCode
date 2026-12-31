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
import com.linflame.xposedsmscode.core.constant.ModulePlatform
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.core.system.ModuleActivation
import com.linflame.xposedsmscode.core.prefs.PrefSyncUtils
import com.linflame.xposedsmscode.core.prefs.PreferenceRules
import com.linflame.xposedsmscode.ui.component.ModuleStatusCard
import com.linflame.xposedsmscode.ui.component.settings.SettingsEntry
import com.linflame.xposedsmscode.ui.component.settings.SettingsGroup
import com.linflame.xposedsmscode.ui.component.settings.SettingsScaffold
import com.linflame.xposedsmscode.ui.compose.rememberPreferenceRevision
import com.linflame.xposedsmscode.ui.rule.CodeRulesActivity
import com.linflame.xposedsmscode.ui.screen.common.AppParserTestDialog
import com.linflame.xposedsmscode.ui.screen.common.rememberSystemToggleEntries
import com.linflame.xposedsmscode.ui.screen.common.AppTextInputDialog
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text

@Composable
internal fun LocalModeNotice() {
    ListItem(
        headlineContent = { Text(stringResource(R.string.local_mode_title)) },
        supportingContent = { Text(stringResource(R.string.local_mode_hint)) },
    )
}

@Composable
fun RecognitionScreen(
    context: Context,
    prefs: SharedPreferences,
    bottomInnerPadding: Dp,
) {
    val revision = rememberPreferenceRevision(
        prefs, PrefConst.KEY_ENABLE, PrefConst.KEY_SMSCODE_KEYWORDS,
    )
    var showKeywords by rememberSaveable { mutableStateOf(false) }
    var showParser by rememberSaveable { mutableStateOf(false) }

    val integration = ModulePlatform.supportsIntegration()

    val enabled = remember(revision) { prefs.getBoolean(PrefConst.KEY_ENABLE, true) }
    val keywords = remember(revision) {
        prefs.getString(PrefConst.KEY_SMSCODE_KEYWORDS, PrefConst.SMSCODE_KEYWORDS_DEFAULT)
            ?: PrefConst.SMSCODE_KEYWORDS_DEFAULT
    }

    val systemToggleEntries = if (integration) rememberSystemToggleEntries(context, prefs) else emptyList()

    SettingsScaffold(
        title = stringResource(R.string.app_name),
        actions = { if (integration) PowerMenu() },
        bottomInnerPadding = bottomInnerPadding,
        header = {
            if (integration) {
                val statusPrefs = remember(context) { context.getSharedPreferences(ModuleActivation.STATUS_PREFS, Context.MODE_PRIVATE) }
                val statusRevision = rememberPreferenceRevision(statusPrefs)
                val status = remember(statusRevision) { ModuleActivation.status(context) }
                ModuleStatusCard(
                    state = status.state,
                    apiVersion = status.apiVersion,
                    runningVersion = status.runningVersion,
                    restartReason = status.restartReason,
                )
            } else LocalModeNotice()
        },
        groups = listOfNotNull(
            if (!integration) null else SettingsGroup(
                entries = listOf(
                    SettingsEntry.Switch(
                        title = stringResource(R.string.pref_enable_title),
                        summary = stringResource(R.string.pref_enable_summary),
                        icon = Icons.Rounded.ToggleOn,
                        checked = enabled,
                        onCheckedChange = { value ->
                            PreferenceRules.setBoolean(prefs, PrefConst.KEY_ENABLE, value)
                            PrefSyncUtils.broadcastPreferences(context)
                        },
                    ),
                ) + systemToggleEntries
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
                        title = stringResource(R.string.rules_title_home),
                        summary = stringResource(R.string.rules_summary),
                        icon = Icons.Rounded.Rule,
                        onClick = { CodeRulesActivity.startToMe(context) },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.parser_title_home),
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
