package com.linflame.xposedsmscode.ui.compose

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

internal enum class BottomBarMode {
    Icons,
    Labels,
    Auto
}

private val BarHorizontalPadding = 8.dp
private val ItemWidthIconOnly = 50.dp
private val ItemWidthWithLabel = 62.dp
private val BarHeightIconOnly = 56.dp
private val BarHeightWithLabel = 64.dp
private val ThumbSizeIconOnly = 44.dp
private val ThumbHeightWithLabel = 58.dp
private val IconSizeIconOnly = 22.dp
private val IconSizeWithLabel = 20.dp
private const val ActiveThumbScaleIconOnly = 1.42f
private const val ActiveThumbScaleWithLabel = 1.216f

private fun lerp(start: Dp, stop: Dp, fraction: Float): Dp =
    start + (stop - start) * fraction

private fun lerp(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

/**
 * 紧凑的 iOS 风格浮动底栏：宽度只包住五个选项并居中。
 * 图标模式选中项为正圆；文字模式选中项为包住图标和文字的胶囊；
 * 自动模式平时只显示图标，长按后展开文字。
 */
@Composable
internal fun FloatingBottomBar(
    backdrop: Backdrop,
    liquidGlass: Boolean,
    selected: Int,
    titles: List<String>,
    icons: List<Int>,
    barMode: BottomBarMode,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val density = LocalDensity.current
    var expanded by remember { mutableStateOf(false) }
    var pressing by remember { mutableStateOf(false) }
    var holdActivated by remember { mutableStateOf(false) }
    var tapPulse by remember { mutableStateOf(false) }
    val labelsTarget = when (barMode) {
        BottomBarMode.Icons -> false
        BottomBarMode.Labels -> true
        BottomBarMode.Auto -> expanded
    }
    val labelFraction by animateFloatAsState(
        targetValue = if (labelsTarget) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 500f), label = "labelFraction"
    )
    val barHeight = lerp(BarHeightIconOnly, BarHeightWithLabel, labelFraction)
    val thumbBaseHeight = lerp(ThumbSizeIconOnly, ThumbHeightWithLabel, labelFraction)
    val activeThumbScale = lerp(ActiveThumbScaleIconOnly, ActiveThumbScaleWithLabel, labelFraction)
    val iconSize = lerp(IconSizeIconOnly, IconSizeWithLabel, labelFraction)
    val shape = RoundedCornerShape(barHeight / 2)
    val showLabelText = labelFraction > 0.3f

    // 三种模式都先做一次短长按判定；判定通过时按钮缩放和自动展开同时开始。
    LaunchedEffect(pressing, barMode) {
        if (pressing) {
            delay(220)
            holdActivated = true
            if (barMode == BottomBarMode.Auto) expanded = true
        }
    }
    LaunchedEffect(barMode) {
        if (barMode != BottomBarMode.Auto) expanded = false
    }
    // 单点抬起后给玻璃按钮一次短促的放大回弹，和长按使用同一目标缩放值。
    LaunchedEffect(tapPulse) {
        if (tapPulse) {
            delay(180)
            tapPulse = false
        }
    }

    val barLens = remember(liquidGlass) {
        if (liquidGlass) android.graphics.RuntimeShader(GLASS_LENS_SHADER) else null
    }
    val thumbLens = remember(liquidGlass) {
        if (liquidGlass) android.graphics.RuntimeShader(GLASS_LENS_SHADER) else null
    }
    val barBackdrop = rememberLayerBackdrop()
    var draggingIndex by remember { mutableStateOf<Float?>(null) }
    val select by rememberUpdatedState(onSelect)
    val thumbIndex by animateFloatAsState(
        targetValue = draggingIndex ?: selected.toFloat(),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 650f), label = "glassSelection"
    )
    val rootHeight = maxOf(barHeight, thumbBaseHeight * activeThumbScale) + 2.dp
    val thumbScale by animateFloatAsState(
        targetValue = if (holdActivated || tapPulse) activeThumbScale else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f),
        label = "thumbScale"
    )
    val thumbProgress = ((thumbScale - 1f) / (activeThumbScale - 1f)).coerceIn(0f, 1f)
    val thumbRefractionPx = with(density) {
        (4.2.dp + (5.2.dp - 4.2.dp) * thumbProgress).toPx()
    }
    val thumbDispersion = 0.005f + 0.025f * thumbProgress
    val thumbHighlight = 0.08f + 0.37f * thumbProgress
    val thumbTintAlpha = if (dark) {
        0.14f - 0.10f * thumbProgress
    } else {
        0.08f - 0.06f * thumbProgress
    }
    val tint = if (dark) Color(0xFF17191F).copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f)
    val rim = Brush.linearGradient(listOf(
        Color.White.copy(alpha = if (dark) 0.45f else 0.95f),
        Color.White.copy(alpha = 0.07f),
        colors.onSurface.copy(alpha = 0.10f),
        Color.White.copy(alpha = 0.5f)
    ))
    val barSurface = if (!dark && LocalSmsCodeUiStyle.current == SmsCodeUiStyle.Miuix) {
        Color(0xFFF7FAFF)
    } else {
        colors.surfaceContainerHigh
    }

    BoxWithConstraints(modifier = modifier.height(rootHeight)) {
        val fitWidth = (maxWidth - BarHorizontalPadding * 2) / titles.size
        val labelsItemWidth = maxOf(44.dp, minOf(ItemWidthWithLabel, fitWidth))
        val itemWidth = lerp(ItemWidthIconOnly, labelsItemWidth, labelFraction)
        val barWidth = itemWidth * titles.size + BarHorizontalPadding * 2
        val barTop = (rootHeight - barHeight) / 2
        val thumbShape = RoundedCornerShape(percent = 50)
        val thumbBaseWidth = lerp(ThumbSizeIconOnly, itemWidth, labelFraction)
        val thumbWidth = thumbBaseWidth * thumbScale
        val thumbHeight = thumbBaseHeight * thumbScale
        val thumbCenterX = BarHorizontalPadding + itemWidth * thumbIndex + itemWidth / 2
        val thumbX = thumbCenterX - thumbWidth / 2
        val thumbY = (rootHeight - thumbHeight) / 2
        val thumbContent: @Composable () -> Unit = {
            Box(
                Modifier.offset(x = thumbX, y = thumbY).requiredSize(thumbWidth, thumbHeight)
                    .clip(thumbShape)
                    .then(if (thumbLens != null) Modifier.drawBackdrop(
                        backdrop = barBackdrop, shape = { thumbShape },
                        effects = {
                            glassLens(thumbLens, (thumbHeight / 2).toPx(), thumbRefractionPx,
                                dispersion = thumbDispersion, highlight = thumbHighlight)
                        }
                    ) else Modifier)
                    .background(if (liquidGlass) colors.primary.copy(alpha = thumbTintAlpha)
                        else colors.primaryContainer, thumbShape)
                    .then(if (liquidGlass) Modifier.border(0.7.dp, rim, thumbShape) else Modifier)
            ) {
                ThumbGloss(thumbProgress, thumbShape, dark)
            }
        }

        Box(
            modifier = Modifier.width(barWidth).height(rootHeight)
                .testTag(if (liquidGlass) "bottom_bar_glass" else "bottom_bar_solid")
        ) {
            Box(Modifier.width(barWidth).height(barHeight).offset(y = barTop)
                .then(if (liquidGlass) Modifier.layerBackdrop(barBackdrop) else Modifier)) {
                Box(
                    Modifier.matchParentSize().shadow(10.dp, shape, clip = false).clip(shape)
                        .then(if (barLens != null) Modifier.drawBackdrop(
                            backdrop = backdrop, shape = { shape },
                            effects = {
                                blur(8.dp.toPx())
                                glassLens(barLens, (barHeight / 2).toPx(), 4.dp.toPx(),
                                    dispersion = 0f, highlight = 0f)
                            }
                        ) else Modifier)
                        .background(if (liquidGlass) tint else barSurface, shape)
                        .border(if (liquidGlass) 1.dp else 0.dp,
                            if (liquidGlass) rim else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)), shape)
                )
                if (!liquidGlass) {
                    Box(
                        Modifier.offset(
                            x = BarHorizontalPadding + itemWidth * thumbIndex + (itemWidth - thumbBaseWidth) / 2,
                            y = (barHeight - thumbBaseHeight) / 2
                        )
                            .size(thumbBaseWidth, thumbBaseHeight)
                            .graphicsLayer { scaleX = thumbScale; scaleY = thumbScale }
                            .clip(thumbShape)
                            .background(colors.primaryContainer, thumbShape)
                    ) {
                        ThumbGloss(thumbProgress, thumbShape, dark)
                    }
                }
                Row(
                    modifier = Modifier.matchParentSize().padding(horizontal = BarHorizontalPadding)
                        .selectableGroup()
                        .pointerInput(titles.size, barMode) {
                            fun positionToIndex(x: Float) =
                                (x / (size.width.toFloat() / titles.size) - 0.5f).coerceIn(0f, (titles.size - 1).toFloat())
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var index = positionToIndex(down.position.x)
                                var moved = false
                                pressing = true
                                holdActivated = false
                                tapPulse = false
                                draggingIndex = index
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (change.pressed) {
                                        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                            moved = true
                                        }
                                        val next = positionToIndex(change.position.x)
                                        if (next != index) {
                                            index = next
                                            draggingIndex = next
                                        }
                                        change.consume()
                                    } else {
                                        val wasHold = holdActivated
                                        pressing = false
                                        holdActivated = false
                                        expanded = false
                                        select(index.roundToInt())
                                        draggingIndex = null
                                        if (!wasHold && !moved) tapPulse = true
                                        change.consume()
                                        break
                                    }
                                }
                                pressing = false
                                holdActivated = false
                                expanded = false
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    titles.forEachIndexed { index, title ->
                        val interaction = remember { MutableInteractionSource() }
                        val color = if (selected == index) colors.primary else colors.onSurfaceVariant
                        val hideSelected = liquidGlass && selected == index
                        Box(
                            modifier = Modifier.width(itemWidth).fillMaxHeight()
                                .testTag("nav_$index")
                                .selectable(selected = selected == index, role = Role.Tab,
                                    interactionSource = interaction, indication = null,
                                    onClick = { select(index) }),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!hideSelected) {
                                Column(
                                    Modifier.fillMaxHeight()
                                        .padding(horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(painterResource(icons[index]), null,
                                        Modifier.size(iconSize), tint = color)
                                    if (showLabelText) {
                                        Spacer(Modifier.height(2.dp))
                                        BottomBarLabel(title, color, selected == index, labelFraction)
                                    }
                                }
                            } else {
                                Spacer(Modifier.height(1.dp))
                            }
                        }
                    }
                }
            }
            if (liquidGlass) {
                thumbContent()
                val contentWidth = if (showLabelText) itemWidth - 8.dp else 22.dp
                val selectedCenterX = BarHorizontalPadding + itemWidth * selected + itemWidth / 2
                Box(
                    Modifier.offset(x = selectedCenterX - contentWidth / 2, y = 0.dp)
                        .width(contentWidth).height(rootHeight),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(painterResource(icons[selected]), contentDescription = null,
                            modifier = Modifier.size(iconSize), tint = colors.primary)
                        if (showLabelText) {
                            Spacer(Modifier.height(2.dp))
                            BottomBarLabel(title = titles[selected], color = colors.primary,
                                selected = true, alpha = labelFraction)
                        }
                    }
                }
            }
        }
    }
}

