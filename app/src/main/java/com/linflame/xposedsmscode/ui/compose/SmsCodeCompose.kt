package com.linflame.xposedsmscode.ui.compose

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linflame.xposedsmscode.BuildConfig
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.common.constant.PrefConst
import com.linflame.xposedsmscode.data.db.entity.ApkVersion
import com.linflame.xposedsmscode.data.http.ApiConst
import com.linflame.xposedsmscode.data.repository.DataRepository
import com.linflame.xposedsmscode.common.utils.PreferenceRules
import com.linflame.xposedsmscode.common.utils.PrefSyncUtils
import com.linflame.xposedsmscode.common.utils.SmsCodeUtils
import com.linflame.xposedsmscode.feature.backup.CodeRecordsBackup
import com.linflame.xposedsmscode.feature.backup.SettingsBackup
import com.linflame.xposedsmscode.ui.block.AppBlockActivity
import com.linflame.xposedsmscode.ui.record.compose.ComposeCodeRecordActivity
import com.linflame.xposedsmscode.ui.rule.CodeRulesActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

private const val TAB_COUNT = 5
private val TAB_ICONS = listOf(R.drawable.nav_recognition, R.drawable.nav_automation,
    R.drawable.nav_notifications, R.drawable.nav_data, R.drawable.nav_settings)

class ComposeHomeActivity : StyledActivity() {
    // Activity-owned state survives replacement of the Miuix/Material root subtree.
    private var selectedTab by mutableIntStateOf(0)
    private var showFirstUsePrivacy by mutableStateOf(false)
    private var pageScrollStates = List(TAB_COUNT) { ScrollState(0) }

    override fun onCreate(savedInstanceState: Bundle?) {
        selectedTab = (savedInstanceState?.getInt("home_selected_tab") ?: 0).coerceIn(0, TAB_COUNT - 1)
        val positions = savedInstanceState?.getIntArray("home_scroll_positions")
        pageScrollStates = List(TAB_COUNT) { ScrollState(positions?.getOrNull(it) ?: 0) }
        showFirstUsePrivacy = savedInstanceState?.getBoolean("first_use_privacy_visible")
            ?: PrivacyNoticeState.shouldShow(this)
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("first_use_privacy_visible", showFirstUsePrivacy)
        outState.putInt("home_selected_tab", selectedTab)
        outState.putIntArray("home_scroll_positions", pageScrollStates.map { it.value }.toIntArray())
        super.onSaveInstanceState(outState)
    }

    @Composable override fun Content() {
        val prefs = remember { getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE) }
        val revision = rememberPreferenceRevision(prefs)
        val style = remember(revision) {
            prefs.getString(PrefConst.KEY_UI_STYLE, PrefConst.UI_STYLE_DEFAULT) ?: PrefConst.UI_STYLE_DEFAULT
        }
        ModuleConnection(this)
        SmsCodeApp(this, style, { prefs.edit().putString(PrefConst.KEY_UI_STYLE, it).apply() },
            selectedTab, { selectedTab = it }, pageScrollStates,
            checkUpdatesOnStart = !showFirstUsePrivacy)
        if (showFirstUsePrivacy) {
            LaunchedEffect(Unit) { PrivacyNoticeState.markDisplayed(this@ComposeHomeActivity) }
            PrivacyNoticeDialog(this, firstUse = true) { showFirstUsePrivacy = false }
        }
    }

}

