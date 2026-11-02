package com.linflame.xposedsmscode.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Typography = Typography(
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    )
)

/** 全局等宽字体：内置 Monospace，稍微加粗。 */
fun monospaceTypography(base: Typography = Typography, bold: Boolean = false): Typography = Typography(
    displayLarge = base.displayLarge.monospace(bold),
    displayMedium = base.displayMedium.monospace(bold),
    displaySmall = base.displaySmall.monospace(bold),
    headlineLarge = base.headlineLarge.monospace(bold),
    headlineMedium = base.headlineMedium.monospace(bold),
    headlineSmall = base.headlineSmall.monospace(bold),
    titleLarge = base.titleLarge.monospace(bold),
    titleMedium = base.titleMedium.monospace(bold),
    titleSmall = base.titleSmall.monospace(bold),
    bodyLarge = base.bodyLarge.monospace(bold),
    bodyMedium = base.bodyMedium.monospace(bold),
    bodySmall = base.bodySmall.monospace(bold),
    labelLarge = base.labelLarge.monospace(bold),
    labelMedium = base.labelMedium.monospace(bold),
    labelSmall = base.labelSmall.monospace(bold),
)

private fun TextStyle.monospace(bold: Boolean): TextStyle = copy(
    fontFamily = FontFamily.Monospace,
    fontWeight = if (bold) FontWeight.Medium else FontWeight.Normal,
)

