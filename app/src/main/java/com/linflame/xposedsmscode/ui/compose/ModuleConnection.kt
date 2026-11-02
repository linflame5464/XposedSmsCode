package com.linflame.xposedsmscode.ui.compose

import android.content.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.linflame.xposedsmscode.BuildConfig
import com.linflame.xposedsmscode.common.utils.PrefSyncUtils

@Composable
fun ModuleConnection(context: Context) {
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == "com.linflame.xposedsmscode.ACTION_REQUEST_PREF_SYNC") {
                    PrefSyncUtils.broadcastPreferences(context)
                } else {
                    context.getSharedPreferences("module_status", Context.MODE_PRIVATE).edit()
                        .putBoolean("is_activated", true)
                        .putInt("api_version", intent.getIntExtra("apiVersion", 102))
                        .putInt("module_version", intent.getIntExtra("moduleVersion", BuildConfig.MODULE_VERSION))
                        .putString("hook_signature", intent.getStringExtra("hookSignature").orEmpty())
                        .putLong("last_heartbeat", System.currentTimeMillis()).apply()
                }
            }
        }
        val filter = IntentFilter("com.linflame.xposedsmscode.ACTION_PONG_ACTIVATION")
        filter.addAction("com.linflame.xposedsmscode.ACTION_REQUEST_PREF_SYNC")
        context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        PrefSyncUtils.broadcastPreferences(context)
        listOf(null, "com.android.phone", "android").forEach {
            context.sendBroadcast(Intent("com.linflame.xposedsmscode.ACTION_PING_ACTIVATION").setPackage(it))
        }
    }
}
