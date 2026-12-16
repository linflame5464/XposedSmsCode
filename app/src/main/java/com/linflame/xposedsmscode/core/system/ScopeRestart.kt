package com.linflame.xposedsmscode.core.system

import com.linflame.xposedsmscode.feature.scope.ScopeRequester
import java.util.concurrent.TimeUnit

/**
 * 重启模块作用域内的应用进程（排除系统框架）。
 *
 * 作用域来自 LSPosed 服务（ScopeRequester 缓存），服务未就绪时回退到模块声明的
 * 作用域。系统框架以 `system` / `android` 表示，结束它会触发整机软重启，因此排除。
 */
object ScopeRestart {
    private val ALWAYS_EXCLUDED = setOf("system", "android")

    private data class ShellResult(
        val exitCode: Int,
        val output: String,
        val timedOut: Boolean = false,
    )

    fun restart(): Result<Unit> {
        val packages = ScopeRequester.currentScope()
            .filter { it.isNotBlank() && it !in ALWAYS_EXCLUDED }
        if (packages.isEmpty()) return Result.failure(IllegalStateException("empty scope"))

        val targets = packages.joinToString(" ") { shellQuote(it) }
        val result = runRoot(
            """
            for pkg in $targets; do
              ps -A -o PID,NAME | awk -v p="${'$'}pkg" '${'$'}2 == p || index(${'$'}2, p ":") == 1 { print ${'$'}1 }' | while read pid; do
                kill -9 "${'$'}pid" 2>/dev/null
              done
            done
            echo SCOPE_RESTARTED
            """.trimIndent()
        ) ?: return Result.failure(IllegalStateException("root unavailable"))
        if (result.timedOut) return Result.failure(IllegalStateException("root timeout"))
        if (result.exitCode != 0 || !result.output.contains("SCOPE_RESTARTED")) {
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

    private fun shellQuote(value: String): String =
        "'" + value.replace("'", "'\\''") + "'"
}
