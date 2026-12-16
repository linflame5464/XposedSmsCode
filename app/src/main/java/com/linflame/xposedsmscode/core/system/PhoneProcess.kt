package com.linflame.xposedsmscode.core.system

import java.util.concurrent.TimeUnit

/**
 * 重启 com.android.phone 进程，让更新后的 Hook 代码在电话进程中重新加载。
 * 需要 root；系统会自动拉起被结束的常驻电话进程。
 */
object PhoneProcess {
    private const val PROCESS_NAME = "com.android.phone"

    private data class ShellResult(
        val exitCode: Int,
        val output: String,
        val timedOut: Boolean = false,
    )

    fun restart(): Result<Unit> {
        val result = runRoot(
            """
            pid=${'$'}(pidof $PROCESS_NAME)
            if [ -z "${'$'}pid" ]; then
                echo PHONE_PROCESS_NOT_FOUND
                exit 2
            fi
            kill -9 ${'$'}pid
            echo PHONE_PROCESS_KILLED
            """.trimIndent()
        ) ?: return Result.failure(IllegalStateException("root unavailable"))
        if (result.timedOut) return Result.failure(IllegalStateException("root timeout"))
        if (result.exitCode != 0 || !result.output.contains("PHONE_PROCESS_KILLED")) {
            return Result.failure(
                IllegalStateException(result.output.ifBlank { "exit ${result.exitCode}" })
            )
        }
        return Result.success(Unit)
    }

    private fun runRoot(command: String): ShellResult? {
        return try {
            val process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()
            val finished = process.waitFor(20, TimeUnit.SECONDS)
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
}
