package com.linflame.xposedsmscode.ui.record.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.common.utils.SimSlotUtils
import com.linflame.xposedsmscode.data.db.entity.SmsMsg
import com.linflame.xposedsmscode.ui.component.material.ExpressiveDialog
import com.linflame.xposedsmscode.ui.component.material.ExpressiveScaffold
import com.linflame.xposedsmscode.ui.component.material.TopBarBackButton
import com.linflame.xposedsmscode.ui.component.material.expressiveTopAppBarColors
import com.linflame.xposedsmscode.ui.theme.LocalColorMode
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.icon.extended.Messages
import top.yukonga.miuix.kmp.icon.extended.SelectAll
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun Material3CodeRecordScaffold(
    state: CodeRecordUiState,
    actions: CodeRecordActions,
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
    val subtitle = if (state.editing) {
        stringResource(R.string.edit_smscode_records)
    } else {
        pluralStringResource(R.plurals.record_count, state.records.size, state.records.size)
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val haptic = LocalHapticFeedback.current
    var overflowExpanded by remember { mutableStateOf(false) }
    ExpressiveScaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Column {
                        Text(
                            text = title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = subtitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    TopBarBackButton(
                        onClick = actions.onBack,
                        contentDescription = stringResource(R.string.record_action_back),
                    )
                },
                actions = {
                    Box {
                        IconButton(onClick = { overflowExpanded = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.record_action_more),
                            )
                        }
                        DropdownMenu(
                            expanded = overflowExpanded,
                            onDismissRequest = { overflowExpanded = false },
                        ) {
                            if (state.editing) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                if (state.allSelected) R.string.record_action_deselect_all
                                                else R.string.action_select_all
                                            )
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(MiuixIcons.SelectAll, contentDescription = null)
                                    },
                                    enabled = state.records.isNotEmpty(),
                                    onClick = {
                                        overflowExpanded = false
                                        actions.onToggleSelectAll()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.record_action_assign_card)) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Phone, contentDescription = null)
                                    },
                                    enabled = state.selectedIds.isNotEmpty(),
                                    onClick = {
                                        overflowExpanded = false
                                        actions.onAssignSim()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.record_action_delete_selected)) },
                                    leadingIcon = {
                                        Icon(MiuixIcons.Delete, contentDescription = null)
                                    },
                                    enabled = state.selectedIds.isNotEmpty(),
                                    onClick = {
                                        overflowExpanded = false
                                        actions.onDelete()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.record_action_exit_edit)) },
                                    leadingIcon = {
                                        Icon(MiuixIcons.Close, contentDescription = null)
                                    },
                                    onClick = {
                                        overflowExpanded = false
                                        actions.onExitEdit()
                                    },
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.favorites_folder)) },
                                    leadingIcon = {
                                        Icon(
                                            if (state.favoritesOnly) Icons.Rounded.Star
                                            else Icons.Rounded.StarBorder,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        overflowExpanded = false
                                        actions.onToggleFavoritesView()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.record_action_clear_records)) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
                                    },
                                    onClick = {
                                        overflowExpanded = false
                                        actions.onCleanup()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.record_action_batch_select)) },
                                    leadingIcon = {
                                        Icon(MiuixIcons.SelectAll, contentDescription = null)
                                    },
                                    enabled = state.records.isNotEmpty(),
                                    onClick = {
                                        overflowExpanded = false
                                        actions.onEnterEdit()
                                    },
                                )
                            }
                        }
                    }
                },
                colors = expressiveTopAppBarColors(),
                windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    ) { padding ->
        val pullToRefreshState = rememberPullToRefreshState()
        PullToRefreshBox(
            state = pullToRefreshState,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    modifier = Modifier.align(Alignment.TopCenter),
                    isRefreshing = state.isRefreshing,
                    state = pullToRefreshState,
                )
            },
            isRefreshing = state.isRefreshing,
            onRefresh = {
                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                actions.onRefresh()
            },
            modifier = Modifier
                .padding(padding)
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .fillMaxSize()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "record_filter_bar") {
                    CodeRecordFilterBar(state, actions)
                }
                if (state.records.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillParentMaxSize()
                                .padding(horizontal = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (state.isRefreshing) {
                                CircularProgressIndicator(modifier = Modifier.size(36.dp))
                            } else {
                                Material3EmptyState()
                            }
                        }
                    }
                } else {
                    items(state.records, key = { it.id ?: it.date }) { record ->
                        val selected = record.id?.let(state.selectedIds::contains) == true
                        Material3RecordCard(
                            record = record,
                            date = listFormat.format(Date(record.date)),
                            editing = state.editing,
                            selected = selected,
                            onClick = { actions.onItemClick(record) },
                            onLongClick = { actions.onItemLongClick(record) },
                            onShowDetails = { actions.onShowDetails(record) }
                        )
                    }
                }
            }
        }
    }

    state.detail?.let { record ->
        Material3RecordDetailsDialog(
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
            }
        )
    }
}

@Composable
private fun Material3RecordCard(
    record: SmsMsg,
    date: String,
    editing: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onShowDetails: () -> Unit
) {
    val monet = LocalColorMode.current >= 3
    val containerColor = when {
        selected -> MaterialTheme.colorScheme.primaryContainer
        monet -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        else -> MaterialTheme.colorScheme.surfaceBright
    }
    val simLabel = if (record.simSlot != null) {
        SimSlotUtils.labelForRecord(LocalContext.current, record)
    } else {
        ""
    }

    com.linflame.xposedsmscode.ui.component.material.TonalCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = containerColor,
        shape = RoundedCornerShape(20.dp),
        onClick = onClick,
        onLongClick = onLongClick,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (record.simSlot == null) 72.dp else 84.dp)
                .padding(horizontal = 14.dp),
        ) {
            if (editing) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = null,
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
                SmsAppIcon(record, size = 36.dp)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = record.senderLabel(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (simLabel.isNotEmpty()) {
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = simLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (record.hasBody()) {
                        IconButton(onClick = onShowDetails) {
                            Text(
                                text = "⋯",
                                fontSize = 20.sp,
                                lineHeight = 18.sp,
                                color = MaterialTheme.colorScheme.primary,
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
            Surface(
                modifier = Modifier.align(Alignment.Center),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ) {
                Text(
                    text = record.codeLabel(),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                    fontSize = 16.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}

@Composable
private fun Material3EmptyState() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = MiuixIcons.Messages,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.record_empty_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.record_empty_summary),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun Material3RecordDetailsDialog(
    record: SmsMsg,
    date: String,
    onDismiss: () -> Unit,
    onCopyCode: () -> Unit,
    onCopySms: () -> Unit
) {
    ExpressiveDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = record.senderLabel(),
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(2.dp))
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
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Start,
                    )
                    Text(
                        text = timePart,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                    )
                }
                // 第二行：卡名顶左边、号码顶右边
                val simRemark = if (record.simSlot != null) {
                    SimSlotUtils.labelForRecord(LocalContext.current, record)
                } else {
                    ""
                }
                val simNumber = record.simNumber.orEmpty().trim()
                if (simRemark.isNotEmpty() || simNumber.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = simRemark,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Start,
                        )
                        Text(
                            text = simNumber,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = record.codeLabel(),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = record.body.orEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 22.sp,
                    textAlign = TextAlign.Start,
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.record_action_close))
                }
                TextButton(onClick = onCopySms) {
                    Text(stringResource(R.string.copy_sms))
                }
                TextButton(onClick = onCopyCode) {
                    Text(stringResource(R.string.copy_smscode))
                }
            }
        },
        dismissButton = null,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface
    )
}

