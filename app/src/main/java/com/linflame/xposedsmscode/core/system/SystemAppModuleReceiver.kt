package com.linflame.xposedsmscode.core.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.linflame.xposedsmscode.core.constant.ModulePlatform
import java.util.concurrent.Executors

/**
 * 应用更新完成后触发一次系统固化模块刷新。
 *
 * 即使更新后没有打开应用，系统也会发送 MY_PACKAGE_REPLACED，
 * 这里在后台线程把模块内容同步到当前版本。
 */
class SystemAppModuleReceiver : BroadcastReceiver() {

    companion object {
        private val executor = Executors.newSingleThreadExecutor()
    }

    override fun onReceive(context: Context, intent: Intent?) {
        if (!ModulePlatform.supportsIntegration() || intent?.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        val appContext = context.applicationContext
        executor.execute {
            try {
                SystemAppModule.syncAfterUpdate(appContext)
            } finally {
                pending.finish()
            }
        }
    }
}
