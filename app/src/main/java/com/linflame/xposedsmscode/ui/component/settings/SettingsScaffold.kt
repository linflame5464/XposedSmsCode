package com.linflame.xposedsmscode.ui.component.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState as rememberMaterialPullToRefreshState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import com.linflame.xposedsmscode.ui.component.bottombar.LocalRailCenterObstructionStart
import com.linflame.xposedsmscode.ui.component.bottombar.LocalRailTitleAlpha
import com.linflame.xposedsmscode.ui.component.bottombar.miuixPageHorizontalInsets
import com.linflame.xposedsmscode.ui.component.bottombar.miuixPageTopBarInsets
import com.linflame.xposedsmscode.ui.component.bottombar.shouldShowSplitPane
import com.linflame.xposedsmscode.ui.component.material.ExpressiveScaffold
import com.linflame.xposedsmscode.ui.component.material.SegmentedColumn
import com.linflame.xposedsmscode.ui.component.material.SegmentedDropdownItem
import com.linflame.xposedsmscode.ui.component.material.SegmentedItemContainer
import com.linflame.xposedsmscode.ui.component.material.SegmentedListItem
import com.linflame.xposedsmscode.ui.component.material.SegmentedSwitchItem
import com.linflame.xposedsmscode.ui.component.material.SnackBarHost
import com.linflame.xposedsmscode.ui.component.material.TopBarBackButton
import com.linflame.xposedsmscode.ui.component.material.expressiveTopAppBarColors
import com.linflame.xposedsmscode.ui.theme.LocalEnableBlur
import com.linflame.xposedsmscode.ui.navigation.LocalPageReady
import com.linflame.xposedsmscode.ui.util.LocalPageBackdrop
import com.linflame.xposedsmscode.ui.util.overScrollTopAppBar
import com.linflame.xposedsmscode.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState as rememberMiuixPullToRefreshState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/** 一条设置项，Material 与 MIUIX 两套页面共用同一份数据。 */
sealed interface SettingsEntry {
    data class Switch(
        val title: String,
        val summary: String? = null,
        val icon: ImageVector? = null,
        val leadingContent: (@Composable () -> Unit)? = null,
        val endPadding: Dp = 0.dp,
        val checked: Boolean,
        val enabled: Boolean = true,
        val onCheckedChange: (Boolean) -> Unit,
    ) : SettingsEntry

    data class Link(
        val title: String,
        val summary: String? = null,
        val icon: ImageVector? = null,
        val value: String? = null,
        val enabled: Boolean = true,
        val onClick: () -> Unit,
    ) : SettingsEntry

    data class Dropdown(
        val title: String,
        val summary: String? = null,
        val icon: ImageVector? = null,
        val items: List<String>,
        val selectedIndex: Int,
        val enabled: Boolean = true,
        val onSelected: (Int) -> Unit,
    ) : SettingsEntry

    data class Custom(
        val content: @Composable () -> Unit,
    ) : SettingsEntry
}

data class SettingsGroup(
    val entries: List<SettingsEntry>,
    val title: String? = null,
)

/**
 * KernelSU 风格的设置页骨架：
 * Material 3 使用 LargeFlexibleTopAppBar + SegmentedColumn，MIUIX 使用 GlassTopAppBar + Card/Preference。
 */
