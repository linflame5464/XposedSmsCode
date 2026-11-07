package com.linflame.xposedsmscode.ui.component.bottombar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.ui.theme.LocalBottomBarMode
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.common.constant.PrefConst

@Composable
fun BottomBarMaterial() {
    val mainPagerState = LocalMainPagerState.current
    val barMode = LocalBottomBarMode.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val showLabels = when (barMode) {
        PrefConst.BOTTOM_BAR_MODE_LABELS -> true
        PrefConst.BOTTOM_BAR_MODE_AUTO -> screenWidthDp >= 600
        else -> false
    }

    val items = listOf(
        Triple(R.string.tab_recognition, Icons.Filled.Sms, Icons.Outlined.Sms),
        Triple(R.string.tab_automation, Icons.Filled.SmartToy, Icons.Outlined.SmartToy),
        Triple(R.string.tab_notifications, Icons.Filled.Notifications, Icons.Outlined.Notifications),
        Triple(R.string.tab_data, Icons.Filled.Folder, Icons.Outlined.Folder),
        Triple(R.string.tab_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
    )
    val labels = items.map { stringResource(it.first) }
    val labelStyle = MaterialTheme.typography.labelMedium.copy(textAlign = TextAlign.Center)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    var barWidthPx by remember { mutableIntStateOf(0) }
    val labelWidthPx = with(density) {
        if (barWidthPx > 0) {
            ((barWidthPx.toDp() - 40.dp) / items.size.toFloat() - 4.dp).roundToPx()
        } else {
            0
        }
    }
    val uniformFontSize = remember(labels, labelWidthPx, labelStyle) {
        uniformBottomBarFontSize(labels, labelWidthPx, labelStyle, measurer)
    }

    Box(
        Modifier.fillMaxWidth()
            .onSizeChanged { barWidthPx = it.width }
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        if (showLabels) {
        ShortNavigationBar(
            modifier = Modifier.padding(horizontal = 20.dp),
            containerColor = Color.Transparent,
            windowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout).only(
                WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
            )
        ) {
            items.forEachIndexed { index, (label, selectedIcon, unselectedIcon) ->
                val selected = mainPagerState.selectedPage == index
                ShortNavigationBarItem(
                    selected = selected,
                    onClick = {
                        if (!selected) {
                            mainPagerState.animateToPage(index)
                        }
                    },
                    modifier = Modifier.testTag("nav_$index"),
                    icon = {
                        Icon(
                            imageVector = if (selected) selectedIcon else unselectedIcon,
                            contentDescription = stringResource(label),
                            modifier = Modifier.size(24.dp),
                        )
                    },
                    label = {
                        AutoSizeBottomBarLabel(
                            text = labels[index],
                            style = labelStyle.copy(color = LocalContentColor.current),
                            modifier = Modifier.padding(horizontal = 2.dp),
                            fontSizeOverride = uniformFontSize,
                        )
                    }
                )
            }
        }
        } else {
            Row(
                Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, (label, selectedIcon, unselectedIcon) ->
                    val selected = mainPagerState.selectedPage == index
                    Box(
                        Modifier.weight(1f).fillMaxHeight().clickable {
                            if (!selected) mainPagerState.animateToPage(index)
                        },
                        contentAlignment = androidx.compose.ui.Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (selected) selectedIcon else unselectedIcon,
                            contentDescription = stringResource(label),
                            modifier = Modifier.size(24.dp),
                            tint = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

