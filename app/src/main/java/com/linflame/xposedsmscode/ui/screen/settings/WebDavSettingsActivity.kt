package com.linflame.xposedsmscode.ui.screen.settings

import com.linflame.xposedsmscode.ui.compose.styleSecondaryColor

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.feature.backup.BackupScope
import com.linflame.xposedsmscode.feature.backup.WebDavSync
import com.linflame.xposedsmscode.feature.backup.WebDavSyncScheduler
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import com.linflame.xposedsmscode.ui.component.settings.SettingsEntry
import com.linflame.xposedsmscode.ui.component.settings.SettingsGroup
import com.linflame.xposedsmscode.ui.component.settings.SettingsScaffold
import com.linflame.xposedsmscode.ui.compose.StyleDialog
import com.linflame.xposedsmscode.ui.compose.StyleIconButton
import com.linflame.xposedsmscode.ui.compose.StyleTextButton
import com.linflame.xposedsmscode.ui.compose.StyleTextField
import com.linflame.xposedsmscode.ui.compose.StyledActivity
import com.linflame.xposedsmscode.ui.compose.rememberPreferenceRevision
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WebDavSettingsActivity : StyledActivity() {

    companion object {
        @JvmStatic
        fun start(context: Context) {
            if (context is com.linflame.xposedsmscode.ui.MainActivity &&
                context.navigate(com.linflame.xposedsmscode.ui.navigation.Route.WebDav)) return
            context.startActivity(Intent(context, WebDavSettingsActivity::class.java))
        }
    }

    @Composable
    override fun Content() = WebDavSettingsScreen { finish() }
}

