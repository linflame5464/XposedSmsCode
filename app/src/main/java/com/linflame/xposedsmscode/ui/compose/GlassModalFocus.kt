package com.linflame.xposedsmscode.ui.compose

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import com.linflame.xposedsmscode.ui.util.LocalPageBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialog

private val LocalGlassModalFocus = staticCompositionLocalOf<GlassModalFocusState?> { null }

private class GlassModalPanel(private val initialFocus: FocusRequester) {
    val group = FocusRequester()
    private var hasSavedFocus = false

    fun saveFocus() {
        hasSavedFocus = group.saveFocusedChild()
    }

    fun requestFocus(): Boolean {
        val restored = hasSavedFocus && group.restoreFocusedChild()
        hasSavedFocus = false
        return restored || initialFocus.requestFocus()
    }
}

private class GlassModalFocusState {
    val page = FocusRequester()
    private val panels = mutableStateListOf<GlassModalPanel>()
    val activePanel: GlassModalPanel? get() = panels.lastOrNull()
    var hasSavedFocus by mutableStateOf(false)
        private set

    fun attach(panel: GlassModalPanel) {
        val previousPanel = activePanel
        if (previousPanel != null) {
            previousPanel.saveFocus()
        } else if (!hasSavedFocus) {
            hasSavedFocus = page.saveFocusedChild()
        }
        panels.add(panel)
    }

    fun detach(panel: GlassModalPanel) {
        panels.remove(panel)
    }

    fun restorePageFocus() {
        if (panels.isNotEmpty() || !hasSavedFocus) return
        hasSavedFocus = false
        page.restoreFocusedChild()
    }
}

@Composable
internal fun GlassModalFocusHost(
    content: @Composable () -> Unit,
) {
    val state = remember { GlassModalFocusState() }
    val shouldRestore = state.activePanel == null && state.hasSavedFocus
    LaunchedEffect(shouldRestore) {
        if (shouldRestore) {
            // Let the closing panel detach and any replacement panel register first.
            withFrameNanos { }
            state.restorePageFocus()
        }
    }
    Box(
        modifier = Modifier
            .focusRequester(state.page)
            .focusProperties {
                onEnter = { if (state.activePanel != null) cancelFocusChange() }
            }
            .focusGroup(),
        propagateMinConstraints = true,
    ) {
        CompositionLocalProvider(LocalGlassModalFocus provides state, content = content)
    }
}

@Composable
internal fun ModalGlassDialog(
    show: Boolean,
    initialFocus: FocusRequester,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    firstFocus: FocusRequester = initialFocus,
    lastFocus: FocusRequester = initialFocus,
    content: @Composable () -> Unit,
) {
    val state = LocalGlassModalFocus.current
    val panel = remember(initialFocus) { GlassModalPanel(initialFocus) }
    val isActive = { state == null || state.activePanel === panel }
    GlassDialog(
        backdrop = LocalPageBackdrop.current,
        renderInRootScaffold = true,
        show = show,
        modifier = modifier
            .focusRequester(panel.group)
            .focusProperties {
                onExit = {
                    if (isActive()) {
                        val wrapTo = when (requestedFocusDirection) {
                            FocusDirection.Next -> firstFocus
                            FocusDirection.Previous -> lastFocus
                            else -> null
                        }
                        if (wrapTo?.requestFocus() != true) cancelFocusChange()
                    }
                }
                onEnter = { if (!isActive()) cancelFocusChange() }
            }
            .focusGroup(),
        onDismissRequest = { if (show && isActive()) onDismissRequest() },
    ) {
        // GlassDialog keeps its panel and scrim mounted until its exit animation finishes.
        DisposableEffect(state, panel) {
            state?.attach(panel)
            onDispose { state?.detach(panel) }
        }
        val active = isActive()
        val focusManager = LocalFocusManager.current
        LaunchedEffect(active, panel) {
            if (active && isActive() && !panel.requestFocus()) {
                focusManager.clearFocus(force = true)
                panel.requestFocus()
            }
        }
        CompositionLocalProvider(LocalGlassModalFocus provides state, content = content)
    }
}
