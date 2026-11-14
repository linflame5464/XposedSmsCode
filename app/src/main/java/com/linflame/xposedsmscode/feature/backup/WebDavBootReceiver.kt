package com.linflame.xposedsmscode.feature.backup

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** 重启后 AlarmManager 的定时任务会丢失，开机时重新挂上。 */
class WebDavBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            WebDavSyncScheduler.schedule(context)
        }
    }
}
