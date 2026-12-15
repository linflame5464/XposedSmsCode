package com.linflame.xposedsmscode.feature.backup

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.core.log.XLog

object WebDavSyncScheduler {

    private const val REQUEST_CODE = 4317
    private const val KEY_NEXT_SYNC = "pref_webdav_next_sync"

    /**
     * @param force true 时从当前时间重新计算下一次同步；普通启动只恢复已保存的时间，
     *              避免每次打开应用都把定时任务往后推 24 小时。
     */
    @Synchronized
    fun schedule(context: Context, force: Boolean = false) {
        val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, WebDavSyncReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.cancel(pendingIntent)
        if (!prefs.getBoolean(PrefConst.KEY_WEBDAV_SCHEDULE, false)) {
            prefs.edit().remove(KEY_NEXT_SYNC).apply()
            return
        }
        if (!WebDavSync.hasConfig(context)) {
            prefs.edit().remove(KEY_NEXT_SYNC).apply()
            return
        }
        val hours = prefs.getInt(PrefConst.KEY_WEBDAV_INTERVAL_HOURS, 24)
            .coerceIn(1, 24 * 7)
        val interval = hours * 60L * 60L * 1000L
        val now = System.currentTimeMillis()
        val stored = prefs.getLong(KEY_NEXT_SYNC, 0L)
        val next = when {
            force || stored <= now -> now + interval
            else -> stored
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pendingIntent)
        prefs.edit().putLong(KEY_NEXT_SYNC, next).apply()
        XLog.i("WebDAV next sync scheduled at %d", next)
    }
}
