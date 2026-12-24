package com.linflame.xposedsmscode.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope
import top.yukonga.miuix.kmp.nav.core.NavEntryBuilder
import top.yukonga.miuix.kmp.nav.transition.NavRole
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection

// Only expensive lists wait for the slide. Navigation alone is not a loading operation.
internal enum class PageEntry {
    Deferred, Settled;

    val contentReady: Boolean get() = this == Settled

    // Keep a real first read visible until the rows can replace it, even on a fast device.
    fun showProgress(busy: Boolean, initiallyBusy: Boolean): Boolean = busy || (initiallyBusy && !contentReady)
}

internal val Route.initialPageEntry: PageEntry
    get() = when (this) {
        Route.Main, Route.Notifications, Route.Theme, Route.RecordCleanup,
        Route.WebDav, Route.Sponsor, Route.About -> PageEntry.Settled
        Route.Rules, Route.Records, Route.AppBlock, Route.SimCards -> PageEntry.Deferred
    }

// Standalone activities don't have an in-app transition, but can still report real work.
internal val LocalPageEntry = compositionLocalOf { PageEntry.Settled }

internal inline fun <reified T : Route> NavEntryBuilder.page(
    swipeDismiss: NavSwipeDirection,
    noinline content: @Composable () -> Unit,
) {
    entry<T>(swipeDismiss = swipeDismiss) { route ->
        PageDestination(route.initialPageEntry, content)
    }
}

// On the first frame the incoming entry can exist before NavDisplay starts its animation.
// Recheck after the buffer frame, including when a new gesture interrupts the previous one.
internal suspend fun awaitPageSettled(atRest: () -> Boolean) {
    do {
        snapshotFlow(atRest).first { it }
        withFrameNanos { }
    } while (!atRest())
}

/** Entry is one-shot: an outgoing gesture or returning to an existing page must not replay it. */
@Composable
internal fun PageDestination(initial: PageEntry, content: @Composable () -> Unit) {
    if (initial == PageEntry.Settled) {
        content()
        return
    }
    var settled by rememberSaveable { mutableStateOf(false) }
    if (!settled) {
        val transition = LocalNavTransitionScope.current
        LaunchedEffect(transition) {
            awaitPageSettled { !transition.isRunning && transition.role == NavRole.Top }
            settled = true
        }
    }
    val entry = if (settled) PageEntry.Settled else initial
    CompositionLocalProvider(LocalPageEntry provides entry, content = content)
}
