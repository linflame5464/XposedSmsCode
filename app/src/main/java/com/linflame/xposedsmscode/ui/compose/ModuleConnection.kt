package com.linflame.xposedsmscode.ui.compose

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.core.content.ContextCompat
import com.linflame.xposedsmscode.core.constant.ModulePlatform
import com.linflame.xposedsmscode.core.prefs.PrefSyncUtils
import com.linflame.xposedsmscode.core.system.ModuleActivation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val PONG = "com.linflame.xposedsmscode.ACTION_PONG_ACTIVATION"
private const val PROBE_TIMEOUT_MS = 5_000L

@Composable
fun ModuleConnection(context: Context) {
    if (!ModulePlatform.supportsIntegration()) return
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    PrefSyncUtils.ACTION_REQUEST_PREF_SYNC -> PrefSyncUtils.broadcastPreferences(context)
                    PONG -> intent.extras?.let { ModuleActivation.recordPong(context, it) }
                }
            }
        }
        val filter = IntentFilter(PONG)
        filter.addAction(PrefSyncUtils.ACTION_REQUEST_PREF_SYNC)
        // 限制发送方；不能把广播自报的 fromPackage 当作身份验证。
        ContextCompat.registerReceiver(
            context, receiver, filter, Manifest.permission.MODIFY_PHONE_STATE, null,
            ContextCompat.RECEIVER_EXPORTED
        )
        onDispose { context.unregisterReceiver(receiver) }
    }
    val scope = rememberCoroutineScope()
    LifecycleResumeEffect(context) {
        PrefSyncUtils.broadcastPreferences(context)
        val probeStart = System.currentTimeMillis()
        listOf("com.android.phone", "android").forEach {
            context.sendBroadcast(Intent("com.linflame.xposedsmscode.ACTION_PING_ACTIVATION").setPackage(it))
        }
        val timeout = scope.launch {
            delay(PROBE_TIMEOUT_MS)
            ModuleActivation.expireUnanswered(context, probeStart)
        }
        onPauseOrDispose { timeout.cancel() }
    }
}
