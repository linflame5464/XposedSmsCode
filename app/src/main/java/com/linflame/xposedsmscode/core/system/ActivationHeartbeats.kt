package com.linflame.xposedsmscode.core.system

import com.linflame.xposedsmscode.BuildConfig
import com.linflame.xposedsmscode.core.constant.ModulePlatform

/** 旧版 PONG 没有来源，不能据此认定电话进程已加载。 */
internal enum class HeartbeatSource(val key: String) {
    PHONE("phone"), SYSTEM("system"), LEGACY("legacy");

    companion object {
        fun resolve(fromPackage: String?, viaPhoneProvider: Boolean): HeartbeatSource? =
            when (fromPackage) {
                "com.android.phone" -> PHONE
                "android" -> if (viaPhoneProvider) null else SYSTEM
                null, "" -> if (viaPhoneProvider) PHONE else LEGACY
                else -> null
            }
    }
}

internal data class HookHeartbeat(
    val api: Int,
    val version: Int,
    val signature: String,
    val timestamp: Long,
    val bootCount: Int,
)

/** 只比较同一进程内的时间；system_server 不参与电话进程的新旧判断。 */
internal class ActivationHeartbeats(
    stored: Map<HeartbeatSource, HookHeartbeat>,
    private val now: Long,
    bootTime: Long,
    private val bootCount: Int,
    lastCompletedProbe: Long = 0L,
) {
    // 保留已完成探测的时间边界，防止过期后又收到排队的旧广播，重新点亮状态。
    private val earliest = lastCompletedProbe.takeIf { it in bootTime..now } ?: bootTime

    private fun valid(beat: HookHeartbeat): Boolean =
        ModulePlatform.supportsRuntimeApi(beat.api) && beat.version > 0 && beat.timestamp > 0 &&
            beat.timestamp in earliest..now &&
            (bootCount < 0 || beat.bootCount < 0 || beat.bootCount == bootCount)

    private val current = stored.filterValues(::valid)

    fun accepts(source: HeartbeatSource, incoming: HookHeartbeat): Boolean {
        if (!valid(incoming)) return false
        val previous = current[source] ?: return true
        // 同一次电话心跳的 Provider 和广播可重复到达，但迟到的旧消息不能回滚状态。
        return incoming == previous || incoming.timestamp > previous.timestamp
    }

    fun status(version: Int, signature: String, firstInstall: () -> Boolean): ModuleActivationStatus {
        val phone = current[HeartbeatSource.PHONE]
        val beat = phone ?: current[HeartbeatSource.SYSTEM] ?: current[HeartbeatSource.LEGACY]
        if (beat == null) {
            return if (firstInstall()) {
                ModuleActivationStatus(ModuleActivationState.RESTART_REQUIRED, -1, -1, ModuleRestartReason.FIRST_INSTALL)
            } else {
                ModuleActivationStatus(ModuleActivationState.INACTIVE, -1, -1)
            }
        }
        val reason = when {
            beat.version != version -> ModuleRestartReason.MODULE_UPDATED
            beat.signature.isBlank() || beat.signature != signature -> ModuleRestartReason.HOOK_CHANGED
            phone == null -> ModuleRestartReason.FIRST_INSTALL
            else -> null
        }
        val state = if (reason == null) ModuleActivationState.ACTIVE else ModuleActivationState.RESTART_REQUIRED
        return ModuleActivationStatus(state, beat.api, beat.version, reason)
    }
}