@Composable
fun SmsCodeApp(
    context: Context,
    style: String,
    onStyleChange: (String) -> Unit,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    scrollStates: List<ScrollState>,
    checkUpdatesOnStart: Boolean
) {
    val prefs = remember { context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE) }
    val revision = rememberPreferenceRevision(prefs)
    var startupUpdate by remember { mutableStateOf<UpdateCheckResult?>(null) }
    LaunchedEffect(checkUpdatesOnStart) {
        if (!checkUpdatesOnStart) return@LaunchedEffect
        val latest = withContext(Dispatchers.IO) {
            runCatching { DataRepository.getLatestVersion().blockingFirst() }.getOrNull()
        } ?: return@LaunchedEffect
        val hasUpdate = ApkVersion(BuildConfig.VERSION_NAME, "")
            .compareTo(ApkVersion(latest.versionName, "")) < 0
        if (hasUpdate) {
            startupUpdate = UpdateCheckResult(latest.versionName, plainReleaseNotes(latest.versionInfo), true)
        }
    }
    val liquidGlass = remember(revision) { prefs.getBoolean(PrefConst.KEY_LIQUID_GLASS, PrefConst.LIQUID_GLASS_DEFAULT) }
    val barMode = remember(revision) { readBottomBarMode(prefs) }
    val tabTitles = listOf(
        stringResource(R.string.tab_recognition),
        stringResource(R.string.tab_automation),
        stringResource(R.string.tab_notifications),
        stringResource(R.string.tab_data),
        stringResource(R.string.tab_settings)
    )
    val backdrop = rememberLayerBackdrop()
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()
            .then(if (liquidGlass) Modifier.layerBackdrop(backdrop) else Modifier)
            .background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
            HomeTitle(tabTitles[selectedTab])
            key(selectedTab) {
                Column(Modifier.fillMaxWidth().weight(1f).testTag("home_page_$selectedTab")
                    .verticalScroll(scrollStates[selectedTab]).padding(bottom = 120.dp)) {
                    when (selectedTab) {
                        0 -> RecognitionPage(context, prefs)
                        1 -> AutomationPage(context, prefs)
                        2 -> NotificationPage(context, prefs)
                        3 -> DataPage(context, prefs)
                        else -> SettingsPage(context, prefs, style, onStyleChange)
                    }
                }
            }
        }
        FloatingBottomBar(backdrop, liquidGlass, selectedTab, tabTitles, TAB_ICONS, barMode, onSelectTab,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 16.dp))
    }
    startupUpdate?.let { state ->
        UpdateDialog(context, state) { startupUpdate = null }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 26.dp, top = 18.dp, bottom = 6.dp))
}

@Composable
private fun GroupCard(content: @Composable ColumnScope.() -> Unit) {
    StyleCard(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        Column(Modifier.padding(vertical = 6.dp), content = content)
    }
}

@Composable
private fun SwitchRow(
    title: String, summary: String, key: String, prefs: SharedPreferences,
    defaultValue: Boolean, context: Context, enabled: Boolean = true,
    onChanged: ((Boolean) -> Unit)? = null
) {
    val revision = rememberPreferenceRevision(prefs)
    val checked = remember(revision, key) { prefs.getBoolean(key, defaultValue) }
    Row(Modifier.fillMaxWidth().testTag(key).alpha(if (enabled) 1f else 0.38f)
        .padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontSize = 16.sp, color = MaterialTheme.colorScheme.onBackground)
            Text(summary, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        StyleSwitch(checked = checked, enabled = enabled, onCheckedChange = { value ->
            if (enabled) {
                PreferenceRules.setBoolean(prefs, key, value)
                PrefSyncUtils.broadcastPreferences(context)
                onChanged?.invoke(value)
            }
        })
    }
}

