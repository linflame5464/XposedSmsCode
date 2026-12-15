package com.linflame.xposedsmscode.core.system

import com.linflame.xposedsmscode.core.log.XLog

import android.content.Context
import android.content.pm.ApplicationInfo
import com.linflame.xposedsmscode.BuildConfig
import com.linflame.xposedsmscode.core.constant.PrefConst
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * 通过 root 将本应用安装为 Magisk/KernelSU 系统应用模块。
 *
 * 模块只写入 /data/adb/modules，重启后由 KernelSU 元模块或 Magisk 挂载。
 * 不直接修改 /system，因此系统 OTA 不会破坏模块。
 */
object SystemAppModule {
    const val MODULE_ID = "xposedsmscode_system"
    private const val MODULE_DIR = "/data/adb/modules/$MODULE_ID"
    private const val APK_RELATIVE_PATH = "system/app/XposedSmsCode/XposedSmsCode.apk"

    private val syncLock = Any()

    data class Status(
        val rootAvailable: Boolean,
        val installed: Boolean,
        val active: Boolean = false,
        val moduleVersionCode: Int = 0,
        val metaModuleAvailable: Boolean = false,
        val error: String? = null,
    )

    private data class ShellResult(
        val exitCode: Int,
        val output: String,
        val timedOut: Boolean = false,
    )

    fun queryStatus(context: Context): Status {
        val result = runRoot(
            """
            if [ -f "$MODULE_DIR/module.prop" ] && [ ! -e "$MODULE_DIR/remove" ] && [ ! -e "$MODULE_DIR/disable" ]; then
                echo INSTALLED=1
                grep -m1 '^versionCode=' "$MODULE_DIR/module.prop"
            elif [ -f "/data/adb/modules_update/$MODULE_ID/module.prop" ]; then
                echo INSTALLED=1
                grep -m1 '^versionCode=' "/data/adb/modules_update/$MODULE_ID/module.prop"
            else
                echo INSTALLED=0
            fi
            META=0
            if [ -e /data/adb/metamodule ] && [ ! -e /data/adb/metamodule/disable ]; then
                META=1
            elif [ -d /data/adb/magisk ]; then
                META=1
            else
                for prop in /data/adb/modules/*/module.prop; do
                    [ -f "${'$'}prop" ] || continue
                    dir=${'$'}{prop%/module.prop}
                    [ -e "${'$'}dir/disable" ] && continue
                    if grep -qE '^metamodule=(1|true)$' "${'$'}prop"; then
                        META=1
                        break
                    fi
                done
            fi
            echo META=${'$'}META
            """.trimIndent()
        )
        if (result == null) {
            return Status(rootAvailable = false, installed = false)
        }
        if (result.timedOut) {
            return Status(rootAvailable = true, installed = false, error = "timeout")
        }
        if (result.exitCode != 0) {
            return Status(
                rootAvailable = true,
                installed = false,
                error = result.output.ifBlank { "exit ${result.exitCode}" },
            )
        }
        val installed = result.output.contains("INSTALLED=1")
        val versionCode = Regex("versionCode=(\\d+)")
            .find(result.output)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        return Status(
            rootAvailable = true,
            installed = installed,
            active = installed && isSystemApp(context),
            moduleVersionCode = versionCode,
            metaModuleAvailable = result.output.contains("META=1"),
        )
    }

    fun isSystemApp(context: Context): Boolean {
        val flags = context.applicationInfo.flags
        val systemFlags = ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
        return flags and systemFlags != 0
    }

    /**
     * 应用升级后，如果系统固化模块已安装并启用，自动用当前 APK 刷新模块内容。
     * 只在应用版本变化时执行一次，避免每次启动都请求 root。
     */
    fun syncAfterUpdate(context: Context) {
        synchronized(syncLock) {
            syncAfterUpdateLocked(context)
        }
    }

