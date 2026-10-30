package com.linflame.xposedsmscode.ui.component.bottombar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp

/**
 * 底栏文字按实际可用宽度自动缩小，最小 5.5sp。
 * 不使用 BoxWithConstraints：底栏可能被 IntrinsicSize 测量，SubcomposeLayout 会直接抛异常。
 */
@Composable
internal fun AutoSizeBottomBarLabel(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    fontSizeOverride: Float? = null,
) {
    val measurer = rememberTextMeasurer()
    var widthPx by remember { mutableIntStateOf(0) }
    val maxSize = if (style.fontSize.isSpecified) style.fontSize.value else 11f
    val fontSize = remember(text, widthPx, style, fontSizeOverride) {
        when {
            fontSizeOverride != null -> fontSizeOverride.coerceIn(5.5f, maxSize)
            widthPx <= 0 -> maxSize
            else -> {
                var size = maxSize
                while (size > 5.5f) {
                    val result = measurer.measure(
                        text = AnnotatedString(text),
                        style = style.copy(fontSize = size.sp),
                        maxLines = 1,
                        softWrap = false,
                        constraints = Constraints(),
                    )
                    if (result.size.width <= widthPx) break
                    size -= 0.5f
                }
                size
            }
        }
    }
    Box(
        modifier.fillMaxWidth().onSizeChanged { widthPx = it.width }
    ) {
        BasicText(
            text = text,
            modifier = Modifier.fillMaxWidth(),
            style = style.copy(
                fontSize = fontSize.sp,
                lineHeight = (fontSize * 1.15f).sp,
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
    }
}

/**
 * 所有底栏标签共用一个字号：取每个标签各自能放下的字号中最小的一个，
 * 避免首尾长标签比中间标签明显更小。
 */
internal fun uniformBottomBarFontSize(
    labels: List<String>,
    maxWidthPx: Int,
    style: TextStyle,
    measurer: TextMeasurer,
): Float {
    val maxSize = if (style.fontSize.isSpecified) style.fontSize.value else 11f
    if (maxWidthPx <= 0) return maxSize
    var uniform = maxSize
    labels.forEach { label ->
        var size = maxSize
        while (size > 5.5f) {
            val result = measurer.measure(
                text = AnnotatedString(label),
                style = style.copy(fontSize = size.sp),
                maxLines = 1,
                softWrap = false,
                constraints = Constraints(),
            )
            if (result.size.width <= maxWidthPx) break
            size -= 0.5f
        }
        uniform = minOf(uniform, size)
    }
    return uniform
}
