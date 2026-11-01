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
                    WebDavSync.sync(context)
                    XLog.i("WebDAV scheduled sync completed")
                }
            } catch (t: Throwable) {
                XLog.e("WebDAV scheduled sync failed", t)
                context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(PrefConst.KEY_WEBDAV_LAST_RESULT, t.message.orEmpty())
                    .apply()
            } finally {
                pending.finish()
            }
        }
    }
}