@Composable
private fun LinkRow(title: String, summary: String, tag: String = "", onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val background by animateColorAsState(if (pressed) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        else Color.Transparent, label = "rowBackground")
    Row(Modifier.fillMaxWidth().testTag(tag).background(background)
        .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), onClick = onClick)
        .padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, color = MaterialTheme.colorScheme.onBackground)
            Text(summary, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("›", fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RecognitionPage(context: Context, prefs: SharedPreferences) {
    var showKeywords by remember { mutableStateOf(false) }
    var showTest by remember { mutableStateOf(false) }
    val status = remember { context.getSharedPreferences("module_status", Context.MODE_PRIVATE) }
    val statusRevision = rememberPreferenceRevision(status)
    val active = remember(statusRevision) { com.linflame.xposedsmscode.common.utils.ModuleUtils.isModuleEnabled(context) }
    GroupCard {
        Column(Modifier.padding(18.dp)) {
            Text(if (active) context.getString(R.string.module_active) else context.getString(R.string.module_inactive),
                style = MaterialTheme.typography.titleLarge)
            Text(if (active) "Xposed API ${com.linflame.xposedsmscode.common.utils.ModuleUtils.getApiVersion(context)}"
                else context.getString(R.string.module_inactive_hint), style = MaterialTheme.typography.bodySmall)
        }
    }
    SectionTitle(context.getString(R.string.section_recognition))
    GroupCard {
        SwitchRow(context.getString(R.string.pref_enable_title), context.getString(R.string.pref_enable_summary),
            PrefConst.KEY_ENABLE, prefs, true, context)
        SwitchRow(context.getString(R.string.pref_dedup_title), context.getString(R.string.pref_dedup_summary),
            PrefConst.KEY_DEDUPLICATE_SMS, prefs, false, context)
        SwitchRow(context.getString(R.string.pref_toast_title), context.getString(R.string.pref_toast_summary),
            PrefConst.KEY_SHOW_TOAST, prefs, true, context)
    }
    SectionTitle(context.getString(R.string.section_rules))
    GroupCard {
        LinkRow(context.getString(R.string.keywords_title), context.getString(R.string.keywords_summary), "open_keywords") { showKeywords = true }
        LinkRow(context.getString(R.string.rules_title), context.getString(R.string.rules_summary), "open_rules") { CodeRulesActivity.startToMe(context) }
        LinkRow(context.getString(R.string.parser_title), context.getString(R.string.parser_summary), "open_parser") { showTest = true }
    }
    if (showKeywords) TextInputDialog(context.getString(R.string.keywords_dialog_title),
        prefs.getString(PrefConst.KEY_SMSCODE_KEYWORDS, PrefConst.SMSCODE_KEYWORDS_DEFAULT) ?: PrefConst.SMSCODE_KEYWORDS_DEFAULT,
        onDismiss = { showKeywords = false }, onConfirm = {
            prefs.edit().putString(PrefConst.KEY_SMSCODE_KEYWORDS, it).apply()
            PrefSyncUtils.broadcastPreferences(context); showKeywords = false
        })
    if (showTest) TestParserDialog(context, prefs) { showTest = false }
}

@Composable
private fun AutomationPage(context: Context, prefs: SharedPreferences) {
    val revision = rememberPreferenceRevision(prefs)
    val blocked = remember(revision) { prefs.getBoolean(PrefConst.KEY_BLOCK_SMS, false) }
    val delay = remember(revision) { prefs.getString(PrefConst.KEY_AUTO_INPUT_CODE_DELAY, PrefConst.KEY_AUTO_INPUT_CODE_DELAY_DEFAULT) }
    var showDelay by remember { mutableStateOf(false) }
    SectionTitle(context.getString(R.string.section_input))
    GroupCard {
        SwitchRow(context.getString(R.string.auto_input_title), context.getString(R.string.auto_input_summary),
            PrefConst.KEY_ENABLE_AUTO_INPUT_CODE, prefs, true, context)
        SwitchRow(context.getString(R.string.clipboard_title), context.getString(R.string.clipboard_summary),
            PrefConst.KEY_COPY_TO_CLIPBOARD, prefs, false, context)
        LinkRow(context.getString(R.string.delay_title),
            context.getString(R.string.delay_summary, formatDelaySeconds(delay)), "open_delay") { showDelay = true }
        LinkRow(context.getString(R.string.blocklist_title), context.getString(R.string.blocklist_summary),
            "open_blocked_apps") { AppBlockActivity.startMe(context) }
    }
    SectionTitle(context.getString(R.string.section_intercept))
    GroupCard {
        SwitchRow(context.getString(R.string.intercept_title), context.getString(R.string.intercept_summary),
            PrefConst.KEY_BLOCK_SMS, prefs, false, context)
    }
    SectionTitle(context.getString(R.string.pref_experimental_title))
    GroupCard {
        val blockedSummary = context.getString(R.string.pref_sms_operate_blocked_summary)
        SwitchRow(context.getString(R.string.pref_mark_as_read_title),
            if (blocked) blockedSummary else context.getString(R.string.pref_mark_as_read_summary),
            PrefConst.KEY_MARK_AS_READ, prefs, false, context, enabled = !blocked)
        SwitchRow(context.getString(R.string.pref_delete_sms_title),
            if (blocked) blockedSummary else context.getString(R.string.pref_delete_sms_summary),
            PrefConst.KEY_DELETE_SMS, prefs, false, context, enabled = !blocked)
        SwitchRow(context.getString(R.string.pref_kill_me_title), context.getString(R.string.pref_kill_me_summary),
            PrefConst.KEY_KILL_ME, prefs, false, context)
    }
    if (showDelay) TextInputDialog(context.getString(R.string.delay_title), delay ?: "0", keyboardNumber = true,
        onDismiss = { showDelay = false }, onConfirm = {
            prefs.edit().putString(PrefConst.KEY_AUTO_INPUT_CODE_DELAY, it).apply()
            PrefSyncUtils.broadcastPreferences(context); showDelay = false
        })
}

@Composable
private fun NotificationPage(context: Context, prefs: SharedPreferences) {
    val revision = rememberPreferenceRevision(prefs)
    val retention = remember(revision) { prefs.getString(PrefConst.KEY_NOTIFICATION_RETENTION_TIME, PrefConst.NOTIFICATION_RETENTION_TIME_DEFAULT)
        ?: PrefConst.NOTIFICATION_RETENTION_TIME_DEFAULT }
    var showRetention by remember { mutableStateOf(false) }
    val showNotification = remember(revision) { prefs.getBoolean(PrefConst.KEY_SHOW_CODE_NOTIFICATION, true) }
    val notifyFromApp = remember(revision) { prefs.getBoolean(PrefConst.KEY_NOTIFY_FROM_APP, false) }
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
    SectionTitle(context.getString(R.string.section_notification))
    GroupCard {
        SwitchRow(context.getString(R.string.notification_show_title), context.getString(R.string.notification_show_summary),
            PrefConst.KEY_SHOW_CODE_NOTIFICATION, prefs, true, context)
        SwitchRow(context.getString(R.string.notification_from_app_title), context.getString(R.string.notification_from_app_summary),
            PrefConst.KEY_NOTIFY_FROM_APP, prefs, false, context) {
            if (it && !hasNotificationPermission(context)) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (showNotification && notifyFromApp && !permissionGranted) {
            LinkRow(context.getString(R.string.notification_permission_title),
                context.getString(R.string.notification_permission_summary), "notification_permission") {
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        SwitchRow(context.getString(R.string.notification_auto_cancel_title), context.getString(R.string.notification_auto_cancel_summary),
            PrefConst.KEY_AUTO_CANCEL_CODE_NOTIFICATION, prefs, false, context)
        LinkRow(context.getString(R.string.retention_title),
            context.getString(R.string.retention_summary, retention.toIntOrNull() ?: 0), "open_retention") { showRetention = true }
    }
    if (showRetention) ChoiceDialog(context.getString(R.string.retention_dialog_title),
        listOf(
            context.getString(R.string.retention_5s) to "5",
            context.getString(R.string.retention_10s) to "10",
            context.getString(R.string.retention_30s) to "30",
            context.getString(R.string.retention_1m) to "60",
            context.getString(R.string.retention_5m) to "300"
        ), retention,
        onDismiss = { showRetention = false }, onSelect = {
            prefs.edit().putString(PrefConst.KEY_NOTIFICATION_RETENTION_TIME, it).apply()
            PrefSyncUtils.broadcastPreferences(context); showRetention = false
        })
}

@Composable
private fun DataPage(context: Context, prefs: SharedPreferences) {
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun runBackup(operation: () -> Boolean, successMessage: (() -> String)? = null) {
        if (busy) return
        scope.launch {
            busy = true
            val success = withContext(Dispatchers.IO) { operation() }
            setLauncherIconVisible(context, !prefs.getBoolean(PrefConst.KEY_HIDE_LAUNCHER_ICON, false))
            AppCompatDelegate.setDefaultNightMode(prefs.getInt("ui_night_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM))
            busy = false
            message = if (success) successMessage?.invoke() ?: context.getString(R.string.operation_success)
                else context.getString(R.string.operation_failed)
        }
    }
    val importNotificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            PreferenceRules.setBoolean(prefs, PrefConst.KEY_NOTIFY_FROM_APP, false)
            PrefSyncUtils.broadcastPreferences(context)
            message = context.getString(R.string.import_notification_permission_denied)
        } else {
            message = context.getString(R.string.import_notification_permission_granted)
        }
    }
    val exportSettings = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runBackup(operation = { SettingsBackup.exportSettings(context, uri) })
    }
    val importSettings = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runBackup(
            operation = {
                (SettingsBackup.importSettings(context, uri) >= 0).also { if (it) PrefSyncUtils.broadcastPreferences(context) }
            },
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
            }
        )
    }
    val exportRecords = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runBackup(operation = { CodeRecordsBackup.exportRecords(context, uri) })
    }
    val importRecords = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runBackup(operation = { CodeRecordsBackup.importRecords(context, uri) >= 0 })
    }
    if (busy) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
    SectionTitle(context.getString(R.string.section_history))
    GroupCard {
        SwitchRow(context.getString(R.string.records_enable_title), context.getString(R.string.records_enable_summary),
            PrefConst.KEY_ENABLE_CODE_RECORDS, prefs, true, context)
        LinkRow(context.getString(R.string.records_history_title), context.getString(R.string.records_history_summary),
            "open_records") { ComposeCodeRecordActivity.start(context) }
    }
    SectionTitle(context.getString(R.string.section_backup))
    GroupCard {
        LinkRow(context.getString(R.string.export_settings_title), context.getString(R.string.export_settings_summary),
            "export_settings") { exportSettings.launch("xposedsmscode-settings.json") }
        LinkRow(context.getString(R.string.import_settings_title), context.getString(R.string.import_settings_summary),
            "import_settings") { importSettings.launch(arrayOf("application/json", "*/*")) }
        LinkRow(context.getString(R.string.export_records_title), context.getString(R.string.export_records_summary),
            "export_records") { exportRecords.launch("xposedsmscode-records.json") }
        LinkRow(context.getString(R.string.import_records_title), context.getString(R.string.import_records_summary),
            "import_records") { importRecords.launch(arrayOf("application/json", "*/*")) }
    }
    SectionTitle(context.getString(R.string.section_privacy))
    GroupCard {
        SwitchRow(context.getString(R.string.verbose_log_title), context.getString(R.string.verbose_log_summary),
            PrefConst.KEY_VERBOSE_LOG_MODE, prefs, false, context)
        LinkRow(context.getString(R.string.privacy_entry_title), context.getString(R.string.privacy_entry_summary),
            "open_privacy") { showPrivacy = true }
    }
    message?.let { text -> StyleDialog(onDismissRequest = { message = null }, title = { Text(context.getString(R.string.backup_dialog_title)) },
        text = { Text(text) }, confirmButton = { StyleTextButton(onClick = { message = null }) { Text(context.getString(R.string.close)) } }) }
    if (showPrivacy) PrivacyNoticeDialog(context) { showPrivacy = false }
}

