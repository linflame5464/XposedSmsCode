package com.linflame.xposedsmscode.ui.compose

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.navigation.BackGestureSettings
import com.linflame.xposedsmscode.ui.UiMode
import com.linflame.xposedsmscode.ui.component.miuix.GlassMenuHost
import com.linflame.xposedsmscode.ui.theme.KernelSUTheme
import com.linflame.xposedsmscode.ui.theme.LocalColorMode
import com.linflame.xposedsmscode.ui.theme.LocalEnableBlur
import com.linflame.xposedsmscode.ui.theme.LocalBottomBarMode
import com.linflame.xposedsmscode.ui.theme.LocalEnableFloatingBottomBar
import com.linflame.xposedsmscode.ui.theme.LocalEnableFloatingBottomBarBlur
import com.linflame.xposedsmscode.ui.theme.ThemePreferences
import com.linflame.xposedsmscode.ui.util.LocalPageBackdrop
import com.linflame.xposedsmscode.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop

/** Omit keys to observe the whole file. A null key denotes SharedPreferences.clear(). */
@Composable
fun rememberPreferenceRevision(prefs: SharedPreferences, vararg keys: String): Int {
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(prefs, *keys) {
        val watched = keys.toSet()
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || watched.isEmpty() || key in watched) revision++
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return revision
}

@Composable
internal fun rememberAppearanceRevision(prefs: SharedPreferences, vararg extraKeys: String) =
    rememberPreferenceRevision(
        prefs,
        PrefConst.KEY_UI_STYLE, PrefConst.KEY_THEME_MODE,
        PrefConst.KEY_MIUIX_MONET, PrefConst.KEY_MIUIX_PURE_BLACK,
        PrefConst.KEY_KEY_COLOR, PrefConst.KEY_COLOR_STYLE, PrefConst.KEY_COLOR_SPEC,
        PrefConst.KEY_ENABLE_BLUR, PrefConst.KEY_PAGE_SCALE,
        PrefConst.KEY_FLOATING_BOTTOM_BAR, PrefConst.KEY_FLOATING_BOTTOM_BAR_BLUR,
        PrefConst.KEY_BOTTOM_BAR_MODE,
        *extraKeys,
    )

abstract class StyledActivity : AppCompatActivity() {
    override fun onResume() {
        super.onResume()
        applyRecentsVisibility()
        // 每次回到前台都重新应用一次预测性返回开关，避免系统状态偶发失效。
        val prefs = getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        BackGestureSettings.setPredictiveBack(
            applicationInfo,
            prefs.getBoolean(PrefConst.KEY_ENABLE_PREDICTIVE_BACK, false),
        )
    }

    /**
     * 只把当前任务从最近任务列表排除，不结束 Activity 或进程。
     * 这样进入二级页面、系统文件选择器时不会被误判为“离开应用”。
     */
    fun applyRecentsVisibility() {
        val hidden = getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(PrefConst.KEY_HIDE_FROM_RECENTS, false)
        setTaskExcludedFromRecents(hidden)
    }

    fun setTaskExcludedFromRecents(excluded: Boolean) {
        runCatching {
            val manager = getSystemService(ActivityManager::class.java) ?: return
            val currentTaskId = taskId
            val task = manager.appTasks.firstOrNull { it.taskInfo?.id == currentTaskId }
                ?: manager.appTasks.firstOrNull()
            task?.setExcludeFromRecents(excluded)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initializeViewTreeOwners()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    } else {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
            }
        }
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        val prefs = getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        setContent {
            val revision = rememberAppearanceRevision(prefs)
            val uiMode = remember(revision) { ThemePreferences.uiMode(prefs) }
            val appSettings = remember(revision) { ThemePreferences.getAppSettings(prefs) }
            val darkMode = appSettings.colorMode.isDark ||
                (appSettings.colorMode.isSystem && isSystemInDarkTheme())

            DisposableEffect(darkMode) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) { darkMode },
                    navigationBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) { darkMode },
                )
                window.isNavigationBarContrastEnforced = false
                onDispose { }
            }

            val enableBlur = remember(revision) {
                prefs.getBoolean(PrefConst.KEY_ENABLE_BLUR, true)
            }
            val enableFloatingBottomBar = remember(revision) {
                prefs.getBoolean(PrefConst.KEY_FLOATING_BOTTOM_BAR, false)
            }
            val enableFloatingBottomBarBlur = remember(revision) {
                prefs.getBoolean(PrefConst.KEY_FLOATING_BOTTOM_BAR_BLUR, false)
            }
            val bottomBarMode = remember(revision) {
                prefs.getString(PrefConst.KEY_BOTTOM_BAR_MODE, PrefConst.BOTTOM_BAR_MODE_DEFAULT)
                    ?: PrefConst.BOTTOM_BAR_MODE_DEFAULT
            }
            val pageScale = remember(revision) {
                prefs.getFloat(PrefConst.KEY_PAGE_SCALE, PrefConst.PAGE_SCALE_DEFAULT)
            }
            val systemDensity = LocalDensity.current
            val density = remember(systemDensity, pageScale) {
                Density(systemDensity.density * pageScale.coerceIn(0.5f, 2.0f), systemDensity.fontScale)
            }

            CompositionLocalProvider(
                LocalUiMode provides uiMode,
                LocalColorMode provides appSettings.colorMode.value,
                LocalEnableBlur provides enableBlur,
                LocalEnableFloatingBottomBar provides enableFloatingBottomBar,
                LocalEnableFloatingBottomBarBlur provides enableFloatingBottomBarBlur,
                LocalBottomBarMode provides bottomBarMode,
                LocalDensity provides density,
            ) {
                KernelSUTheme(appSettings = appSettings, uiMode = uiMode) {
                    if (uiMode == UiMode.Miuix) {
                        val pageBackdrop = rememberBlurBackdrop(enableBlur)
                        // Capture the page, never the root Scaffold's own dialog overlay.
                        Scaffold(
                            modifier = Modifier.fillMaxSize().semantics { testTagsAsResourceId = true },
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            containerColor = MaterialTheme.colorScheme.background
                        ) {
                            CompositionLocalProvider(LocalPageBackdrop provides pageBackdrop) {
                                GlassModalFocusHost {
                                    GlassMenuHost {
                                        Surface(
                                            Modifier.fillMaxSize().then(
                                                if (pageBackdrop != null) Modifier.layerBackdrop(pageBackdrop) else Modifier
                                            ),
                                            color = Color.Transparent
                                        ) { Content() }
                                    }
                                }
                            }
                        }
                    } else {
                        Surface(
                            Modifier.fillMaxSize().semantics { testTagsAsResourceId = true },
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) { Content() }
                    }
                }
            }
        }
    }

    @Composable
    abstract fun Content()
}
