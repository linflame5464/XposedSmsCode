package com.linflame.xposedsmscode.ui.screen.theme

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.R
import kotlin.math.roundToInt
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.ui.component.bottombar.shouldShowSplitPane
import com.linflame.xposedsmscode.ui.component.miuix.ScaleDialog
import com.linflame.xposedsmscode.ui.theme.AppSettings
import com.linflame.xposedsmscode.ui.theme.ColorMode
import com.linflame.xposedsmscode.ui.theme.LocalEnableBlur
import com.linflame.xposedsmscode.ui.theme.PaletteStyle
import com.linflame.xposedsmscode.ui.theme.keyColorOptions
import com.linflame.xposedsmscode.ui.theme.rememberMiuixThemeController
import com.linflame.xposedsmscode.ui.theme.withPureBlackBackground
import com.linflame.xposedsmscode.ui.util.LocalPageBackdrop
import com.linflame.xposedsmscode.ui.util.overScrollTopAppBar
import com.linflame.xposedsmscode.ui.util.rememberBlurBackdrop
import com.materialkolor.dynamiccolor.ColorSpec
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.textStyles
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun ThemeScreenMiuix(
    state: ThemeUiState,
    actions: ThemeActions,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlurState = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlurState)
    val wide = shouldShowSplitPane()

    Scaffold(
        topBar = {
            GlassTopAppBar(
                backdrop = backdrop,
                progressiveBlur = true,
                expandable = !wide,
                title = stringResource(R.string.settings_theme),
                navigationIcon = {
                    GlassIconButton(
                        onClick = actions.onBack
                    ) {
                        val layoutDirection = LocalLayoutDirection.current
                        Icon(
                            modifier = Modifier.size(28.dp).graphicsLayer {
                                if (layoutDirection == LayoutDirection.Rtl) scaleX = -1f
                            },
                            imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                            contentDescription = null,
                            tint = colorScheme.onBackground
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        popupHost = { },
        contentWindowInsets = WindowInsets.systemBars.add(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        val showScaleDialog = rememberSaveable { mutableStateOf(false) }

        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxHeight()
                    .scrollEndHaptic()
                    .overScrollTopAppBar(scrollBehavior)
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = innerPadding,
                overscrollEffect = null,
            ) {
                item(key = "themePreviews") {
                    ThemeModePreviews(state, wide, actions.onSetColorMode)
                }
                item(key = "themePreferences") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    ) {
                        FollowSystemSetting(state.appSettings.colorMode, actions.onSetColorMode)
                        SwitchPreference(
                            title = stringResource(id = R.string.settings_monet),
                            checked = state.monet,
                            onCheckedChange = {
                                actions.onSetMonet(it)
                            }
                        )

                        AnimatedVisibility(
                            visible = state.monet
                        ) {
                            Column {
                                val colorItems = listOf(
                                    stringResource(id = R.string.settings_key_color_default),
                                    stringResource(id = R.string.color_red),
                                    stringResource(id = R.string.color_pink),
                                    stringResource(id = R.string.color_purple),
                                    stringResource(id = R.string.color_deep_purple),
                                    stringResource(id = R.string.color_indigo),
                                    stringResource(id = R.string.color_blue),
                                    stringResource(id = R.string.color_cyan),
                                    stringResource(id = R.string.color_teal),
                                    stringResource(id = R.string.color_green),
                                    stringResource(id = R.string.color_yellow),
                                    stringResource(id = R.string.color_amber),
                                    stringResource(id = R.string.color_orange),
                                    stringResource(id = R.string.color_brown),
                                    stringResource(id = R.string.color_blue_grey),
                                    stringResource(id = R.string.color_sakura),
                                )
                                val colorValues = listOf(0) + keyColorOptions
                                GlassDropdownPreference(
                                    backdrop = LocalPageBackdrop.current,
                                    title = stringResource(id = R.string.settings_key_color),
                                    items = colorItems,
                                    selectedIndex = colorValues.indexOf(state.appSettings.keyColor).takeIf { it >= 0 } ?: 0,
                                    onSelectedIndexChange = { index ->
                                        actions.onSetKeyColor(colorValues[index])
                                    }
                                )

                                val styles = PaletteStyle.entries
                                GlassDropdownPreference(
                                    backdrop = LocalPageBackdrop.current,
                                    title = stringResource(R.string.settings_color_style),
                                    items = styles.map { it.name },
                                    selectedIndex = state.appSettings.paletteStyle.ordinal,
                                    onSelectedIndexChange = { index ->
                                        actions.onSetColorStyle(styles[index].name)
                                    },
                                )

                                val isCmf = state.appSettings.paletteStyle == PaletteStyle.Cmf
                                val specs = if (isCmf) listOf(ColorSpec.SpecVersion.SPEC_2026)
                                else ColorSpec.SpecVersion.entries.filter { it != ColorSpec.SpecVersion.SPEC_2026 }
                                GlassDropdownPreference(
                                    backdrop = LocalPageBackdrop.current,
                                    title = stringResource(R.string.settings_color_spec),
                                    items = specs.map { it.name },
                                    selectedIndex = specs.indexOf(state.appSettings.colorSpec).coerceAtLeast(0),
                                    enabled = !isCmf,
                                    onSelectedIndexChange = { index ->
                                        actions.onSetColorSpec(specs[index].name)
                                    },
                                )
                                SwitchPreference(
                                    title = stringResource(R.string.settings_theme_pure_black),
                                    summary = stringResource(R.string.settings_theme_pure_black_summary),
                                    checked = state.appSettings.miuixPureBlack,
                                    onCheckedChange = actions.onSetMiuixPureBlack,
                                )
                            }
                        }
                    }
                }
                item(key = "interface") {
                    ThemeSettingsGroup(R.string.settings_theme_group_interface) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            SwitchPreference(
                                title = stringResource(id = R.string.settings_enable_blur),
                                summary = stringResource(id = R.string.settings_enable_blur_summary),
                                checked = state.blur,
                                onCheckedChange = actions.onSetBlur,
                            )
                        }
                        var sliderValue by remember(state.pageScale) { mutableFloatStateOf(state.pageScale) }
                        ArrowPreference(
                            title = stringResource(id = R.string.settings_page_scale),
                            summary = stringResource(id = R.string.settings_page_scale_summary),
                            endActions = {
                                Text(
                                    text = "${(sliderValue * 100).roundToInt()}%",
                                    color = colorScheme.onSurfaceVariantActions,
                                    fontSize = textStyles.body2.fontSize,
                                )
                            },
                            onClick = { showScaleDialog.value = true },
                            holdDownState = showScaleDialog.value,
                            bottomAction = {
                                Slider(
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
                item(key = "navigation") {
                    ThemeSettingsGroup(R.string.settings_theme_group_navigation) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val bottomBarStyles = listOf(stringResource(R.string.settings_key_color_default), "iOS")
                            val bottomBarStyle = if (state.floating) 1 else 0
                            GlassDropdownPreference(
                                backdrop = LocalPageBackdrop.current,
                                title = stringResource(R.string.settings_floating_bottom_bar),
                                items = bottomBarStyles,
                                selectedIndex = bottomBarStyle,
                                onSelectedIndexChange = { actions.onSetFloating(it == 1) },
                            )
                            AnimatedVisibility(visible = state.floating) {
                                Column {
                                    val modes = listOf(PrefConst.BOTTOM_BAR_MODE_ICONS, PrefConst.BOTTOM_BAR_MODE_LABELS)
                                    GlassDropdownPreference(
                                        backdrop = LocalPageBackdrop.current,
                                        title = stringResource(R.string.bottom_bar_mode_title),
                                        items = listOf(
                                            stringResource(R.string.bottom_bar_mode_icons),
                                            stringResource(R.string.bottom_bar_mode_labels),
                                        ),
                                        selectedIndex = modes.indexOf(state.barMode).coerceAtLeast(0),
                                        onSelectedIndexChange = { actions.onSetBarMode(modes[it]) },
                                    )
                                    SwitchPreference(
                                        title = stringResource(R.string.settings_enable_glass),
                                        summary = stringResource(R.string.settings_enable_glass_summary),
                                        checked = state.glass,
                                        onCheckedChange = actions.onSetGlass,
                                    )
                                }
                            }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                            SwitchPreference(
                                title = stringResource(id = R.string.settings_enable_predictive_back),
                                summary = stringResource(id = R.string.settings_enable_predictive_back_summary),
                                checked = state.predictiveBack,
                                onCheckedChange = actions.onSetPredictiveBack,
                            )
                        }
                        SwitchPreference(
                            title = stringResource(id = R.string.settings_enable_swipe_dismiss),
                            summary = stringResource(id = R.string.settings_enable_swipe_dismiss_summary),
                            checked = state.swipeDismiss,
                            onCheckedChange = actions.onSetSwipeDismiss,
                        )
                        GlassDropdownPreference(
                            backdrop = LocalPageBackdrop.current,
                            title = stringResource(id = R.string.settings_pager_gesture_mode),
                            items = listOf(
                                stringResource(id = R.string.settings_pager_gesture_native),
                                stringResource(id = R.string.settings_pager_gesture_cross_axis),
                            ),
                            selectedIndex = state.pagerInterceptionMode,
                            onSelectedIndexChange = actions.onSetPagerInterceptionMode,
                        )
                    }
                }
                item {
                    Spacer(
                        Modifier.height(
                            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
                                    WindowInsets.captionBar.asPaddingValues().calculateBottomPadding() +
                                    12.dp
                        )
                    )
                }
            }
        }
        ScaleDialog(
            show = showScaleDialog.value,
            onDismissRequest = { showScaleDialog.value = false },
            volumeState = { state.pageScale },
            onVolumeChange = actions.onSetPageScale,
        )
    }
}

@Composable
private fun ThemeModePreviews(state: ThemeUiState, wide: Boolean, onSetColorMode: (ColorMode) -> Unit) {
    val isDark = state.appSettings.colorMode.usesDarkColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 12.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ThemeModePreview(
            title = stringResource(R.string.settings_theme_mode_light),
            dark = false,
            wide = wide,
            colors = previewMonetColors(state, dark = false),
            selected = !isDark,
            onClick = { onSetColorMode(ColorMode.LIGHT) },
            modifier = Modifier.weight(1f),
        )
        ThemeModePreview(
            title = stringResource(R.string.settings_theme_mode_dark),
            dark = true,
            wide = wide,
            colors = previewMonetColors(state, dark = true),
            selected = isDark,
            onClick = { onSetColorMode(ColorMode.DARK) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun FollowSystemSetting(mode: ColorMode, onSetColorMode: (ColorMode) -> Unit) {
    val isDark = mode.usesDarkColors()
    SwitchPreference(
        title = stringResource(R.string.settings_theme_mode_system),
        checked = mode.isSystem,
        onCheckedChange = { followSystem ->
            val nextMode = if (followSystem) ColorMode.SYSTEM else if (isDark) ColorMode.DARK else ColorMode.LIGHT
            onSetColorMode(nextMode)
        },
    )
}

@Composable
private fun ColorMode.usesDarkColors(): Boolean = isDark || (isSystem && isSystemInDarkTheme())

@Composable
private fun previewMonetColors(state: ThemeUiState, dark: Boolean): Colors? {
    if (!state.monet) return null
    val settings = AppSettings(
        colorMode = if (dark) ColorMode.MONET_DARK else ColorMode.MONET_LIGHT,
        keyColor = state.appSettings.keyColor,
        paletteStyle = state.appSettings.paletteStyle,
        colorSpec = state.appSettings.colorSpec,
    )
    val colors = rememberMiuixThemeController(settings, darkTheme = dark).currentColors()
    return if (dark && state.appSettings.miuixPureBlack) {
        remember(colors) { colors.withPureBlackBackground() }
    } else {
        colors
    }
}

@Composable
private fun ThemeModePreview(
    title: String,
    dark: Boolean,
    wide: Boolean,
    colors: Colors?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = colorScheme.primary
    Card(
        modifier = modifier.selectable(
            selected = selected,
            interactionSource = null,
            indication = null,
            role = Role.RadioButton,
            onClick = onClick,
        ),
        cornerRadius = 26.dp,
        insideMargin = PaddingValues(bottom = 6.dp),
        colors = CardDefaults.defaultColors(color = Color.Transparent),
    ) {
        ThemeModeIllustration(
            dark = dark,
            wide = wide,
            colors = colors,
            modifier = Modifier
                .fillMaxWidth()
                .squircleBorder(3.dp, if (selected) accent else Color.Transparent, 26.dp)
                .padding(6.dp),
        )
        Text(
            text = title,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            color = if (selected) accent else colorScheme.onSurfaceSecondary,
            style = textStyles.body2,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ThemeModeIllustration(dark: Boolean, wide: Boolean, colors: Colors?, modifier: Modifier = Modifier) {
    val gradient = remember { Brush.verticalGradient(listOf(Color(0xFF406EFF), Color(0xFF55B9FA))) }
    val panelColor = if (dark) Color.Black.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.2f)
    val lineColor = if (dark) Color.White.copy(alpha = 0.35f) else Color(0xFF285ABC).copy(alpha = 0.6f)
    Canvas(
        modifier = modifier
            .aspectRatio(if (wide) 2f else 1f)
            .squircleClip(20.dp),
    ) {
        if (colors == null) drawRect(brush = gradient) else drawRect(color = colors.background)

        val illustrationWidth = size.width * if (wide) 0.7f else 1f
        val start = (size.width - illustrationWidth) / 2f
        val unitX = illustrationWidth / 680f
        val unitY = size.height / 680f
        val cornerUnit = minOf(unitX, unitY)
        repeat(2) { panel ->
            val top = 148f + 208f * panel
            val containerColor = if (panel == 0) colors?.secondaryContainerVariant else colors?.surfaceContainer
            val contentColor = if (panel == 0) colors?.onSecondaryContainerVariant else colors?.onSurfaceContainer
            drawRoundRect(
                color = containerColor ?: panelColor,
                topLeft = Offset(start + 48f * unitX, top * unitY),
                size = Size(584f * unitX, 176f * unitY),
                cornerRadius = CornerRadius(44f * cornerUnit),
            )
            repeat(2) { line ->
                drawRoundRect(
                    color = contentColor ?: lineColor,
                    topLeft = Offset(start + 112f * unitX, (top + 52f + 48f * line) * unitY),
                    size = Size((if (line == 0) 460f else 312f) * unitX, 24f * unitY),
                    cornerRadius = CornerRadius(12f * cornerUnit),
                )
            }
        }
    }
}

@Composable
private fun ThemeSettingsGroup(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    Column {
        SmallTitle(text = stringResource(title))
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 6.dp),
            content = content,
        )
    }
}