@Composable
fun WebDavSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val strings = androidx.compose.ui.platform.LocalResources.current
    val prefs = remember {
        context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
    }
    val revision = rememberPreferenceRevision(
        prefs,
        PrefConst.KEY_WEBDAV_URL, PrefConst.KEY_WEBDAV_USER,
        PrefConst.KEY_WEBDAV_SCHEDULE, PrefConst.KEY_WEBDAV_INTERVAL_HOURS,
        PrefConst.KEY_WEBDAV_TRIM_CLOUD, PrefConst.KEY_WEBDAV_OVERWRITE_CLOUD,
        PrefConst.KEY_WEBDAV_SCHEDULE_SCOPE, PrefConst.KEY_WEBDAV_LAST_RESULT,
        PrefConst.KEY_WEBDAV_LAST_SYNC, PrefConst.KEY_WEBDAV_LAST_FAIL_TIME,
    )
    val scope = rememberCoroutineScope()
    var serverDialog by remember { mutableStateOf(false) }
    var intervalDialog by remember { mutableStateOf(false) }
    var urlDraft by remember { mutableStateOf("") }
    var userDraft by remember { mutableStateOf("") }
    var passwordDraft by remember { mutableStateOf("") }
    var intervalDraft by remember { mutableStateOf("24") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var backupScopeDialog by remember { mutableStateOf(false) }
    var restoreScopeDialog by remember { mutableStateOf(false) }
    var testingConnection by remember { mutableStateOf(false) }

    val url = remember(revision) { prefs.getString(PrefConst.KEY_WEBDAV_URL, "").orEmpty() }
    val user = remember(revision) { prefs.getString(PrefConst.KEY_WEBDAV_USER, "").orEmpty() }
    val schedule = remember(revision) { prefs.getBoolean(PrefConst.KEY_WEBDAV_SCHEDULE, false) }
    val interval = remember(revision) {
        prefs.getInt(PrefConst.KEY_WEBDAV_INTERVAL_HOURS, 24).takeIf { it > 0 } ?: 24
    }
    val trimCloud = remember(revision) { prefs.getBoolean(PrefConst.KEY_WEBDAV_TRIM_CLOUD, false) }
    val overwriteCloud = remember(revision) {
        prefs.getBoolean(PrefConst.KEY_WEBDAV_OVERWRITE_CLOUD, false)
    }
    val scheduleScope = remember(revision) {
        BackupScope.fromValue(prefs.getString(PrefConst.KEY_WEBDAV_SCHEDULE_SCOPE, null))
    }
    val lastResult = remember(revision) { prefs.getString(PrefConst.KEY_WEBDAV_LAST_RESULT, "").orEmpty() }
    val lastSync = remember(revision) { prefs.getLong(PrefConst.KEY_WEBDAV_LAST_SYNC, 0L) }
    val lastFailTime = remember(revision) {
        prefs.getLong(PrefConst.KEY_WEBDAV_LAST_FAIL_TIME, 0L)
    }

    fun recordFailure(reason: String?) {
        val text = reason?.takeIf { it.isNotBlank() } ?: "unknown error"
        prefs.edit()
            .putString(PrefConst.KEY_WEBDAV_LAST_RESULT, text)
            .putLong(PrefConst.KEY_WEBDAV_LAST_FAIL_TIME, System.currentTimeMillis())
            .apply()
    }

    fun openServerDialog() {
        urlDraft = url
        userDraft = user
        passwordDraft = prefs.getString(PrefConst.KEY_WEBDAV_PASSWORD, "").orEmpty()
        serverDialog = true
    }

    /** 用弹窗里当前填写的内容测试连通性，不需要先保存。 */
    fun testConnection() {
        if (testingConnection) return
        if (urlDraft.isBlank()) {
            Toast.makeText(context, R.string.webdav_invalid_url, Toast.LENGTH_SHORT).show()
            return
        }
        testingConnection = true
        val testUrl = urlDraft.trim()
        val testUser = userDraft
        val testPassword = passwordDraft
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { WebDavSync.checkConnection(testUrl, testUser, testPassword) }.getOrDefault(false)
            }
            testingConnection = false
            Toast.makeText(
                context,
                if (ok) R.string.webdav_test_success else R.string.webdav_test_failed,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun saveServer() {
        prefs.edit()
            .putString(PrefConst.KEY_WEBDAV_URL, urlDraft.trim())
            .putString(PrefConst.KEY_WEBDAV_USER, userDraft.trim())
            .putString(PrefConst.KEY_WEBDAV_PASSWORD, passwordDraft)
            .apply()
        WebDavSyncScheduler.schedule(context, force = true)
        serverDialog = false
    }

    fun runSync(backupScope: BackupScope) {
        if (url.isBlank()) {
            message = strings.getString(R.string.webdav_invalid_url)
            recordFailure(strings.getString(R.string.webdav_invalid_url))
            openServerDialog()
            return
        }
        if (busy) return
        scope.launch {
            busy = true
            val reachable = withContext(Dispatchers.IO) {
                runCatching { WebDavSync.checkConnection(context) }.getOrDefault(false)
            }
            if (!reachable) {
                busy = false
                message = strings.getString(R.string.webdav_unreachable)
                recordFailure(strings.getString(R.string.webdav_unreachable))
                openServerDialog()
                return@launch
            }
            val result = withContext(Dispatchers.IO) {
                runCatching { WebDavSync.sync(context, backupScope) }
            }
            busy = false
            result.onSuccess {
                prefs.edit()
                    .putString(PrefConst.KEY_WEBDAV_LAST_RESULT, "")
                    .putLong(PrefConst.KEY_WEBDAV_LAST_SYNC, System.currentTimeMillis())
                    .putLong(PrefConst.KEY_WEBDAV_LAST_FAIL_TIME, 0L)
                    .apply()
                message = strings.getString(
                    R.string.webdav_sync_success,
                    it.importedRecords,
                    it.uploadedRecords,
                    it.cloudTrimmed,
                )
            }.onFailure {
                val detail = it.message.orEmpty()
                recordFailure(detail)
                message = strings.getString(R.string.webdav_sync_failed, detail)
            }
        }
    }

    fun runRestore(backupScope: BackupScope) {
        if (url.isBlank()) {
            message = strings.getString(R.string.webdav_invalid_url)
            recordFailure(strings.getString(R.string.webdav_invalid_url))
            openServerDialog()
            return
        }
        if (busy) return
        scope.launch {
            busy = true
            val reachable = withContext(Dispatchers.IO) {
                runCatching { WebDavSync.checkConnection(context) }.getOrDefault(false)
            }
            if (!reachable) {
                busy = false
                message = strings.getString(R.string.webdav_unreachable)
                recordFailure(strings.getString(R.string.webdav_unreachable))
                openServerDialog()
                return@launch
            }
            val result = withContext(Dispatchers.IO) {
                runCatching { WebDavSync.restore(context, backupScope) }
            }
            busy = false
            result.onSuccess {
                prefs.edit()
                    .putString(PrefConst.KEY_WEBDAV_LAST_RESULT, "")
                    .putLong(PrefConst.KEY_WEBDAV_LAST_SYNC, System.currentTimeMillis())
                    .putLong(PrefConst.KEY_WEBDAV_LAST_FAIL_TIME, 0L)
                    .apply()
                message = if (it.cloudFound) {
                    strings.getString(
                        R.string.webdav_restore_success,
                        it.importedRecords,
                    )
                } else {
                    strings.getString(R.string.webdav_restore_empty)
                }
            }.onFailure {
                val detail = it.message.orEmpty()
                recordFailure(detail)
                message = strings.getString(R.string.webdav_sync_failed, detail)
            }
        }
    }

    SettingsScaffold(
        title = stringResource(R.string.webdav_title),
        onBack = onBack,
        bottomInnerPadding = 32.dp,
        actions = {
            StyleIconButton(onClick = { openServerDialog() }) {
                Icon(
                    Icons.Rounded.Public,
                    contentDescription = stringResource(R.string.webdav_server),
                )
            }
        },
        header = if (busy) {
            {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        } else null,
        groups = listOf(
            SettingsGroup(
                entries = listOf(
                    SettingsEntry.Link(
                        title = stringResource(R.string.webdav_sync_now),
                        summary = stringResource(R.string.webdav_sync_now_summary),
                        icon = Icons.Rounded.CloudUpload,
                        enabled = !busy,
                        onClick = { backupScopeDialog = true },
                    ),
                    SettingsEntry.Link(
                        title = stringResource(R.string.webdav_restore_now),
                        summary = stringResource(R.string.webdav_restore_now_summary),
                        icon = Icons.Rounded.CloudDownload,
                        enabled = !busy,
                        onClick = { restoreScopeDialog = true },
                    ),
                    SettingsEntry.Dropdown(
                        title = stringResource(R.string.webdav_backup_mode),
                        summary = stringResource(R.string.webdav_backup_mode_summary),
                        icon = Icons.Rounded.SwapVert,
                        items = listOf(
                            stringResource(R.string.webdav_backup_mode_merge),
                            stringResource(R.string.webdav_backup_mode_overwrite),
                        ),
                        selectedIndex = if (overwriteCloud) 1 else 0,
                        onSelected = { index ->
                            prefs.edit()
                                .putBoolean(PrefConst.KEY_WEBDAV_OVERWRITE_CLOUD, index == 1)
                                .apply()
                        },
                    ),
                ),
            ),
            SettingsGroup(
                entries = buildList {
                    add(
                        SettingsEntry.Switch(
                            title = stringResource(R.string.webdav_schedule),
                            summary = stringResource(R.string.webdav_schedule_summary),
                            icon = Icons.Rounded.Schedule,
                            checked = schedule,
                            onCheckedChange = {
                                prefs.edit().putBoolean(PrefConst.KEY_WEBDAV_SCHEDULE, it).apply()
                                WebDavSyncScheduler.schedule(context, force = true)
                            },
                        )
                    )
                    if (schedule) {
                        // 定时同步的范围：默认全部数据
                        add(
                            SettingsEntry.Dropdown(
                                title = stringResource(R.string.webdav_schedule_scope),
                                summary = stringResource(R.string.webdav_schedule_scope_summary),
                                icon = Icons.Rounded.Storage,
                                items = listOf(
                                    stringResource(R.string.backup_scope_settings),
                                    stringResource(R.string.backup_scope_records),
                                    stringResource(R.string.backup_scope_all),
                                ),
                                selectedIndex = BackupScope.entries
                                    .indexOf(scheduleScope)
                                    .coerceAtLeast(0),
                                onSelected = { index ->
                                    val picked = BackupScope.entries.getOrNull(index)
                                        ?: BackupScope.ALL
                                    prefs.edit()
                                        .putString(
                                            PrefConst.KEY_WEBDAV_SCHEDULE_SCOPE,
                                            picked.value,
                                        )
                                        .apply()
                                    WebDavSyncScheduler.schedule(context, force = true)
                                },
                            )
                        )
                    }
                    if (schedule) {
                        add(
                            SettingsEntry.Link(
                                title = stringResource(R.string.webdav_interval),
                                icon = Icons.Rounded.Timer,
                                summary = stringResource(R.string.webdav_interval_summary, interval),
                                onClick = {
                                    intervalDraft = interval.toString()
                                    intervalDialog = true
                                },
                            )
                        )
                    }
                    add(
                        SettingsEntry.Switch(
                            title = stringResource(R.string.webdav_trim_cloud),
                            icon = Icons.Rounded.ContentCut,
                            summary = stringResource(R.string.webdav_trim_cloud_summary),
                            checked = trimCloud,
                            onCheckedChange = {
                                prefs.edit().putBoolean(PrefConst.KEY_WEBDAV_TRIM_CLOUD, it).apply()
                            },
                        )
                    )
                },
            ),
            SettingsGroup(
                entries = listOf(
                    SettingsEntry.Custom {
                        Column(Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.webdav_folder_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = styleSecondaryColor(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                textAlign = TextAlign.Center,
                            )
                            if (lastSync > 0) {
                                Text(
                                    text = stringResource(R.string.webdav_last_sync, formatTime(lastSync)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = styleSecondaryColor(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    textAlign = TextAlign.Center,
                                )
                            }
                            if (lastFailTime > 0 || lastResult.isNotEmpty()) {
                                Text(
                                    text = if (lastFailTime > 0) {
                                        stringResource(
                                            R.string.webdav_last_fail,
                                            formatTime(lastFailTime),
                                            lastResult,
                                        )
                                    } else {
                                        stringResource(R.string.webdav_last_error, lastResult)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = styleSecondaryColor(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    },
                )
            ),
        ),
    )

    if (serverDialog) {
        StyleDialog(
            onDismissRequest = { serverDialog = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.webdav_server))
                    val testButton: @Composable () -> Unit = {
                        if (testingConnection) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                Icons.Rounded.NetworkCheck,
                                contentDescription = stringResource(R.string.webdav_test_connection),
                            )
                        }
                    }
                    if (LocalUiMode.current == UiMode.Miuix) {
                        // MIUIX：无背景的普通图标按钮，直接融入玻璃弹窗
                        MiuixIconButton(onClick = { testConnection() }) { testButton() }
                    } else {
                        StyleIconButton(onClick = { testConnection() }) { testButton() }
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StyleTextField(
                        value = urlDraft,
                        onValueChange = { urlDraft = it },
                        label = { Text(stringResource(R.string.webdav_url)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    StyleTextField(
                        value = userDraft,
                        onValueChange = { userDraft = it },
                        label = { Text(stringResource(R.string.webdav_user)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    StyleTextField(
                        value = passwordDraft,
                        onValueChange = { passwordDraft = it },
                        label = { Text(stringResource(R.string.webdav_password)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                StyleTextButton(onClick = { saveServer() }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                StyleTextButton(onClick = { serverDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (intervalDialog) {
        StyleDialog(
            onDismissRequest = { intervalDialog = false },
            title = { Text(stringResource(R.string.webdav_interval)) },
            text = {
                StyleTextField(
                    value = intervalDraft,
                    onValueChange = { intervalDraft = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.webdav_interval_hours)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                StyleTextButton(onClick = {
                    val hours = intervalDraft.toIntOrNull()?.coerceIn(1, 24 * 7)
                    if (hours != null) {
                        prefs.edit().putInt(PrefConst.KEY_WEBDAV_INTERVAL_HOURS, hours).apply()
                        WebDavSyncScheduler.schedule(context, force = true)
                        intervalDialog = false
                    }
                }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                StyleTextButton(onClick = { intervalDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (backupScopeDialog) {
        WebDavScopeDialog(
            title = stringResource(R.string.webdav_sync_now),
            description = stringResource(R.string.webdav_sync_now_summary),
            onDismiss = { backupScopeDialog = false },
            onSelected = {
                backupScopeDialog = false
                runSync(it)
            },
        )
    }

    if (restoreScopeDialog) {
        WebDavScopeDialog(
            title = stringResource(R.string.webdav_restore_now),
            description = stringResource(R.string.webdav_restore_now_summary),
            onDismiss = { restoreScopeDialog = false },
            onSelected = {
                restoreScopeDialog = false
                runRestore(it)
            },
        )
    }

    message?.let {
        StyleDialog(
            onDismissRequest = { message = null },
            title = { Text(stringResource(R.string.webdav_title)) },
            text = { Text(it) },
            confirmButton = {
                StyleTextButton(onClick = { message = null }) {
                    Text(stringResource(R.string.confirm))
                }
            },
        )
    }
}

@Composable
private fun WebDavScopeDialog(
    title: String,
    description: String,
    onDismiss: () -> Unit,
    onSelected: (BackupScope) -> Unit,
) {
    StyleDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = styleSecondaryColor(),
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                StyleTextButton(
                    onClick = { onSelected(BackupScope.SETTINGS) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.backup_scope_settings))
                }
                StyleTextButton(
                    onClick = { onSelected(BackupScope.RECORDS) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.backup_scope_records))
                }
                StyleTextButton(
                    onClick = { onSelected(BackupScope.ALL) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.backup_scope_all))
                }
            }
        },
        confirmButton = {
            StyleTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

private fun formatTime(millis: Long): String {
    if (millis <= 0) return ""
    return java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
        .format(java.util.Date(millis))
}


