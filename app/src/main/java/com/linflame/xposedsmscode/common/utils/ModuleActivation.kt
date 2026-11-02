package com.linflame.xposedsmscode.common.utils

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.linflame.xposedsmscode.BuildConfig

enum class ModuleActivationState {
    /** 当前版本已经注入目标进程并上报心跳。 */
    ACTIVE,

    /** 模块已安装/已启用，但运行中的 Hook 还是旧版本，或首次启用尚未重启。 */
    RESTART_REQUIRED,

    /** 没有检测到任何运行中的 Hook。 */
    INACTIVE,
}

/** 需要重启的具体原因，用于选择提示文案。 */
enum class ModuleRestartReason {
    /** 应用版本更新，运行中的 Hook 还是旧版本。 */
    MODULE_UPDATED,

    /** 版本号没变但 Hook 源码变了，旧进程还在跑旧 Hook。 */
    HOOK_CHANGED,

    /** 首次安装/启用，还没有任何心跳。 */
    FIRST_INSTALL,
}

data class ModuleActivationStatus(
    val state: ModuleActivationState,
    val apiVersion: Int,
    val runningVersion: Int,
    val restartReason: ModuleRestartReason? = null,
)

/**
 * 根据 Hook 进程上报的心跳判断模块激活状态。
 *
 * 心跳有两个来源：电话进程和 system_server。每次写入都带运行中的模块版本号、
 * Hook 源码指纹与时间戳，因此可以区分：
 * - 当前版本与当前 Hook 已生效（绿色）
 * - 应用更新或 Hook 代码变化后仍是旧代码（黄色，需要重启）
 * - 本次开机后完全没有心跳（红色，未激活）
 */
object ModuleActivation {

    const val STATUS_PREFS = "module_status"

    private const val KEY_ACTIVATED = "is_activated"
    private const val KEY_API = "api_version"
    private const val KEY_VERSION = "module_version"
    private const val KEY_SIGNATURE = "hook_signature"
    private const val KEY_TIME = "last_heartbeat"

    private const val GLOBAL_API = "xsmscode_active_api"
    private const val GLOBAL_VERSION = "xsmscode_active_version"
    private const val GLOBAL_SIGNATURE = "xsmscode_active_sig"
    private const val GLOBAL_TIME = "xsmscode_active_time"

    /** 刚安装/更新后还没有心跳时的宽限期，此期间提示“需重启”。 */
    private const val FIRST_INSTALL_GRACE_MS = 30L * 60L * 1000L

    /** 开机时间判断的容差。 */
    private const val BOOT_TOLERANCE_MS = 5_000L

    private const val LSPOSED_PACKAGE = "org.lsposed.manager"

    fun status(context: Context): ModuleActivationStatus {
        var api = -1
        var version = -1
        var time = 0L
        var signature = ""
        try {
            val resolver = context.contentResolver
            api = Settings.Global.getInt(resolver, GLOBAL_API, -1)
            version = Settings.Global.getInt(resolver, GLOBAL_VERSION, -1)
            signature = Settings.Global.getString(resolver, GLOBAL_SIGNATURE).orEmpty()
            time = Settings.Global.getLong(resolver, GLOBAL_TIME, 0L)
        } catch (_: Throwable) {
        }

        val prefs = context.getSharedPreferences(STATUS_PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_ACTIVATED, false)) {
            // 电话进程的心跳才是短信 Hook 是否生效的依据，优先使用它。
            val prefVersion = prefs.getInt(KEY_VERSION, -1)
            if (prefVersion > 0) {
                api = prefs.getInt(KEY_API, -1)
                version = prefVersion
                signature = prefs.getString(KEY_SIGNATURE, "").orEmpty()
                time = prefs.getLong(KEY_TIME, 0L)
            }
        }

        val bootTime = System.currentTimeMillis() - SystemClock.elapsedRealtime()
        val activeThisBoot = time > 0 && time >= bootTime - BOOT_TOLERANCE_MS

        var state = ModuleActivationState.INACTIVE
        var reason: ModuleRestartReason? = null
        if (api <= 0 && version <= 0) {
            if (withinInstallGrace(context) && isLsposedInstalled(context)) {
                state = ModuleActivationState.RESTART_REQUIRED
                reason = ModuleRestartReason.FIRST_INSTALL
            }
        } else if (!activeThisBoot) {
            // 本次开机后没有任何心跳：模块没有在运行
            state = ModuleActivationState.INACTIVE
        } else if (version != BuildConfig.MODULE_VERSION) {
            // 心跳版本落后于当前安装的版本
            state = ModuleActivationState.RESTART_REQUIRED
            reason = ModuleRestartReason.MODULE_UPDATED
        } else if (signature != BuildConfig.HOOK_SIGNATURE) {
            // 版本号没变但 Hook 源码变了（或旧版本没有上报指纹）
            state = ModuleActivationState.RESTART_REQUIRED
            reason = ModuleRestartReason.HOOK_CHANGED
        } else if (api < 100) {
            // 传统 Xposed 无法加载 Modern API
            state = ModuleActivationState.INACTIVE
        } else {
            state = ModuleActivationState.ACTIVE
        }

        return ModuleActivationStatus(
            state = state,
            apiVersion = api,
            runningVersion = version,
            restartReason = reason,
        )
    }

    /** 安装或更新后的短时间内视为“首次激活/更新后待重启”。 */
    private fun withinInstallGrace(context: Context): Boolean {
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val changed = maxOf(info.lastUpdateTime, info.firstInstallTime)
            val age = System.currentTimeMillis() - changed
            age in 0..FIRST_INSTALL_GRACE_MS
        } catch (_: Throwable) {
            false
        }
    }

    private fun isLsposedInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(LSPOSED_PACKAGE, 0)
            true
        } catch (_: Throwable) {
            false
        }
    }
}
