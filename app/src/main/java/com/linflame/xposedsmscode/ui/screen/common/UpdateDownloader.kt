package com.linflame.xposedsmscode.ui.screen.common

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.common.constant.PrefConst

/** 把更新 APK 直接下载到系统 Download 目录，完成后交给安装器。 */
object UpdateDownloader {
    private const val KEY_DOWNLOAD_ID = "pref_update_download_id"

    fun start(context: Context, version: String, url: String): Boolean {
        if (url.isBlank() || !url.substringBefore('?').endsWith(".apk", ignoreCase = true)) {
            return false
        }
        val manager = context.getSystemService(DownloadManager::class.java) ?: return false
        val fileName = "XposedSmsCode-${version.ifBlank { "latest" }}.apk"
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(fileName)
            .setDescription(context.getString(R.string.update_downloading))
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
        val id = runCatching { manager.enqueue(request) }.getOrNull() ?: return false
        context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_DOWNLOAD_ID, id)
            .apply()
        return true
    }

}

class UpdateDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
        val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
        if (id < 0) return
        val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        if (prefs.getLong("pref_update_download_id", -1L) != id) return
        prefs.edit().remove("pref_update_download_id").apply()

        val manager = context.getSystemService(DownloadManager::class.java) ?: return
        val uri = manager.getUriForDownloadedFile(id) ?: return
        val install = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(install) }.onFailure {
            Toast.makeText(context, R.string.update_install_failed, Toast.LENGTH_LONG).show()
        }
    }
}