private fun readBottomBarMode(prefs: SharedPreferences): BottomBarMode =
    when (prefs.getString(PrefConst.KEY_BOTTOM_BAR_MODE, null)) {
        PrefConst.BOTTOM_BAR_MODE_LABELS -> BottomBarMode.Labels
        PrefConst.BOTTOM_BAR_MODE_AUTO -> BottomBarMode.Auto
        PrefConst.BOTTOM_BAR_MODE_ICONS -> BottomBarMode.Icons
        else -> if (prefs.getBoolean(PrefConst.KEY_BOTTOM_BAR_LABELS, PrefConst.BOTTOM_BAR_LABELS_DEFAULT)) {
            BottomBarMode.Labels
        } else {
            BottomBarMode.Icons
        }
    }

private fun bottomBarModeValue(mode: BottomBarMode): String = when (mode) {
    BottomBarMode.Icons -> PrefConst.BOTTOM_BAR_MODE_ICONS
    BottomBarMode.Labels -> PrefConst.BOTTOM_BAR_MODE_LABELS
    BottomBarMode.Auto -> PrefConst.BOTTOM_BAR_MODE_AUTO
}

@Composable
private fun bottomBarModeLabel(mode: BottomBarMode): String = stringResource(
    when (mode) {
        BottomBarMode.Icons -> R.string.bottom_bar_mode_icons
        BottomBarMode.Labels -> R.string.bottom_bar_mode_labels
        BottomBarMode.Auto -> R.string.bottom_bar_mode_auto
    }
)

