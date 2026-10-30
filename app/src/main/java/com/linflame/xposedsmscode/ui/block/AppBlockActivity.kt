package com.linflame.xposedsmscode.ui.block

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.common.utils.PrefSyncUtils
import com.linflame.xposedsmscode.data.db.DBManager
import com.linflame.xposedsmscode.data.db.entity.AppInfo
import com.linflame.xposedsmscode.ui.component.settings.SettingsEntry
import com.linflame.xposedsmscode.ui.component.settings.SettingsGroup
import com.linflame.xposedsmscode.ui.component.settings.SettingsScaffold
import com.linflame.xposedsmscode.ui.compose.StyleDialog
import com.linflame.xposedsmscode.ui.compose.StyleIconButton
import com.linflame.xposedsmscode.ui.compose.StyleTextButton
import com.linflame.xposedsmscode.ui.compose.StyleTextField
import com.linflame.xposedsmscode.ui.compose.StyledActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppBlockActivity : StyledActivity() {
    companion object {
        @JvmStatic
        fun startMe(context: Context) {
            context.startActivity(Intent(context, AppBlockActivity::class.java))
        }
    }

    @Composable
    override fun Content() {
        var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
        var blocked by remember { mutableStateOf<Set<String>>(emptySet()) }
        var search by rememberSaveable { mutableStateOf("") }
        var onlyBlocked by rememberSaveable { mutableStateOf(false) }
        var loading by remember { mutableStateOf(true) }
        var refreshing by remember { mutableStateOf(false) }
        var saving by remember { mutableStateOf(false) }
        var message by remember { mutableStateOf<String?>(null) }
        val scope = rememberCoroutineScope()
        val db = remember { DBManager.get(this) }

        suspend fun loadApps() {
            try {
                val result = withContext(Dispatchers.IO) {
                    val selected = db.queryAllBlockedApps().map { it.packageName }.toSet()
                    val installed = packageManager.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
                        .map { AppInfo(packageManager.getApplicationLabel(it).toString(), it.packageName) }
                    installed to selected
                }
                apps = result.first
                blocked = result.second
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                message = getString(R.string.read_apps_failed, e.localizedMessage)
            }
        }

        LaunchedEffect(Unit) {
            loadApps()
            loading = false
        }

        fun refresh() {
            if (refreshing) return
            refreshing = true
            scope.launch {
                try {
                    loadApps()
                } finally {
                    refreshing = false
                }
            }
        }

        val visibleApps = remember(apps, blocked, search, onlyBlocked) {
            apps.filter {
                (!onlyBlocked || it.packageName in blocked) &&
                        (it.label.contains(search, true) || it.packageName.contains(search, true))
            }.sortedWith(
                compareByDescending<AppInfo> { it.packageName in blocked }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }
                    .thenBy { it.packageName }
            )
        }

        val groups = buildList {
            if (loading || refreshing || saving) {
                add(SettingsGroup(entries = listOf(SettingsEntry.Custom {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
                })))
            }
            add(
                SettingsGroup(
                    entries = listOf(
                        SettingsEntry.Switch(
                            title = stringResource(R.string.only_disabled, blocked.size),
                            checked = onlyBlocked,
                            onCheckedChange = { onlyBlocked = it },
                        )
                    )
                )
            )
            visibleApps.forEach { app ->
                add(
                    SettingsGroup(
                        entries = listOf(
                            SettingsEntry.Switch(
                                title = app.label,
                                summary = app.packageName,
                                checked = app.packageName in blocked,
                                enabled = !saving,
                                onCheckedChange = { checked ->
                                    saving = true
                                    scope.launch {
                                        try {
                                            withContext(Dispatchers.IO) {
                                                if (checked) {
                                                    db.insertOrReplace(
                                                        AppInfo::class.java,
                                                        AppInfo(app.packageName, app.label, true)
                                                    )
                                                } else {
                                                    db.removeBlockedApps(listOf(app)).blockingFirst()
                                                }
                                                com.linflame.xposedsmscode.feature.store.EntityStoreManager.storeEntitiesToFile(
                                                    com.linflame.xposedsmscode.feature.store.EntityType.BLOCKED_APP,
                                                    db.queryAllBlockedApps()
                                                )
                                            }
                                            blocked = if (checked) blocked + app.packageName else blocked - app.packageName
                                            PrefSyncUtils.broadcastPreferences(this@AppBlockActivity)
                                        } catch (e: Exception) {
                                            if (e is CancellationException) throw e
                                            message = getString(R.string.save_failed, e.localizedMessage)
                                        } finally {
                                            saving = false
                                        }
                                    }
                                },
                            )
                        )
                    )
                )
            }
        }

        SettingsScaffold(
            title = stringResource(R.string.app_block_settings),
            groups = groups,
            bottomInnerPadding = 32.dp,
            onBack = { finish() },
            isRefreshing = refreshing,
            onRefresh = { refresh() },
            header = {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    StyleTextField(
                        search, { search = it },
                        label = { Text(stringResource(R.string.search_app)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            actions = {
                StyleIconButton(enabled = !refreshing, onClick = { refresh() }) {
                    Icon(Icons.Rounded.Refresh, stringResource(R.string.record_action_refresh))
                }
            },
        )

        message?.let { value ->
            StyleDialog(
                onDismissRequest = { message = null },
                title = { Text(stringResource(R.string.notice)) },
                text = { Text(value) },
                confirmButton = {
                    StyleTextButton(onClick = { message = null }) { Text(stringResource(R.string.confirm)) }
                }
            )
        }
    }
}
