package com.linflame.xposedsmscode.ui

import android.Manifest
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.Bundle
import java.time.Duration
import java.time.Instant
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.PagerDefaults.flingBehavior
import androidx.compose.foundation.pager.PagerDefaults.pageNestedScrollConnection
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold as Material3Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainWidth
import com.linflame.xposedsmscode.ui.navigation.DeferredDestination
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.core.util.AppCatalog
import com.linflame.xposedsmscode.data.db.entity.ApkVersion
import com.linflame.xposedsmscode.data.repository.DataRepository
import com.linflame.xposedsmscode.ui.block.AppBlockScreen
import com.linflame.xposedsmscode.ui.component.bottombar.BottomBar
import com.linflame.xposedsmscode.ui.component.bottombar.BottomBarDestination
import com.linflame.xposedsmscode.ui.component.bottombar.LocalMainPagerState
import com.linflame.xposedsmscode.ui.component.bottombar.NavigationRailMaterial
import com.linflame.xposedsmscode.ui.component.bottombar.NavigationRailMiuix
import com.linflame.xposedsmscode.ui.component.bottombar.WithMiuixPageRailInsets
import com.linflame.xposedsmscode.ui.component.bottombar.rememberMainPagerState
import com.linflame.xposedsmscode.ui.component.bottombar.rememberMaterialNavigationRailState
import com.linflame.xposedsmscode.ui.component.bottombar.rememberMiuixNavigationRailState
import com.linflame.xposedsmscode.ui.component.bottombar.useNavigationRail
import com.linflame.xposedsmscode.ui.compose.ModuleConnection
import com.linflame.xposedsmscode.ui.compose.PrivacyNoticeDialog
import com.linflame.xposedsmscode.ui.compose.PrivacyNoticeState
import com.linflame.xposedsmscode.ui.compose.StyledActivity
import com.linflame.xposedsmscode.ui.compose.rememberPreferenceRevision
import com.linflame.xposedsmscode.ui.navigation.Route
import com.linflame.xposedsmscode.ui.record.compose.CodeRecordScreen
import com.linflame.xposedsmscode.ui.record.compose.RecordCleanupScreen
import com.linflame.xposedsmscode.ui.rule.RulesScreen
import com.linflame.xposedsmscode.ui.screen.automation.AutomationScreen
import com.linflame.xposedsmscode.ui.screen.common.AppUpdateDialog
import com.linflame.xposedsmscode.ui.screen.common.UpdateCheckResult
import com.linflame.xposedsmscode.ui.screen.common.localizedReleaseNotes
import com.linflame.xposedsmscode.ui.screen.common.plainReleaseNotes
import com.linflame.xposedsmscode.ui.screen.data.DataScreen
import com.linflame.xposedsmscode.ui.screen.notification.NotificationScreen
import com.linflame.xposedsmscode.ui.screen.notification.hasNotificationPermission
import com.linflame.xposedsmscode.ui.screen.recognition.RecognitionScreen
import com.linflame.xposedsmscode.ui.screen.settings.SettingsScreen
import com.linflame.xposedsmscode.ui.screen.settings.SimCardManagementScreen
import com.linflame.xposedsmscode.ui.screen.settings.SponsorScreen
import com.linflame.xposedsmscode.ui.screen.settings.WebDavSettingsScreen
import com.linflame.xposedsmscode.ui.screen.theme.ThemeScreen
import com.linflame.xposedsmscode.ui.screen.about.AboutScreen
import com.linflame.xposedsmscode.ui.theme.LocalEnableBlur
import com.linflame.xposedsmscode.ui.theme.LocalEnableFloatingBottomBar
import com.linflame.xposedsmscode.ui.theme.LocalEnableFloatingBottomBarBlur
import com.linflame.xposedsmscode.ui.util.rememberBlurBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride

