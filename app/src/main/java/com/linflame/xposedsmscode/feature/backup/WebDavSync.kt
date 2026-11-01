package com.linflame.xposedsmscode.feature.backup

import android.content.Context
import android.net.Uri
import com.linflame.xposedsmscode.common.constant.PrefConst
import com.linflame.xposedsmscode.common.utils.AppIconRuleStore
import com.linflame.xposedsmscode.common.utils.PrefSyncUtils
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets

object WebDavSync {

    data class Result(
        val cloudFound: Boolean,
        val importedRecords: Int,
        val uploadedRecords: Int,
        val cloudTrimmed: Int,
    )

    data class RestoreResult(
        val cloudFound: Boolean,
        val importedRecords: Int,
        val cloudTrimmed: Int,
    )

    fun sync(context: Context): Result {
        val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        val url = prefs.getString(PrefConst.KEY_WEBDAV_URL, "").orEmpty().trim()
        require(url.isNotEmpty()) { "WebDAV URL is empty" }
        val client = WebDavClient(
            baseUrl = url,
            userName = prefs.getString(PrefConst.KEY_WEBDAV_USER, "").orEmpty(),
            password = prefs.getString(PrefConst.KEY_WEBDAV_PASSWORD, "").orEmpty(),
        )
        val trimEnabled = prefs.getBoolean(PrefConst.KEY_WEBDAV_TRIM_CLOUD, false)
        val retentionDays = prefs.getInt(PrefConst.KEY_RECORD_AUTO_CLEAR_DAYS, 30)
            .takeIf { it > 0 } ?: 30
        val cutoff = System.currentTimeMillis() - retentionDays * DAY_MILLIS

        val cloudFile = File(context.cacheDir, "webdav-download.json")
        val uploadFile = File(context.cacheDir, "webdav-upload.json")
        var imported = 0
        var trimmed = 0
        try {
            val cloud = client.download()
            if (cloud != null) {
                var json = JSONObject(String(cloud, StandardCharsets.UTF_8))
                if (trimEnabled) {
                    val before = json.optJSONArray(BackupConst.KEY_RECORDS)?.length() ?: 0
                    json = trimRecords(json, cutoff)
                    trimmed += before - (json.optJSONArray(BackupConst.KEY_RECORDS)?.length() ?: 0)
                }
                stripWebDavSettings(json)
                cloudFile.writeText(json.toString(), StandardCharsets.UTF_8)
                imported = AllDataBackup.importAll(context, Uri.fromFile(cloudFile))
                check(imported >= 0) { "Failed to merge cloud data" }
                PrefSyncUtils.broadcastPreferences(context)
                AppIconRuleStore.applyToRecords(context)
            }

            check(AllDataBackup.exportAll(context, Uri.fromFile(uploadFile))) {
                "Failed to build local backup"
            }
            var uploadJson = JSONObject(uploadFile.readText(StandardCharsets.UTF_8))
            stripWebDavSettings(uploadJson)
            if (trimEnabled) {
                val before = uploadJson.optJSONArray(BackupConst.KEY_RECORDS)?.length() ?: 0
                uploadJson = trimRecords(uploadJson, cutoff)
                trimmed += before - (uploadJson.optJSONArray(BackupConst.KEY_RECORDS)?.length() ?: 0)
            }
            val uploadBytes = uploadJson.toString().toByteArray(StandardCharsets.UTF_8)
            client.upload(uploadBytes)
            val uploaded = uploadJson.optJSONArray(BackupConst.KEY_RECORDS)?.length() ?: 0
            return Result(
                cloudFound = cloud != null,
                importedRecords = imported,
                uploadedRecords = uploaded,
                cloudTrimmed = trimmed,
            )
        } finally {
            cloudFile.delete()
            uploadFile.delete()
        }
    }

    /** Pull the cloud copy, merge it locally, and do not upload anything. */
    fun restore(context: Context): RestoreResult {
        val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        val url = prefs.getString(PrefConst.KEY_WEBDAV_URL, "").orEmpty().trim()
        require(url.isNotEmpty()) { "WebDAV URL is empty" }
        val client = WebDavClient(
            baseUrl = url,
            userName = prefs.getString(PrefConst.KEY_WEBDAV_USER, "").orEmpty(),
            password = prefs.getString(PrefConst.KEY_WEBDAV_PASSWORD, "").orEmpty(),
        )
        val trimEnabled = prefs.getBoolean(PrefConst.KEY_WEBDAV_TRIM_CLOUD, false)
        val retentionDays = prefs.getInt(PrefConst.KEY_RECORD_AUTO_CLEAR_DAYS, 30)
            .takeIf { it > 0 } ?: 30
        val cutoff = System.currentTimeMillis() - retentionDays * DAY_MILLIS
        val cloudFile = File(context.cacheDir, "webdav-restore.json")
        try {
            val cloud = client.download() ?: return RestoreResult(false, 0, 0)
            var json = JSONObject(String(cloud, StandardCharsets.UTF_8))
            var trimmed = 0
            if (trimEnabled) {
                val before = json.optJSONArray(BackupConst.KEY_RECORDS)?.length() ?: 0
                json = trimRecords(json, cutoff)
                trimmed = before - (json.optJSONArray(BackupConst.KEY_RECORDS)?.length() ?: 0)
            }
            stripWebDavSettings(json)
            cloudFile.writeText(json.toString(), StandardCharsets.UTF_8)
            val imported = AllDataBackup.importAll(context, Uri.fromFile(cloudFile))
            check(imported >= 0) { "Failed to merge cloud data" }
            PrefSyncUtils.broadcastPreferences(context)
            AppIconRuleStore.applyToRecords(context)
            return RestoreResult(true, imported, trimmed)
        } finally {
            cloudFile.delete()
        }
    }

    fun hasConfig(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getString(PrefConst.KEY_WEBDAV_URL, "").orEmpty().isNotBlank()
    }

    private fun trimRecords(root: JSONObject, cutoff: Long): JSONObject {
        val records = root.optJSONArray(BackupConst.KEY_RECORDS) ?: return root
        val kept = JSONArray()
        for (i in 0 until records.length()) {
            val record = records.optJSONObject(i) ?: continue
            val date = record.optLong(BackupConst.KEY_DATE, 0L)
            val favorite = record.optBoolean(BackupConst.KEY_FAVORITE, false)
            if (date >= cutoff || favorite) kept.put(record)
        }
        root.put(BackupConst.KEY_RECORDS, kept)
        return root
    }

    /** Never send WebDAV credentials to/from the cloud. */
    private fun stripWebDavSettings(root: JSONObject) {
        val settings = root.optJSONObject(BackupConst.KEY_SETTINGS) ?: return
        val names = settings.keys().asSequence().toList()
        names.forEach { name ->
            if (name.startsWith("pref_webdav_")) settings.remove(name)
        }
    }

    private const val DAY_MILLIS = 24L * 60L * 60L * 1000L
}
