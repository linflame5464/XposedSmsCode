package com.linflame.xposedsmscode.ui.record.compose

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.ui.compose.StyledActivity
import com.linflame.xposedsmscode.ui.compose.rememberPreferenceRevision
import com.linflame.xposedsmscode.ui.navigation.Route
import com.linflame.xposedsmscode.ui.navigation.page
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection

class ComposeCodeRecordActivity : StyledActivity() {
    private var navigateToCleanup: (() -> Unit)? = null

    fun openCleanup(): Boolean {
        val action = navigateToCleanup ?: return false
        action()
        return true
    }

    @Composable override fun Content() {
        val backStack = rememberNavBackStack<Route>(Route.Records)
        val prefs = remember { getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE) }
        val revision = rememberPreferenceRevision(prefs, PrefConst.KEY_ENABLE_SWIPE_DISMISS)
        val swipeEnabled = remember(revision) { prefs.getBoolean(PrefConst.KEY_ENABLE_SWIPE_DISMISS, true) }
        val swipe = if (!swipeEnabled) NavSwipeDirection.None
        else if (LocalLayoutDirection.current == LayoutDirection.Rtl) NavSwipeDirection.RightToLeft
        else NavSwipeDirection.LeftToRight
        var editing by remember { mutableStateOf(false) }
        DisposableEffect(backStack) {
            navigateToCleanup = { if (backStack.lastOrNull() != Route.RecordCleanup) backStack.add(Route.RecordCleanup) }
            onDispose { navigateToCleanup = null }
        }
        NavDisplay(
            backStack = backStack,
            effects = NavDisplayEffects(cornerClipRadius = rememberNavSystemCornerRadius()),
            onBack = { if (backStack.size > 1) backStack.removeLastOrNull() else finish() },
        ) {
            page<Route.Records>(swipeDismiss = if (editing) NavSwipeDirection.None else swipe) {
                CodeRecordScreen(
                    onBack = { finish() },
                    onEditingChange = { editing = it },
                    isActive = backStack.lastOrNull() == Route.Records,
                )
            }
            page<Route.RecordCleanup>(swipeDismiss = swipe) { RecordCleanupScreen { backStack.removeLastOrNull() } }
        }
    }
    companion object {
        @JvmStatic
        fun start(context: Context) {
            if (context is com.linflame.xposedsmscode.ui.MainActivity &&
                context.navigate(Route.Records)) return
            context.startActivity(Intent(context, ComposeCodeRecordActivity::class.java))
        }
    }
}
