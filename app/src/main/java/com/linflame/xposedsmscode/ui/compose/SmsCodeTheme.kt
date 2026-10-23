package com.linflame.xposedsmscode.ui.compose

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.linflame.xposedsmscode.common.constant.PrefConst
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 记录页等 Compose 页面使用的界面风格。 */
enum class SmsCodeUiStyle {
    Material3,
    Miuix
}

val LocalSmsCodeUiStyle = staticCompositionLocalOf { SmsCodeUiStyle.Material3 }

fun resolveUiStyle(style: String?): SmsCodeUiStyle =
    if (style == PrefConst.UI_STYLE_MIUIX) SmsCodeUiStyle.Miuix else SmsCodeUiStyle.Material3

/**
 * 双风格主题：Material 3 使用应用原有的蓝色配色，MIUIX 使用纯黑/深灰 + 蓝色强调色。
 *
 * 两种模式都会提供 MiuixTheme，避免旧页面里的 MIUIX 组件在 Material 3 模式下取不到颜色。
 */
@Composable
fun SmsCodeTheme(
    style: String?,
    content: @Composable () -> Unit
) {
    val dark = isSystemInDarkTheme()
    val uiStyle = resolveUiStyle(style)
    val materialColors = if (uiStyle == SmsCodeUiStyle.Miuix) {
        if (dark) miuiXDarkColorScheme() else miuiXLightColorScheme()
    } else {
        if (dark) appDarkColorScheme() else appLightColorScheme()
    }
    val miuixColors = if (dark) {
        top.yukonga.miuix.kmp.theme.darkColorScheme(
            background = Color(0xFF000000),
            surface = Color(0xFF000000),
            surfaceVariant = Color(0xFF1C1C1E),
            surfaceContainer = Color(0xFF1C1C1E),
            surfaceContainerHigh = Color(0xFF2C2C2E),
            surfaceContainerHighest = Color(0xFF2C2C2E)
        )
    } else {
        top.yukonga.miuix.kmp.theme.lightColorScheme(
            background = Color(0xFFF2F2F7),
            surface = Color(0xFFF2F2F7),
            surfaceVariant = Color(0xFFFFFFFF),
            surfaceContainer = Color(0xFFFFFFFF),
            surfaceContainerHigh = Color(0xFFEFEFF4),
            surfaceContainerHighest = Color(0xFFE5E5EA)
        )
    }

    MiuixTheme(colors = miuixColors) {
        MaterialTheme(colorScheme = materialColors) {
            CompositionLocalProvider(LocalSmsCodeUiStyle provides uiStyle) {
                content()
            }
        }
    }
}

/** Material 3 浅色：与 values/colors.xml 中的应用配色保持一致。 */
private fun appLightColorScheme(): ColorScheme = lightColorScheme(
    primary = Color(0xFF0B57D0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E3FD),
    onPrimaryContainer = Color(0xFF041E49),
    inversePrimary = Color(0xFF98CBFF),
    secondary = Color(0xFF00639B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC2E7FF),
    onSecondaryContainer = Color(0xFF001D35),
    background = Color(0xFFF0F4F9),
    onBackground = Color(0xFF1F1F1F),
    surface = Color(0xFFF0F4F9),
    onSurface = Color(0xFF1F1F1F),
    surfaceVariant = Color(0xFFE1E2EC),
    onSurfaceVariant = Color(0xFF44474E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFD),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE9EEF6),
    surfaceContainerHighest = Color(0xFFE0E8F3),
    surfaceDim = Color(0xFFD9E2EF),
    surfaceBright = Color(0xFFF8FAFD),
    outline = Color(0xFF74777F),
    outlineVariant = Color(0xFFC4C7C5)
)

/** Material 3 深色：与 values-night/colors.xml 保持一致。 */
private fun appDarkColorScheme(): ColorScheme = darkColorScheme(
    primary = Color(0xFF98CBFF),
    onPrimary = Color(0xFF013354),
    primaryContainer = Color(0xFF1B3B60),
    onPrimaryContainer = Color(0xFFD3E3FD),
    inversePrimary = Color(0xFF0B57D0),
    secondary = Color(0xFF7FCFFF),
    onSecondary = Color(0xFF00344F),
    secondaryContainer = Color(0xFF004B73),
    onSecondaryContainer = Color(0xFFC2E7FF),
    background = Color(0xFF192028),
    onBackground = Color(0xFFE1E3E8),
    surface = Color(0xFF192028),
    onSurface = Color(0xFFE1E3E8),
    surfaceVariant = Color(0xFF242D38),
    onSurfaceVariant = Color(0xFF9CA2AE),
    surfaceContainerLowest = Color(0xFF080D13),
    surfaceContainerLow = Color(0xFF0A1017),
    surfaceContainer = Color(0xFF0C131B),
    surfaceContainerHigh = Color(0xFF1A222C),
    surfaceContainerHighest = Color(0xFF222B36),
    surfaceDim = Color(0xFF0B1117),
    surfaceBright = Color(0xFF2A3442),
    outline = Color(0xFF444C58),
    outlineVariant = Color(0xFF2A323D)
)

/** MIUIX 深色：纯黑背景、深灰卡片、蓝色强调色。 */
private fun miuiXDarkColorScheme(): ColorScheme = darkColorScheme(
    primary = Color(0xFF3482FF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1B3B60),
    onPrimaryContainer = Color(0xFFD3E3FD),
    secondary = Color(0xFF3482FF),
    background = Color(0xFF000000),
    onBackground = Color(0xFFEDEDED),
    surface = Color(0xFF1C1C1E),
    onSurface = Color(0xFFEDEDED),
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFF8E8E93),
    surfaceContainerLow = Color(0xFF161618),
    surfaceContainer = Color(0xFF1C1C1E),
    surfaceContainerHigh = Color(0xFF242426),
    surfaceContainerHighest = Color(0xFF2C2C2E),
    outline = Color(0xFF3A3A3C),
    outlineVariant = Color(0xFF2C2C2E)
)

/** MIUIX 浅色：浅灰背景、白色卡片、蓝色强调色。 */
private fun miuiXLightColorScheme(): ColorScheme = lightColorScheme(
    primary = Color(0xFF3482FF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E3FD),
    onPrimaryContainer = Color(0xFF041E49),
    secondary = Color(0xFF3482FF),
    background = Color(0xFFF2F2F7),
    onBackground = Color(0xFF1A1A1A),
    surface = Color(0xFFF7F7F8),
    onSurface = Color(0xFF1A1A1A),
    surfaceVariant = Color(0xFFEFEFF0),
    onSurfaceVariant = Color(0xFF8E8E93),
    surfaceContainerLow = Color(0xFFFAFAFA),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEFEFF0),
    surfaceContainerHighest = Color(0xFFE5E5E7),
    outline = Color(0xFFC7C7CC),
    outlineVariant = Color(0xFFE5E5EA)
)
