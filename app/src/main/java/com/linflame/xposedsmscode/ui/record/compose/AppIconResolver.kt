package com.linflame.xposedsmscode.ui.record.compose

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import java.util.Locale

/**
 * SMS 内容里的企业名并不直接带包名，按已安装应用的名称做一次本地匹配。
 * 匹配结果只在内存中缓存，不落盘、不上传。
 */
internal object AppIconResolver {
    private data class AppEntry(
        val packageName: String,
        val label: String,
        val normalizedLabel: String,
    )

    @Volatile
    private var cache: List<AppEntry>? = null

    fun loadIcon(context: Context, company: String?): Drawable? {
        val packageName = resolvePackage(context, company) ?: return null
        return try {
            context.packageManager.getApplicationIcon(packageName)
        } catch (_: Throwable) {
            null
        }
    }

    fun resolvePackage(context: Context, company: String?): String? {
        val normalizedCompany = normalize(company) ?: return null
        val apps = apps(context)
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

    private fun apps(context: Context): List<AppEntry> {
        cache?.let { return it }
        val pm = context.packageManager
        val loaded = try {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
                .asSequence()
                .filter { it.packageName != context.packageName }
                .mapNotNull { info ->
                    val label = pm.getApplicationLabel(info).toString().trim()
                    val normalized = normalize(label) ?: return@mapNotNull null
                    AppEntry(info.packageName, label, normalized) to
                        (info.flags and ApplicationInfo.FLAG_SYSTEM != 0)
                }
                .sortedBy { (entry, system) -> if (system) 1 else 0 }
                .map { it.first }
                .toList()
        } catch (_: Throwable) {
            emptyList()
        }
        cache = loaded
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
