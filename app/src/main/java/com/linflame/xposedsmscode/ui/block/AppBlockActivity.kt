package com.linflame.xposedsmscode.ui.block

import com.linflame.xposedsmscode.ui.compose.styleSecondaryColor

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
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


@Composable
fun AppBlockScreen(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var systemApps by remember { mutableStateOf<Set<String>>(emptySet()) }
    var blocked by remember { mutableStateOf<Set<String>>(emptySet()) }
    var search by rememberSaveable { mutableStateOf("") }
    var onlyBlocked by rememberSaveable { mutableStateOf(false) }
    var showSystemApps by rememberSaveable { mutableStateOf(false) }
    var showXposedModules by rememberSaveable { mutableStateOf(false) }
    var launchableApps by remember { mutableStateOf<Set<String>>(emptySet()) }
    var xposedApps by remember { mutableStateOf<Set<String>>(emptySet()) }
    var noCodeApps by remember { mutableStateOf<Set<String>>(emptySet()) }
    var systemMenuExpanded by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var searchDialog by remember { mutableStateOf(false) }
    var previewLetter by remember { mutableStateOf<Char?>(null) }
    var previewTick by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val db = remember { DBManager.get(context) }

    suspend fun applyEntries(entries: List<AppCatalog.Entry>) {
        apps = entries.map { AppInfo(it.label, it.packageName) }
        systemApps = entries.asSequence().filter { it.isSystem }.map { it.packageName }.toSet()
        launchableApps = entries.asSequence().filter { it.isLaunchable }.map { it.packageName }.toSet()
        xposedApps = entries.asSequence().filter { it.isXposedModule }.map { it.packageName }.toSet()
        noCodeApps = entries.asSequence().filter { !it.hasCode }.map { it.packageName }.toSet()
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

    // 初次进入时「读取应用列表」权限是系统弹窗，授权后页面还停在空列表上；
    // 回到前台时如果列表仍为空，就清缓存重新扫一次，不需要重启应用。
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (apps.isEmpty()) {
            scope.launch {
                AppCatalog.invalidate()
                loadApps(force = true)
                loading = false
            }
        }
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

    var groupedApps by remember { mutableStateOf<List<Pair<Char, List<AppInfo>>>>(emptyList()) }
    var pinnedApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var didInitialScroll by remember { mutableStateOf(false) }
    var listLoading by remember { mutableStateOf(true) }
    // 不使用 rememberSaveable 的列表状态，避免重新进入时恢复上次滚动位置。
    val listState = remember { LazyListState() }
    LaunchedEffect(previewTick) {
        if (previewLetter != null) {
            delay(700)
            previewLetter = null
        }
    }
    val collator = remember { java.text.Collator.getInstance(java.util.Locale.CHINA) }

    LaunchedEffect(apps, blocked, systemApps, search, onlyBlocked, showSystemApps, showXposedModules) {
        listLoading = true
        // 轻微防抖，避免搜索时每个按键都闪烁一次转圈。
        delay(120)
        val startedAt = System.currentTimeMillis()
        val result = withContext(Dispatchers.Default) {
            val filtered = apps.asSequence()
                .filter {
                    val pinned = it.packageName in blocked
                    (if (onlyBlocked) pinned else true) &&
                            (pinned || (
                                    (showSystemApps || it.packageName !in systemApps) &&
                                            (it.packageName in launchableApps ||
                                                    (showXposedModules && it.packageName in xposedApps)) &&
                                            it.packageName !in noCodeApps &&
                                            (showXposedModules || it.packageName !in xposedApps)
                                    )) &&
                            (it.label.contains(search, true) || it.packageName.contains(search, true))
                }
                .sortedWith(compareBy<AppInfo> { it.label }.thenBy { it.packageName })
                .toList()
            val pinned = filtered.filter { it.packageName in blocked }
            val letters = filtered.filter { it.packageName !in blocked }
                .groupBy { AppSections.of(it.label) }
                .toList()
                .sortedBy { AppSections.letters.indexOf(it.first) }
            Pair(pinned, letters)
        }
        val elapsed = System.currentTimeMillis() - startedAt
        if (elapsed < 260) delay(260 - elapsed)
        pinnedApps = result.first
        groupedApps = result.second
        listLoading = false
    }
    val selectedTitle = stringResource(R.string.selected_apps)
    fun appEntry(app: AppInfo): SettingsEntry = SettingsEntry.Switch(
        title = app.label,
        summary = app.packageName,
        leadingContent = { PackageAppIcon(app.packageName) },
        endPadding = 18.dp,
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

    // 「默认视图一条都列不出来」比「apps 为空」更贴近实际故障：
    // 极少数 ROM 不弹「读取应用列表」授权框，getInstalledApplications 可能只返回系统应用，
    // 或者 queryIntentActivities 直接为空——此时 apps 非空但全被默认筛选过滤掉，页面同样空白。
    // 只在没有任何用户筛选时才当作权限问题，避免搜索无结果时误报。
    val noFilterApplied = search.isBlank() && !onlyBlocked && !showSystemApps && !showXposedModules
    val defaultViewEmpty = pinnedApps.isEmpty() && groupedApps.isEmpty()
    val appListMissing = !loading && !listLoading &&
        (apps.isEmpty() || (noFilterApplied && defaultViewEmpty))
    // 权限被拒后（尤其「不再询问」）系统不会再弹框，只能让用户去应用信息里手动开启。
    fun openAppDetails() {
        val intent = Intent(
            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.fromParts("package", context.packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
    val permissionTitle = stringResource(R.string.app_list_permission_title)
    val permissionSummary = stringResource(R.string.app_list_permission_summary)
    val groups = remember(
        pinnedApps, groupedApps, blocked, saving, selectedTitle,
        appListMissing, permissionTitle, permissionSummary,
    ) {
        buildList {
            if (appListMissing) {
                add(
                    SettingsGroup(
                        entries = listOf(
                            SettingsEntry.Link(
                                title = permissionTitle,
                                summary = permissionSummary,
                                icon = Icons.Rounded.WarningAmber,
                                onClick = { openAppDetails() },
                            )
                        )
                    )
                )
            }
            if (pinnedApps.isNotEmpty()) {
                add(SettingsGroup(title = selectedTitle, entries = pinnedApps.map { appEntry(it) }))
            }
            groupedApps.forEach { (letter, letterApps) ->
                add(SettingsGroup(title = letter.toString(), entries = letterApps.map { appEntry(it) }))
            }
        }
    }
    val indexOffset = if (pinnedApps.isNotEmpty()) 2 else 0

    LaunchedEffect(pinnedApps, groupedApps) {
        if (!didInitialScroll && (pinnedApps.isNotEmpty() || groupedApps.isNotEmpty())) {
            listState.scrollToItem(0)
            didInitialScroll = true
        }
    }
    Box(Modifier.fillMaxSize()) {
    SettingsScaffold(
        title = stringResource(R.string.app_block_settings),
        groups = groups,
        bottomInnerPadding = 32.dp,
        onBack = onBack,
        isRefreshing = refreshing,
        onRefresh = { refresh() },
        listState = listState,
        actions = {
            StyleIconButton(onClick = { searchDialog = true }) {
                Icon(
                    Icons.Rounded.Search,
                    stringResource(R.string.search_app),
                )
            }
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
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.show_xposed_modules)) },
                        trailingIcon = {
                            Switch(checked = showXposedModules, onCheckedChange = null)
                        },
                        onClick = {
                            showXposedModules = !showXposedModules
                            systemMenuExpanded = false
                        },
                    )
                }
            }
        },
    )
        if (listLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else if (groupedApps.isNotEmpty()) {
            AlphabetIndexBar(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(y = 90.dp)
                    .padding(end = 20.dp),
                available = groupedApps.mapTo(HashSet()) { it.first },
                onSelect = { letter ->
                    previewLetter = letter
                    previewTick++
                    val index = groupedApps.indexOfFirst { it.first == letter }
                    if (index >= 0) {
                        scope.launch {
                            listState.scrollToItem(indexOffset + index * 2)
                        }
                    }
                },
            )
        }
        previewLetter?.let { letter ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.18f)),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(116.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.96f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = letter.toString(),
                    fontSize = 54.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }

    if (searchDialog) {
        StyleDialog(
            onDismissRequest = { searchDialog = false },
            title = { Text(stringResource(R.string.search_title)) },
            text = {
                StyleTextField(
                    search, { search = it },
                    label = { Text(stringResource(R.string.search_app)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                StyleTextButton(onClick = { searchDialog = false }) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                StyleTextButton(onClick = {
                    search = ""
                    searchDialog = false
                }) {
                    Text(stringResource(R.string.clear))
                }
            },
        )
    }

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



@Composable
private fun AlphabetIndexBar(
    available: Set<Char>,
    onSelect: (Char) -> Unit,
    modifier: Modifier = Modifier,
) {
    var heightPx by remember { mutableIntStateOf(0) }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f))
            .onSizeChanged { heightPx = it.height }
            .pointerInput(available, heightPx) {
                fun selectAt(y: Float) {
                    if (heightPx <= 0) return
                    val index = (y / (heightPx.toFloat() / AppSections.letters.size))
                        .toInt()
                        .coerceIn(0, AppSections.letters.lastIndex)
                    onSelect(AppSections.letters[index])
                }
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: continue
                        if (change.pressed) {
                            selectAt(change.position.y)
                            change.consume()
                        }
                    }
                }
            }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppSections.letters.forEach { letter ->
            val enabled = letter in available
            Text(
                text = letter.toString(),
                fontSize = 7.sp,
                color = if (enabled) MaterialTheme.colorScheme.primary
                else styleSecondaryColor().copy(alpha = 0.35f),
                modifier = Modifier
                    .height(17.dp)
                    .padding(horizontal = 6.dp),
            )
        }
    }
}




















