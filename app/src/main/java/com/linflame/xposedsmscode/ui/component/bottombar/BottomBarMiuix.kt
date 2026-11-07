package com.linflame.xposedsmscode.ui.component.bottombar

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Sms
import top.yukonga.miuix.kmp.theme.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.common.constant.PrefConst
import com.linflame.xposedsmscode.ui.component.FloatingBottomBar
import com.linflame.xposedsmscode.ui.component.FloatingBottomBarItem
import com.linflame.xposedsmscode.ui.component.LocalFloatingBottomBarTabWidthPx
import com.linflame.xposedsmscode.ui.theme.LocalEnableFloatingBottomBar
import com.linflame.xposedsmscode.ui.theme.LocalBottomBarMode
import com.linflame.xposedsmscode.ui.theme.LocalEnableFloatingBottomBarBlur
import com.linflame.xposedsmscode.ui.util.BlurredBar
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun BottomBarMiuix(
    blurBackdrop: LayerBackdrop?,
    backdrop: Backdrop,
    modifier: Modifier,
) {
    val mainState = LocalMainPagerState.current
    val enableFloatingBottomBar = LocalEnableFloatingBottomBar.current
    val enableFloatingBottomBarBlur = LocalEnableFloatingBottomBarBlur.current
    val barMode = LocalBottomBarMode.current
    var autoExpanded by remember { mutableStateOf(false) }
    val showLabels = when (barMode) {
        PrefConst.BOTTOM_BAR_MODE_LABELS -> true
        PrefConst.BOTTOM_BAR_MODE_AUTO -> autoExpanded
        else -> false
    }

    val items = BottomBarDestination.entries.mapIndexed { index, destination ->
        NavigationItem(
            label = stringResource(destination.label),
            icon = if (mainState.selectedPage == index) destination.selectedIcon
            else destination.unselectedIcon,
        )
    }
    val labels = items.map { it.label }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    var barWidthPx by remember { mutableIntStateOf(0) }
    val normalLabelStyle = TextStyle(fontSize = 11.sp, textAlign = TextAlign.Center)
    val normalLabelWidthPx = with(density) {
        if (barWidthPx > 0) {
            ((barWidthPx.toDp() - 40.dp) / items.size.toFloat() - 4.dp).roundToPx()
        } else {
            0
        }
    }
    val normalFontSize = remember(labels, normalLabelWidthPx, normalLabelStyle) {
        uniformBottomBarFontSize(labels, normalLabelWidthPx, normalLabelStyle, measurer)
    }
    val autoLabelWidthPx = with(density) { (64.dp - 6.dp).roundToPx() }
    val autoFontSize = remember(labels, autoLabelWidthPx, normalLabelStyle) {
        uniformBottomBarFontSize(labels, autoLabelWidthPx, normalLabelStyle, measurer)
    }
    if (!enableFloatingBottomBar) {
        BlurredBar(blurBackdrop) {
            Column(
                modifier.fillMaxWidth()
                    .onSizeChanged { barWidthPx = it.width }
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    .navigationBarsPadding()
            ) {
                Row(
                    Modifier.fillMaxWidth().height(64.dp)
                        .padding(horizontal = 20.dp)
                        .selectableGroup(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, item ->
                        val selected = mainState.selectedPage == index
                        val itemColor = if (selected) MiuixTheme.colorScheme.onBackground
                        else MiuixTheme.colorScheme.onSurfaceVariantSummary
                        val interaction = remember { MutableInteractionSource() }
                        Column(
                            Modifier.weight(1f).fillMaxHeight()
                                .selectable(
                                    selected = selected,
                                    interactionSource = interaction,
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = { mainState.animateToPage(index) }
                                )
                                .testTag("nav_$index"),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                modifier = Modifier.size(24.dp),
                                tint = itemColor
                            )
                            Spacer(Modifier.height(2.dp))
                            AutoSizeBottomBarLabel(
                                text = item.label,
                                style = normalLabelStyle.copy(color = itemColor),
                                modifier = Modifier.padding(horizontal = 2.dp),
                                fontSizeOverride = normalFontSize,
                            )
                        }
                    }
                }
            }
        }
    } else {
        val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            .let { inset -> if (inset != 0.dp) 8.dp + inset else 28.dp }
        val autoLongPressModifier = if (barMode == PrefConst.BOTTOM_BAR_MODE_AUTO) {
            Modifier.pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val released = withTimeoutOrNull(240) {
                        waitForUpOrCancellation(pass = PointerEventPass.Initial)
                    }
                    if (released == null) {
                        autoExpanded = true
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.none { it.pressed }) break
                        }
                        autoExpanded = false
                    }
                }
            }
        } else Modifier
        Box(
            modifier = Modifier.fillMaxWidth()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .then(autoLongPressModifier),
            contentAlignment = Alignment.Center,
        ) {
            FloatingBottomBar(
                modifier = modifier
                    .pointerInput(Unit) {
                        detectTapGestures { }
                    }
                    .padding(start = 28.dp, end = 28.dp, bottom = bottomPadding),
                selectedIndex = mainState.selectedPage,
                onSelected = { mainState.animateToPage(it) },
                backdrop = backdrop,
                tabsCount = items.size,
                isBlurEnabled = enableFloatingBottomBarBlur,
                compact = !showLabels,
            ) { activateTab ->
                items.forEachIndexed { index, item ->
                val itemMinWidth by animateDpAsState(
                    targetValue = if (showLabels) 64.dp else 48.dp,
                    animationSpec = tween(180),
                    label = "barItemWidth",
                )
                FloatingBottomBarItem(
                    selected = mainState.selectedPage == index,
                    onClick = {
                        activateTab(index)
                    },
                    modifier = Modifier.defaultMinSize(minWidth = itemMinWidth)
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        modifier = Modifier.size(24.dp),
                    )
                    if (barMode == PrefConst.BOTTOM_BAR_MODE_LABELS) {
                        val tabWidthPx = LocalFloatingBottomBarTabWidthPx.current
                        val labelWidthPx = with(density) {
                            if (tabWidthPx > 0f) {
                                (tabWidthPx.toDp() - 6.dp).roundToPx()
                            } else {
                                0
                            }
                        }
                        val labelFontSize = remember(labels, labelWidthPx, normalLabelStyle) {
                            uniformBottomBarFontSize(
                                labels,
                                labelWidthPx,
                                normalLabelStyle,
                                measurer,
                            )
                        }
                        AutoSizeBottomBarLabel(
                            text = item.label,
                            style = normalLabelStyle.copy(color = LocalContentColor.current),
                            modifier = Modifier.padding(horizontal = 2.dp),
                            fontSizeOverride = labelFontSize,
                        )
                    } else {
                        AnimatedVisibility(
                            visible = showLabels,
                            enter = fadeIn(tween(150)) + scaleIn(
                                initialScale = 0.8f,
                                animationSpec = tween(200),
                            ),
                            exit = fadeOut(tween(120)) + scaleOut(
                                targetScale = 0.8f,
                                animationSpec = tween(160),
                            ),
                        ) {
                            Box(
                                Modifier
                                    .width((itemMinWidth - 4.dp).coerceAtLeast(0.dp))
                                    .clipToBounds(),
                                contentAlignment = Alignment.Center,
                            ) {
                                AutoSizeBottomBarLabel(
                                    text = item.label,
                                    style = normalLabelStyle.copy(color = LocalContentColor.current),
                                    modifier = Modifier.padding(horizontal = 2.dp),
                                    fontSizeOverride = autoFontSize,
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

enum class BottomBarDestination(
    @get:StringRes val label: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    Recognition(R.string.tab_recognition, Icons.Filled.Sms, Icons.Outlined.Sms),
    Automation(R.string.tab_automation, Icons.Filled.SmartToy, Icons.Outlined.SmartToy),
    Notification(
        R.string.tab_notifications,
        Icons.Filled.Notifications,
        Icons.Outlined.Notifications,
    ),
    Data(R.string.tab_data, Icons.Filled.Folder, Icons.Outlined.Folder),
    Setting(R.string.tab_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
}






