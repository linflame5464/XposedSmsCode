package com.linflame.xposedsmscode.ui

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold as Material3Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.linflame.xposedsmscode.core.util.AppCatalog
import com.linflame.xposedsmscode.data.db.entity.ApkVersion
import com.linflame.xposedsmscode.data.repository.DataRepository
import com.linflame.xposedsmscode.ui.component.bottombar.BottomBar
import com.linflame.xposedsmscode.ui.component.bottombar.LocalMainPagerState
import com.linflame.xposedsmscode.ui.component.bottombar.rememberMainPagerState
import com.linflame.xposedsmscode.ui.compose.ModuleConnection
import com.linflame.xposedsmscode.ui.compose.PrivacyNoticeDialog
import com.linflame.xposedsmscode.ui.compose.PrivacyNoticeState
import com.linflame.xposedsmscode.ui.compose.StyledActivity
import com.linflame.xposedsmscode.ui.compose.rememberPreferenceRevision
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
import com.linflame.xposedsmscode.ui.theme.LocalEnableBlur
import com.linflame.xposedsmscode.ui.theme.LocalEnableFloatingBottomBar
import com.linflame.xposedsmscode.ui.theme.LocalEnableFloatingBottomBarBlur
import com.linflame.xposedsmscode.ui.navigation.Route
import com.linflame.xposedsmscode.ui.screen.theme.ThemeScreen
import com.linflame.xposedsmscode.ui.rule.RulesScreen
import com.linflame.xposedsmscode.ui.record.compose.CodeRecordScreen
import com.linflame.xposedsmscode.ui.record.compose.RecordCleanupScreen
import com.linflame.xposedsmscode.ui.block.AppBlockScreen
import com.linflame.xposedsmscode.ui.screen.settings.SimCardManagementScreen
import com.linflame.xposedsmscode.ui.screen.settings.WebDavSettingsScreen
import com.linflame.xposedsmscode.ui.screen.settings.SponsorScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import com.linflame.xposedsmscode.core.constant.PrefConst

class MainActivity : StyledActivity() {
    // Kept on the Activity so changing the Material/MIUIX style does not jump back to page 0.
    private var selectedPage by mutableIntStateOf(0)
    private var navigateTo: ((Route) -> Unit)? = null

    fun navigate(route: Route): Boolean {
        val action = navigateTo ?: return false
        action(route)
        return true
    }

    @Composable
    override fun Content() {
        val backStack = rememberNavBackStack<Route>(Route.Main)
        val prefs = remember { getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE) }
        val revision = rememberPreferenceRevision(prefs)
        val swipeEnabled = remember(revision) { prefs.getBoolean(PrefConst.KEY_ENABLE_SWIPE_DISMISS, true) }
        val swipe = if (swipeEnabled) {
            if (LocalLayoutDirection.current == LayoutDirection.Rtl) NavSwipeDirection.RightToLeft
            else NavSwipeDirection.LeftToRight
        } else NavSwipeDirection.None
        var rulesEditing by remember { mutableStateOf(false) }
        var recordsEditing by remember { mutableStateOf(false) }
        DisposableEffect(backStack) {
            navigateTo = { route -> if (route != backStack.lastOrNull()) backStack.add(route) }
            onDispose { navigateTo = null }
        }
        NavDisplay(
            backStack = backStack,
            effects = NavDisplayEffects(cornerClipRadius = rememberNavSystemCornerRadius()),
            onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
        ) {
            entry<Route.Main>(swipeDismiss = swipe) {
                MainScreen(
                    initialPage = selectedPage,
                    onPageChanged = { selectedPage = it },
                    isRoot = backStack.size == 1 && backStack.lastOrNull() == Route.Main,
                )
            }
            entry<Route.Theme>(swipeDismiss = swipe) { ThemeScreen { backStack.removeLastOrNull() } }
            entry<Route.Rules>(swipeDismiss = if (rulesEditing) NavSwipeDirection.None else swipe) {
                RulesScreen(onBack = { backStack.removeLastOrNull() }, onEditingChange = { rulesEditing = it })
            }
            entry<Route.Records>(swipeDismiss = if (recordsEditing) NavSwipeDirection.None else swipe) {
                CodeRecordScreen(
                    onBack = { backStack.removeLastOrNull() },
                    onEditingChange = { recordsEditing = it },
                    isActive = backStack.lastOrNull() == Route.Records,
                )
            }
            entry<Route.RecordCleanup>(swipeDismiss = swipe) { RecordCleanupScreen { backStack.removeLastOrNull() } }
            entry<Route.AppBlock>(swipeDismiss = swipe) { AppBlockScreen { backStack.removeLastOrNull() } }
            entry<Route.SimCards>(swipeDismiss = swipe) { SimCardManagementScreen { backStack.removeLastOrNull() } }
            entry<Route.WebDav>(swipeDismiss = swipe) { WebDavSettingsScreen { backStack.removeLastOrNull() } }
            entry<Route.Sponsor>(swipeDismiss = swipe) { SponsorScreen { backStack.removeLastOrNull() } }
        }
    }
}

