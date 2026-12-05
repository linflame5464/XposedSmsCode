package com.linflame.xposedsmscode.feature.backup

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.linflame.xposedsmscode.common.constant.PrefConst
import com.linflame.xposedsmscode.common.utils.XLog
import java.util.concurrent.Executors

class WebDavSyncReceiver : BroadcastReceiver() {

    companion object {
        private val executor = Executors.newSingleThreadExecutor()
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        executor.execute {
            try {
                if (WebDavSync.hasConfig(context)) {
                    val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
                    val scope = BackupScope.fromValue(
                        prefs.getString(PrefConst.KEY_WEBDAV_SCHEDULE_SCOPE, null)
                    )
                    val result = WebDavSync.sync(context, scope, forceMerge = true)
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
                WebDavSyncScheduler.schedule(context, force = true)
                pending.finish()
            }
        }
    }
}