@Composable
private fun nightModeLabel(mode: Int): String = when (mode) {
    AppCompatDelegate.MODE_NIGHT_NO -> stringResource(R.string.theme_light)
    AppCompatDelegate.MODE_NIGHT_YES -> stringResource(R.string.theme_dark)
    else -> stringResource(R.string.theme_system)
}

@Composable
private fun languageLabel(tag: String): String = when {
    tag.isEmpty() -> stringResource(R.string.language_system)
    tag.startsWith("zh-TW") || tag.startsWith("zh-Hant") -> stringResource(R.string.language_zh_tw)
    tag.startsWith("zh") -> stringResource(R.string.language_zh_cn)
    else -> stringResource(R.string.language_en)
}

@Composable
private fun SettingsPage(context: Context, prefs: SharedPreferences, style: String, onStyleChange: (String) -> Unit) {
    val revision = rememberPreferenceRevision(prefs)
    val currentMode = remember(revision) { prefs.getInt("ui_night_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM) }
    var showTheme by remember { mutableStateOf(false) }
    var showLanguage by remember { mutableStateOf(false) }
    var showBarMode by remember { mutableStateOf(false) }
    var updateState by remember { mutableStateOf<UpdateCheckResult?>(null) }
    val barMode = remember(revision) { readBottomBarMode(prefs) }
    val scope = rememberCoroutineScope()
    val currentLanguage = AppCompatDelegate.getApplicationLocales().toLanguageTags()
    SectionTitle(context.getString(R.string.section_appearance))
    GroupCard {
        LinkRow(context.getString(R.string.ui_style_title), if (style == PrefConst.UI_STYLE_MIUIX) "MIUIX" else "Material 3", "change_ui_style") {
            onStyleChange(if (style == PrefConst.UI_STYLE_MIUIX) PrefConst.UI_STYLE_MATERIAL3 else PrefConst.UI_STYLE_MIUIX)
        }
        LinkRow(context.getString(R.string.theme_title), nightModeLabel(currentMode), "open_theme") { showTheme = true }
        LinkRow(context.getString(R.string.language_title), languageLabel(currentLanguage), "open_language") { showLanguage = true }
        SwitchRow(context.getString(R.string.glass_title), context.getString(R.string.glass_summary),
            PrefConst.KEY_LIQUID_GLASS, prefs, PrefConst.LIQUID_GLASS_DEFAULT, context)
        LinkRow(context.getString(R.string.bottom_bar_mode_title), bottomBarModeLabel(barMode), "bottom_bar_mode") {
            showBarMode = true
        }
    }
    SectionTitle(context.getString(R.string.section_behavior))
    GroupCard {
        SwitchRow(context.getString(R.string.hide_icon_title), context.getString(R.string.hide_icon_summary),
            PrefConst.KEY_HIDE_LAUNCHER_ICON, prefs, false, context) { setLauncherIconVisible(context, !it) }
        SwitchRow(context.getString(R.string.hide_recents_title), context.getString(R.string.hide_recents_summary),
            PrefConst.KEY_HIDE_FROM_RECENTS, prefs, false, context) {
            (context as? StyledActivity)?.setTaskExcludedFromRecents(it)
        }
    }
    SectionTitle(context.getString(R.string.section_about))
    GroupCard {
        LinkRow(context.getString(R.string.update_title), context.getString(R.string.update_summary, BuildConfig.VERSION_NAME), "check_updates") {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching { DataRepository.getLatestVersion().blockingFirst() }
                }
                updateState = result.fold(
                    { latest ->
                        val hasUpdate = ApkVersion(BuildConfig.VERSION_NAME, "")
                            .compareTo(ApkVersion(latest.versionName, "")) < 0
                        UpdateCheckResult(latest.versionName, plainReleaseNotes(latest.versionInfo), hasUpdate)
                    },
                    { UpdateCheckResult("", "", false, it.localizedMessage ?: "") }
                )
            }
        }
        LinkRow(context.getString(R.string.source_title), context.getString(R.string.source_summary), "open_source") {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(ApiConst.GITLAB_PROJECT_URL))) }
        }
    }
    if (showTheme) StyleDialog(onDismissRequest = { showTheme = false }, title = { Text(stringResource(R.string.theme_title)) },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM, AppCompatDelegate.MODE_NIGHT_NO, AppCompatDelegate.MODE_NIGHT_YES).forEach { mode ->
                    SelectionRow(nightModeLabel(mode), mode == currentMode, "theme_option_$mode") {
                        showTheme = false
                        prefs.edit().putInt("ui_night_mode", mode).apply()
                        AppCompatDelegate.setDefaultNightMode(mode)
                    }
                }
            }
        }, confirmButton = { StyleTextButton(onClick = { showTheme = false }) { Text(stringResource(R.string.close)) } })
    if (showLanguage) StyleDialog(onDismissRequest = { showLanguage = false },
        title = { Text(stringResource(R.string.language_dialog_title)) },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "" to R.string.language_system,
                    "en" to R.string.language_en,
                    "zh-CN" to R.string.language_zh_cn,
                    "zh-TW" to R.string.language_zh_tw
                ).forEach { (tag, label) ->
                    SelectionRow(stringResource(label), currentLanguage == tag,
                        "language_option_${tag.ifEmpty { "system" }}") {
                        showLanguage = false
                        AppCompatDelegate.setApplicationLocales(
                            if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList()
                            else LocaleListCompat.forLanguageTags(tag)
                        )
                    }
                }
            }
        }, confirmButton = { StyleTextButton(onClick = { showLanguage = false }) { Text(stringResource(R.string.close)) } })
    if (showBarMode) StyleDialog(
        onDismissRequest = { showBarMode = false },
        title = { Text(stringResource(R.string.bottom_bar_mode_title)) },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    BottomBarMode.Icons to R.string.bottom_bar_mode_icons,
                    BottomBarMode.Labels to R.string.bottom_bar_mode_labels,
                    BottomBarMode.Auto to R.string.bottom_bar_mode_auto
                ).forEach { (mode, label) ->
                    SelectionRow(stringResource(label), mode == barMode, "bar_mode_${mode.name}") {
                        showBarMode = false
                        prefs.edit()
                            .putString(PrefConst.KEY_BOTTOM_BAR_MODE, bottomBarModeValue(mode))
                            .putBoolean(PrefConst.KEY_BOTTOM_BAR_LABELS, mode != BottomBarMode.Icons)
                            .apply()
                        PrefSyncUtils.broadcastPreferences(context)
                    }
                }
            }
        },
        confirmButton = { StyleTextButton(onClick = { showBarMode = false }) { Text(stringResource(R.string.close)) } }
    )
    updateState?.let { state ->
        UpdateDialog(context, state) { updateState = null }
    }
}

