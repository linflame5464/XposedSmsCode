package com.linflame.xposedsmscode.ui.component.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.ui.component.material.ExpressiveScaffold
import com.linflame.xposedsmscode.ui.component.material.SegmentedColumn
import com.linflame.xposedsmscode.ui.component.material.SegmentedDropdownItem
import com.linflame.xposedsmscode.ui.component.material.SegmentedItemContainer
import com.linflame.xposedsmscode.ui.component.material.SegmentedListItem
import com.linflame.xposedsmscode.ui.component.material.SegmentedSwitchItem
import com.linflame.xposedsmscode.ui.component.material.SnackBarHost
import com.linflame.xposedsmscode.ui.component.material.expressiveTopAppBarColors
import com.linflame.xposedsmscode.ui.theme.LocalEnableBlur
import com.linflame.xposedsmscode.ui.util.BlurredBar
import com.linflame.xposedsmscode.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState as rememberMiuixPullToRefreshState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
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
 * Material 3 使用 LargeFlexibleTopAppBar + SegmentedColumn，MIUIX 使用 TopAppBar + Card/Preference。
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
) {
    when (com.linflame.xposedsmscode.ui.LocalUiMode.current) {
        com.linflame.xposedsmscode.ui.UiMode.Material -> SettingsScaffoldMaterial(
            title = title,
            groups = groups,
            bottomInnerPadding = bottomInnerPadding,
            header = header,
            actions = actions,
            onBack = onBack,
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            snackbarHostState = snackbarHostState,
            listState = listState,
        )

        com.linflame.xposedsmscode.ui.UiMode.Miuix -> SettingsScaffoldMiuix(
            title = title,
            groups = groups,
            bottomInnerPadding = bottomInnerPadding,
            header = header,
            actions = actions,
            onBack = onBack,
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            listState = listState,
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
) {
    val defaultListState = rememberLazyListState()
    val lazyState = listState ?: defaultListState
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    ExpressiveScaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    onBack?.let { com.linflame.xposedsmscode.ui.component.material.TopBarBackButton(onClick = it) }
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
        val pullState = rememberMaterialPullToRefreshState()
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
                    group.title?.let { groupTitle ->
                        item(key = "title_$index") {
                            Text(
                                text = groupTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 2.dp),
                            )
                        }
                    }
                    item(key = "group_$index") {
                        Spacer(Modifier.height(4.dp))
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
                        SegmentedColumn(
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                            content = items,
                        )
                    }
                }
            }
        }
        if (onRefresh != null) {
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
) {
    val defaultListState = rememberLazyListState()
    val lazyState = listState ?: defaultListState
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val barColor = if (backdrop != null) Color.Transparent else colorScheme.surface
    val pullToRefreshState = rememberMiuixPullToRefreshState()
    val refreshTexts = listOf(
        stringResource(R.string.refresh_pulling),
        stringResource(R.string.refresh_release),
        stringResource(R.string.refresh_refreshing),
        stringResource(R.string.refresh_complete),
    )

    Scaffold(
        topBar = {
            BlurredBar(backdrop) {
                TopAppBar(
                    color = barColor,
                    title = title,
                    navigationIcon = {
                        onBack?.let { back ->
                            top.yukonga.miuix.kmp.basic.IconButton(onClick = back) {
                                val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
                                MiuixIcon(
                                    modifier = Modifier.graphicsLayer {
                                        if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl) scaleX = -1f
                                    },
                                    imageVector = top.yukonga.miuix.kmp.icon.MiuixIcons.Back,
                                    contentDescription = null,
                                    tint = colorScheme.onBackground,
                                )
                            }
                        }
                    },
                    actions = actions,
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        popupHost = { },
        contentWindowInsets = WindowInsets.systemBars.add(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        val content: @Composable () -> Unit = {
            Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
                LazyColumn(
                state = lazyState,
                modifier = Modifier
                    .fillMaxHeight()
                    .scrollEndHaptic()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .padding(horizontal = 12.dp),
                contentPadding = innerPadding,
                overscrollEffect = null,
            ) {
                header?.let { headerContent ->
                    item(key = "header") { headerContent() }
                }
                groups.forEachIndexed { index, group ->
                    group.title?.let { groupTitle ->
                        item(key = "title_$index") {
                            Text(
                                text = groupTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 2.dp),
                            )
                        }
                    }
                    item(key = "group_$index") {
                        Card(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .fillMaxWidth(),
                        ) {
                            Column {
                                group.entries.forEach { entry ->
                                    when (entry) {
                                        is SettingsEntry.Switch -> SwitchPreference(
                                            modifier = Modifier.padding(end = entry.endPadding),
                                            title = entry.title,
                                            summary = entry.summary,
                                            startAction = entry.leadingContent ?: entry.icon?.let { icon ->
                                                {
                                                    MiuixIcon(
                                                        imageVector = icon,
                                                        contentDescription = entry.title,
                                                        modifier = Modifier.padding(end = 6.dp),
                                                        tint = colorScheme.onBackground,
                                                    )
                                                }
                                            },
                                            enabled = entry.enabled,
                                            checked = entry.checked,
                                            onCheckedChange = entry.onCheckedChange,
                                        )

                                        is SettingsEntry.Link -> {
                                            val startAction: (@Composable () -> Unit)? = entry.icon?.let { icon ->
                                                {
                                                    MiuixIcon(
                                                        imageVector = icon,
                                                        contentDescription = entry.title,
                                                        modifier = Modifier.padding(end = 6.dp),
                                                        tint = colorScheme.onBackground,
                                                    )
                                                }
                                            }
                                            val endActions: @Composable RowScope.() -> Unit = {
                                                entry.value?.let { value ->
                                                    MiuixText(value, color = colorScheme.onSurfaceVariantActions)
                                                }
                                            }
                                            ArrowPreference(
                                                title = entry.title,
                                                summary = entry.summary,
                                                startAction = startAction,
                                                endActions = endActions,
                                                enabled = entry.enabled,
                                                onClick = entry.onClick,
                                            )
                                        }

                                        is SettingsEntry.Dropdown -> {
                                            val startAction: (@Composable () -> Unit)? = entry.icon?.let { icon ->
                                                {
                                                    MiuixIcon(
                                                        imageVector = icon,
                                                        contentDescription = entry.title,
                                                        modifier = Modifier.padding(end = 6.dp),
                                                        tint = colorScheme.onBackground,
                                                    )
                                                }
                                            }
                                            OverlayDropdownPreference(
                                                title = entry.title,
                                                summary = entry.summary,
                                                items = entry.items,
                                                startAction = startAction,
                                                enabled = entry.enabled,
                                                selectedIndex = entry.selectedIndex.coerceIn(
                                                0,
                                                (entry.items.size - 1).coerceAtLeast(0)
                                            ),
                                            onSelectedIndexChange = entry.onSelected,
                                            )
                                        }

                                        is SettingsEntry.Custom -> entry.content()
                                    }
                                }
                            }
                        }
                    }
                }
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
                modifier = Modifier.fillMaxSize(),
                pullToRefreshState = pullToRefreshState,
                contentPadding = PaddingValues(top = innerPadding.calculateTopPadding()),
                refreshTexts = refreshTexts,
            ) {
                content()
            }
        } else {
            content()
        }
    }
}





