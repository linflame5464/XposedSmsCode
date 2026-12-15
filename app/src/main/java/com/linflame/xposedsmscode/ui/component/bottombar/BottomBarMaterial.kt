package com.linflame.xposedsmscode.ui.component.bottombar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun BottomBarMaterial() {
    val mainPagerState = LocalMainPagerState.current

    val items = BottomBarDestination.entries
    val labels = items.map { stringResource(it.label) }
    val labelStyle = MaterialTheme.typography.labelMedium.copy(textAlign = TextAlign.Center)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    var barWidthPx by remember { mutableIntStateOf(0) }
    val labelWidthPx = with(density) {
        if (barWidthPx > 0) {
            (barWidthPx.toDp() / items.size.toFloat() - 4.dp).roundToPx()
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
        ShortNavigationBar(
            containerColor = Color.Transparent,
            windowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout).only(
                WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
            )
        ) {
            items.forEachIndexed { index, item ->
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
                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = labels[index],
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
    }
}