@Composable
fun SettingsScaffold(
    title: String,
    groups: List<SettingsGroup>,
    bottomInnerPadding: Dp,
    header: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    onBack: (() -> Unit)? = null,
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    snackbarHostState: SnackbarHostState? = null,
    listState: LazyListState? = null,
    lazyContent: LazyListScope.() -> Unit = {},
) {
    val ready = LocalPageReady.current
    when (LocalUiMode.current) {
        UiMode.Material -> SettingsScaffoldMaterial(
            title = title,
            groups = if (ready) groups else emptyList(),
            bottomInnerPadding = bottomInnerPadding,
            header = if (ready) header else null,
            actions = actions,
            onBack = onBack,
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            snackbarHostState = snackbarHostState,
            listState = listState,
            lazyContent = if (ready) lazyContent else ({}),
        )

        UiMode.Miuix -> SettingsScaffoldMiuix(
            title = title,
            groups = if (ready) groups else emptyList(),
            bottomInnerPadding = bottomInnerPadding,
            header = if (ready) header else null,
            actions = actions,
            onBack = onBack,
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            listState = listState,
            lazyContent = if (ready) lazyContent else ({}),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsScaffoldMaterial(
    title: String,
    groups: List<SettingsGroup>,
    bottomInnerPadding: Dp,
    header: (@Composable () -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
    onBack: (() -> Unit)?,
    isRefreshing: Boolean,
    onRefresh: (() -> Unit)?,
    snackbarHostState: SnackbarHostState?,
    listState: LazyListState? = null,
    lazyContent: LazyListScope.() -> Unit,
) {
    val lazyState = listState ?: rememberLazyListState()
    // 转场结束后内容一次性挂载时，LazyColumn 会以占位项（底部 Spacer）为锚点而停在底部；
    // 每次进入页面都回到顶部，避免直接显示“完整同步记录”等底部内容。
    val ready = LocalPageReady.current
    LaunchedEffect(ready) {
        if (ready) lazyState.requestScrollToItem(0)
    }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    ExpressiveScaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    if (onBack != null) TopBarBackButton(onClick = onBack, contentDescription = stringResource(R.string.record_action_back))
                },
                actions = actions,
                colors = expressiveTopAppBarColors(),
                windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = {
            snackbarHostState?.let {
                SnackBarHost(hostState = it, modifier = Modifier.padding(bottom = bottomInnerPadding))
            }
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    ) { padding ->
        val haptic = LocalHapticFeedback.current
        val content: @Composable (Modifier) -> Unit = { contentModifier ->
            LazyColumn(
                state = lazyState,
                modifier = contentModifier.nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(bottom = 8.dp + bottomInnerPadding),
            ) {
                header?.let { headerContent ->
                    item(key = "header") { headerContent() }
                }
                groups.forEachIndexed { index, group ->
                    item(key = "group_$index") {
                        SettingsGroupMaterial(
                            group = group,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                            title = group.title.orEmpty(),
                        )
                    }
                }
                lazyContent()
            }
        }
        if (onRefresh != null) {
            val pullState = rememberMaterialPullToRefreshState()
            PullToRefreshBox(
                modifier = Modifier.fillMaxSize().padding(padding),
                isRefreshing = isRefreshing,
                onRefresh = {
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    onRefresh.invoke()
                },
                state = pullState,
                indicator = {
                    PullToRefreshDefaults.LoadingIndicator(
                        modifier = Modifier.align(Alignment.TopCenter),
                        isRefreshing = isRefreshing,
                        state = pullState,
                    )
                },
            ) {
                content(Modifier.fillMaxSize())
            }
        } else {
            content(Modifier.padding(padding).fillMaxSize())
        }
    }
}

@Composable
private fun SettingsScaffoldMiuix(
    title: String,
    groups: List<SettingsGroup>,
    bottomInnerPadding: Dp,
    header: (@Composable () -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
    onBack: (() -> Unit)?,
    isRefreshing: Boolean,
    onRefresh: (() -> Unit)?,
    listState: LazyListState? = null,
    lazyContent: LazyListScope.() -> Unit,
) {
    val lazyState = listState ?: rememberLazyListState()
    val ready = LocalPageReady.current
    LaunchedEffect(ready) {
        if (ready) lazyState.requestScrollToItem(0)
    }
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)

    Scaffold(
        topBar = {
            GlassTopAppBar(
                title = title,
                expandable = !shouldShowSplitPane(),
                titleAlpha = LocalRailTitleAlpha.current,
                centerObstructionStart = LocalRailCenterObstructionStart.current(),
                contentModifier = Modifier.miuixPageTopBarInsets(),
                defaultWindowInsetsPadding = false,
                backdrop = backdrop,
                progressiveBlur = true,
                navigationIcon = {
                    if (onBack != null) {
                        GlassIconButton(onClick = onBack) {
                            val direction = LocalLayoutDirection.current
                            MiuixIcon(
                                modifier = Modifier.size(28.dp).graphicsLayer {
                                    if (direction == LayoutDirection.Rtl) scaleX = -1f
                                },
                                imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                                contentDescription = stringResource(R.string.record_action_back),
                                tint = colorScheme.onBackground,
                            )
                        }
                    }
                },
                actions = actions,
                scrollBehavior = scrollBehavior,
            )
        },
        popupHost = {},
        contentWindowInsets = miuixPageHorizontalInsets(),
    ) { innerPadding ->
        val capture = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier
        // The indicator and the first row share the same inset below the glass header.
        val listPadding = if (onRefresh == null) innerPadding else PaddingValues(
            start = innerPadding.calculateLeftPadding(LayoutDirection.Ltr),
            end = innerPadding.calculateRightPadding(LayoutDirection.Ltr),
            top = innerPadding.calculateTopPadding() + 12.dp,
            bottom = innerPadding.calculateBottomPadding(),
        )
        val content: @Composable () -> Unit = {
            Box(modifier = if (onRefresh == null) capture else Modifier) {
                LazyColumn(
                    state = lazyState,
                    modifier = Modifier
                        .focusRestorer()
                        .fillMaxHeight()
                        .scrollEndHaptic()
                        .overScrollTopAppBar(scrollBehavior)
                        .nestedScroll(scrollBehavior.nestedScrollConnection)
                        .padding(horizontal = 12.dp),
                    contentPadding = listPadding,
                    overscrollEffect = null,
                ) {
                    header?.let { headerContent ->
                        item(key = "header") { headerContent() }
                    }
                    groups.forEachIndexed { index, group ->
                        item(key = "group_$index") {
                            group.title?.let { SmallTitle(text = it) }
                            SettingsGroupMiuix(
                                group = group,
                                modifier = if (group.title == null) Modifier.padding(top = 12.dp) else Modifier,
                            )
                        }
                    }
                    lazyContent()
                    item(key = "bottom") {
                        Spacer(Modifier.height(bottomInnerPadding + 12.dp))
                    }
                }
            }
        }
        if (onRefresh != null) {
            PullToRefresh(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize().then(capture),
                pullToRefreshState = rememberMiuixPullToRefreshState(),
                contentPadding = listPadding,
                refreshTexts = listOf(
                    stringResource(R.string.refresh_pulling),
                    stringResource(R.string.refresh_release),
                    stringResource(R.string.refresh_refreshing),
                    stringResource(R.string.refresh_complete),
                ),
            ) {
                content()
            }
        } else {
            content()
        }
    }
}

@Composable
private fun SettingsGroupMaterial(group: SettingsGroup, modifier: Modifier, title: String) {
    val items: List<@Composable () -> Unit> = group.entries.map { entry ->
        @Composable {
            when (entry) {
                is SettingsEntry.Switch -> SegmentedSwitchItem(
                    modifier = Modifier.padding(end = entry.endPadding),
                    icon = entry.icon,
                    leadingContent = entry.leadingContent,
                    title = entry.title,
                    summary = entry.summary,
                    checked = entry.checked,
                    enabled = entry.enabled,
                    onCheckedChange = entry.onCheckedChange,
                )

                is SettingsEntry.Link -> SegmentedListItem(
                    onClick = entry.onClick,
                    enabled = entry.enabled,
                    headlineContent = { Text(entry.title) },
                    supportingContent = entry.summary?.let { summary -> { Text(summary) } },
                    leadingContent = entry.icon?.let { icon -> { Icon(icon, entry.title) } },
                    trailingContent = {
                        if (entry.value != null) {
                            Text(entry.value, color = MaterialTheme.colorScheme.primary)
                        } else {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                        }
                    },
                )

                is SettingsEntry.Dropdown -> SegmentedDropdownItem(
                    icon = entry.icon,
                    title = entry.title,
                    summary = entry.summary,
                    items = entry.items,
                    selectedIndex = entry.selectedIndex,
                    enabled = entry.enabled,
                    onItemSelected = entry.onSelected,
                )

                is SettingsEntry.Custom -> SegmentedItemContainer {
                    entry.content()
                }
            }
        }
    }
    SegmentedColumn(modifier = modifier, title = title, content = items)
}

@Composable
private fun SettingsGroupMiuix(group: SettingsGroup, modifier: Modifier) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column {
            group.entries.forEach { entry ->
                when (entry) {
                    is SettingsEntry.Switch -> SwitchPreference(
                        modifier = Modifier.padding(end = entry.endPadding),
                        title = entry.title,
                        summary = entry.summary,
                        startAction = entry.leadingContent ?: preferenceIcon(entry.icon),
                        enabled = entry.enabled,
                        checked = entry.checked,
                        onCheckedChange = entry.onCheckedChange,
                    )

                    is SettingsEntry.Link -> ArrowPreference(
                        title = entry.title,
                        summary = entry.summary,
                        startAction = preferenceIcon(entry.icon),
                        endActions = {
                            entry.value?.let { MiuixText(it, color = colorScheme.onSurfaceVariantActions) }
                        },
                        enabled = entry.enabled,
                        onClick = entry.onClick,
                    )

                    is SettingsEntry.Dropdown -> GlassDropdownPreference(
                        backdrop = LocalPageBackdrop.current,
                        title = entry.title,
                        summary = entry.summary,
                        items = entry.items,
                        startAction = preferenceIcon(entry.icon),
                        enabled = entry.enabled && entry.items.isNotEmpty(),
                        selectedIndex = entry.selectedIndex.coerceIn(0, entry.items.lastIndex.coerceAtLeast(0)),
                        onSelectedIndexChange = entry.onSelected,
                    )

                    is SettingsEntry.Custom -> entry.content()
                }
            }
        }
    }
}

internal fun preferenceIcon(icon: ImageVector?): (@Composable () -> Unit)? = icon?.let {
    @Composable {
        MiuixIcon(
            imageVector = it,
            contentDescription = null,
            modifier = Modifier.padding(end = 6.dp),
            tint = colorScheme.onBackground,
        )
    }
}
