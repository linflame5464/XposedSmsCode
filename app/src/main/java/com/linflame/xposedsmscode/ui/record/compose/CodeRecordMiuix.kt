package com.linflame.xposedsmscode.ui.record.compose

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.data.db.entity.SmsMsg
import com.linflame.xposedsmscode.ui.component.PageBody
import com.linflame.xposedsmscode.ui.component.pageTopBar
import com.linflame.xposedsmscode.ui.component.bottombar.LocalRailCenterObstructionStart
import com.linflame.xposedsmscode.ui.component.bottombar.LocalRailTitleAlpha
import com.linflame.xposedsmscode.ui.component.bottombar.miuixPageHorizontalInsets
import com.linflame.xposedsmscode.ui.component.bottombar.miuixPageTopBarInsets
import com.linflame.xposedsmscode.ui.component.bottombar.shouldShowSplitPane
import com.linflame.xposedsmscode.ui.component.miuix.GlassMenuButton
import com.linflame.xposedsmscode.ui.component.miuix.GlassMenuLayer
import com.linflame.xposedsmscode.ui.component.miuix.GlassScreenSearch
import com.linflame.xposedsmscode.ui.component.miuix.GlassSearchButton
import com.linflame.xposedsmscode.ui.component.miuix.rememberGlassMenuState
import com.linflame.xposedsmscode.ui.component.miuix.searchPage
import com.linflame.xposedsmscode.ui.compose.StyleDialog
import com.linflame.xposedsmscode.ui.compose.StyleTextButton
import com.linflame.xposedsmscode.ui.theme.LocalColorMode
import com.linflame.xposedsmscode.ui.theme.LocalEnableBlur
import com.linflame.xposedsmscode.ui.theme.isInDarkTheme
import com.linflame.xposedsmscode.ui.util.LocalPageBackdrop
import com.linflame.xposedsmscode.ui.util.overScrollTopAppBar
import com.linflame.xposedsmscode.ui.util.rememberBlurBackdrop
import com.linflame.xposedsmscode.ui.util.rememberTopBarOverlap
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ArrowDown
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.MessagesFill
import top.yukonga.miuix.kmp.icon.symbol.MoreCircle
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun MiuixCodeRecordScaffold(
    state: CodeRecordUiState,
    actions: CodeRecordActions,
    searching: Boolean,
    onSearchingChange: (Boolean) -> Unit,
    snackbarHostState: SnackbarHostState
) {
    val listFormat = remember { SimpleDateFormat("MM.dd HH:mm", Locale.getDefault()) }
    val detailFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }
    val title = if (state.editing) {
        stringResource(R.string.record_selected_count, state.selectedIds.size)
    } else if (state.favoritesOnly) {
        stringResource(R.string.favorites_folder)
    } else {
        stringResource(R.string.smscode_records)
    }
    val subtitle = state.recordSubtitle()

    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    // Editing a search result keeps the query, but exposes the batch action bar.
    val showSearch = searching && !state.editing
    val searchLabel = stringResource(R.string.record_search_label)
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val refreshTexts = listOf(
        stringResource(R.string.refresh_pulling),
        stringResource(R.string.refresh_release),
        stringResource(R.string.refresh_refreshing),
        stringResource(R.string.refresh_complete),
    )

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.searchPage(showSearch),
            topBar = pageTopBar(busy = state.isLoading) {
                val overlap = rememberTopBarOverlap(listState, scrollBehavior)
                GlassTopAppBar(
                    title = title,
                    subtitle = subtitle,
                    backdrop = backdrop,
                    progressiveBlur = true,
                    scrollBehavior = scrollBehavior,
                    isContentScrolled = overlap.value,
                    backgroundAlpha = { if (overlap.value) 1f else 0f },
                    expandable = !shouldShowSplitPane(),
                    titleAlpha = LocalRailTitleAlpha.current,
                    centerObstructionStart = LocalRailCenterObstructionStart.current(),
                    contentModifier = Modifier.miuixPageTopBarInsets(),
                    defaultWindowInsetsPadding = false,
                    navigationIcon = {
                        GlassIconButton(onClick = actions.onBack) {
                            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                            Icon(
                                MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                                stringResource(R.string.record_action_back),
                                Modifier.size(28.dp).graphicsLayer { if (rtl) scaleX = -1f },
                            )
                        }
                    },
                    actions = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (state.editing && state.records.isNotEmpty()) {
                                GlassIconButton(onClick = actions.onToggleSelectAll) {
                                    Icon(
                                        MiuixIcons.Symbol.SelectAll.toImageVector(),
                                        stringResource(if (state.allSelected) R.string.record_action_deselect_all else R.string.action_select_all),
                                        Modifier.size(28.dp),
                                    )
                                }
                            } else if (!state.editing) {
                                GlassSearchButton(searchLabel) { onSearchingChange(true) }
                            }
                            RecordMenu(state, actions)
                        }
                    },
                )
            },
            popupHost = {},
            contentWindowInsets = miuixPageHorizontalInsets(),
            snackbarHost = { if (!showSearch) SnackbarHost(snackbarHostState) },
        ) { padding ->
            val contentModifier = Modifier.fillMaxSize()
                .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                .windowInsetsPadding(miuixPageHorizontalInsets())
            PageBody(state.isLoading, modifier = contentModifier) {
                val contentPadding = PaddingValues(
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = padding.calculateBottomPadding() + 28.dp,
                )
                PullToRefresh(
                    isRefreshing = state.isRefreshing,
                    onRefresh = actions.onRefresh,
                    pullToRefreshState = rememberPullToRefreshState(),
                    refreshTexts = refreshTexts,
                    contentPadding = contentPadding,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize()
                            .scrollEndHaptic()
                            .overScrollTopAppBar(scrollBehavior)
                            .nestedScroll(scrollBehavior.nestedScrollConnection)
                            .padding(horizontal = 14.dp),
                        contentPadding = contentPadding,
                        overscrollEffect = null,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = "record_filter_bar") { RecordFilters(state, actions) }
                        recordItems(state, actions, listFormat)
                    }
                }
            }
        }
        if (!state.editing) GlassScreenSearch(
            expanded = searching,
            query = state.searchQuery,
            onQueryChange = actions.onSearchChange,
            onDismiss = { onSearchingChange(false) },
            label = searchLabel,
            isLoading = state.isLoading,
        ) { results, padding ->
            Box(Modifier.fillMaxSize()) {
                LazyColumn(
                    state = results,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                    contentPadding = padding,
                    overscrollEffect = null,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "record_filter_bar") { RecordFilters(state, actions) }
                    recordItems(state, actions, listFormat)
                }
                if (searching) {
                    Box(Modifier.align(Alignment.BottomCenter)) { SnackbarHost(snackbarHostState) }
                }
            }
        }
        state.detail?.let { record ->
            MiuixRecordDetailsDialog(
                record = record,
                date = detailFormat.format(Date(record.date)),
                onDismiss = actions.onDismissDetails,
                onCopyCode = {
                    actions.onCopyCode(record)
                    actions.onDismissDetails()
                },
                onCopySms = {
                    actions.onCopySms(record)
                    actions.onDismissDetails()
                },
            )
        }
    }
}

