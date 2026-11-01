package com.linflame.xposedsmscode.feature.record

import android.content.Context
import com.linflame.xposedsmscode.common.constant.PrefConst
import com.linflame.xposedsmscode.data.db.DBManager

object RecordCleaner {

    private const val DAY_MILLIS = 24L * 60L * 60L * 1000L

    fun clearBefore(context: Context, cutoffMillis: Long): Int {
        val db = DBManager.get(context)
        val old = db.queryAllSmsMsg().filter { it.date < cutoffMillis && !it.isFavorite() }
        if (old.isNotEmpty()) db.removeSmsMsgList(old)
        return old.size
    }

    fun clearDaysAgo(context: Context, days: Int): Int {
        if (days <= 0) return 0
        return clearBefore(context, System.currentTimeMillis() - days * DAY_MILLIS)
    }

    /**
     * 自动清理规则在应用启动和打开历史记录时执行。
     */
    fun cleanupScheduled(context: Context): Int {
        val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(PrefConst.KEY_RECORD_AUTO_CLEAR_ENABLED, false)) return 0
        val days = prefs.getInt(PrefConst.KEY_RECORD_AUTO_CLEAR_DAYS, 0)
        return clearDaysAgo(context, days)
    }
}
