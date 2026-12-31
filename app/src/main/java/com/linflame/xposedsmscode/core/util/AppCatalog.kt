package com.linflame.xposedsmscode.core.util

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.io.File
import java.util.zip.ZipFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var inFlight: Deferred<List<Entry>>? = null
    private var generation = 0L
    @Volatile
    private var entries: List<Entry>? = null

    // Size by bitmap allocation, not app count. A 96px icon usually takes 36 KiB.
    private val iconBudget = (Runtime.getRuntime().maxMemory() / 8).coerceAtMost(16L * 1024 * 1024).toInt()
    private val iconCache = object : LruCache<String, ImageBitmap>(iconBudget) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.asAndroidBitmap().allocationByteCount
    }
    private val iconDispatcher = Dispatchers.IO.limitedParallelism(4)
    private val iconLocks = Array(32) { Mutex() }

    fun cached(): List<Entry>? = entries

    suspend fun load(context: Context, force: Boolean = false): List<Entry> {
        if (!force) entries?.let { return it }
        val app = context.applicationContext
        // Only coordinate publication here. Scanning APKs and waiting for a result never hold the lock.
        val task = synchronized(lock) {
            if (!force) entries?.let { return it }
            inFlight ?: startScan(app, generation).also { scan ->
                inFlight = scan
                scan.invokeOnCompletion {
                    synchronized(lock) { if (inFlight === scan) inFlight = null }
                }
            }
        }
        return task.await()
    }

    // An individual page may leave while another page is still awaiting the same scan.
    private fun startScan(app: Context, version: Long) = scope.async {
        val loaded = scanPackages(app)
        synchronized(lock) {
            if (generation == version && loaded.isNotEmpty()) entries = loaded
            // Some ROMs return an empty list until access is granted. Leave that result retryable.
            entries ?: loaded
        }
    }

    private fun scanPackages(context: Context): List<Entry> {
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
        return try {
            val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(
                    PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(PackageManager.GET_META_DATA)
            }
            apps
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
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** 清空缓存，下次 load 会重新扫描（例如刚授予应用列表权限后调用）。 */
    fun invalidate() {
        synchronized(lock) {
            generation++
            inFlight = null
            entries = null
            iconCache.evictAll()
        }
    }

    suspend fun icon(context: Context, packageName: String?): ImageBitmap? {
        if (packageName.isNullOrBlank()) return null
        iconCache.get(packageName)?.let { return it }
        val app = context.applicationContext
        val stripe = iconLocks[packageName.hashCode() and (iconLocks.size - 1)]
        return withContext(iconDispatcher) {
            stripe.withLock {
                iconCache.get(packageName)?.let { return@withLock it }
                val icon = try {
                    app.packageManager.getApplicationIcon(packageName).toBitmap(96, 96).asImageBitmap()
                } catch (_: Exception) {
                    return@withLock null
                }
                iconCache.put(packageName, icon)
                icon
            }
        }
    }

    fun invalidateIcons() {
        iconCache.evictAll()
    }

    private const val SYSTEM_FLAGS =
        ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
}
