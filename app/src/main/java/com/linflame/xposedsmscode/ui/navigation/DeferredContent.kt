package com.linflame.xposedsmscode.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope

// Standalone activities don't have a navigation transition.
internal val LocalPageReady = compositionLocalOf { true }

/** Keep the actual scaffold mounted. Only the expensive content waits for the transition. */
@Composable
internal fun DeferredDestination(content: @Composable () -> Unit) {
    var ready by rememberSaveable { mutableStateOf(false) }
    if (!ready) {
        val running = LocalNavTransitionScope.current.isRunning
        LaunchedEffect(running) {
            if (!running) {
                withFrameNanos { }
                ready = true
            }
        }
    }
    CompositionLocalProvider(LocalPageReady provides ready, content = content)
}
