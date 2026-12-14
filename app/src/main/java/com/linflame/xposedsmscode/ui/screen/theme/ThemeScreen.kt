package com.linflame.xposedsmscode.ui.screen.theme

import android.annotation.SuppressLint
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brightness1
import androidx.compose.material.icons.filled.Brightness3
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Brightness7
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.CallToAction
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.DesignServices
import androidx.compose.material.icons.rounded.MenuOpen
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import com.linflame.xposedsmscode.ui.component.material.ExpressiveScaffold
import com.linflame.xposedsmscode.ui.component.material.ExpressiveToggleButton
import com.linflame.xposedsmscode.ui.component.material.SegmentedColumn
import com.linflame.xposedsmscode.ui.component.material.SegmentedDropdownItem
import com.linflame.xposedsmscode.ui.component.material.SegmentedSwitchItem
import com.linflame.xposedsmscode.ui.component.material.TonalCard
import com.linflame.xposedsmscode.ui.component.material.TopBarBackButton
import com.linflame.xposedsmscode.ui.component.material.expressiveTopAppBarColors
import com.linflame.xposedsmscode.ui.compose.rememberPreferenceRevision
import com.linflame.xposedsmscode.ui.component.miuix.ScaleDialog
import com.linflame.xposedsmscode.ui.theme.ColorMode
import com.linflame.xposedsmscode.ui.theme.LocalEnableBlur
import com.linflame.xposedsmscode.ui.theme.ThemePreferences
import com.linflame.xposedsmscode.ui.theme.keyColorOptions
import com.linflame.xposedsmscode.ui.theme.effectiveFor
import com.linflame.xposedsmscode.ui.theme.rememberKernelSUColorScheme
import com.linflame.xposedsmscode.ui.util.BlurredBar
import com.linflame.xposedsmscode.ui.util.rememberBlurBackdrop
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicColorScheme
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Slider as MiuixSlider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private val keyColorLabels = listOf(
    R.string.settings_key_color_default,
    R.string.color_red,
    R.string.color_pink,
    R.string.color_purple,
    R.string.color_deep_purple,
    R.string.color_indigo,
    R.string.color_blue,
    R.string.color_cyan,
    R.string.color_teal,
    R.string.color_green,
    R.string.color_yellow,
    R.string.color_amber,
    R.string.color_orange,
    R.string.color_brown,
    R.string.color_blue_grey,
    R.string.color_sakura,
)

/** KernelSU 式主题设置页。 */
@Composable
fun ThemeScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { ThemePreferences.prefs(context) }
    val revision = rememberPreferenceRevision(prefs)
    val appSettings = remember(revision) { ThemePreferences.getAppSettings(prefs) }
    val monet = remember(revision) { prefs.getBoolean(PrefConst.KEY_MIUIX_MONET, false) }
    val blur = remember(revision) { prefs.getBoolean(PrefConst.KEY_ENABLE_BLUR, false) }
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

private data class ThemeUiState(
    val appSettings: com.linflame.xposedsmscode.ui.theme.AppSettings,
    val monet: Boolean,
    val blur: Boolean,
    val floating: Boolean,
    val glass: Boolean,
    val barMode: String,
    val pageScale: Float,
    val predictiveBack: Boolean,
    val swipeDismiss: Boolean,
)

