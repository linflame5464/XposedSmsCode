package com.linflame.xposedsmscode.ui.screen.theme

import android.annotation.SuppressLint
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.filled.Brightness1
import androidx.compose.material.icons.filled.Brightness3
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Brightness7
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DesignServices
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.ViewCarousel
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.R
import kotlin.math.roundToInt
import com.linflame.xposedsmscode.ui.component.bottombar.useNavigationRail
import com.linflame.xposedsmscode.ui.component.material.ExpressiveScaffold
import com.linflame.xposedsmscode.ui.component.material.ExpressiveToggleButton
import com.linflame.xposedsmscode.ui.component.material.SegmentedColumn
import com.linflame.xposedsmscode.ui.component.material.SegmentedDropdownItem
import com.linflame.xposedsmscode.ui.component.material.SegmentedSwitchItem
import com.linflame.xposedsmscode.ui.component.material.TonalCard
import com.linflame.xposedsmscode.ui.component.material.TopBarBackButton
import com.linflame.xposedsmscode.ui.component.material.expressiveTopAppBarColors
import com.linflame.xposedsmscode.ui.theme.ColorButtonPalette
import com.linflame.xposedsmscode.ui.theme.ColorMode
import com.linflame.xposedsmscode.ui.theme.PaletteStyle
import com.linflame.xposedsmscode.ui.theme.computeColorButtonPalette
import com.linflame.xposedsmscode.ui.theme.keyColorOptions
import com.linflame.xposedsmscode.ui.theme.rememberKernelSUColorScheme
import com.linflame.xposedsmscode.ui.theme.resolveDefaultSeedColor
import com.linflame.xposedsmscode.ui.theme.toColorButtonPalette
import com.materialkolor.dynamiccolor.ColorSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

