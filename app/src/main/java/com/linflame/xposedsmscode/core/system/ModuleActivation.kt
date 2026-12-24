package com.linflame.xposedsmscode.core.system

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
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

    /** 首次安装/启用，或只有系统、旧版匿名心跳，尚未确认电话进程已运行。 */
    FIRST_INSTALL,
}

data class ModuleActivationStatus(
    val state: ModuleActivationState,
    val apiVersion: Int,
    val runningVersion: Int,
    val restartReason: ModuleRestartReason? = null,
)

/** 旧版无前缀偏好和 Settings.Global 混有普通 IPC、系统和电话状态，不能迁移成电话心跳。 */
object ModuleActivation {

    const val STATUS_PREFS = "module_status"
    private const val LAST_PROBE = "last_completed_probe_start"

    /** 刚安装/更新后还没有心跳时的宽限期，此期间提示“需重启”。 */
    private const val FIRST_INSTALL_GRACE_MS = 30L * 60L * 1000L
    private const val LSPOSED_PACKAGE = "org.lsposed.manager"

    private fun preferences(context: Context) = context.getSharedPreferences(STATUS_PREFS, Context.MODE_PRIVATE)

    private fun bootCount(context: Context): Int = try {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    } catch (_: RuntimeException) {
        -1 // 部分 ROM 不开放 BOOT_COUNT，仍检查时间是否落在本次开机之后。
    }

    private fun snapshot(prefs: SharedPreferences, now: Long, boot: Int): ActivationHeartbeats {
        // 同一份快照读取所有字段，不拼接两次并发心跳的时间、版本或签名。
        val values = prefs.all
        val stored = HeartbeatSource.entries.associateWith { source ->
            val key = source.key
            HookHeartbeat(
                values["$key.api"] as? Int ?: -1,
                values["$key.version"] as? Int ?: -1,
                values["$key.signature"] as? String ?: "",
                values["$key.time"] as? Long ?: 0L,
                values["$key.boot"] as? Int ?: -1,
            )
        }
        return ActivationHeartbeats(
            stored, now, now - SystemClock.elapsedRealtime(), boot, values[LAST_PROBE] as? Long ?: 0L,
        )
    }

    /** 只供已经通过 Access.PHONE 校验的 Provider 心跳使用。 */
    @JvmStatic
    fun recordPhoneHeartbeat(context: Context, extras: Bundle): Boolean =
        record(context, extras, viaPhoneProvider = true)

    internal fun recordPong(context: Context, extras: Bundle) =
        record(context, extras, viaPhoneProvider = false)

    @Synchronized
    private fun record(context: Context, extras: Bundle, viaPhoneProvider: Boolean): Boolean {
        val source = HeartbeatSource.resolve(extras.getString("fromPackage"), viaPhoneProvider) ?: return false
        val now = System.currentTimeMillis()
        val boot = bootCount(context)
        val beat = HookHeartbeat(
            extras.getInt("apiVersion", -1),
            extras.getInt("moduleVersion", -1),
            extras.getString("hookSignature").orEmpty(),
            extras.getLong("timestamp", if (viaPhoneProvider || source == HeartbeatSource.LEGACY) now else 0L),
            boot,
        )
        val prefs = preferences(context)
        if (!snapshot(prefs, now, boot).accepts(source, beat)) return false
        val key = source.key
        prefs.edit()
            .putInt("$key.api", beat.api)
            .putInt("$key.version", beat.version)
            .putString("$key.signature", beat.signature)
            .putLong("$key.time", beat.timestamp)
            .putInt("$key.boot", beat.bootCount)
            .apply()
        return true
    }

    /** 只有前台探测超时才过期，避免刚打开页面时先清空再点亮或空闲时误判。 */
    @Synchronized
    internal fun expireUnanswered(context: Context, probeStart: Long) {
        val prefs = preferences(context)
        val now = System.currentTimeMillis()
        if (probeStart > now || prefs.getLong(LAST_PROBE, 0L) in probeStart..now) return
        prefs.edit().putLong(LAST_PROBE, probeStart).apply()
    }

    fun status(context: Context): ModuleActivationStatus {
        val beats = snapshot(preferences(context), System.currentTimeMillis(), bootCount(context))
        return beats.status(BuildConfig.MODULE_VERSION, BuildConfig.HOOK_SIGNATURE) {
            withinInstallGrace(context) && isLsposedInstalled(context)
        }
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
