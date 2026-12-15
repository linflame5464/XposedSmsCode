package com.linflame.xposedsmscode.ui.block

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.rememberUpdatedState
import com.linflame.xposedsmscode.ui.component.material.SegmentedItem
import com.linflame.xposedsmscode.ui.component.material.SegmentedSwitchItem
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.core.prefs.PrefSyncUtils
import com.linflame.xposedsmscode.core.util.AppCatalog
import com.linflame.xposedsmscode.data.db.DBManager
import com.linflame.xposedsmscode.data.db.entity.AppInfo
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import com.linflame.xposedsmscode.ui.component.material.ListSearchField
import com.linflame.xposedsmscode.ui.component.miuix.GlassMenuButton
import com.linflame.xposedsmscode.ui.component.miuix.GlassScreenSearch
import com.linflame.xposedsmscode.ui.component.miuix.GlassSearchButton
import com.linflame.xposedsmscode.ui.component.miuix.searchPage
import com.linflame.xposedsmscode.ui.component.settings.PackageAppIcon
import com.linflame.xposedsmscode.ui.component.settings.SettingsEntry
import com.linflame.xposedsmscode.ui.component.settings.SettingsGroup
import com.linflame.xposedsmscode.ui.component.settings.SettingsScaffold
import com.linflame.xposedsmscode.ui.compose.StyleDialog
import com.linflame.xposedsmscode.ui.compose.StyleIconButton
import com.linflame.xposedsmscode.ui.compose.StyleTextButton
import com.linflame.xposedsmscode.ui.compose.StyledActivity
import com.linflame.xposedsmscode.ui.compose.styleSecondaryColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.MoreCircle
import top.yukonga.miuix.kmp.symbol.toImageVector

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
fun AppBlockScreen(onSearchingChange: (Boolean) -> Unit = {}, onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val strings = androidx.compose.ui.platform.LocalResources.current
    var index by remember { mutableStateOf<List<IndexedApp>>(emptyList()) }
    var blocked by remember { mutableStateOf<Set<String>>(emptySet()) }
    var search by rememberSaveable { mutableStateOf("") }
    var onlyBlocked by rememberSaveable { mutableStateOf(false) }
    var showSystemApps by rememberSaveable { mutableStateOf(false) }
    var showXposedModules by rememberSaveable { mutableStateOf(false) }
    var systemMenuExpanded by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val miuix = LocalUiMode.current == UiMode.Miuix
    var searching by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(searching, miuix) { onSearchingChange(searching && miuix) }
    DisposableEffect(Unit) { onDispose { onSearchingChange(false) } }
    var previewLetter by remember { mutableStateOf<Char?>(null) }
    var previewTick by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val appContext = context.applicationContext

    val listState = remember { LazyListState() }
    val sections = remember(index, blocked, onlyBlocked, showSystemApps, showXposedModules) {
        appSections(index, blocked, onlyBlocked, showSystemApps, showXposedModules)
    }
    val appListMissing = !loading && (index.isEmpty() ||
        (!onlyBlocked && !showSystemApps && !showXposedModules && sections.isEmpty()))

    suspend fun loadApps(force: Boolean) {
        try {
            coroutineScope {
                val selected = async(Dispatchers.IO) {
                    DBManager.get(appContext).queryAllBlockedApps().map { it.packageName }.toSet()
                }
                val sorted = BlockListIndex.get(AppCatalog.load(appContext, force))
                blocked = selected.await()
                index = sorted
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            message = strings.getString(R.string.read_apps_failed, e.localizedMessage)
        } finally {
            loading = false
            refreshing = false
        }
    }

    LaunchedEffect(Unit) { loadApps(force = false) }
    fun refresh() {
        if (refreshing || loading || saving) return
        refreshing = true
        scope.launch { loadApps(force = true) }
    }
    // Initial ON_RESUME must not invalidate the homepage prefetch or run a second scan.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (appListMissing) refresh()
    }

    LaunchedEffect(previewTick) {
        if (previewLetter != null) {
            delay(700)
            previewLetter = null
        }
    }
    fun toggle(app: AppCatalog.Entry, checked: Boolean) {
        if (saving || refreshing || checked == (app.packageName in blocked)) return
        saving = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val db = DBManager.get(appContext)
                    val entity = AppInfo(app.packageName, app.label, true)
                    if (checked) db.insertOrReplace(AppInfo::class.java, entity)
                    else db.removeBlockedApps(listOf(entity))
                    com.linflame.xposedsmscode.feature.store.EntityStoreManager.storeEntitiesToFile(
                        com.linflame.xposedsmscode.feature.store.EntityType.BLOCKED_APP,
                        db.queryAllBlockedApps()
                    )
                }
                blocked = if (checked) blocked + app.packageName else blocked - app.packageName
                PrefSyncUtils.broadcastPreferences(context)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                message = strings.getString(R.string.save_failed, e.localizedMessage)
            } finally {
                saving = false
            }
        }
    }

    // 权限被拒后（尤其「不再询问」）系统不会再弹框，只能让用户去应用信息里手动开启。
    fun openAppDetails() {
        val intent = Intent(
            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.fromParts("package", context.packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
    val permissionGroups = if (appListMissing) listOf(
        SettingsGroup(entries = listOf(SettingsEntry.Link(
            title = stringResource(R.string.app_list_permission_title),
            summary = stringResource(R.string.app_list_permission_summary),
            icon = Icons.Rounded.WarningAmber,
            onClick = { openAppDetails() },
        )))
    ) else emptyList()
    val matches = remember(sections, search) { sections.matching(search) }
    val visible = if (miuix) sections else matches
    val offsets = remember(visible, miuix) { visible.letterOffsets(if (miuix) 0 else 1) }
    val searchLabel = stringResource(R.string.search_app)
    val selectedTitle = stringResource(R.string.selected_apps)
    val onToggle: (AppCatalog.Entry, Boolean) -> Unit = remember { { app, checked -> toggle(app, checked) } }
    LaunchedEffect(onlyBlocked, showSystemApps, showXposedModules, if (miuix) null else search) {
        listState.requestScrollToItem(0)
    }
    Box(Modifier.fillMaxSize()) {
        Box(if (miuix) Modifier.fillMaxSize().searchPage(searching) else Modifier.fillMaxSize()) {
            SettingsScaffold(
                title = stringResource(R.string.app_block_settings),
                groups = permissionGroups,
                lazyContent = { appRows(visible, selectedTitle, miuix, !saving && !refreshing, onToggle) },
                header = if (miuix) null else ({
                    ListSearchField(search, { search = it }, searchLabel)
                }),
                bottomInnerPadding = 32.dp,
                onBack = onBack,
                isRefreshing = refreshing,
                onRefresh = { refresh() },
                listState = listState,
                actions = {
                    if (miuix) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassSearchButton(searchLabel) { searching = true }
                            GlassMenuButton(
                                MiuixIcons.Symbol.MoreCircle.toImageVector(),
                                stringResource(R.string.show_system_apps),
                            ) { dismiss ->
                                GlassPopupItem(text = stringResource(R.string.show_system_apps), selected = showSystemApps,
                                    onClick = { showSystemApps = !showSystemApps; dismiss() })
                                GlassPopupItem(text = stringResource(R.string.only_disabled, blocked.size), selected = onlyBlocked,
                                    onClick = { onlyBlocked = !onlyBlocked; dismiss() })
                                GlassPopupItem(text = stringResource(R.string.show_xposed_modules), selected = showXposedModules,
                                    onClick = { showXposedModules = !showXposedModules; dismiss() })
                            }
                        }
                    } else Box {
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
            if (loading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            } else if (offsets.isNotEmpty()) {
                AlphabetIndexBar(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .offset(y = 32.dp)
                        .padding(end = 20.dp),
                    available = offsets.keys,
                    onSelect = { letter ->
                        previewLetter = letter
                        previewTick++
                        offsets[letter]?.let { listState.requestScrollToItem(it) }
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
        if (miuix) {
            GlassScreenSearch(
                expanded = searching,
                query = search,
                onQueryChange = { search = it },
                onDismiss = { searching = false },
                label = searchLabel,
            ) { results, padding ->
                LazyColumn(
                    state = results,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    contentPadding = padding,
                    overscrollEffect = null,
                ) {
                    appRows(matches, selectedTitle, true, !saving && !refreshing, onToggle)
                }
            }
        }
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
    val select by rememberUpdatedState(onSelect)
    var heightPx by remember { mutableIntStateOf(0) }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f))
            .onSizeChanged { heightPx = it.height }
            .pointerInput(available, heightPx) {
                var previous: Char? = null
                fun selectAt(y: Float) {
                    if (heightPx <= 0) return
                    val index = (y / (heightPx.toFloat() / AppSections.letters.size))
                        .toInt()
                        .coerceIn(0, AppSections.letters.lastIndex)
                    val letter = AppSections.letters[index]
                    if (letter != previous && letter in available) select(letter)
                    previous = letter
                }
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: continue
                        if (!change.pressed) previous = null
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

private fun LazyListScope.appRows(
    sections: List<AppSection>,
    selectedTitle: String,
    miuix: Boolean,
    enabled: Boolean,
    toggle: (AppCatalog.Entry, Boolean) -> Unit,
) {
    for ((letter, apps) in sections) {
        item(key = "section:$letter", contentType = "heading") {
            val title = letter?.toString() ?: selectedTitle
            if (miuix) SmallTitle(text = title)
            else Text(title, Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        }
        itemsIndexed(apps, key = { _, app -> app.packageName }, contentType = { _, _ -> "app" }) { position, app ->
            val icon: @Composable () -> Unit = { PackageAppIcon(app.packageName) }
            val change: (Boolean) -> Unit = { toggle(app, it) }
            if (miuix) {
                val top = if (position == 0) 16.dp else 0.dp
                val bottom = if (position == apps.lastIndex) 16.dp else 0.dp
                val shape = RoundedCornerShape(top, top, bottom, bottom)
                SwitchPreference(
                    modifier = Modifier.fillMaxWidth().clip(shape).background(MiuixTheme.colorScheme.surface)
                        .padding(end = 20.dp),
                    title = app.label, summary = app.packageName, startAction = icon,
                    checked = letter == null, enabled = enabled, onCheckedChange = change,
                )
            } else {
                SegmentedItem(position, apps.size) {
                    SegmentedSwitchItem(
                        modifier = Modifier.padding(start = 16.dp, end = 32.dp, bottom = 2.dp),
                        title = app.label, summary = app.packageName, leadingContent = icon,
                        checked = letter == null, enabled = enabled, onCheckedChange = change,
                    )
                }
            }
        }
    }
}
