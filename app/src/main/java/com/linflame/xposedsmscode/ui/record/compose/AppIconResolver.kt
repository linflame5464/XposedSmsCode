package com.linflame.xposedsmscode.ui.record.compose

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.linflame.xposedsmscode.common.utils.AppCatalog
import java.util.Locale

/**
 * 短信内容里的企业名并不直接带包名，按已安装应用的名称做一次本地匹配。
 * 应用列表与图标统一复用 [AppCatalog] 的进程级缓存，避免记录页和
 * 应用屏蔽页各自扫描一遍 PackageManager。
 */
internal object AppIconResolver {

    private val lock = Any()
    private val companyToPackage = HashMap<String, String>()

    /** Bumped after a record's icon override changes, so visible cards reload immediately. */
    var iconRevision by mutableIntStateOf(0)
        private set

    fun bumpIconRevision() {
        synchronized(lock) { companyToPackage.clear() }
        AppCatalog.invalidateIcons()
        iconRevision++
    }

    suspend fun loadIcon(context: Context, company: String?): ImageBitmap? {
        val normalizedCompany = normalize(company) ?: return null
        val cached = synchronized(lock) { companyToPackage[normalizedCompany] }
        val packageName = cached ?: resolvePackage(context, normalizedCompany)?.also { resolved ->
            synchronized(lock) { companyToPackage[normalizedCompany] = resolved }
        } ?: return null
        return loadPackageIcon(context, packageName)
    }

    suspend fun loadPackageIcon(context: Context, packageName: String?): ImageBitmap? =
        AppCatalog.icon(context, packageName)

    private suspend fun resolvePackage(context: Context, normalizedCompany: String): String? {
        val apps = AppCatalog.load(context)
        apps.firstOrNull { normalize(it.label) == normalizedCompany }?.let {
            return it.packageName
        }
        return apps.asSequence()
            .mapNotNull { app ->
                val label = normalize(app.label) ?: return@mapNotNull null
                val score = when {
                    label.length < 2 -> 0
                    label.contains(normalizedCompany) -> 100 - label.length
                    normalizedCompany.contains(label) -> 90 - label.length
                    else -> 0
                }
                if (score > 0) app to score else null
            }
            .maxByOrNull { it.second }
            ?.first
            ?.packageName
    }

    private fun normalize(value: String?): String? {
        val normalized = value
            ?.lowercase(Locale.getDefault())
            ?.filter { it.isLetterOrDigit() }
            ?.trim()
        return normalized?.takeIf { it.length >= 2 }
    }
}