class MainActivity : StyledActivity() {
    // Kept on the Activity so changing the Material/MIUIX style does not jump back to page 0.
    private var selectedPage by mutableIntStateOf(0)
    private var navigateTo: ((Route) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The system already started the vector before our first frame. Only finish its
        // remaining motion; never start a second 500 ms timer or hold an iconless window.
        splashScreen.setOnExitAnimationListener { view ->
            val start = view.iconAnimationStart
            val duration = view.iconAnimationDuration
            val remaining = if (start != null && duration != null && ValueAnimator.areAnimatorsEnabled()) {
                Duration.between(Instant.now(), start.plus(duration)).toMillis().coerceIn(0L, 500L)
            } else 0L
            if (remaining == 0L) view.remove() else view.postDelayed({ view.remove() }, remaining)
        }
    }

    fun navigate(route: Route): Boolean {
        val action = navigateTo ?: return false
        action(route)
        return true
    }

    @Composable
    override fun Content() {
        val backStack = rememberNavBackStack<Route>(Route.Main)
        val pagerState = rememberPagerState(initialPage = selectedPage) { BottomBarDestination.entries.size }
        val prefs = remember { getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE) }
        val revision = rememberPreferenceRevision(prefs, PrefConst.KEY_ENABLE_SWIPE_DISMISS, PrefConst.KEY_PAGER_INTERCEPTION_MODE)
        val swipeEnabled = remember(revision) { prefs.getBoolean(PrefConst.KEY_ENABLE_SWIPE_DISMISS, true) }
        val pagerMode = remember(revision) {
            PagerInterceptionMode.entries.getOrElse(prefs.getInt(PrefConst.KEY_PAGER_INTERCEPTION_MODE, 1)) {
                PagerInterceptionMode.Native
            }
        }
        val swipe = if (swipeEnabled) {
            if (LocalLayoutDirection.current == LayoutDirection.Rtl) NavSwipeDirection.RightToLeft
            else NavSwipeDirection.LeftToRight
        } else NavSwipeDirection.None
        var rulesEditing by remember { mutableStateOf(false) }
        var recordsEditing by remember { mutableStateOf(false) }
        var appBlockSearching by remember { mutableStateOf(false) }
        // NavDisplay only rebuilds its entry configuration when the captured values change.
        val rulesSwipe = if (rulesEditing) NavSwipeDirection.None else swipe
        val recordsSwipe = if (recordsEditing) NavSwipeDirection.None else swipe
        val appBlockSwipe = if (appBlockSearching) NavSwipeDirection.None else swipe
        DisposableEffect(backStack) {
            navigateTo = { route -> if (route != backStack.lastOrNull()) backStack.add(route) }
            onDispose { navigateTo = null }
        }
        val back: () -> Unit = remember(backStack) { { if (backStack.size > 1) backStack.removeLastOrNull() } }
        NavDisplay(
            backStack = backStack,
            effects = NavDisplayEffects(cornerClipRadius = rememberNavSystemCornerRadius()),
            onBack = back,
        ) {
            entry<Route.Main>(swipeDismiss = swipe) {
                MainScreen(
                    pagerState = pagerState,
                    pagerMode = pagerMode,
                    onNotifications = { navigate(Route.Notifications) },
                    onAbout = { navigate(Route.About) },
                    onPageChanged = { selectedPage = it },
                    isRoot = backStack.size == 1 && backStack.lastOrNull() == Route.Main,
                )
            }
            entry<Route.Notifications>(swipeDismiss = swipe) {
                NotificationScreen(
                    context = this@MainActivity,
                    prefs = prefs,
                    onBack = back,
                    onOpenHome = {
                        pagerState.requestScrollToPage(BottomBarDestination.Recognition.ordinal)
                        back()
                    },
                )
            }
            // Render previews with the incoming page; ART warms this path, not a placeholder.
            entry<Route.Theme>(swipeDismiss = swipe) { ThemeScreen(back) }
            entry<Route.Rules>(swipeDismiss = rulesSwipe) {
                DeferredDestination {
                    RulesScreen(onBack = back, onEditingChange = { rulesEditing = it })
                }
            }
            entry<Route.Records>(swipeDismiss = recordsSwipe) {
                DeferredDestination {
                    CodeRecordScreen(
                        onBack = back,
                        onEditingChange = { recordsEditing = it },
                        isActive = backStack.lastOrNull() == Route.Records,
                    )
                }
            }
            entry<Route.RecordCleanup>(swipeDismiss = swipe) { RecordCleanupScreen { backStack.removeLastOrNull() } }
            entry<Route.AppBlock>(swipeDismiss = appBlockSwipe) {
                DeferredDestination {
                    AppBlockScreen(onBack = back, onSearchingChange = { appBlockSearching = it })
                }
            }
            entry<Route.SimCards>(swipeDismiss = swipe) {
                DeferredDestination { SimCardManagementScreen(back) }
            }
            entry<Route.WebDav>(swipeDismiss = swipe) {
                DeferredDestination { WebDavSettingsScreen(back) }
            }
            entry<Route.Sponsor>(swipeDismiss = swipe) { SponsorScreen { backStack.removeLastOrNull() } }
            entry<Route.About>(swipeDismiss = swipe) { AboutScreen(back) }
        }
    }
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
private fun MainScreen(
    pagerMode: PagerInterceptionMode,
    pagerState: PagerState,
    onNotifications: () -> Unit,
    onAbout: () -> Unit,
    onPageChanged: (Int) -> Unit = {},
    isRoot: Boolean = true,
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
    }
    var firstUsePrivacy by rememberSaveable { mutableStateOf(PrivacyNoticeState.shouldShow(context)) }
    var startupUpdate by remember { mutableStateOf<UpdateCheckResult?>(null) }
    val uiMode = LocalUiMode.current
    val enableBlur = LocalEnableBlur.current
    val enableFloatingBottomBar = uiMode == UiMode.Miuix && LocalEnableFloatingBottomBar.current
    val captureFloatingBar = enableFloatingBottomBar && LocalEnableFloatingBottomBarBlur.current && isRuntimeShaderSupported()
    val useNavigationRail = useNavigationRail(enableFloatingBottomBar)
    val glassRailState = if (useNavigationRail && uiMode == UiMode.Miuix) {
        rememberMiuixNavigationRailState(prefs)
    } else {
        null
    }
    val materialRailState = if (useNavigationRail && uiMode == UiMode.Material) {
        rememberMaterialNavigationRailState(prefs)
    } else {
        null
    }
    val railAnimating: (() -> Boolean)? = remember(glassRailState, materialRailState) {
        when {
            glassRailState != null -> ({ glassRailState.progress != if (glassRailState.expanded) 1f else 0f })
            materialRailState != null -> ({ materialRailState.isAnimating })
            else -> null
        }
    }
    val mainPagerState = rememberMainPagerState(
        pagerState = pagerState,
        animatePageChanges = { glassRailState?.let { !it.expanded } ?: !useNavigationRail },
    )
    // The regular and floating bars are mutually exclusive. Never record two pager layers.
    val captureBar = captureFloatingBar ||
        (uiMode == UiMode.Miuix && enableBlur && !useNavigationRail && !enableFloatingBottomBar)
    val barBackdrop = rememberBlurBackdrop(captureBar)

    ModuleConnection(context)
    val transitionRunning = LocalNavTransitionScope.current.isRunning
    var preloadRadius by remember { mutableIntStateOf(0) }
    val scrolling by remember(pagerState) { derivedStateOf { pagerState.isScrollInProgress } }
    // Compose one neighboring layer at a time. Pause warming during a gesture or child route.
    LaunchedEffect(isRoot, transitionRunning, scrolling, firstUsePrivacy) {
        if (!isRoot || transitionRunning || scrolling || firstUsePrivacy) return@LaunchedEffect
        while (preloadRadius < BottomBarDestination.entries.lastIndex) {
            withFrameNanos { }
            withFrameNanos { }
            preloadRadius++
        }
    }
    val warm = preloadRadius == BottomBarDestination.entries.lastIndex
    LaunchedEffect(warm) {
        if (!warm) return@LaunchedEffect
        withFrameNanos { }
        val app = context.applicationContext
        launch(Dispatchers.IO) { runCatching { AppCatalog.load(app) } }
        val latest = withContext(Dispatchers.IO) {
            runCatching { DataRepository.getLatestVersion(context).blockingFirst() }.getOrNull()
        } ?: return@LaunchedEffect
        val ignored = prefs.getString(PrefConst.KEY_IGNORED_UPDATE_VERSION, "").orEmpty()
        if (latest.versionName == ignored) return@LaunchedEffect
        val hasUpdate = ApkVersion(com.linflame.xposedsmscode.BuildConfig.VERSION_NAME, "")
            .compareTo(ApkVersion(latest.versionName, "")) < 0
        if (hasUpdate) {
            startupUpdate = UpdateCheckResult(
                latest.versionName,
                plainReleaseNotes(localizedReleaseNotes(context, latest.versionInfo)),
                true,
                downloadUrl = latest.downloadUrl,
                releasePageUrl = DataRepository.getLatestReleasePageUrl(context),
            )
        }
    }

    LaunchedEffect(pagerState.settledPage) {
        mainPagerState.syncPage()
        onPageChanged(pagerState.settledPage)
    }
    LaunchedEffect(pagerState.currentPage) {
        mainPagerState.syncPage()
    }
    val backEventState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = backEventState,
        isBackEnabled = isRoot && mainPagerState.selectedPage != 0,
        onBackCompleted = { mainPagerState.animateToPage(0) },
    )

    CompositionLocalProvider(LocalMainPagerState provides mainPagerState) {
        val pagerFlingBehavior = flingBehavior(state = pagerState, snapAnimationSpec = PagerNavigationSpringSpec)
        val pagerContent: @Composable (Dp) -> Unit = { bottomPadding ->
            Box(modifier = if (barBackdrop != null) Modifier.layerBackdrop(barBackdrop) else Modifier) {
                HorizontalPager(
                    modifier = Modifier.fillMaxSize()
                        .then(if (uiMode == UiMode.Miuix) Modifier.focusRestorer() else Modifier)
                        .pagerGestureOverride(
                            pagerState = pagerState,
                            flingBehavior = pagerFlingBehavior,
                            mode = pagerMode,
                            enabled = true,
                        ),
                    state = pagerState,
                    beyondViewportPageCount = preloadRadius,
                    overscrollEffect = null,
                    userScrollEnabled = pagerMode != PagerInterceptionMode.CrossAxis,
                    pageNestedScrollConnection = if (pagerMode == PagerInterceptionMode.CrossAxis) {
                        PagerGestureNestedScrollConnection
                    } else {
                        pageNestedScrollConnection(pagerState, androidx.compose.foundation.gestures.Orientation.Horizontal)
                    },
                    flingBehavior = pagerFlingBehavior,
                ) { page ->
                    if (preloadRadius == 0 && !scrolling && page != pagerState.currentPage) return@HorizontalPager
                    MainPagerPage(page, uiMode, railAnimating) {
                        Box(Modifier.fillMaxSize().testTag("home_page_$page")) {
                            when (BottomBarDestination.entries[page]) {
                                BottomBarDestination.Recognition -> RecognitionScreen(context, prefs, bottomPadding)
                                BottomBarDestination.Automation -> AutomationScreen(context, prefs, bottomPadding, onNotifications)
                                BottomBarDestination.Data -> DataScreen(context, prefs, bottomPadding)
                                BottomBarDestination.Setting -> SettingsScreen(context, prefs, bottomPadding, onAbout)
                            }
                        }
                    }
                }
            }
        }

        if (useNavigationRail) {
            val startInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Start)
            val navBarBottomPadding = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()

            when (uiMode) {
                UiMode.Material -> Material3Scaffold(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Row {
                        if (materialRailState != null) {
                            NavigationRailMaterial(materialRailState)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .consumeWindowInsets(startInsets)
                        ) {
                            pagerContent(navBarBottomPadding)
                        }
                    }
                }

                UiMode.Miuix -> MiuixScaffold(popupHost = {}) { _ ->
                    if (glassRailState != null) {
                        NavigationRailMiuix(glassRailState) { pagerContent(navBarBottomPadding) }
                    } else {
                        pagerContent(navBarBottomPadding)
                    }
                }
            }
        } else {
            val bottomBar = @Composable {
                Box(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BottomBar(
                        backdrop = barBackdrop,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }

            when (uiMode) {
                UiMode.Material -> Material3Scaffold(
                    bottomBar = bottomBar,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) { innerPadding ->
                    pagerContent(innerPadding.calculateBottomPadding())
                }

                UiMode.Miuix -> MiuixScaffold(bottomBar = bottomBar, popupHost = {}) { innerPadding ->
                    pagerContent(innerPadding.calculateBottomPadding())
                }
            }
        }
    }

    val permissionScope = rememberCoroutineScope()
    fun requestAppListPermission() {
        permissionScope.launch(Dispatchers.IO) {
            runCatching { AppCatalog.load(context.applicationContext) }
        }
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        // 通知权限弹窗关闭后再触发应用列表权限，避免两个系统弹窗互相覆盖。
        requestAppListPermission()
        PrivacyNoticeState.markPermissionsRequested(context)
    }
    LaunchedEffect(firstUsePrivacy) {
        if (firstUsePrivacy) return@LaunchedEffect
        if (!PrivacyNoticeState.shouldRequestPermissions(context)) return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            requestAppListPermission()
            PrivacyNoticeState.markPermissionsRequested(context)
        }
    }

    if (firstUsePrivacy) {
        LaunchedEffect(Unit) { PrivacyNoticeState.markDisplayed(context) }
        PrivacyNoticeDialog(context, firstUse = true) { firstUsePrivacy = false }
    }
    startupUpdate?.let { state ->
        AppUpdateDialog(context, state) { startupUpdate = null }
    }
}

