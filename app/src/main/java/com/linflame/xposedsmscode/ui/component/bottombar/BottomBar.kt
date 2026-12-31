package com.linflame.xposedsmscode.ui.component.bottombar

import androidx.annotation.StringRes
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.BackupData
import top.yukonga.miuix.kmp.icon.symbol.HomeFill
import top.yukonga.miuix.kmp.icon.symbol.MessagesFill
import top.yukonga.miuix.kmp.icon.symbol.SettingsFill
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.utils.springAnimateToPage

internal const val RAIL_EXPANDED = "nav_rail_expanded"

internal enum class BottomBarDestination(
    @get:StringRes val label: Int,
    selected: () -> ImageVector,
    unselected: () -> ImageVector,
    symbol: () -> ImageVector,
) {
    Recognition(R.string.tab_recognition, { Icons.Filled.Home }, { Icons.Outlined.Home }, { MiuixIcons.Symbol.HomeFill.toImageVector() }),
    Automation(R.string.tab_automation, { Icons.Filled.Sms }, { Icons.Outlined.Sms }, { MiuixIcons.Symbol.MessagesFill.toImageVector() }),
    Data(R.string.tab_data, { Icons.Filled.Storage }, { Icons.Outlined.Storage }, { MiuixIcons.Symbol.BackupData.toImageVector() }),
    Setting(R.string.tab_settings, { Icons.Filled.Settings }, { Icons.Outlined.Settings }, { MiuixIcons.Symbol.SettingsFill.toImageVector() });

    // Don't build the other skin's vector paths when the pager reads entries.size.
    val selectedIcon by lazy(selected)
    val unselectedIcon by lazy(unselected)
    val miuixIcon by lazy(symbol)
}

val LocalMainPagerState = staticCompositionLocalOf<MainPagerState> {
    error("LocalMainPagerState not provided")
}

/** KernelSU 式主分页状态：底栏点击与横向滑动共用同一份选中页。 */
class MainPagerState(
    val pagerState: PagerState,
    private val coroutineScope: CoroutineScope,
    private val animatePageChanges: () -> Boolean,
) {
    var selectedPage by mutableIntStateOf(pagerState.currentPage)
        private set

    var isNavigating by mutableStateOf(false)
        private set

    private var navJob: Job? = null

    fun animateToPage(targetIndex: Int) {
        if (targetIndex == selectedPage) return

        navJob?.cancel()

        selectedPage = targetIndex
        isNavigating = true

        // scrollToPage can finish synchronously; publish the job before its finally block runs.
        navJob = coroutineScope.launch(start = CoroutineStart.LAZY) {
            val myJob = coroutineContext.job
            try {
                if (animatePageChanges()) {
                    pagerState.springAnimateToPage(targetIndex)
                } else {
                    pagerState.scrollToPage(targetIndex)
                }
            } finally {
                if (navJob == myJob) {
                    isNavigating = false
                    if (pagerState.currentPage != targetIndex) {
                        selectedPage = pagerState.currentPage
                    }
                }
            }
        }
        navJob?.start()
    }

    fun syncPage() {
        if (!isNavigating && selectedPage != pagerState.currentPage) {
            selectedPage = pagerState.currentPage
        }
    }
}

@Composable
fun rememberMainPagerState(
    pagerState: PagerState,
    coroutineScope: CoroutineScope = rememberCoroutineScope(),
    animatePageChanges: () -> Boolean = { true },
): MainPagerState {
    val latest = androidx.compose.runtime.rememberUpdatedState(animatePageChanges)
    return remember(pagerState, coroutineScope) {
        MainPagerState(pagerState, coroutineScope) { latest.value() }
    }
}

@Composable
fun shouldShowSplitPane(): Boolean {
    val density = Density(LocalResources.current.displayMetrics.density)
    val direction = LocalLayoutDirection.current
    val safeInsets = miuixSafeInsets()
    val availableWidth = LocalWindowInfo.current.containerSize.width -
        safeInsets.getLeft(density, direction) - safeInsets.getRight(density, direction)
    return availableWidth >= 840f * density.density
}

@Composable
fun useNavigationRail(enableFloatingBottomBar: Boolean): Boolean {
    return shouldShowSplitPane() && !(LocalUiMode.current == UiMode.Miuix && enableFloatingBottomBar)
}

@Composable
fun BottomBar(
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
) {
    when (LocalUiMode.current) {
        UiMode.Miuix -> BottomBarMiuix(backdrop, modifier)
        UiMode.Material -> BottomBarMaterial()
    }
}
