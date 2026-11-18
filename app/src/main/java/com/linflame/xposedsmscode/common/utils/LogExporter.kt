package com.linflame.xposedsmscode.common.utils

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * 把 XLog 的日志文件导出到「下载」目录，方便取出来排查。
 *
 * <p>日志由电话进程（uid radio）写在 /data/misc/radio/xsmscode/ 下，
 * 该目录的 SELinux 类型与权限只允许 radio 访问，App 直接读不到，
 * 所以这里通过 `su -c cat` 取内容（本模块本来就依赖 root）。</p>
 */
object LogExporter {

    data class Result(val fileName: String, val uri: Uri)

    /**
     * 导出日志。没有任何日志或取不到 root 时返回 null。
     */
    fun export(context: Context): Result? {
        val content = readLogAsRoot() ?: return null
        if (content.isBlank()) return null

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
            out.write(content.toByteArray(Charsets.UTF_8))
        } ?: return null

        return Result(fileName, uri)
    }

    /**
     * 按时间顺序拼接轮转日志：先 .1（旧）再当前日志。
     */
    private fun readLogAsRoot(): String? {
        val dir = XLog.LOG_DIR_PATH
        val name = XLog.LOG_FILE_NAME
        val command = "cat '$dir/$name.1' 2>/dev/null; cat '$dir/$name' 2>/dev/null"
        return try {
            val process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            if (!process.waitFor(20, TimeUnit.SECONDS)) {
                process.destroy()
                return null
            }
            if (process.exitValue() != 0 && output.isEmpty()) null else output
        } catch (_: Throwable) {
            null
        }
    }
}