@Composable
private fun MainPagerPage(
    page: Int,
    uiMode: UiMode,
    railAnimating: (() -> Boolean)?,
    content: @Composable () -> Unit,
) {
    if (railAnimating == null) {
        content()
        return
    }

    val pagerState = LocalMainPagerState.current.pagerState
    val freeze = remember(pagerState, page, railAnimating) {
        derivedStateOf {
            kotlin.math.abs(page - pagerState.currentPage - pagerState.currentPageOffsetFraction) >= 1f && railAnimating()
        }
    }
    // Update preloaded pages at rest, before the next swipe can expose their old layout.
    val shouldFreeze = remember(freeze) { { freeze.value } }
    when (uiMode) {
        UiMode.Miuix -> WithMiuixPageRailInsets(shouldFreeze, content)
        UiMode.Material -> Box(remember(shouldFreeze) { Modifier.keepPageWidthWhileFrozen(shouldFreeze) }) { content() }
    }
}

private fun Modifier.keepPageWidthWhileFrozen(freeze: () -> Boolean): Modifier {
    var lastWidth: Constraints? = null
    return clipToBounds().layout { measurable, constraints ->
        val held = lastWidth
        val used = if (freeze() && held != null) {
            constraints.copy(minWidth = held.minWidth, maxWidth = held.maxWidth)
        } else {
            constraints.also { lastWidth = it }
        }
        val placeable = measurable.measure(used)
        layout(constraints.constrainWidth(placeable.width), placeable.height) {
            placeable.placeRelative(0, 0)
        }
    }
}