private class ThemeActions(
    val onBack: () -> Unit,
    val onSetColorMode: (ColorMode) -> Unit,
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

@Composable
private fun ThemeScreenMaterial(state: ThemeUiState, actions: ThemeActions) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val currentColorMode = state.appSettings.colorMode
    val displayMode = if (currentColorMode.isAmoled) {
        ColorMode.DARK_AMOLED
    } else {
        ColorMode.fromValue(currentColorMode.toNonMonetMode())
    }
    val keyColor = state.appSettings.keyColor
    val colorStyle = state.appSettings.paletteStyle
    val colorSpec = state.appSettings.colorSpec
    val haptic = LocalHapticFeedback.current
    val isDark = currentColorMode.isDark || (currentColorMode.isSystem && isSystemInDarkTheme())
    val isAmoled = currentColorMode.isAmoled

    ExpressiveScaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                navigationIcon = { TopBarBackButton(onClick = actions.onBack) },
                title = { Text(stringResource(R.string.settings_theme)) },
                colors = expressiveTopAppBarColors(),
                windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                scrollBehavior = scrollBehavior,
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    ) { paddingValues ->
        val navBars = WindowInsets.navigationBars.asPaddingValues()
        val captionBar = WindowInsets.captionBar.asPaddingValues()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        ThemePreviewCardMaterial(
                            keyColor = keyColor,
                            isDark = false,
                            isAmoled = false,
                            paletteStyle = colorStyle,
                            colorSpec = colorSpec,
                        )
                        Text(
                            text = stringResource(R.string.settings_theme_mode_light),
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariantActions,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        ThemePreviewCardMaterial(
                            keyColor = keyColor,
                            isDark = true,
                            isAmoled = isAmoled,
                            paletteStyle = colorStyle,
                            colorSpec = colorSpec,
                        )
                        Text(
                            text = stringResource(R.string.settings_theme_mode_dark),
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariantActions,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            item {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        ColorButtonMaterial(
                            color = Color.Unspecified,
                            isSelected = keyColor == 0,
                            isDark = isDark,
                            isAmoled = isAmoled,
                            paletteStyle = colorStyle,
                            colorSpec = colorSpec,
                            onClick = { actions.onSetKeyColor(0) },
                        )
                    }
                    items(keyColorOptions) { color ->
                        ColorButtonMaterial(
                            color = Color(color),
                            isSelected = keyColor == color,
                            isDark = isDark,
                            isAmoled = isAmoled,
                            paletteStyle = colorStyle,
                            colorSpec = colorSpec,
                            onClick = { actions.onSetKeyColor(color) },
                        )
                    }
                }
            }

            item {
                val options = listOf(
                    ColorMode.SYSTEM,
                    ColorMode.LIGHT,
                    ColorMode.DARK,
                    ColorMode.DARK_AMOLED,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                ) {
                    options.forEachIndexed { index, mode ->
                        ExpressiveToggleButton(
                            checked = displayMode == mode,
                            onCheckedChange = {
                                if (it) {
                                    haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                                    actions.onSetColorMode(mode)
                                }
                            },
                            modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                            shapes = when (index) {
                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            },
                        ) {
                            Icon(
                                imageVector = when (mode) {
                                    ColorMode.SYSTEM -> Icons.Filled.Brightness4
                                    ColorMode.LIGHT -> Icons.Filled.Brightness7
                                    ColorMode.DARK -> Icons.Filled.Brightness3
                                    else -> Icons.Filled.Brightness1
                                },
                                contentDescription = stringResource(
                                    when (mode) {
                                        ColorMode.SYSTEM -> R.string.settings_theme_mode_system
                                        ColorMode.LIGHT -> R.string.settings_theme_mode_light
                                        ColorMode.DARK -> R.string.settings_theme_mode_dark
                                        else -> R.string.settings_theme_mode_amoled
                                    }
                                ),
                            )
                        }
                    }
                }
            }

            item {
                SegmentedColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
                    item {
                        val styles = PaletteStyle.entries
                        SegmentedDropdownItem(
                            icon = Icons.Rounded.Style,
                            title = stringResource(R.string.settings_color_style),
                            items = styles.map { it.name },
                            selectedIndex = styles.indexOf(colorStyle).coerceAtLeast(0),
                            onItemSelected = { actions.onSetColorStyle(styles[it].name) },
                        )
                    }
                    item {
                        val specs = ColorSpec.SpecVersion.entries
                        SegmentedDropdownItem(
                            icon = Icons.Rounded.DesignServices,
                            title = stringResource(R.string.settings_color_spec),
                            items = specs.map { it.name },
                            selectedIndex = specs.indexOf(colorSpec).coerceAtLeast(0),
                            onItemSelected = { actions.onSetColorSpec(specs[it].name) },
                        )
                    }
                }
            }

            item {
                PageScaleCardMaterial(state.pageScale, actions.onSetPageScale)
            }

            item {
                SegmentedColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
                    item(visible = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        SegmentedSwitchItem(
                            icon = Icons.Rounded.MenuOpen,
                            title = stringResource(R.string.settings_enable_predictive_back),
                            summary = stringResource(R.string.settings_enable_predictive_back_summary),
                            checked = state.predictiveBack,
                            onCheckedChange = actions.onSetPredictiveBack,
                        )
                    }
                    item {
                        SegmentedSwitchItem(
                            icon = Icons.Rounded.Swipe,
                            title = stringResource(R.string.settings_enable_swipe_dismiss),
                            summary = stringResource(R.string.settings_enable_swipe_dismiss_summary),
                            checked = state.swipeDismiss,
                            onCheckedChange = actions.onSetSwipeDismiss,
                        )
                    }
                }
            }

            item {
                Spacer(
                    Modifier.height(
                        16.dp + navBars.calculateBottomPadding() + captionBar.calculateBottomPadding()
                    )
                )
            }
        }
    }
}