@Composable
private fun UpdateDialog(context: Context, state: UpdateCheckResult, onDismiss: () -> Unit) {
    StyleDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(when {
                state.error != null -> stringResource(R.string.update_failed)
                state.hasUpdate -> stringResource(R.string.update_found, state.latestVersion)
                else -> stringResource(R.string.update_latest)
            })
        },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                Text(state.error ?: if (state.hasUpdate) {
                    state.info.ifBlank { context.getString(R.string.update_found_body, state.latestVersion) }
                } else {
                    context.getString(R.string.update_latest_body, BuildConfig.VERSION_NAME)
                })
            }
        },
        confirmButton = {
            if (state.hasUpdate) {
                StyleTextButton(onClick = {
                    onDismiss()
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW,
                            android.net.Uri.parse(ApiConst.GITLAB_LATEST_RELEASE_URL)))
                    }
                }) { Text(stringResource(R.string.download)) }
            } else {
                StyleTextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) }
            }
        },
        dismissButton = if (state.hasUpdate) {
            { StyleTextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } }
        } else null
    )
}

@Composable
private fun TextInputDialog(
    title: String,
    initial: String,
    keyboardNumber: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initial) }
    val valid = if (keyboardNumber) {
        value.toFloatOrNull()?.let { it.isFinite() && it >= 0 && it <= 60 } == true
    } else {
        value.isNotBlank() && runCatching { Regex(value) }.isSuccess
    }
    StyleDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StyleTextField(
                    value = value,
                    onValueChange = { value = it },
                    singleLine = keyboardNumber,
                    minLines = if (keyboardNumber) 1 else 5,
                    maxLines = if (keyboardNumber) 1 else 10,
                    isError = !valid,
                    textStyle = if (keyboardNumber) MaterialTheme.typography.bodyLarge
                        else MaterialTheme.typography.bodyMedium.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                    modifier = Modifier.testTag(if (keyboardNumber) "delay_editor" else "keywords_editor")
                        .fillMaxWidth().heightIn(min = if (keyboardNumber) 64.dp else 160.dp, max = 280.dp),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = if (keyboardNumber) androidx.compose.ui.text.input.KeyboardType.Decimal
                            else androidx.compose.ui.text.input.KeyboardType.Text
                    )
                )
                if (!keyboardNumber) Text(stringResource(R.string.regex_hint), style = MaterialTheme.typography.bodySmall)
                if (!valid) Text(
                    stringResource(if (keyboardNumber) R.string.delay_invalid else R.string.regex_invalid),
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = { StyleTextButton(enabled = valid, onClick = { onConfirm(value) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { StyleTextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
@Composable
private fun ChoiceDialog(
    title: String,
    options: List<Pair<String, String>>,
    current: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    StyleDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.fillMaxWidth().testTag("choice_options"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { (label, value) ->
                    SelectionRow(label, value == current, "choice_$value") { onSelect(value) }
                }
            }
        },
        confirmButton = { StyleTextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } }
    )
}

@Composable
private fun TestParserDialog(context: Context, prefs: SharedPreferences, onDismiss: () -> Unit) {
    var content by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    StyleDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.parser_title)) },
        text = {
            Column {
                StyleTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(stringResource(R.string.sms_content)) },
                    modifier = Modifier.testTag("parser_editor"),
                    minLines = 3
                )
                if (result != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = stringResource(R.string.parse_result, result ?: ""))
                }
            }
        },
        confirmButton = {
            StyleTextButton(onClick = {
                val code = SmsCodeUtils.parseSmsCodeIfExists(context, content, prefs)
                result = if (code.isNullOrEmpty()) context.getString(R.string.no_code_found) else code
            }) { Text(stringResource(R.string.parse)) }
        },
        dismissButton = { StyleTextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } }
    )
}