@Composable
private fun RecordMenu(state: CodeRecordUiState, actions: CodeRecordActions) {
    GlassMenuButton(MiuixIcons.Symbol.MoreCircle.toImageVector(), stringResource(R.string.record_action_more)) { dismiss ->
        GlassPopupItem(
            text = stringResource(if (state.editing) R.string.rematch_selected else R.string.rematch_list),
            enabled = if (state.editing) state.selectedIds.isNotEmpty() else state.records.isNotEmpty(),
            onClick = { dismiss(); actions.onRematch() },
        )
        if (state.editing) {
            GlassPopupItem(text = stringResource(R.string.record_action_assign_card), enabled = state.selectedIds.isNotEmpty(),
                onClick = { dismiss(); actions.onAssignSim() })
            GlassPopupItem(text = stringResource(R.string.record_action_delete_selected), enabled = state.selectedIds.isNotEmpty(),
                onClick = { dismiss(); actions.onDelete() })
            GlassPopupItem(text = stringResource(R.string.record_action_exit_edit), onClick = { dismiss(); actions.onExitEdit() })
        } else {
            GlassPopupItem(text = stringResource(R.string.favorites_folder), selected = state.favoritesOnly,
                onClick = { dismiss(); actions.onToggleFavoritesView() })
            GlassPopupItem(text = stringResource(R.string.record_action_clear_records), onClick = { dismiss(); actions.onCleanup() })
            GlassPopupItem(text = stringResource(R.string.record_action_batch_select), enabled = state.records.isNotEmpty(),
                onClick = { dismiss(); actions.onEnterEdit() })
        }
    }
}