@Composable
internal fun ThemeScreenMaterial(
    state: ThemeUiState,
    actions: ThemeActions,
) {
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
    val context = LocalContext.current

    ExpressiveScaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                navigationIcon = {
                    TopBarBackButton(onClick = actions.onBack)
                },
                title = { Text(stringResource(R.string.settings_theme)) },
                colors = expressiveTopAppBarColors(),
                windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                scrollBehavior = scrollBehavior
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    ) { paddingValues ->
        val navBars = WindowInsets.navigationBars.asPaddingValues()
        val captionBar = WindowInsets.captionBar.asPaddingValues()
        val isDark = currentColorMode.isDark || currentColorMode.isSystem && isSystemInDarkTheme()
        val isAmoled = currentColorMode.isAmoled
        val defaultSeed = remember(context, isDark) { resolveDefaultSeedColor(context, isDark) }
        var swatches by remember { mutableStateOf<Map<Int, ColorButtonPalette>>(emptyMap()) }

        LaunchedEffect(defaultSeed, isDark, isAmoled, colorStyle, colorSpec) {
            swatches = withContext(Dispatchers.Default) {
                coroutineScope {
                    val seeds = ArrayList<Pair<Int, Color>>(keyColorOptions.size + 1).apply {
                        add(0 to defaultSeed)
                        keyColorOptions.forEach { add(it to Color(it)) }
                    }
                    seeds.map { (key, seed) ->
                        async {
                            key to computeColorButtonPalette(
                                seedColor = seed,
                                isDark = isDark,
                                isAmoled = isAmoled,
                                paletteStyle = colorStyle,
                                colorSpec = colorSpec,
                            )
                        }
                    }.awaitAll().toMap()
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            verticalArrangement = Arrangement.spacedBy(13.dp)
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    item(key = 0) {
                        ColorButtonMaterial(
                            palette = swatches[0],
                            isSelected = keyColor == 0,
                            onClick = {
                                actions.onSetKeyColor(0)
                            }
                        )
                    }

                    items(keyColorOptions, key = { it }) { color ->
                        ColorButtonMaterial(
                            palette = swatches[color],
                            isSelected = keyColor == color,
                            onClick = {
                                actions.onSetKeyColor(color)
                            }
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
                        val isCmf = colorStyle == PaletteStyle.Cmf
                        val specs = if (isCmf) listOf(ColorSpec.SpecVersion.SPEC_2026)
                        else ColorSpec.SpecVersion.entries.filter { it != ColorSpec.SpecVersion.SPEC_2026 }
                        SegmentedDropdownItem(
                            icon = Icons.Rounded.DesignServices,
                            title = stringResource(R.string.settings_color_spec),
                            items = specs.map { it.name },
                            selectedIndex = specs.indexOf(colorSpec).coerceAtLeast(0),
                            enabled = !isCmf,
                            onItemSelected = { actions.onSetColorSpec(specs[it].name) },
                        )
                    }
                }
            }

            item {
                SegmentedColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
                    item(visible = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        SegmentedSwitchItem(
                            icon = Icons.AutoMirrored.Rounded.MenuOpen,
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
                    item {
                        SegmentedDropdownItem(
                            icon = Icons.Rounded.ViewCarousel,
                            title = stringResource(R.string.settings_pager_gesture_mode),
                            items = listOf(
                                stringResource(R.string.settings_pager_gesture_native),
                                stringResource(R.string.settings_pager_gesture_cross_axis),
                            ),
                            selectedIndex = state.pagerInterceptionMode,
                            onItemSelected = actions.onSetPagerInterceptionMode,
                        )
                    }
                }
            }

            item {
                PageScaleCardMaterial(state.pageScale, actions.onSetPageScale)
            }

            item {
                Spacer(modifier = Modifier.height(16.dp + navBars.calculateBottomPadding() + captionBar.calculateBottomPadding()))
            }
        }
    }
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
                    text = "${(value * 100).roundToInt()}%",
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

    val useRail = useNavigationRail(enableFloatingBottomBar = false)
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .aspectRatio(screenRatio),
            color = colorScheme.surfaceContainer,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, color = colorScheme.outlineVariant)
        ) {
            val content: @Composable ColumnScope.() -> Unit = {
                // top bar
                Box(
                    modifier = Modifier
                        .height(if (useRail) 36.dp else 48.dp)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopStart
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 12.dp, top = if (useRail) 8.dp else 16.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(id = R.string.app_name),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurface
                        )
                    }
                }

                BoxWithConstraints(modifier = Modifier.weight(1f)) {
                    val showInfoCard = maxHeight >= 72.dp
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TonalCard(
                            containerColor = colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp),
                            shape = RoundedCornerShape(8.dp),
                            content = { }
                        )
                        if (showInfoCard) {
                            TonalCard(
                                containerColor = colorScheme.surfaceBright,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                content = { }
                            )
                        }
                    }
                }
            }

            if (useRail) {
                Row {
                    Surface(
                        color = colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(36.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.Home, null, tint = colorScheme.primary)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) { content() }
                }
            } else {
                Column {
                    content()

                    // bottom bar
                    Surface(
                        color = colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .height(40.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Filled.Home, null, tint = colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorButtonMaterial(
    palette: ColorButtonPalette?,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val resolvedPalette = palette ?: if (isSelected) {
        MaterialTheme.colorScheme.toColorButtonPalette()
    } else {
        null
    }
    val containerColor = resolvedPalette?.surfaceContainer ?: MaterialTheme.colorScheme.surfaceContainer
    val contentAlphaState = animateFloatAsState(targetValue = if (resolvedPalette != null) 1f else 0f)
    val selectedProgressState = animateFloatAsState(targetValue = if (isSelected) 1f else 0f)
    val showCheck by remember { derivedStateOf { selectedProgressState.value > 0f } }

    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(containerColor)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val colors = resolvedPalette ?: return@Canvas
            val alpha = contentAlphaState.value
            if (alpha <= 0f) return@Canvas

            val arcSize = 48.dp.toPx()
            val arcOffset = Offset((size.width - arcSize) / 2f, (size.height - arcSize) / 2f)
            val arcDim = Size(arcSize, arcSize)
            drawArc(
                color = colors.primaryContainer,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = arcOffset,
                size = arcDim,
                alpha = alpha,
            )
            drawArc(
                color = colors.tertiaryContainer,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = arcOffset,
                size = arcDim,
                alpha = alpha,
            )

            val progress = selectedProgressState.value.coerceIn(0f, 1f)
            val outerScale = 1f + 0.1f * progress

            val unselectedAlpha = (1f - progress) * alpha
            if (unselectedAlpha > 0f) {
                val unselectedScale = outerScale * (0.8f + 0.2f * (1f - progress))
                drawCircle(
                    color = colors.primary,
                    radius = 10.dp.toPx() * unselectedScale,
                    alpha = unselectedAlpha,
                )
            }

            val selectedAlpha = progress * alpha
            if (selectedAlpha > 0f) {
                val selectedScale = outerScale * (0.8f + 0.2f * progress)
                drawCircle(
                    color = colors.primary,
                    radius = 27.dp.toPx() * selectedScale,
                    style = Stroke(width = 2.dp.toPx() * selectedScale),
                    alpha = selectedAlpha,
                )
                drawCircle(
                    color = colors.primary,
                    radius = 12.dp.toPx() * selectedScale,
                    alpha = selectedAlpha,
                )
            }
        }

        if (resolvedPalette != null && showCheck) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = resolvedPalette.onPrimary,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer {
                        val progress = selectedProgressState.value.coerceIn(0f, 1f)
                        val s = (1f + 0.1f * progress) * (0.8f + 0.2f * progress)
                        scaleX = s
                        scaleY = s
                        alpha = progress * contentAlphaState.value
                    }
            )
        }
    }
}
