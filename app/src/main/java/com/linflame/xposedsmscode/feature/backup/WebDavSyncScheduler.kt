package com.linflame.xposedsmscode.feature.backup

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.linflame.xposedsmscode.common.constant.PrefConst

object WebDavSyncScheduler {

    private const val REQUEST_CODE = 4317

    fun schedule(context: Context) {
        val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, WebDavSyncReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.cancel(pendingIntent)
        if (!prefs.getBoolean(PrefConst.KEY_WEBDAV_SCHEDULE, false)) return
        if (!WebDavSync.hasConfig(context)) return
        val hours = prefs.getInt(PrefConst.KEY_WEBDAV_INTERVAL_HOURS, 24)
            .coerceIn(1, 24 * 7)
        val interval = hours * 60L * 60L * 1000L
        alarmManager.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            android.os.SystemClock.elapsedRealtime() + interval,
            interval,
            pendingIntent,
        )
    }
}