    private fun syncAfterUpdateLocked(context: Context) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        if (prefs.getInt(PrefConst.KEY_SYSTEM_APP_SYNC_VERSION, 0) == BuildConfig.VERSION_CODE) {
            return
        }
        var refreshed = false
        var recordVersion = true
        try {
            val status = queryStatus(appContext)
            when {
                // su 执行失败（例如授权被拒）：不记录版本，下次启动再试。
                status.error != null -> recordVersion = false
                status.rootAvailable && status.installed &&
                    status.moduleVersionCode != BuildConfig.VERSION_CODE -> {
                    refreshed = install(appContext).isSuccess
                    recordVersion = refreshed
                }
                else -> recordVersion = true
            }
        } catch (_: Throwable) {
            recordVersion = false
        } finally {
            if (recordVersion) {
                prefs.edit()
                    .putInt(PrefConst.KEY_SYSTEM_APP_SYNC_VERSION, BuildConfig.VERSION_CODE)
                    .apply()
            }
        }
        if (refreshed) {
            XLog.i("System app module refreshed to versionCode %d", BuildConfig.VERSION_CODE)
        }
    }

    fun install(context: Context): Result<Unit> {
        val appContext = context.applicationContext
        val apk = File(appContext.applicationInfo.sourceDir)
        if (!apk.isFile) {
            return Result.failure(IllegalStateException("APK not found: ${apk.absolutePath}"))
        }

        val cacheDir = appContext.cacheDir
        val stagedApk = File(cacheDir, "xposedsmscode-system.apk")
        val propFile = File(cacheDir, "xposedsmscode-module.prop")
        val serviceFile = File(cacheDir, "xposedsmscode-service.sh")
        val iconFile = File(cacheDir, "xposedsmscode-icon.png")
        val scriptFile = File(cacheDir, "xposedsmscode-install-module.sh")
        return try {
            // 先复制到缓存，避免模块已挂载时 rm -rf 后 sourceDir 失效。
            apk.copyTo(stagedApk, overwrite = true)
            propFile.writeText(moduleProp())
            appContext.assets.open("systemapp/service.sh").use { input ->
                serviceFile.outputStream().use { output -> input.copyTo(output) }
            }
            appContext.assets.open("systemapp/icon.png").use { input ->
                iconFile.outputStream().use { output -> input.copyTo(output) }
            }

            val script = """
                #!/system/bin/sh
                set -e
                MODDIR="$MODULE_DIR"
                rm -rf "${'$'}MODDIR"
                # 清理已暂存但尚未生效的旧模块，避免下次开机被它覆盖。
                rm -rf "/data/adb/modules_update/$MODULE_ID"
                mkdir -p "${'$'}MODDIR/system/app/XposedSmsCode"
                cp ${shellQuote(stagedApk.absolutePath)} "${'$'}MODDIR/$APK_RELATIVE_PATH"
                cp ${shellQuote(propFile.absolutePath)} "${'$'}MODDIR/module.prop"
                cp ${shellQuote(serviceFile.absolutePath)} "${'$'}MODDIR/service.sh"
                cp ${shellQuote(iconFile.absolutePath)} "${'$'}MODDIR/icon.png"
                chown -R 0:0 "${'$'}MODDIR" 2>/dev/null || true
                chmod -R 0755 "${'$'}MODDIR"
                chmod 0644 "${'$'}MODDIR/module.prop" "${'$'}MODDIR/$APK_RELATIVE_PATH" "${'$'}MODDIR/icon.png"
                chmod 0755 "${'$'}MODDIR/service.sh"
                chcon -R u:object_r:system_file:s0 "${'$'}MODDIR/system" 2>/dev/null || true
                echo INSTALL_OK
            """.trimIndent()
            scriptFile.writeText(script)

            val result = runRoot("sh ${shellQuote(scriptFile.absolutePath)}")
            result.toResult("INSTALL_OK")
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            stagedApk.delete()
            propFile.delete()
            serviceFile.delete()
            iconFile.delete()
            scriptFile.delete()
        }
    }

    fun uninstall(): Result<Unit> {
        val result = runRoot(
            """
            MODDIR="$MODULE_DIR"
            if [ -d "${'$'}MODDIR" ]; then
                touch "${'$'}MODDIR/remove"
            fi
            rm -rf "/data/adb/modules_update/$MODULE_ID"
            echo REMOVE_OK
            """.trimIndent()
        )
        return result.toResult("REMOVE_OK")
    }

    fun reboot(): Result<Unit> {
        val result = runRoot("reboot") ?: return Result.failure(IllegalStateException("root unavailable"))
        if (result.timedOut) {
            return Result.failure(IllegalStateException("timeout"))
        }
        if (result.exitCode != 0) return Result.failure(IllegalStateException("reboot failed"))
        return Result.success(Unit)
    }

    private fun moduleProp(): String = buildString {
        appendLine("id=$MODULE_ID")
        appendLine("name=XposedSmsCode System")
        appendLine("version=${BuildConfig.VERSION_NAME}")
        appendLine("versionCode=${BuildConfig.VERSION_CODE}")
        appendLine("author=linflame")
        appendLine("description=将 XposedSmsCode 固化为系统应用，解除部分后台限制。")
        appendLine("webuiIcon=icon.png")
    }

    private fun ShellResult?.toResult(successMarker: String): Result<Unit> {
        if (this == null) {
            return Result.failure(IllegalStateException("root unavailable"))
        }
        if (timedOut) {
            return Result.failure(IllegalStateException("root timeout"))
        }
        if (exitCode != 0 || !output.contains(successMarker)) {
            return Result.failure(
                IllegalStateException(output.ifBlank { "exit $exitCode" })
            )
        }
        return Result.success(Unit)
    }

    private fun runRoot(command: String): ShellResult? {
        return try {
            val process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()
            val finished = process.waitFor(60, TimeUnit.SECONDS)
            if (!finished) {
                process.destroy()
                ShellResult(exitCode = -1, output = "", timedOut = true)
            } else {
                val output = process.inputStream.bufferedReader().use { it.readText() }
                ShellResult(process.exitValue(), output)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun shellQuote(value: String): String =
        "'" + value.replace("'", "'\\''") + "'"
}

