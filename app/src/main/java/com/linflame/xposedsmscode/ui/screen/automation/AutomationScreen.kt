package com.linflame.xposedsmscode.ui.screen.automation

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Timer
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
import com.linflame.xposedsmscode.core.prefs.PrefSyncUtils
import com.linflame.xposedsmscode.core.prefs.PreferenceRules
import com.linflame.xposedsmscode.ui.block.AppBlockActivity
import com.linflame.xposedsmscode.ui.component.settings.PageAction
import com.linflame.xposedsmscode.ui.component.settings.SettingsEntry
import com.linflame.xposedsmscode.ui.component.settings.SettingsGroup
import com.linflame.xposedsmscode.ui.component.settings.SettingsScaffold
import com.linflame.xposedsmscode.ui.compose.rememberPreferenceRevision
import com.linflame.xposedsmscode.ui.screen.common.AppTextInputDialog
import com.linflame.xposedsmscode.ui.screen.common.AppParserTestDialog
import com.linflame.xposedsmscode.ui.screen.recognition.LocalModeNotice
import com.linflame.xposedsmscode.ui.screen.common.formatDelaySeconds

@Composable
fun AutomationScreen(
    context: Context,
    prefs: SharedPreferences,
    bottomInnerPadding: Dp,
    onNotifications: () -> Unit,
) {
    if (!ModulePlatform.supportsIntegration()) {
        var showTest by rememberSaveable { mutableStateOf(false) }
        SettingsScaffold(
            title = stringResource(R.string.tab_automation),
            header = { LocalModeNotice() },
            bottomInnerPadding = bottomInnerPadding,
            groups = listOf(SettingsGroup(listOf(
                SettingsEntry.Link(
                    title = stringResource(R.string.parser_title_home),
                    summary = stringResource(R.string.parser_summary),
                    icon = Icons.Rounded.Science,
                    onClick = { showTest = true },
                ),
            ))),
        )
        if (showTest) AppParserTestDialog(context) { showTest = false }
        return
    }
    val revision = rememberPreferenceRevision(
        prefs,
        PrefConst.KEY_ENABLE_AUTO_INPUT_CODE, PrefConst.KEY_AUTO_INPUT_CODE_DELAY,
        PrefConst.KEY_COPY_TO_CLIPBOARD, PrefConst.KEY_DEDUPLICATE_SMS,
        PrefConst.KEY_BLOCK_SMS, PrefConst.KEY_DELETE_SMS, PrefConst.KEY_MARK_AS_READ,
        PrefConst.KEY_KILL_ME, PrefConst.KEY_NOTIFY_FROM_APP,
    )
    var showDelay by rememberSaveable { mutableStateOf(false) }

    val autoInput = remember(revision) { prefs.getBoolean(PrefConst.KEY_ENABLE_AUTO_INPUT_CODE, true) }
    val clipboard = remember(revision) { prefs.getBoolean(PrefConst.KEY_COPY_TO_CLIPBOARD, false) }
    val blockSms = remember(revision) { prefs.getBoolean(PrefConst.KEY_BLOCK_SMS, false) }
    val deleteSms = remember(revision) { prefs.getBoolean(PrefConst.KEY_DELETE_SMS, false) }
    val markAsRead = remember(revision) { prefs.getBoolean(PrefConst.KEY_MARK_AS_READ, false) }
    val killMe = remember(revision) { prefs.getBoolean(PrefConst.KEY_KILL_ME, false) }
    val notifyFromApp = remember(revision) {
        prefs.getBoolean(PrefConst.KEY_NOTIFY_FROM_APP, false)
    }
    val delay = remember(revision) {
        prefs.getString(PrefConst.KEY_AUTO_INPUT_CODE_DELAY, PrefConst.KEY_AUTO_INPUT_CODE_DELAY_DEFAULT)
            ?: PrefConst.KEY_AUTO_INPUT_CODE_DELAY_DEFAULT
    }

    fun setBoolean(key: String, value: Boolean) {
        PreferenceRules.setBoolean(prefs, key, value)
        PrefSyncUtils.broadcastPreferences(context)
    }

    SettingsScaffold(
        title = stringResource(R.string.tab_automation),
        actions = { PageAction(Icons.Filled.Notifications, R.string.tab_notifications, onNotifications) },
        bottomInnerPadding = bottomInnerPadding,
        groups = listOf(
            SettingsGroup(
                entries = listOf(
                    SettingsEntry.Switch(
                        title = stringResource(R.string.auto_input_title),
                        summary = stringResource(R.string.auto_input_summary),
                        icon = Icons.Rounded.Timer,
                        checked = autoInput,
                        onCheckedChange = { setBoolean(PrefConst.KEY_ENABLE_AUTO_INPUT_CODE, it) },
                    ),
                    SettingsEntry.Switch(
                        title = stringResource(R.string.clipboard_title),
                        summary = stringResource(R.string.clipboard_summary),
                        icon = Icons.Rounded.ContentCopy,
                        checked = clipboard,
                        onCheckedChange = { setBoolean(PrefConst.KEY_COPY_TO_CLIPBOARD, it) },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.delay_title),
                        summary = stringResource(R.string.delay_summary, formatDelaySeconds(delay)),
                        icon = Icons.Rounded.Schedule,
                        value = formatDelaySeconds(delay) + "s",
                        onClick = { showDelay = true },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.blocklist_title),
                        summary = stringResource(R.string.blocklist_summary),
                        icon = Icons.Rounded.Block,
                        onClick = { AppBlockActivity.startMe(context) },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.tab_notifications),
                        summary = stringResource(R.string.notification_options_summary),
                        icon = Icons.Filled.Notifications,
                        onClick = onNotifications,
                    ),
                )
            ),
            SettingsGroup(
                entries = listOf(
                    SettingsEntry.Switch(
                        title = stringResource(R.string.pref_dedup_title),
                        summary = stringResource(R.string.pref_dedup_summary),
                        icon = Icons.Rounded.FilterAlt,
                        checked = remember(revision) { prefs.getBoolean(PrefConst.KEY_DEDUPLICATE_SMS, false) },
                        onCheckedChange = { setBoolean(PrefConst.KEY_DEDUPLICATE_SMS, it) },
                    ),
                    SettingsEntry.Switch(
                        title = stringResource(R.string.intercept_title),
                        summary = stringResource(R.string.intercept_summary),
                        icon = Icons.Rounded.DoneAll,
                        checked = blockSms,
                        onCheckedChange = { setBoolean(PrefConst.KEY_BLOCK_SMS, it) },
                    ),
                    SettingsEntry.Switch(
                        title = stringResource(R.string.pref_mark_as_read_title),
                        summary = stringResource(R.string.pref_mark_as_read_summary),
                        icon = Icons.Rounded.Done,
                        checked = markAsRead,
                        onCheckedChange = { setBoolean(PrefConst.KEY_MARK_AS_READ, it) },
                    ),
                    SettingsEntry.Switch(
                        title = stringResource(R.string.pref_delete_sms_title),
                        summary = stringResource(R.string.pref_delete_sms_summary),
                        icon = Icons.Rounded.DeleteSweep,
                        checked = deleteSms,
                        onCheckedChange = { setBoolean(PrefConst.KEY_DELETE_SMS, it) },
                    ),
                    SettingsEntry.Switch(
                        title = stringResource(R.string.pref_kill_me_title),
                        summary = if (notifyFromApp) {
                            stringResource(R.string.pref_kill_me_disabled_summary)
                        } else {
                            stringResource(R.string.pref_kill_me_summary)
                        },
                        icon = Icons.Rounded.PowerSettingsNew,
                        checked = killMe && !notifyFromApp,
                        enabled = !notifyFromApp,
                        onCheckedChange = { setBoolean(PrefConst.KEY_KILL_ME, it) },
                    ),
                )
            ),
        )
    )

    if (showDelay) {
        AppTextInputDialog(
            title = context.getString(R.string.delay_title),
            initial = delay,
            keyboardNumber = true,
            onDismiss = { showDelay = false },
            onConfirm = {
                prefs.edit().putString(PrefConst.KEY_AUTO_INPUT_CODE_DELAY, it).apply()
                PrefSyncUtils.broadcastPreferences(context)
                showDelay = false
            },
        )
    }
}