@Composable
private fun ThemeScreenMiuix(state: ThemeUiState, actions: ThemeActions) {
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val barColor = if (backdrop != null) Color.Transparent else colorScheme.surface
    val currentColorMode = state.appSettings.colorMode
    val keyColor = state.appSettings.keyColor
    val colorStyle = state.appSettings.paletteStyle
    val colorSpec = state.appSettings.colorSpec
    val isDark = currentColorMode.isDark || (currentColorMode.isSystem && isSystemInDarkTheme())
    val showScaleDialog = rememberSaveable { mutableStateOf(false) }
    var sliderValue by remember(state.pageScale) { mutableFloatStateOf(state.pageScale) }
    val effectiveModeIndex = when (currentColorMode) {
        ColorMode.SYSTEM, ColorMode.MONET_SYSTEM -> 0
        ColorMode.LIGHT, ColorMode.MONET_LIGHT -> 1
        else -> 2
    }

    Scaffold(
        topBar = {
            BlurredBar(backdrop) {
                TopAppBar(
                    color = barColor,
                    title = stringResource(R.string.settings_theme),
                    navigationIcon = {
                        MiuixIconButton(onClick = actions.onBack) {
                            val layoutDirection = LocalLayoutDirection.current
                            MiuixIcon(
                                modifier = Modifier.graphicsLayer {
                                    if (layoutDirection == LayoutDirection.Rtl) scaleX = -1f
                                },
                                imageVector = MiuixIcons.Back,
                                contentDescription = null,
                                tint = colorScheme.onBackground,
                            )
                        }
                    },
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        popupHost = { },
        contentWindowInsets = WindowInsets.systemBars.add(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxHeight()
                    .scrollEndHaptic()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .padding(horizontal = 12.dp),
                contentPadding = innerPadding,
                overscrollEffect = null,
            ) {
                item {
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            ThemePreviewCardMiuix(
                                keyColor = keyColor,
                                isDark = false,
                                miuixMonet = state.monet,
                                enableFloatingBottomBar = state.floating,
                                enableFloatingBottomBarBlur = state.glass,
                                paletteStyle = colorStyle,
                                colorSpec = colorSpec,
                            )
                            MiuixText(
                                text = stringResource(R.string.settings_theme_mode_light),
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                textAlign = TextAlign.Center,
                                fontSize = 12.sp,
                                color = colorScheme.onSurfaceVariantActions,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            ThemePreviewCardMiuix(
                                keyColor = keyColor,
                                isDark = true,
                                miuixMonet = state.monet,
                                enableFloatingBottomBar = state.floating,
                                enableFloatingBottomBarBlur = state.glass,
                                paletteStyle = colorStyle,
                                colorSpec = colorSpec,
                            )
                            MiuixText(
                                text = stringResource(R.string.settings_theme_mode_dark),
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                textAlign = TextAlign.Center,
                                fontSize = 12.sp,
                                color = colorScheme.onSurfaceVariantActions,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(48.dp))
                    TabRow(
                        tabs = listOf(
                            stringResource(R.string.settings_theme_mode_system),
                            stringResource(R.string.settings_theme_mode_light),
                            stringResource(R.string.settings_theme_mode_dark),
                        ),
                        selectedTabIndex = effectiveModeIndex,
                        onTabSelected = { index ->
                            actions.onSetColorMode(
                                when (index) {
                                    0 -> if (state.monet) ColorMode.MONET_SYSTEM else ColorMode.SYSTEM
                                    1 -> if (state.monet) ColorMode.MONET_LIGHT else ColorMode.LIGHT
                                    else -> if (state.monet) ColorMode.MONET_DARK else ColorMode.DARK
                                }
                            )
                        },
                    )
                }

                item {
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        SwitchPreference(
                            title = stringResource(R.string.settings_monet),
                            summary = stringResource(R.string.settings_monet_summary),
                            startAction = {
                                MiuixIcon(
                                    Icons.Rounded.Wallpaper,
                                    modifier = Modifier.padding(end = 6.dp),
                                    contentDescription = stringResource(R.string.settings_monet),
                                    tint = colorScheme.onBackground,
                                )
                            },
                            checked = state.monet,
                            onCheckedChange = actions.onSetMonet,
                        )
                        AnimatedVisibility(visible = state.monet) {
                            Column {
                                val values = listOf(0) + keyColorOptions
                                OverlayDropdownPreference(
                                    title = stringResource(R.string.settings_key_color),
                                    items = keyColorLabels.map { stringResource(it) },
                                    startAction = {
                                        MiuixIcon(
                                            Icons.Rounded.Colorize,
                                            modifier = Modifier.padding(end = 6.dp),
                                            contentDescription = stringResource(R.string.settings_key_color),
                                            tint = colorScheme.onBackground,
                                        )
                                    },
                                    selectedIndex = values.indexOf(keyColor).takeIf { it >= 0 } ?: 0,
                                    onSelectedIndexChange = { actions.onSetKeyColor(values[it]) },
                                )
                                AnimatedVisibility(visible = keyColor != 0) {
                                    Column {
                                        val styles = PaletteStyle.entries
                                        OverlayDropdownPreference(
                                            title = stringResource(R.string.settings_color_style),
                                            items = styles.map { it.name },
                                            startAction = {
                                                MiuixIcon(
                                                    Icons.Rounded.Style,
                                                    modifier = Modifier.padding(end = 6.dp),
                                                    contentDescription = stringResource(R.string.settings_color_style),
                                                    tint = colorScheme.onBackground,
                                                )
                                            },
                                            selectedIndex = styles.indexOf(colorStyle).coerceAtLeast(0),
                                            onSelectedIndexChange = { actions.onSetColorStyle(styles[it].name) },
                                        )
                                        val specs = ColorSpec.SpecVersion.entries
                                        OverlayDropdownPreference(
                                            title = stringResource(R.string.settings_color_spec),
                                            items = specs.map { it.name },
                                            startAction = {
                                                MiuixIcon(
                                                    Icons.Rounded.DesignServices,
                                                    modifier = Modifier.padding(end = 6.dp),
                                                    contentDescription = stringResource(R.string.settings_color_spec),
                                                    tint = colorScheme.onBackground,
                                                )
                                            },
                                            selectedIndex = specs.indexOf(colorSpec).coerceAtLeast(0),
                                            onSelectedIndexChange = { actions.onSetColorSpec(specs[it].name) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            SwitchPreference(
                                title = stringResource(R.string.settings_enable_blur),
                                summary = stringResource(R.string.settings_enable_blur_summary),
                                startAction = {
                                    MiuixIcon(
                                        Icons.Rounded.BlurOn,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = stringResource(R.string.settings_enable_blur),
                                        tint = colorScheme.onBackground,
                                    )
                                },
                                checked = state.blur,
                                onCheckedChange = actions.onSetBlur,
                            )
                        }
                        SwitchPreference(
                            title = stringResource(R.string.settings_floating_bottom_bar),
                            summary = stringResource(R.string.settings_floating_bottom_bar_summary),
                            startAction = {
                                MiuixIcon(
                                    Icons.Rounded.CallToAction,
                                    modifier = Modifier.padding(end = 6.dp),
                                    contentDescription = stringResource(R.string.settings_floating_bottom_bar),
                                    tint = colorScheme.onBackground,
                                )
                            },
                            checked = state.floating,
                            onCheckedChange = actions.onSetFloating,
                        )
                        AnimatedVisibility(visible = state.floating) {
                            Column {
                                val barModes = listOf(
                                    PrefConst.BOTTOM_BAR_MODE_ICONS,
                                    PrefConst.BOTTOM_BAR_MODE_LABELS,
                                )
                                OverlayDropdownPreference(
                                    title = stringResource(R.string.bottom_bar_mode_title),
                                    items = listOf(
                                        stringResource(R.string.bottom_bar_mode_icons),
                                        stringResource(R.string.bottom_bar_mode_labels),
                                    ),
                                    startAction = {
                                        MiuixIcon(
                                            Icons.Rounded.CallToAction,
                                            modifier = Modifier.padding(end = 6.dp),
                                            contentDescription = stringResource(R.string.bottom_bar_mode_title),
                                            tint = colorScheme.onBackground,
                                        )
                                    },
                                    selectedIndex = barModes.indexOf(state.barMode).coerceAtLeast(0),
                                    onSelectedIndexChange = { actions.onSetBarMode(barModes[it]) },
                                )
                            }
                        }
                        AnimatedVisibility(visible = state.floating && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            SwitchPreference(
                                title = stringResource(R.string.settings_enable_glass),
                                summary = stringResource(R.string.settings_enable_glass_summary),
                                startAction = {
                                    MiuixIcon(
                                        Icons.Rounded.WaterDrop,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = stringResource(R.string.settings_enable_glass),
                                        tint = colorScheme.onBackground,
                                    )
                                },
                                checked = state.glass,
                                onCheckedChange = actions.onSetGlass,
                            )
                        }
                    }
                }

                item {
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                            SwitchPreference(
                                title = stringResource(R.string.settings_enable_predictive_back),
                                summary = stringResource(R.string.settings_enable_predictive_back_summary),
                                startAction = {
                                    MiuixIcon(
                                        Icons.Rounded.MenuOpen,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = stringResource(R.string.settings_enable_predictive_back),
                                        tint = colorScheme.onBackground,
                                    )
                                },
                                checked = state.predictiveBack,
                                onCheckedChange = actions.onSetPredictiveBack,
                            )
                        }
                        SwitchPreference(
                            title = stringResource(R.string.settings_enable_swipe_dismiss),
                            summary = stringResource(R.string.settings_enable_swipe_dismiss_summary),
                            startAction = {
                                MiuixIcon(
                                    Icons.Rounded.Swipe,
                                    modifier = Modifier.padding(end = 6.dp),
                                    contentDescription = stringResource(R.string.settings_enable_swipe_dismiss),
                                    tint = colorScheme.onBackground,
                                )
                            },
                            checked = state.swipeDismiss,
                            onCheckedChange = actions.onSetSwipeDismiss,
                        )
                    }
                }

                item {
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth(),
                    ) {
                        ArrowPreference(
                            title = stringResource(R.string.settings_page_scale),
                            summary = stringResource(R.string.settings_page_scale_summary),
                            startAction = {
                                MiuixIcon(
                                    Icons.Rounded.AspectRatio,
                                    modifier = Modifier.padding(end = 6.dp),
                                    contentDescription = stringResource(R.string.settings_page_scale),
                                    tint = colorScheme.onBackground,
                                )
                            },
                            endActions = {
                                MiuixText(
                                    text = "${(sliderValue * 100).toInt()}%",
                                    color = colorScheme.onSurfaceVariantActions,
                                )
                            },
                            onClick = { showScaleDialog.value = !showScaleDialog.value },
                            holdDownState = showScaleDialog.value,
                            bottomAction = {
                                MiuixSlider(
                                    value = sliderValue,
                                    onValueChange = { sliderValue = it },
                                    onValueChangeFinished = { actions.onSetPageScale(sliderValue) },
                                    valueRange = 0.8f..1.1f,
                                    showKeyPoints = true,
                                    keyPoints = listOf(0.8f, 0.9f, 1f, 1.1f),
                                    magnetThreshold = 0.01f,
                                    hapticEffect = SliderDefaults.SliderHapticEffect.Step,
                                )
                            },
                        )
                    }
                }

                item {
                    Spacer(
                        Modifier.height(
                            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
                                    WindowInsets.captionBar.asPaddingValues().calculateBottomPadding() +
                                    28.dp
                        )
                    )
                }
            }
        }
    }
    ScaleDialog(
        show = showScaleDialog.value,
        onDismissRequest = { showScaleDialog.value = false },
        volumeState = { state.pageScale },
        onVolumeChange = { actions.onSetPageScale(it) },
    )
}

@Composable
private fun PageScaleCardMaterial(pageScale: Float, onSetPageScale: (Float) -> Unit) {
    var value by remember(pageScale) { mutableFloatStateOf(pageScale) }
    TonalCard(modifier = Modifier.padding(horizontal = 16.dp)) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.AspectRatio,
                    contentDescription = stringResource(R.string.settings_page_scale),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_page_scale),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_page_scale_summary),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = "${(value * 100).toInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Slider(
                value = value,
                onValueChange = { value = it },
                onValueChangeFinished = { onSetPageScale(value) },
                valueRange = 0.8f..1.1f,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@SuppressLint("ConfigurationScreenWidthHeight")
@Composable
private fun ThemePreviewCardMaterial(
    keyColor: Int,
    isDark: Boolean,
    isAmoled: Boolean = false,
    paletteStyle: PaletteStyle = PaletteStyle.TonalSpot,
    colorSpec: ColorSpec.SpecVersion = ColorSpec.SpecVersion.SPEC_2025,
    modifier: Modifier = Modifier,
) {
    val configuration = LocalConfiguration.current
    val screenRatio = configuration.screenWidthDp.toFloat() / configuration.screenHeightDp.toFloat()

    val colorScheme = rememberKernelSUColorScheme(
        seedColor = if (keyColor == 0) Color.Unspecified else Color(keyColor),
        isDark = isDark,
        isAmoled = isAmoled,
        paletteStyle = paletteStyle,
        colorSpec = colorSpec,
    )

    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .aspectRatio(screenRatio),
            color = colorScheme.surfaceContainer,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, color = colorScheme.outlineVariant),
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopStart,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 12.dp, top = 16.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurface,
                        )
                    }
                }

                BoxWithConstraints(modifier = Modifier.weight(1f)) {
                    val showInfoCard = maxHeight >= 72.dp
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TonalCard(
                            containerColor = colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp),
                            shape = RoundedCornerShape(8.dp),
                            content = { },
                        )
                        if (showInfoCard) {
                            TonalCard(
                                containerColor = colorScheme.surfaceBright,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                content = { },
                            )
                        }
                    }
                }

                Surface(
                    color = colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .height(40.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Home, null, tint = colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorButtonMaterial(
    color: Color,
    isSelected: Boolean,
    isDark: Boolean,
    isAmoled: Boolean = false,
    paletteStyle: PaletteStyle = PaletteStyle.TonalSpot,
    colorSpec: ColorSpec.SpecVersion = ColorSpec.SpecVersion.SPEC_2025,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val colorScheme = rememberKernelSUColorScheme(
        seedColor = color,
        isDark = isDark,
        isAmoled = isAmoled,
        paletteStyle = paletteStyle,
        colorSpec = colorSpec,
    )

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
            onClick()
        },
        shape = RoundedCornerShape(20.dp),
        color = colorScheme.surfaceContainer,
        modifier = Modifier.size(72.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(48.dp)) {
                drawArc(
                    color = colorScheme.primaryContainer,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                )
                drawArc(
                    color = colorScheme.tertiaryContainer,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = true,
                )
            }

            val scale by animateFloatAsState(targetValue = if (isSelected) 1.1f else 1.0f)
            Box(
                modifier = Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
                contentAlignment = Alignment.Center,
            ) {
                AnimatedVisibility(
                    visible = isSelected,
                    enter = fadeIn() + scaleIn(initialScale = 0.8f),
                    exit = fadeOut() + scaleOut(targetScale = 0.8f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .border(2.dp, colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(colorScheme.primary, CircleShape),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colorScheme.onPrimary,
                                modifier = Modifier.align(Alignment.Center).size(16.dp),
                            )
                        }
                    }
                }
                AnimatedVisibility(
                    visible = !isSelected,
                    enter = fadeIn() + scaleIn(initialScale = 0.8f),
                    exit = fadeOut() + scaleOut(targetScale = 0.8f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .background(colorScheme.primary, CircleShape),
                    )
                }
            }
        }
    }
}

