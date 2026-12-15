package com.linflame.xposedsmscode.ui.screen.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import com.linflame.xposedsmscode.ui.compose.rememberAppearanceRevision
import com.linflame.xposedsmscode.ui.theme.AppSettings
import com.linflame.xposedsmscode.ui.theme.ColorMode
import com.linflame.xposedsmscode.ui.theme.ThemePreferences

/** KernelSU 式主题设置页。 */
@Composable
fun ThemeScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { ThemePreferences.prefs(context) }
    val revision = rememberAppearanceRevision(
        prefs, PrefConst.KEY_ENABLE_PREDICTIVE_BACK, PrefConst.KEY_ENABLE_SWIPE_DISMISS,
        PrefConst.KEY_PAGER_INTERCEPTION_MODE,
    )
    val appSettings = remember(revision) { ThemePreferences.getAppSettings(prefs) }
    val monet = remember(revision) { prefs.getBoolean(PrefConst.KEY_MIUIX_MONET, false) }
    val blur = remember(revision) { prefs.getBoolean(PrefConst.KEY_ENABLE_BLUR, true) }
    val floating = remember(revision) { prefs.getBoolean(PrefConst.KEY_FLOATING_BOTTOM_BAR, false) }
    val glass = remember(revision) { prefs.getBoolean(PrefConst.KEY_FLOATING_BOTTOM_BAR_BLUR, false) }
    val barMode = remember(revision) {
        prefs.getString(PrefConst.KEY_BOTTOM_BAR_MODE, PrefConst.BOTTOM_BAR_MODE_DEFAULT)
            ?: PrefConst.BOTTOM_BAR_MODE_DEFAULT
    }
    val pageScale = remember(revision) { prefs.getFloat(PrefConst.KEY_PAGE_SCALE, PrefConst.PAGE_SCALE_DEFAULT) }
    val predictiveBack = remember(revision) { prefs.getBoolean(PrefConst.KEY_ENABLE_PREDICTIVE_BACK, false) }
    val swipeDismiss = remember(revision) { prefs.getBoolean(PrefConst.KEY_ENABLE_SWIPE_DISMISS, true) }

    fun setInt(key: String, value: Int) = prefs.edit().putInt(key, value).apply()
    fun setBoolean(key: String, value: Boolean) = prefs.edit().putBoolean(key, value).apply()
    fun setString(key: String, value: String) = prefs.edit().putString(key, value).apply()

    val state = ThemeUiState(
        appSettings = appSettings,
        monet = monet,
        pagerInterceptionMode = prefs.getInt(PrefConst.KEY_PAGER_INTERCEPTION_MODE, 1).coerceIn(0, 1),
        blur = blur,
        floating = floating,
        glass = glass,
        barMode = barMode,
        pageScale = pageScale,
        predictiveBack = predictiveBack,
        swipeDismiss = swipeDismiss,
    )
    val actions = ThemeActions(
        onBack = onBack,
        onSetColorMode = {
            setInt(PrefConst.KEY_THEME_MODE, it.value)
            androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
                when (it) {
                    ColorMode.LIGHT, ColorMode.MONET_LIGHT ->
                        androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO

                    ColorMode.DARK, ColorMode.MONET_DARK, ColorMode.DARK_AMOLED ->
                        androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES

                    else -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                }
            )
        },
        onSetPagerInterceptionMode = { setInt(PrefConst.KEY_PAGER_INTERCEPTION_MODE, it) },
        onSetMiuixPureBlack = { setBoolean(PrefConst.KEY_MIUIX_PURE_BLACK, it) },
        onSetMonet = { setBoolean(PrefConst.KEY_MIUIX_MONET, it) },
        onSetKeyColor = { setInt(PrefConst.KEY_KEY_COLOR, it) },
        onSetColorStyle = { setString(PrefConst.KEY_COLOR_STYLE, it) },
        onSetColorSpec = { setString(PrefConst.KEY_COLOR_SPEC, it) },
        onSetBlur = { setBoolean(PrefConst.KEY_ENABLE_BLUR, it) },
        onSetFloating = { setBoolean(PrefConst.KEY_FLOATING_BOTTOM_BAR, it) },
        onSetGlass = { setBoolean(PrefConst.KEY_FLOATING_BOTTOM_BAR_BLUR, it) },
        onSetBarMode = { setString(PrefConst.KEY_BOTTOM_BAR_MODE, it) },
        onSetPageScale = { prefs.edit().putFloat(PrefConst.KEY_PAGE_SCALE, it).apply() },
        onSetPredictiveBack = {
            setBoolean(PrefConst.KEY_ENABLE_PREDICTIVE_BACK, it)
            com.linflame.xposedsmscode.ui.navigation.BackGestureSettings.setPredictiveBack(context.applicationInfo, it)
            (context as? android.app.Activity)?.recreate()
        },
        onSetSwipeDismiss = { setBoolean(PrefConst.KEY_ENABLE_SWIPE_DISMISS, it) },
    )

    when (LocalUiMode.current) {
        UiMode.Material -> ThemeScreenMaterial(state, actions)
        UiMode.Miuix -> ThemeScreenMiuix(state, actions)
    }
}

internal data class ThemeUiState(
    val appSettings: AppSettings,
    val monet: Boolean,
    val pagerInterceptionMode: Int,
    val blur: Boolean,
    val floating: Boolean,
    val glass: Boolean,
    val barMode: String,
    val pageScale: Float,
    val predictiveBack: Boolean,
    val swipeDismiss: Boolean,
)

internal class ThemeActions(
    val onBack: () -> Unit,
    val onSetColorMode: (ColorMode) -> Unit,
    val onSetPagerInterceptionMode: (Int) -> Unit,
    val onSetMiuixPureBlack: (Boolean) -> Unit,
    val onSetMonet: (Boolean) -> Unit,
    val onSetKeyColor: (Int) -> Unit,
    val onSetColorStyle: (String) -> Unit,
    val onSetColorSpec: (String) -> Unit,
    val onSetBlur: (Boolean) -> Unit,
    val onSetFloating: (Boolean) -> Unit,
    val onSetGlass: (Boolean) -> Unit,
    val onSetBarMode: (String) -> Unit,
    val onSetPageScale: (Float) -> Unit,
    val onSetPredictiveBack: (Boolean) -> Unit,
    val onSetSwipeDismiss: (Boolean) -> Unit,
)
