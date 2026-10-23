package com.linflame.xposedsmscode.ui.compose

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.linflame.xposedsmscode.common.constant.PrefConst

@Composable
fun rememberPreferenceRevision(prefs: SharedPreferences): Int {
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> revision++ }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return revision
}

abstract class StyledActivity : AppCompatActivity() {
    override fun onResume() {
        super.onResume()
        applyRecentsVisibility()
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
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        val prefs = getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        setContent {
            val revision = rememberPreferenceRevision(prefs)
            val style = remember(revision) { prefs.getString(PrefConst.KEY_UI_STYLE, PrefConst.UI_STYLE_DEFAULT) }
            SmsCodeTheme(style) {
                val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                val view = LocalView.current
                SideEffect {
                    WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
                    WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !dark
                }
                // OverlayDialog registers with the outermost Miuix Scaffold's popup host.
                // Keep this host above page scrolling and backdrop capture in every activity.
                if (LocalSmsCodeUiStyle.current == SmsCodeUiStyle.Miuix) {
                    top.yukonga.miuix.kmp.basic.Scaffold(
                        modifier = Modifier.fillMaxSize().semantics { testTagsAsResourceId = true },
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        containerColor = MaterialTheme.colorScheme.background
                    ) {
                        Surface(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }, color = MaterialTheme.colorScheme.background) { Content() }
                    }
                } else {
                    Surface(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }, color = MaterialTheme.colorScheme.background) { Content() }
                }
            }
        }
    }
    @Composable abstract fun Content()
}

