package com.linflame.xposedsmscode.ui.record.compose

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.util.Locale

/**
 * 短信内容里的企业名并不直接带包名，按已安装应用的名称做一次本地匹配。
 * 应用列表和图标都在内存中缓存；初始化与应用图标读取串行执行，避免
 * 记录页一次渲染很多条目时同时向 PackageManager 发起大量 Binder 请求。
 */
internal object AppIconResolver {
    private data class AppEntry(
        val packageName: String,
        val normalizedLabel: String,
    )

    private val lock = Any()
    private var appsCache: List<AppEntry>? = null
    private val companyToPackage = HashMap<String, String?>()
    private val iconCache = HashMap<String, ImageBitmap?>()

    /** Bumped after a record's icon override changes, so visible cards reload immediately. */
    var iconRevision by mutableIntStateOf(0)
        private set

    fun bumpIconRevision() {
        iconRevision++
    }

    fun loadIcon(context: Context, company: String?): ImageBitmap? {
        val normalizedCompany = normalize(company) ?: return null
        val packageName = synchronized(lock) {
            if (companyToPackage.containsKey(normalizedCompany)) {
                return@synchronized companyToPackage[normalizedCompany]
            }
            val resolved = resolvePackageLocked(context, normalizedCompany)
            // Do not cache misses: the matching app may be installed/updated later.
            if (resolved != null) companyToPackage[normalizedCompany] = resolved
            else companyToPackage.remove(normalizedCompany)
            resolved
        } ?: return null
        return loadPackageIcon(context, packageName)
    }

    fun loadPackageIcon(context: Context, packageName: String?): ImageBitmap? {
        if (packageName.isNullOrBlank()) return null
        synchronized(lock) {
            if (iconCache.containsKey(packageName)) {
                return iconCache[packageName]
            }
            val icon = try {
                context.packageManager.getApplicationIcon(packageName)
                    .toBitmap(96, 96)
                    .asImageBitmap()
            } catch (_: Throwable) {
                null
            }
            // Do not cache failures: the app may be installed/updated later and the
            // icon must appear without restarting XposedSmsCode.
            if (icon != null) iconCache[packageName] = icon
            return icon
        }
    }

    private fun resolvePackageLocked(context: Context, normalizedCompany: String): String? {
        val apps = appsLocked(context)
        apps.firstOrNull { it.normalizedLabel == normalizedCompany }?.let {
            return it.packageName
        }
        return apps.asSequence()
            .map { app ->
                val score = when {
                    app.normalizedLabel.length < 2 -> 0
                    app.normalizedLabel.contains(normalizedCompany) -> 100 - app.normalizedLabel.length
                    normalizedCompany.contains(app.normalizedLabel) -> 90 - app.normalizedLabel.length
                    else -> 0
                }
                app to score
            }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
            ?.first
            ?.packageName
    }

    private fun appsLocked(context: Context): List<AppEntry> {
        appsCache?.let { return it }
        val pm = context.packageManager
        val loaded = try {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
                .asSequence()
                .filter { it.packageName != context.packageName }
                .mapNotNull { info ->
                    val label = pm.getApplicationLabel(info).toString().trim()
                    val normalized = normalize(label) ?: return@mapNotNull null
                    AppEntry(info.packageName, normalized) to
                        (info.flags and ApplicationInfo.FLAG_SYSTEM != 0)
                }
                .sortedBy { (_, system) -> if (system) 1 else 0 }
                .map { it.first }
                .toList()
        } catch (_: Throwable) {
            emptyList()
        }
        appsCache = loaded
        return loaded
    }

    private fun normalize(value: String?): String? {
        val normalized = value
            ?.lowercase(Locale.getDefault())
            ?.filter { it.isLetterOrDigit() }
            ?.trim()
        return normalized?.takeIf { it.length >= 2 }
    }
}
