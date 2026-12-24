package com.linflame.xposedsmscode.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import com.linflame.xposedsmscode.ui.component.bottombar.miuixPageHorizontalInsets
import com.linflame.xposedsmscode.ui.navigation.LocalPageEntry
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator as MiuixLinearProgressIndicator

/** Anchor progress to the measured title bar, not the first scrollable row. */
@Composable
internal fun pageTopBar(
    busy: Boolean,
    enabled: Boolean = true,
    titleBar: @Composable () -> Unit,
): @Composable () -> Unit {
    if (!enabled) return titleBar
    return {
        Box {
            titleBar()
            PageProgressBar(busy, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
internal fun PageProgressBar(busy: Boolean, modifier: Modifier = Modifier) {
    val initiallyBusy = remember { busy }
    AnimatedVisibility(
        visible = LocalPageEntry.current.showProgress(busy, initiallyBusy),
        modifier = modifier,
        enter = EnterTransition.None,
        exit = fadeOut(tween(100)),
    ) {
        val miuix = LocalUiMode.current == UiMode.Miuix
        val insets = if (miuix) miuixPageHorizontalInsets() else WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
        val label = stringResource(R.string.page_loading)
        val bar = Modifier
            .windowInsetsPadding(insets)
            .padding(horizontal = if (miuix) 12.dp else 16.dp)
            .fillMaxWidth()
            .height(3.dp)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            }
        if (miuix) MiuixLinearProgressIndicator(modifier = bar) else LinearProgressIndicator(modifier = bar)
    }
}

/** Only initial reads and deferred destinations hide rows. Background work keeps them mounted. */
@Composable
internal fun PageBody(
    loading: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val waiting = !LocalPageEntry.current.contentReady || loading
    // Pages already populated on their first frame don't need another layout around the list.
    val initiallyDeferred = remember { waiting }
    Box(modifier.fillMaxSize()) {
        if (initiallyDeferred) {
            PageReveal(visible = !waiting, content = content)
        } else if (!waiting) {
            content()
        }
    }
}

/** Fade the first rows and their index, without changing size or keeping a layer while scrolling. */
@Composable
internal fun PageReveal(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var pending by remember { mutableStateOf(!visible) }
    if (!visible) return
    val fade = if (pending) {
        val opacity = remember { Animatable(0f) }
        LaunchedEffect(opacity) {
            opacity.animateTo(1f, tween(110, easing = LinearOutSlowInEasing))
            pending = false
        }
        Modifier.graphicsLayer { alpha = opacity.value }
    } else Modifier
    Box(modifier.then(fade)) { content() }
}
