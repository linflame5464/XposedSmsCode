package com.linflame.xposedsmscode.ui.component.bottombar

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.ui.theme.isInDarkTheme
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

/**
 * 仅图标的悬浮底栏，布局与 LuckyTool 的 MaterialFloatingBottomBar 一致：
 * 紧贴五个图标、固定 56dp 高、滑动胶囊指示器。
 */
@Composable
fun IconOnlyFloatingBottomBar(
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    backdrop: Backdrop,
    isBlurEnabled: Boolean,
    items: List<BottomBarDestination>,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val isDark = isInDarkTheme()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val itemWidth = 44.dp
    val barHeight = 56.dp
    val horizontalPadding = 4.dp
    val indicatorSize = 40.dp
    val itemWidthPx = with(density) { itemWidth.toPx() }
    val paddingPx = with(density) { horizontalPadding.toPx() }
    var widthPx by remember { mutableFloatStateOf(0f) }
    var dragTarget by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    val indicator = remember { Animatable(selectedIndex.toFloat()) }
    val surface = colors.surfaceContainer
    val containerColor = if (isBlurEnabled) surface.copy(alpha = 0.65f) else surface

    LaunchedEffect(selectedIndex) {
        indicator.animateTo(selectedIndex.toFloat(), spring(1f, 500f, 0.8f))
    }
    LaunchedEffect(widthPx) {
        if (widthPx > 0f) indicator.animateTo(selectedIndex.toFloat(), spring(1f, 500f, 0.8f))
    }

    fun indexAt(x: Float): Int {
        if (itemWidthPx <= 0f) return selectedIndex
        return ((x - paddingPx) / itemWidthPx).toInt().coerceIn(0, items.lastIndex)
    }

    Box(
        modifier = modifier
            .width(itemWidth * items.size + horizontalPadding * 2)
            .onSizeChanged { widthPx = it.width.toFloat() }
            .height(barHeight)
            .dropShadow(
                shape = CircleShape,
                shadow = Shadow(radius = 10.dp, color = Color.Black, alpha = if (isDark) 0.2f else 0.1f),
            )
            .then(
                if (isBlurEnabled) {
                    Modifier.drawBackdrop(
                        backdrop = backdrop,
                        shape = { CircleShape },
                        effects = { blur(25.dp.toPx(), 25.dp.toPx()) },
                        onDrawSurface = { drawRect(containerColor) },
                    )
                } else {
                    Modifier.background(containerColor, CircleShape)
                }
            )
            .padding(horizontal = horizontalPadding, vertical = (barHeight - 48.dp) / 2)
            .pointerInput(items.size) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragTarget = indexAt(offset.x).toFloat()
                        scope.launch { indicator.snapTo(dragTarget) }
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val next = indexAt(change.position.x).toFloat()
                        if (next != dragTarget) {
                            dragTarget = next
                            scope.launch { indicator.snapTo(next) }
                        }
                    },
                    onDragEnd = {
                        val target = dragTarget.roundToInt().coerceIn(0, items.lastIndex)
                        if (target != selectedIndex) onSelected(target)
                    },
                    onDragCancel = {
                        scope.launch { indicator.animateTo(selectedIndex.toFloat()) }
                    },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val offset = with(density) { (indicator.value * itemWidthPx + paddingPx).toDp() }
        Box(
            Modifier.padding(start = offset)
                .size(indicatorSize)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.15f)),
        )
        Row(Modifier.fillMaxHeight()) {
            items.forEachIndexed { index, item ->
                val selected = indicator.value.roundToInt() == index
                Box(
                    Modifier.width(itemWidth).fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (selected || selectedIndex == index) item.selectedIcon
                        else item.unselectedIcon,
                        contentDescription = stringResource(item.label),
                        modifier = Modifier
                            .size(24.dp)
                            .clickable { onSelected(index) },
                        tint = if (selected || selectedIndex == index) colors.primary
                        else colors.onSurface,
                    )
                }
            }
        }
    }
}