@SuppressLint("ConfigurationScreenWidthHeight")
@Composable
private fun ThemePreviewCardMiuix(
    keyColor: Int,
    isDark: Boolean,
    miuixMonet: Boolean,
    enableFloatingBottomBar: Boolean,
    enableFloatingBottomBarBlur: Boolean,
    paletteStyle: PaletteStyle,
    colorSpec: ColorSpec.SpecVersion,
    modifier: Modifier = Modifier,
) {
    val configuration = LocalConfiguration.current
    val screenRatio = configuration.screenWidthDp.toFloat() / configuration.screenHeightDp.toFloat()

    // 预览用与真实主题相同的 Miuix ThemeController 计算配色：
    // Monet 开 → 强调色（未设置则壁纸），Monet 关 → Miuix 默认的白蓝 / 灰蓝；
    // 每张预览按自己的 isDark 独立计算，避免被当前页面主题同化。
    val context = LocalContext.current
    val effectiveStyle = if (keyColor == 0) PaletteStyle.TonalSpot else paletteStyle
    val effectiveSpec = if (keyColor == 0) ColorSpec.SpecVersion.Default else colorSpec
    val previewPaletteStyle = try {
        ThemePaletteStyle.valueOf(effectiveStyle.name)
    } catch (_: Exception) {
        ThemePaletteStyle.TonalSpot
    }
    val previewColorSpec =
        if (effectiveSpec.effectiveFor(effectiveStyle) == ColorSpec.SpecVersion.SPEC_2025) {
            ThemeColorSpec.Spec2025
        } else {
            ThemeColorSpec.Spec2021
        }
    val previewKeyColor: Color? = when {
        !miuixMonet -> null
        keyColor != 0 -> Color(keyColor)
        else ->
            if (isDark) dynamicDarkColorScheme(context).primary
            else dynamicLightColorScheme(context).primary
    }
    val previewController = ThemeController(
        colorSchemeMode = if (miuixMonet) {
            if (isDark) ColorSchemeMode.MonetDark else ColorSchemeMode.MonetLight
        } else {
            if (isDark) ColorSchemeMode.Dark else ColorSchemeMode.Light
        },
        keyColor = previewKeyColor,
        isDark = isDark,
        paletteStyle = previewPaletteStyle,
        colorSpec = previewColorSpec,
    )
    val ps = previewController.currentColors()

    val bgColor = ps.background
    val textColor = ps.onSurface
    val accentCardColor = ps.secondaryContainer
    val cardColor = ps.surfaceContainerHighest
    val navBarColor = ps.surfaceContainer
    val iconColor = ps.primary
    val navSelectedColor = ps.onSurfaceContainer
    val navUnselectedColor = ps.onSurfaceContainer.copy(alpha = 0.5f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .aspectRatio(screenRatio)
                .clip(RoundedCornerShape(20.dp))
                .background(bgColor)
                .border(1.dp, ps.outline, RoundedCornerShape(20.dp)),
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .fillMaxWidth()
                        .padding(start = 12.dp, top = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiuixText(
                        text = stringResource(R.string.app_name),
                        fontSize = 12.sp,
                        color = textColor,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(45.dp)
                        .padding(horizontal = 8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(accentCardColor),
                )

                BoxWithConstraints(modifier = Modifier.weight(1f)) {
                    val smallCardHeight = 12.dp
                    val smallCardCount = when {
                        maxHeight >= 96.dp -> 2
                        maxHeight >= 72.dp -> 1
                        else -> 0
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(cardColor),
                        )
                        repeat(smallCardCount) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(smallCardHeight)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(cardColor),
                            )
                        }
                    }
                }
            }

            if (enableFloatingBottomBar) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (enableFloatingBottomBarBlur) navBarColor.copy(alpha = 0.5f)
                                else navBarColor
                            )
                            .border(0.5.dp, textColor.copy(alpha = 0.1f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(5) {
                            Box(
                                modifier = Modifier
                                    .size(13.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (it == 0) iconColor else textColor),
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(textColor.copy(alpha = 0.1f)),
                    )
                    Row(
                        modifier = Modifier
                            .height(36.dp)
                            .fillMaxWidth()
                            .background(navBarColor)
                            .padding(top = 2.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(5) {
                            Box(
                                modifier = Modifier
                                    .size(15.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (it == 0) navSelectedColor else navUnselectedColor),
                            )
                        }
                    }
                }
            }
        }
    }
}

