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
fun monospaceTypography(base: Typography = Typography): Typography = Typography(
    displayLarge = base.displayLarge.monospace(),
    displayMedium = base.displayMedium.monospace(),
    displaySmall = base.displaySmall.monospace(),
    headlineLarge = base.headlineLarge.monospace(),
    headlineMedium = base.headlineMedium.monospace(),
    headlineSmall = base.headlineSmall.monospace(),
    titleLarge = base.titleLarge.monospace(),
    titleMedium = base.titleMedium.monospace(),
    titleSmall = base.titleSmall.monospace(),
    bodyLarge = base.bodyLarge.monospace(),
    bodyMedium = base.bodyMedium.monospace(),
    bodySmall = base.bodySmall.monospace(),
    labelLarge = base.labelLarge.monospace(),
    labelMedium = base.labelMedium.monospace(),
    labelSmall = base.labelSmall.monospace(),
)

private fun TextStyle.monospace(): TextStyle = copy(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Medium,
)