/** 按压/滑行时叠加在选中按钮上的白色高光与底部反射，不使用彩色折射。 */
@Composable
private fun ThumbGloss(progress: Float, shape: Shape, dark: Boolean) {
    if (progress <= 0.001f) return
    Box(
        Modifier.fillMaxSize().clip(shape).background(
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.42f * progress),
                0.20f to Color.White.copy(alpha = 0.10f * progress),
                0.48f to Color.Transparent,
                0.76f to Color.Transparent,
                0.90f to Color.White.copy(alpha = (if (dark) 0.06f else 0.10f) * progress),
                1f to Color.Transparent
            )
        )
    )
    Box(
        Modifier.fillMaxSize().clip(shape).background(
            Brush.linearGradient(
                0f to Color.Transparent,
                0.24f to Color.White.copy(alpha = 0.18f * progress),
                0.42f to Color.Transparent,
                1f to Color.Transparent
            )
        )
    )
    Box(
        Modifier.fillMaxSize().clip(shape).drawBehind {
            val center = Offset(size.width * 0.32f, size.height * 0.24f)
            val radius = size.minDimension * 0.65f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.32f * progress), Color.Transparent),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
        }
    )
    Box(Modifier.fillMaxSize().clip(shape)
        .border(0.8.dp, Color.White.copy(alpha = 0.20f * progress), shape))
}

/**
 * 底栏文字按可用宽度逐级缩小，最小 5.5sp。
 * 使用实测宽度而不是固定字号，保证英文长标签在不同屏幕上也能完整显示。
 */
@Composable
private fun BottomBarLabel(title: String, color: Color, selected: Boolean, alpha: Float = 1f) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val maxWidthPx = constraints.maxWidth
        val baseStyle = TextStyle(
            fontSize = 11.sp,
            color = color,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = TextAlign.Center
        )
        val fontSize = remember(title, maxWidthPx, selected) {
            var size = 11f
            while (size > 5.5f) {
                val result = measurer.measure(
                    text = AnnotatedString(title),
                    style = baseStyle.copy(fontSize = size.sp),
                    maxLines = 1,
                    softWrap = false,
                    constraints = Constraints()
                )
                if (result.size.width <= maxWidthPx) break
                size -= 0.5f
            }
            size
        }
        BasicText(
            text = title,
            modifier = Modifier.fillMaxWidth().graphicsLayer { this.alpha = alpha },
            style = baseStyle.copy(fontSize = fontSize.sp, lineHeight = (fontSize * 1.15f).sp),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
    }
}
