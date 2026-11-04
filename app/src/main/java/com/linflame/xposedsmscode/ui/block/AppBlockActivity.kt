package com.linflame.xposedsmscode.ui.block

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.linflame.xposedsmscode.common.utils.AppCatalog
import com.linflame.xposedsmscode.data.db.DBManager
import com.linflame.xposedsmscode.data.db.entity.AppInfo
import com.linflame.xposedsmscode.ui.component.settings.PackageAppIcon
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppBlockActivity : StyledActivity() {
    companion object {
        @JvmStatic
        fun startMe(context: Context) {
            if (context is com.linflame.xposedsmscode.ui.MainActivity &&
                context.navigate(com.linflame.xposedsmscode.ui.navigation.Route.AppBlock)) return
            context.startActivity(Intent(context, AppBlockActivity::class.java))
        }
    }

    @Composable
    override fun Content() = AppBlockScreen { finish() }
}

private const val APP_LIST_PAGE_SIZE = 80

@Composable
fun AppBlockScreen(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var systemApps by remember { mutableStateOf<Set<String>>(emptySet()) }
    var blocked by remember { mutableStateOf<Set<String>>(emptySet()) }
    var search by rememberSaveable { mutableStateOf("") }
    var onlyBlocked by rememberSaveable { mutableStateOf(false) }
    var showSystemApps by rememberSaveable { mutableStateOf(false) }
    var systemMenuExpanded by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var visibleLimit by rememberSaveable { mutableIntStateOf(APP_LIST_PAGE_SIZE) }
    val scope = rememberCoroutineScope()
    val db = remember { DBManager.get(context) }

    suspend fun applyEntries(entries: List<AppCatalog.Entry>) {
        apps = entries.map { AppInfo(it.label, it.packageName) }
        systemApps = entries.asSequence().filter { it.isSystem }.map { it.packageName }.toSet()
    }

    suspend fun loadApps(force: Boolean = false) {
        try {
            val entries = AppCatalog.load(context, force)
            val selected = withContext(Dispatchers.IO) {
                db.queryAllBlockedApps().map { it.packageName }.toSet()
            }
            applyEntries(entries)
            blocked = selected
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            message = context.getString(R.string.read_apps_failed, e.localizedMessage)
        }
    }

    LaunchedEffect(Unit) {
        // 首页已预加载时直接显示，避免进入页面先空转一次扫描。
        AppCatalog.cached()?.let {
            applyEntries(it)
            loading = false
        }
        loadApps()
        loading = false
    }
    fun refresh() {
        if (refreshing) return
        refreshing = true
        scope.launch {
            try {
                loadApps(force = true)
                delay(500)
            } finally {
                refreshing = false
            }
        }
    }

    val filteredApps = remember(apps, blocked, systemApps, search, onlyBlocked, showSystemApps) {
        apps.filter {
            (!onlyBlocked || it.packageName in blocked) &&
                    (showSystemApps || it.packageName !in systemApps) &&
                    (it.label.contains(search, true) || it.packageName.contains(search, true))
        }.sortedWith(
            compareByDescending<AppInfo> { it.packageName in blocked }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }
                .thenBy { it.packageName }
        )
    }

    LaunchedEffect(search, onlyBlocked, showSystemApps) {
        visibleLimit = APP_LIST_PAGE_SIZE
    }
    val shownApps = filteredApps.take(visibleLimit)

    val entries = buildList {
        if (loading || refreshing || saving) {
            add(SettingsEntry.Custom {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
            })
        }
        shownApps.forEach { app ->
            add(
                SettingsEntry.Switch(
                    title = app.label,
                    summary = app.packageName,
                    leadingContent = { PackageAppIcon(app.packageName) },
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
                                        db.removeBlockedApps(listOf(app))
                                    }
                                    com.linflame.xposedsmscode.feature.store.EntityStoreManager.storeEntitiesToFile(
                                        com.linflame.xposedsmscode.feature.store.EntityType.BLOCKED_APP,
                                        db.queryAllBlockedApps()
                                    )
                                }
                                blocked = if (checked) blocked + app.packageName else blocked - app.packageName
                                PrefSyncUtils.broadcastPreferences(context)
                            } catch (e: Exception) {
                                if (e is CancellationException) throw e
                                message = context.getString(R.string.save_failed, e.localizedMessage)
                            } finally {
                                saving = false
                            }
                        }
                    },
                )
            )
        }
        if (filteredApps.size > shownApps.size) {
            add(
                SettingsEntry.Link(
                    title = stringResource(
                        R.string.load_more_apps,
                        filteredApps.size - shownApps.size,
                    ),
                    icon = Icons.Rounded.ExpandMore,
                    onClick = { visibleLimit += APP_LIST_PAGE_SIZE },
                )
            )
        }
    }
    // 所有应用放在同一个分组里，避免每个应用之间留下整块卡片间距。
    val groups = listOf(SettingsGroup(entries = entries))

    SettingsScaffold(
        title = stringResource(R.string.app_block_settings),
        groups = groups,
        bottomInnerPadding = 32.dp,
        onBack = onBack,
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
            Box {
                StyleIconButton(onClick = { systemMenuExpanded = true }) {
                    Icon(
                        Icons.Rounded.FilterList,
                        stringResource(R.string.show_system_apps),
                    )
                }
                DropdownMenu(
                    expanded = systemMenuExpanded,
                    onDismissRequest = { systemMenuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.show_system_apps)) },
                        trailingIcon = {
                            Switch(
                                checked = showSystemApps,
                                onCheckedChange = null,
                            )
                        },
                        onClick = {
                            showSystemApps = !showSystemApps
                            systemMenuExpanded = false
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.only_disabled, blocked.size)) },
                        trailingIcon = {
                            Switch(
                                checked = onlyBlocked,
                                onCheckedChange = null,
                            )
                        },
                        onClick = {
                            onlyBlocked = !onlyBlocked
                            systemMenuExpanded = false
                        },
                    )
                }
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