@Composable
private fun MainScreen(
    initialPage: Int = 0,
    onPageChanged: (Int) -> Unit = {},
    isRoot: Boolean = true,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
    }
    var firstUsePrivacy by rememberSaveable { mutableStateOf(PrivacyNoticeState.shouldShow(context)) }
    var startupUpdate by remember { mutableStateOf<UpdateCheckResult?>(null) }
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { 5 })
    val mainPagerState = rememberMainPagerState(pagerState)
    val enableBlur = LocalEnableBlur.current
    val enableFloatingBottomBar = LocalEnableFloatingBottomBar.current
    val enableFloatingBottomBarBlur = LocalEnableFloatingBottomBarBlur.current
    val uiMode = LocalUiMode.current
    val blurBackdrop = com.linflame.xposedsmscode.ui.util.rememberBlurBackdrop(enableBlur)

    val surfaceColor = when (uiMode) {
        UiMode.Material -> MaterialTheme.colorScheme.surface
        UiMode.Miuix -> MiuixTheme.colorScheme.surface
    }
    val backdrop = rememberLayerBackdrop {
        drawRect(surfaceColor)
        drawContent()
    }

    ModuleConnection(context)
    LaunchedEffect(Unit) {
        // 预加载应用列表，屏蔽输入页和记录页进入时无需再扫描 PackageManager。
        runCatching { AppCatalog.load(context) }
    }

    LaunchedEffect(firstUsePrivacy) {
        if (firstUsePrivacy) return@LaunchedEffect
        val latest = withContext(Dispatchers.IO) {
            runCatching { DataRepository.getLatestVersion().blockingFirst() }.getOrNull()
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
        val pagerContent: @Composable (androidx.compose.ui.unit.Dp) -> Unit = { bottomPadding ->
            Box(
                // 参考 KernelSU：普通底栏的模糊层需要页面内容注册进来，
                // 否则 BlurredBar 采样到的是空层，看起来就是纯透明。
                modifier = Modifier
                    .then(
                        if (blurBackdrop != null) Modifier.layerBackdrop(blurBackdrop)
                        else Modifier
                    )
                    .then(
                        if (enableFloatingBottomBar && enableFloatingBottomBarBlur) {
                            Modifier.layerBackdrop(backdrop)
                        } else {
                            Modifier
                        }
                    )
            ) {
                HorizontalPager(
                    modifier = Modifier.fillMaxSize(),
                    state = pagerState,
                    beyondViewportPageCount = 2,
                    overscrollEffect = null,
                ) { page ->
                    androidx.compose.foundation.layout.Box(
                        Modifier.fillMaxSize().testTag("home_page_$page")
                    ) {
                        when (page) {
                            0 -> RecognitionScreen(context, prefs, bottomPadding)
                            1 -> AutomationScreen(context, prefs, bottomPadding)
                            2 -> NotificationScreen(context, prefs, bottomPadding)
                            3 -> DataScreen(context, prefs, bottomPadding)
                            else -> SettingsScreen(context, prefs, bottomPadding)
                        }
                    }
                }
            }
        }
        val bottomBar = @Composable {
            BottomBar(
                blurBackdrop = blurBackdrop,
                backdrop = backdrop,
                modifier = Modifier,
            )
        }

        when (uiMode) {
            UiMode.Material -> Material3Scaffold(
                bottomBar = bottomBar,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ) { innerPadding ->
                pagerContent(innerPadding.calculateBottomPadding())
            }

            UiMode.Miuix -> MiuixScaffold(bottomBar = bottomBar) { innerPadding ->
                pagerContent(innerPadding.calculateBottomPadding())
            }
        }
    }

    val permissionScope = rememberCoroutineScope()
    // 首次启动时应用列表权限是系统弹窗，授权后回到前台要重新预加载，
    // 否则 AppCatalog 里留着空结果，必须重启应用才能恢复。
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (AppCatalog.cached().isNullOrEmpty()) {
            permissionScope.launch(Dispatchers.IO) {
                AppCatalog.invalidate()
                runCatching { AppCatalog.load(context, force = true) }
            }
        }
    }
    fun requestAppListPermission() {
        permissionScope.launch(Dispatchers.IO) {
            runCatching { context.packageManager.getInstalledApplications(0) }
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


