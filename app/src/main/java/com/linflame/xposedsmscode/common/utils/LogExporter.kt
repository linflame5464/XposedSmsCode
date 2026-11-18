package com.linflame.xposedsmscode.common.utils

import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 把 hook 的运行日志导出到「下载」目录。
 *
 * <p>日志文件在电话进程的私有目录里，App 读不到、也不要求 root，
 * 所以走广播：发 [LogExportProtocol.ACTION_REQUEST]，
 * 电话进程读到内容后用 [LogExportProtocol.ACTION_RESULT] 回传。</p>
 */
object LogExporter {

    data class Result(val fileName: String, val uri: Uri)

    private const val TIMEOUT_MS = 6000L

    /**
     * 导出日志。没有日志、或电话进程没响应（模块未激活）时返回 null。
     */
    suspend fun export(context: Context): Result? {
        val text = requestLogText(context) ?: return null
        if (text.isBlank()) return null

        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val fileName = "XposedSmsCode-log-$stamp.txt"

        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, "text/plain")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }

        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = context.contentResolver.insert(collection, values) ?: return null
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
        } ?: return null

        return Result(fileName, uri)
    }

    private suspend fun requestLogText(context: Context): String? {
        val pending = CompletableDeferred<String>()

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != LogExportProtocol.ACTION_RESULT) return
                pending.complete(intent.getStringExtra(LogExportProtocol.EXTRA_TEXT) ?: "")
            }
        }

        val filter = IntentFilter(LogExportProtocol.ACTION_RESULT)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }

        return try {
            // 注意：这里不能 setPackage(自己)，否则只会投递给本 App 自己的 receiver；
            // 真正处理请求的 receiver 在 com.android.phone 进程里。
            context.sendBroadcast(Intent(LogExportProtocol.ACTION_REQUEST))
            withTimeoutOrNull(TIMEOUT_MS) { pending.await() }
        } finally {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }
}
