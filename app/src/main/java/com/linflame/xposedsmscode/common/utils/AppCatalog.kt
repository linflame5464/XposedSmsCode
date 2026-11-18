package com.linflame.xposedsmscode.common.utils

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import java.io.File
import java.util.zip.ZipFile
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 应用列表与图标的进程级缓存。
 *
 * 应用屏蔽页、验证码历史页都要遍历已安装应用；进入页面时再扫描一次
 * 会有明显卡顿，因此首页启动时预加载一次，之后各页面直接复用。
 */
object AppCatalog {

    data class Entry(
        val packageName: String,
        val label: String,
        val isSystem: Boolean,
        val isLaunchable: Boolean = true,
        val isXposedModule: Boolean = false,
        val hasCode: Boolean = true,
    )

    private val lock = Any()
    @Volatile
    private var entries: List<Entry>? = null
    private val iconCache = HashMap<String, ImageBitmap?>()

    fun cached(): List<Entry>? = entries

    suspend fun load(context: Context, force: Boolean = false): List<Entry> =
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                if (!force) entries?.let { return@synchronized it }
                val pm = context.packageManager
                val launchable = HashSet<String>()
                runCatching {
                    pm.queryIntentActivities(
                        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
                    ).forEach { launchable.add(it.activityInfo.packageName) }
                    pm.queryIntentActivities(
                        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0
                    ).forEach { launchable.add(it.activityInfo.packageName) }
                }
                val loaded = try {
                    pm.getInstalledApplications(
                        PackageManager.ApplicationInfoFlags.of(
                            PackageManager.GET_META_DATA.toLong()
                        )
                    )
                        .map { info ->
                            val meta = runCatching { info.metaData }.getOrNull()
                            val hasCode = info.flags and ApplicationInfo.FLAG_HAS_CODE != 0
                            val system = info.flags and SYSTEM_FLAGS != 0
                            val isLaunchable = info.packageName in launchable
                            var xposed = meta != null && (
                                    meta.containsKey("xposedmodule") ||
                                            meta.containsKey("xposedminversion") ||
                                            meta.containsKey("xposeddescription")
                                    )
                            if (!xposed && !system && hasCode) {
                                // 新版 LSPosed/libxposed 模块把声明放在 APK 的 META-INF/xposed 下，
                                // 旧式模块放在 assets/xposed_init，manifest 里可能完全没有 meta-data。
                                xposed = runCatching {
                                    ZipFile(File(info.publicSourceDir)).use { zip ->
                                        zip.getEntry("META-INF/xposed/module.prop") != null ||
                                                zip.getEntry("META-INF/xposed/java_init.list") != null ||
                                                zip.getEntry("assets/xposed_init") != null
                                    }
                                }.getOrDefault(false)
                            }
                            Entry(
                                packageName = info.packageName,
                                label = pm.getApplicationLabel(info).toString(),
                                isSystem = system,
                                isLaunchable = isLaunchable,
                                isXposedModule = xposed,
                                hasCode = hasCode,
                            )
                        }
                } catch (_: Throwable) {
                    emptyList()
                }
                // 应用列表权限还没授予时会拿到空列表；绝不能把它当成有效缓存，
                // 否则授权后整进程都用这份空结果，必须重启应用才能恢复。
                if (loaded.isNotEmpty()) {
                    entries = loaded
                    loaded
                } else {
                    entries ?: loaded
                }
            }
        }

    /** 清空缓存，下次 load 会重新扫描（例如刚授予应用列表权限后调用）。 */
    fun invalidate() {
        synchronized(lock) {
            entries = null
            iconCache.clear()
        }
    }

    suspend fun icon(context: Context, packageName: String?): ImageBitmap? {
        if (packageName.isNullOrBlank()) return null
        synchronized(lock) {
            if (iconCache.containsKey(packageName)) return iconCache[packageName]
        }
        val icon = withContext(Dispatchers.IO) {
            try {
                context.packageManager.getApplicationIcon(packageName)
                    .toBitmap(96, 96)
                    .asImageBitmap()
            } catch (_: Throwable) {
                null
            }
        }
        synchronized(lock) {
            if (icon != null) iconCache[packageName] = icon
        }
        return icon
    }

    fun invalidateIcons() {
        synchronized(lock) { iconCache.clear() }
    }

    private const val SYSTEM_FLAGS =
        ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
}



