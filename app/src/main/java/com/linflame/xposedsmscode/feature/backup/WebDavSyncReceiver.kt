package com.linflame.xposedsmscode.feature.backup

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.core.log.XLog
import java.util.concurrent.Executors

class WebDavSyncReceiver : BroadcastReceiver() {

    companion object {
        private val executor = Executors.newSingleThreadExecutor()
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        executor.execute {
            try {
                val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
                // An alarm may already have been delivered when the user disabled sync.
                if (prefs.getBoolean(PrefConst.KEY_WEBDAV_SCHEDULE, false) && WebDavSync.hasConfig(context)) {
                    val scope = BackupScope.fromValue(
                        prefs.getString(PrefConst.KEY_WEBDAV_SCHEDULE_SCOPE, null)
                    )
                    val result = WebDavSync.syncScheduled(context, scope)
                    if (result == null) {
                        XLog.i("WebDAV scheduled sync skipped: another transfer is active")
                        return@execute
                    }
                    prefs.edit()
                        .putLong(PrefConst.KEY_WEBDAV_LAST_SYNC, System.currentTimeMillis())
                        .putString(PrefConst.KEY_WEBDAV_LAST_RESULT, "")
                        .putLong(PrefConst.KEY_WEBDAV_LAST_FAIL_TIME, 0L)
                        .apply()
                    XLog.i(
                        "WebDAV scheduled sync completed (scope=%s): imported=%d uploaded=%d",
                        scope.value,
                        result.importedRecords,
                        result.uploadedRecords,
                    )
                }
            } catch (t: Throwable) {
                XLog.e("WebDAV scheduled sync failed", t)
                context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(
                        PrefConst.KEY_WEBDAV_LAST_RESULT,
                        t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName,
                    )
                    .putLong(PrefConst.KEY_WEBDAV_LAST_FAIL_TIME, System.currentTimeMillis())
                    .apply()
            } finally {
                try {
                    WebDavSyncScheduler.schedule(context, force = true)
                } finally {
                    pending.finish()
                }
            }
        }
    }
}