/** 自动输入延迟以秒为单位，支持小数；显示时去掉多余的 0。 */
private fun formatDelaySeconds(value: String?): String {
    val seconds = value?.toFloatOrNull() ?: 0f
    if (!seconds.isFinite() || seconds < 0f) return "0"
    return if (seconds % 1f == 0f) seconds.toInt().toString()
    else String.format(java.util.Locale.ROOT, "%.3f", seconds).trimEnd('0').trimEnd('.')
}

/** Android 13+ 的运行时通知权限；由 Xposed 电话进程发出的通知不受此限制。 */
private fun hasNotificationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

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

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun HomeTitle(title: String) {
    if (LocalSmsCodeUiStyle.current == SmsCodeUiStyle.Miuix) {
        top.yukonga.miuix.kmp.basic.Text(title, fontSize = 32.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 26.dp, top = 24.dp, bottom = 12.dp))
    } else {
        androidx.compose.material3.TopAppBar(title = { Text(title) }, windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0))
    }
}

/** Release 说明是 Markdown，弹窗里按纯文本展示。 */
private fun plainReleaseNotes(body: String): String =
    body.replace(Regex("^#{1,6}\\s*", RegexOption.MULTILINE), "")
        .replace(Regex("\\[([^]]+)]\\(([^)]+)\\)"), "$1")
        .replace("**", "")
        .replace("`", "")
        .trim()

/** 最近一次检查更新的结果。 */
private data class UpdateCheckResult(
    val latestVersion: String,
    val info: String,
    val hasUpdate: Boolean,
    val error: String? = null
)
