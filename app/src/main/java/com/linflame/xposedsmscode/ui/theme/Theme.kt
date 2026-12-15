package com.linflame.xposedsmscode.ui.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import com.materialkolor.dynamiccolor.ColorSpec

/** 与 KernelSU 一致的颜色模式。 */
enum class ColorMode(val value: Int) {
    SYSTEM(0),
    LIGHT(1),
    DARK(2),
    MONET_SYSTEM(3),
    MONET_LIGHT(4),
    MONET_DARK(5),
    DARK_AMOLED(6);

    companion object {
        fun fromValue(value: Int) = entries.find { it.value == value } ?: SYSTEM
    }

    val isSystem: Boolean get() = value == 0 || value == 3
    val isDark: Boolean get() = value == 2 || value == 5 || value == 6
    val isAmoled: Boolean get() = value == 6
    val isMonet: Boolean get() = value >= 3

    fun toNonMonetMode(): Int = when (this) {
        MONET_SYSTEM -> 0
        MONET_LIGHT -> 1
        MONET_DARK, DARK_AMOLED -> 2
        else -> value
    }

    fun toMonetMode(): Int = when (this) {
        SYSTEM -> 3
        LIGHT -> 4
        DARK -> 5
        else -> value
    }
}

enum class PaletteStyle {
    TonalSpot,
    Neutral,
    Vibrant,
    Expressive,
    Rainbow,
    FruitSalad,
    Monochrome,
    Fidelity,
    Content,
    Cmf,
}

data class AppSettings(
    val colorMode: ColorMode,
    val keyColor: Int,
    val paletteStyle: PaletteStyle,
    val colorSpec: ColorSpec.SpecVersion,
    val miuixPureBlack: Boolean = false,
)

val PaletteStyle.supportsSpec2025: Boolean
    get() = this == PaletteStyle.TonalSpot ||
            this == PaletteStyle.Neutral ||
            this == PaletteStyle.Vibrant ||
            this == PaletteStyle.Expressive

fun ColorSpec.SpecVersion.effectiveFor(style: PaletteStyle): ColorSpec.SpecVersion =
    when {
        style == PaletteStyle.Cmf -> ColorSpec.SpecVersion.SPEC_2026
        this == ColorSpec.SpecVersion.SPEC_2026 -> ColorSpec.SpecVersion.SPEC_2021
        this == ColorSpec.SpecVersion.SPEC_2025 && !style.supportsSpec2025 -> ColorSpec.SpecVersion.SPEC_2021
        else -> this
    }

/** 读取 XposedSmsCode 的界面偏好；字段与 KernelSU 的 SettingsRepository 一致。 */
object ThemePreferences {
    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)

    fun uiMode(prefs: SharedPreferences): UiMode =
        UiMode.fromValue(prefs.getString(PrefConst.KEY_UI_STYLE, PrefConst.UI_STYLE_DEFAULT) ?: PrefConst.UI_STYLE_DEFAULT)

    fun getAppSettings(prefs: SharedPreferences): AppSettings {
        val uiMode = uiMode(prefs)
        var colorModeValue = prefs.getInt(PrefConst.KEY_THEME_MODE, 0)

        if (uiMode == UiMode.Miuix) {
            val miuixMonet = prefs.getBoolean(PrefConst.KEY_MIUIX_MONET, false)
            val colorMode = ColorMode.fromValue(colorModeValue)
            colorModeValue = if (!miuixMonet && colorMode.isMonet) {
                colorMode.toNonMonetMode()
            } else if (miuixMonet && !colorMode.isMonet) {
                colorMode.toMonetMode()
            } else {
                colorModeValue
            }
        }

        val colorMode = ColorMode.fromValue(colorModeValue)
        val keyColor = prefs.getInt(PrefConst.KEY_KEY_COLOR, 0)
        val paletteStyleStr = prefs.getString(PrefConst.KEY_COLOR_STYLE, PrefConst.COLOR_STYLE_DEFAULT)
            ?: PrefConst.COLOR_STYLE_DEFAULT
        val paletteStyle = try {
            PaletteStyle.valueOf(paletteStyleStr)
        } catch (_: Exception) {
            PaletteStyle.TonalSpot
        }
        val colorSpecStr = prefs.getString(PrefConst.KEY_COLOR_SPEC, PrefConst.COLOR_SPEC_DEFAULT)
            ?: PrefConst.COLOR_SPEC_DEFAULT
        val colorSpec = try {
            ColorSpec.SpecVersion.valueOf(colorSpecStr)
        } catch (_: Exception) {
            ColorSpec.SpecVersion.SPEC_2025
        }

        val pureBlack = prefs.getBoolean(PrefConst.KEY_MIUIX_PURE_BLACK, false)
        return AppSettings(colorMode, keyColor, paletteStyle, colorSpec, pureBlack)
    }
}

@Composable
fun KernelSUTheme(
    appSettings: AppSettings = ThemePreferences.getAppSettings(
        androidx.compose.ui.platform.LocalContext.current.let { context ->
            context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        }
    ),
    uiMode: UiMode = LocalUiMode.current,
    content: @Composable () -> Unit
) {
    when (uiMode) {
        UiMode.Miuix -> MiuixKernelSUTheme(
            appSettings = appSettings,
            content = content
        )

        UiMode.Material -> MaterialKernelSUTheme(
            appSettings = appSettings,
            content = content
        )
    }
}

@Composable
@ReadOnlyComposable
fun isInDarkTheme(): Boolean {
    return when (LocalColorMode.current) {
        1, 4 -> false  // Force light mode
        2, 5, 6 -> true   // Force dark mode
        else -> isSystemInDarkTheme()  // Follow system (0 or default)
    }
}

val LocalColorMode = staticCompositionLocalOf { 0 }

val LocalEnableBlur = staticCompositionLocalOf { false }

val LocalEnableFloatingBottomBar = staticCompositionLocalOf { false }

val LocalEnableFloatingBottomBarBlur = staticCompositionLocalOf { false }

val LocalBottomBarMode = staticCompositionLocalOf { PrefConst.BOTTOM_BAR_MODE_ICONS }
