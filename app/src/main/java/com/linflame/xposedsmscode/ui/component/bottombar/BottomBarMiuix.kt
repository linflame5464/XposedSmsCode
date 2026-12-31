package com.linflame.xposedsmscode.ui.component.bottombar

import android.os.Build
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.ui.component.FloatingBottomBar
import com.linflame.xposedsmscode.ui.component.CompactTabSize
import com.linflame.xposedsmscode.ui.component.FloatingBottomBarItem
import com.linflame.xposedsmscode.ui.component.LocalFloatingBottomBarTabWidthPx
import com.linflame.xposedsmscode.ui.theme.LocalBottomBarMode
import com.linflame.xposedsmscode.ui.theme.LocalEnableFloatingBottomBar
import com.linflame.xposedsmscode.ui.theme.LocalEnableFloatingBottomBarBlur
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.LocalContentColor

@Composable
internal fun glassNavigationItems() = BottomBarDestination.entries.map { item ->
    GlassNavigationItem(icon = item.miuixIcon, label = stringResource(item.label))
}

@Composable
fun BottomBarMiuix(
    backdrop: LayerBackdrop?,
    modifier: Modifier,
) {
    val mainState = LocalMainPagerState.current
    val guardedModifier = modifier
        .windowInsetsPadding(miuixSafeInsets().only(WindowInsetsSides.Horizontal))
        .pointerInput(Unit) { detectTapGestures { } }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !LocalEnableFloatingBottomBar.current) {
        GlassNavigationBar(
            items = glassNavigationItems(),
            selectedIndex = mainState.selectedPage,
            onSelect = { mainState.animateToPage(it) },
            backdrop = backdrop,
            modifier = guardedModifier.padding(horizontal = 24.dp).widthIn(max = 400.dp),
        )
        return
    }

    val items = BottomBarDestination.entries
    val labels = items.map { stringResource(it.label) }
    val showLabels = LocalBottomBarMode.current == PrefConst.BOTTOM_BAR_MODE_LABELS
    val style = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, textAlign = TextAlign.Center)
    val tabModifier = if (showLabels) Modifier.defaultMinSize(minWidth = 76.dp) else Modifier.width(CompactTabSize)
    val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        .let { inset -> if (inset != 0.dp) 8.dp + inset else 28.dp }
    FloatingBottomBar(
        modifier = guardedModifier.padding(start = 28.dp, end = 28.dp, bottom = bottomPadding),
        selectedIndex = mainState.selectedPage,
        onSelected = { mainState.animateToPage(it) },
        backdrop = backdrop ?: rememberLayerBackdrop(),
        tabsCount = items.size,
        isBlurEnabled = LocalEnableFloatingBottomBarBlur.current && isRuntimeShaderSupported(),
        compact = !showLabels,
    ) { activateTab ->
        val fontSize = if (showLabels) {
            val tabWidthPx = LocalFloatingBottomBarTabWidthPx.current
            val labelWidthPx = with(LocalDensity.current) { (tabWidthPx.toDp() - 6.dp).roundToPx().coerceAtLeast(0) }
            val measurer = rememberTextMeasurer()
            remember(labels, labelWidthPx, style, measurer) {
                uniformBottomBarFontSize(labels, labelWidthPx, style, measurer)
            }
        } else null
        items.forEachIndexed { index, item ->
            FloatingBottomBarItem(
                selected = mainState.selectedPage == index,
                onClick = { activateTab(index) },
                modifier = tabModifier,
            ) {
                Icon(imageVector = item.miuixIcon, contentDescription = labels[index], modifier = Modifier.size(24.dp))
                if (showLabels) {
                    AutoSizeBottomBarLabel(
                        text = labels[index],
                        style = style.copy(color = LocalContentColor.current),
                        modifier = Modifier.padding(horizontal = 2.dp),
                        fontSizeOverride = fontSize,
                    )
                }
            }
        }
    }
}
