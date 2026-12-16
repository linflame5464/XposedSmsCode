package com.linflame.xposedsmscode.feature.backup

import android.content.Context
import android.net.Uri
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.core.util.AppIconRuleStore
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
    )

    /**
     * 备份到云端。云端始终只保留一个 JSON，内含设置/记录/规则；
     * 按 [scope] 只替换其中对应部分，未包含的部分沿用云端原内容。
     *
     * 1. 记录范围：先拉取云端记录合并到本机（不预先裁剪，避免丢数据）；
     * 2. 用本机当前数据生成完整备份；
     * 3. 按范围把对应部分写回云端文件后整体上传。
     */
    fun sync(context: Context, scope: BackupScope = BackupScope.ALL): Result =
        WebDavTransfers.manual { syncLocked(context, scope, forceMerge = false) }

    fun syncScheduled(context: Context, scope: BackupScope): Result? =
        WebDavTransfers.scheduled { syncLocked(context, scope, forceMerge = true) }

    private fun syncLocked(context: Context, scope: BackupScope, forceMerge: Boolean): Result {
        val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        val url = prefs.getString(PrefConst.KEY_WEBDAV_URL, "").orEmpty().trim()
        require(url.isNotEmpty()) { "WebDAV URL is empty" }
        val client = WebDavClient(
            baseUrl = url,
            userName = prefs.getString(PrefConst.KEY_WEBDAV_USER, "").orEmpty(),
            password = prefs.getString(PrefConst.KEY_WEBDAV_PASSWORD, "").orEmpty(),
        )
        val trimEnabled = prefs.getBoolean(PrefConst.KEY_WEBDAV_TRIM_CLOUD, false)
        // 定时同步固定合并，避免多设备共用一个账户时互相覆盖记录
        val overwriteCloud = !forceMerge
            && prefs.getBoolean(PrefConst.KEY_WEBDAV_OVERWRITE_CLOUD, false)
        val retentionDays = prefs.getInt(PrefConst.KEY_RECORD_AUTO_CLEAR_DAYS, 30)
            .takeIf { it > 0 } ?: 30
        val cutoff = System.currentTimeMillis() - retentionDays * DAY_MILLIS

        val cloudFile = File(context.cacheDir, "webdav-download.json")
        val uploadFile = File(context.cacheDir, "webdav-upload.json")
        var imported = 0
        var trimmed = 0
        try {
            // 覆盖模式且范围是全部数据时不需要云端内容，直接上传本机数据
            val needsCloud = !overwriteCloud || scope != BackupScope.ALL
            val cloud = if (needsCloud) client.download() else null
            var cloudJson: JSONObject? = null
            if (cloud != null) {
                cloudFile.writeBytes(cloud)
                cloudJson = JSONObject(String(cloud, StandardCharsets.UTF_8))
                stripWebDavSettings(cloudJson)
                if (scope.includesRecords && !overwriteCloud) {
                    // 先合并云端记录到本机数据库，再上传，保证旧记录不会在合并前被丢弃。
                    if (scope.includesSettings && cloudJson.has(BackupConst.KEY_RULES)) {
                        RuleImporter(cloudFile).use { it.doImport(context, true) }
                    }
                    imported = AllDataBackup.importRecords(context, Uri.fromFile(cloudFile))
                    check(imported >= 0) { "Failed to merge cloud records" }
                    AppIconRuleStore.applyToRecords(context)
                }
            }

            check(AllDataBackup.exportAll(context, Uri.fromFile(uploadFile))) {
                "Failed to build local backup"
            }
            val localJson = JSONObject(uploadFile.readText(StandardCharsets.UTF_8))
            stripWebDavSettings(localJson)

            var uploadJson = when (scope) {
                BackupScope.ALL -> localJson
                BackupScope.SETTINGS -> mergeSections(
                    cloudJson, localJson,
                    listOf(BackupConst.KEY_SETTINGS, BackupConst.KEY_RULES),
                )
                BackupScope.RECORDS -> mergeSections(
                    cloudJson, localJson,
                    listOf(BackupConst.KEY_RECORDS),
                )
            }
            if (scope.includesRecords && trimEnabled) {
                val before = uploadJson.optJSONArray(BackupConst.KEY_RECORDS)?.length() ?: 0
                uploadJson = trimRecords(uploadJson, cutoff)
                trimmed = before - (uploadJson.optJSONArray(BackupConst.KEY_RECORDS)?.length() ?: 0)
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

    /**
     * 用 [source] 里 [keys] 指定的部分覆盖 [base]，其余保持云端原内容。
     * [base] 为空（云端还没有文件）时只写入选中的部分和版本号。
     */
    private fun mergeSections(base: JSONObject?, source: JSONObject, keys: List<String>): JSONObject {
        val out = if (base == null) JSONObject() else JSONObject(base.toString())
        keys.forEach { key ->
            val value = source.opt(key)
            if (value != null) out.put(key, value) else out.remove(key)
        }
        // 版本号始终用本机的，避免旧云端文件把它带回去
        out.put(BackupConst.KEY_VERSION, BackupConst.BACKUP_VERSION)
        return out
    }

    /**
     * 从云端恢复：按 [scope] 只导入对应部分，不上传。
     * 设置范围是覆盖本机；记录范围是合并，避免覆盖本机已有历史。
     */
    fun restore(context: Context, scope: BackupScope = BackupScope.ALL): RestoreResult =
        WebDavTransfers.manual { restoreLocked(context, scope) }

    private fun restoreLocked(context: Context, scope: BackupScope): RestoreResult {
        val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        val url = prefs.getString(PrefConst.KEY_WEBDAV_URL, "").orEmpty().trim()
        require(url.isNotEmpty()) { "WebDAV URL is empty" }
        val client = WebDavClient(
            baseUrl = url,
            userName = prefs.getString(PrefConst.KEY_WEBDAV_USER, "").orEmpty(),
            password = prefs.getString(PrefConst.KEY_WEBDAV_PASSWORD, "").orEmpty(),
        )
        val cloudFile = File(context.cacheDir, "webdav-restore.json")
        try {
            val cloud = client.download() ?: return RestoreResult(false, 0)
            val json = JSONObject(String(cloud, StandardCharsets.UTF_8))
            stripWebDavSettings(json)
            cloudFile.writeText(json.toString(), StandardCharsets.UTF_8)

            if (scope.includesSettings) {
                val settingsCount = SettingsBackup.importSettings(context, Uri.fromFile(cloudFile))
                check(settingsCount >= 0) { "Failed to import cloud settings" }
                if (json.has(BackupConst.KEY_RULES)) {
                    RuleImporter(cloudFile).use { it.doImport(context, true) }
                }
            }

            var imported = 0
            if (scope.includesRecords) {
                imported = AllDataBackup.importRecords(context, Uri.fromFile(cloudFile))
                check(imported >= 0) { "Failed to merge cloud records" }
                AppIconRuleStore.applyToRecords(context)
            }
            return RestoreResult(true, imported)
        } finally {
            cloudFile.delete()
        }
    }
    /** 用当前配置做一次轻量连通性检查。 */
    fun checkConnection(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        return checkConnection(
            prefs.getString(PrefConst.KEY_WEBDAV_URL, "").orEmpty(),
            prefs.getString(PrefConst.KEY_WEBDAV_USER, "").orEmpty(),
            prefs.getString(PrefConst.KEY_WEBDAV_PASSWORD, "").orEmpty(),
        )
    }

    /** 用指定配置（无需先保存）做一次轻量连通性检查。 */
    fun checkConnection(baseUrl: String, userName: String, password: String): Boolean {
        val url = baseUrl.trim()
        if (url.isEmpty()) return false
        return WebDavClient(url, userName, password).checkConnection()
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