@Composable
private fun RecordFilters(state: CodeRecordUiState, actions: CodeRecordActions) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RecordFilterButton(
            Modifier.weight(1f), stringResource(R.string.record_filter_all_apps),
            state.selectedCompany, state.appOptions, { it }, { it }, actions.onCompanyFilterChange,
        )
        RecordFilterButton(
            Modifier.weight(1f), stringResource(R.string.record_filter_all_sims),
            state.selectedSimKey, state.simOptions, { it.key }, { it.label }, actions.onSimFilterChange,
        )
    }
}

@Composable
private fun <T> RecordFilterButton(
    modifier: Modifier,
    all: String,
    selected: String?,
    options: List<T>,
    key: (T) -> String,
    label: (T) -> String,
    onSelect: (String?) -> Unit,
) {
    val anchor = rememberGlassPopupAnchor()
    val menu = rememberGlassMenuState()
    val backdrop = LocalPageBackdrop.current
    val current = options.firstOrNull { key(it) == selected }?.let(label) ?: all
    GlassMenuLayer(menu) {
        GlassTransformPopup(
            show = menu.isOpen,
            onDismissRequest = menu::dismiss,
            anchor = anchor,
            backdrop = backdrop,
            anchorContent = { Text(current, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        ) {
            GlassPopupItem(text = all, selected = selected == null, onClick = { menu.dismiss(); onSelect(null) })
            options.forEach { option ->
                GlassPopupItem(text = label(option), selected = selected == key(option),
                    onClick = { menu.dismiss(); onSelect(key(option)) })
            }
        }
    }
    Button(modifier = modifier.glassPopupAnchor(anchor, 22.dp, floating = false), onClick = menu::open) {
        Row(Modifier.glassPopupAnchorContent(anchor), verticalAlignment = Alignment.CenterVertically) {
            Text(current, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(MiuixIcons.Symbol.ArrowDown.toImageVector(), null, Modifier.size(18.dp))
        }
    }
}

private fun LazyListScope.recordItems(state: CodeRecordUiState, actions: CodeRecordActions, listFormat: SimpleDateFormat) {
    if (state.records.isEmpty()) {
        item {
            Box(
                modifier = Modifier
                    .fillParentMaxSize()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                MiuixEmptyState()
            }
        }
    } else {
        items(state.records, key = { it.id ?: it.date }) { record ->
            val selected = record.id?.let(state.selectedIds::contains) == true
            MiuixRecordCard(
                record = record,
                date = listFormat.format(Date(record.date)),
                editing = state.editing,
                selected = selected,
                onClick = { actions.onItemClick(record) },
                onLongClick = { actions.onItemLongClick(record) },
                onShowDetails = { actions.onShowDetails(record) },
            )
        }
    }
}

@Composable
private fun MiuixRecordCard(
    record: SmsMsg,
    date: String,
    editing: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onShowDetails: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val simLabel = if (record.simSlot != null) {
        rememberRecordSimLabel(record)
    } else {
        ""
    }
    val dark = isInDarkTheme()
    val monet = LocalColorMode.current >= 3
    val primary = MiuixTheme.colorScheme.primary
    val cardColor = when {
        selected -> primary.copy(alpha = 0.18f)
        monet -> primary.copy(alpha = if (dark) 0.20f else 0.12f)
        dark -> MiuixTheme.colorScheme.surfaceContainer
        else -> MiuixTheme.colorScheme.surfaceContainerHigh
    }
    val edgeColor = if (monet) {
        primary.copy(alpha = if (dark) 0.34f else 0.24f)
    } else {
        MiuixTheme.colorScheme.outline.copy(alpha = if (dark) 0.32f else 0.22f)
    }
    val colors = CardDefaults.defaultColors(
        color = cardColor,
        contentColor = MiuixTheme.colorScheme.onSurface
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (selected) {
                    Modifier.border(1.dp, MiuixTheme.colorScheme.primary, shape)
                } else {
                    Modifier.border(1.dp, edgeColor, shape)
                }
            ),
        cornerRadius = 20.dp,
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
        colors = colors,
        onClick = onClick,
        onLongPress = onLongClick
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (record.simSlot == null) 56.dp else 64.dp),
        ) {
            if (editing) {
                Checkbox(
                    state = if (selected) ToggleableState.On else ToggleableState.Off,
                    onClick = onClick,
                    modifier = Modifier.align(Alignment.CenterStart),
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = if (editing) 42.dp else 0.dp)
                    .width(80.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SmsAppIcon(record, size = 32.dp)
                Spacer(Modifier.height(1.dp))
                Text(
                    text = record.senderLabel(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                if (simLabel.isNotEmpty()) {
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = simLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        fontSize = 10.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            Layout(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight(),
                content = {
                    Text(
                        text = if (record.isFavorite()) "★ $date" else date,
                        maxLines = 1,
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    if (record.hasBody()) {
                        IconButton(onClick = onShowDetails) {
                            Text(
                                text = "⋯",
                                fontSize = 20.sp,
                                lineHeight = 18.sp,
                                color = MiuixTheme.colorScheme.primary,
                            )
                        }
                    }
                },
            ) { measurables, constraints ->
                val placeables = measurables.map { it.measure(Constraints()) }
                val width = placeables.maxOfOrNull { it.width } ?: 0
                val height = constraints.maxHeight
                layout(width, height) {
                    placeables.getOrNull(0)?.let { placeable ->
                        placeable.placeRelative(
                            width - placeable.width,
                            height / 3 - placeable.height / 2,
                        )
                    }
                    placeables.getOrNull(1)?.let { placeable ->
                        placeable.placeRelative(
                            width - placeable.width,
                            2 * height / 3 - placeable.height / 2,
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 16.dp, vertical = 7.dp)
            ) {
                Text(
                    text = record.codeLabel(),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = MiuixTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun MiuixEmptyState() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = MiuixIcons.Symbol.MessagesFill.toImageVector(),
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MiuixTheme.colorScheme.primary.copy(alpha = 0.55f)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.record_empty_title),
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.record_empty_summary),
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun MiuixRecordDetailsDialog(
    record: SmsMsg,
    date: String,
    onDismiss: () -> Unit,
    onCopyCode: () -> Unit,
    onCopySms: () -> Unit
) {
    // 详情里才显示号码：列表只显示卡名（备注 / 非本机SIM卡）
    val simRemark = if (record.simSlot != null) {
        rememberRecordSimLabel(record)
    } else {
        ""
    }
    val simNumber = record.simNumber.orEmpty().trim()
    StyleDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = record.senderLabel(),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.onSurface,
            )
        },
        text = {
            // 第一行：日期顶左边、时间顶右边
            val datePart = date.substringBefore(' ')
            val timePart = date.substringAfter(' ', "")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = datePart,
                    textAlign = TextAlign.Start,
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Text(
                    text = timePart,
                    textAlign = TextAlign.End,
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            // 第二行：卡名顶左边、号码顶右边
            if (simRemark.isNotEmpty() || simNumber.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = simRemark,
                        textAlign = TextAlign.Start,
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Text(
                        text = simNumber,
                        textAlign = TextAlign.End,
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            Column(Modifier.fillMaxWidth()) {
                Text(
                    text = record.codeLabel(),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp),
                    textAlign = TextAlign.Center,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MiuixTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = record.body.orEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    color = MiuixTheme.colorScheme.onSurface
                )
            }
            StyleTextButton(onClick = onCopySms) { Text(stringResource(R.string.copy_sms)) }
        },
        dismissButton = {
            StyleTextButton(onClick = onDismiss) { Text(stringResource(R.string.record_action_close)) }
        },
        confirmButton = {
            StyleTextButton(onClick = onCopyCode) { Text(stringResource(R.string.copy_smscode)) }
        },
    )
}
