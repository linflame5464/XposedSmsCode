package com.linflame.xposedsmscode.core.log

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 模块日志的读取/清空/保存。
 *
 * <p>日志文件在电话进程的私有目录里，App 读不到、也不要求 root，
 * 所以读写都走广播：发请求 → 电话进程读/删自己的文件 → 广播回传结果。</p>
 */
object LogExporter {

    private const val TIMEOUT_MS = 6000L

    /** 收到完整广播后，使用本次导出时设置页的语言排版，不依赖电话进程的语言。 */
    suspend fun fetchText(context: Context): String? =
        request(context, LogExportProtocol.ACTION_REQUEST, LogExportProtocol.ACTION_RESULT) { intent ->
            intent.getStringExtra(LogExportProtocol.EXTRA_TEXT) ?: ""
        }?.let { raw -> LogReport.render(raw) { id -> context.getString(id) } }

    /** 清空日志（当前 + 轮转历史）。 */
    suspend fun clear(context: Context): Boolean =
        request(context, LogExportProtocol.ACTION_CLEAR, LogExportProtocol.ACTION_CLEAR_RESULT) { intent ->
            intent.getBooleanExtra(LogExportProtocol.EXTRA_OK, false)
        } ?: false

    /** 把文本写入用户选定的 URI（SAF）。 */
    fun writeTo(context: Context, uri: Uri, text: String): Boolean = runCatching {
        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
        } ?: return false
        true
    }.getOrDefault(false)

    /** 默认打开「下载」目录。 */
    fun defaultDownloadUri(): Uri =
        Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload")

    private suspend fun <T> request(
        context: Context,
        requestAction: String,
        resultAction: String,
        extract: (Intent) -> T?,
    ): T? {
        val pending = CompletableDeferred<T?>()

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != resultAction) return
                if (!pending.isCompleted) pending.complete(extract(intent))
            }
        }

        val filter = IntentFilter(resultAction)
        ContextCompat.registerReceiver(
            context, receiver, filter, android.Manifest.permission.MODIFY_PHONE_STATE,
            null, ContextCompat.RECEIVER_EXPORTED
        )

        return try {
            context.sendBroadcast(Intent(requestAction).setPackage("com.android.phone"))
            withTimeoutOrNull(TIMEOUT_MS) { pending.await() }
        } finally {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }
}
