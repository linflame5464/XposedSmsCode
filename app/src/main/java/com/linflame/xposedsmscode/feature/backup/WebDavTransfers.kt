package com.linflame.xposedsmscode.feature.backup

import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/** 手动备份、恢复和定时同步在同一进程内，共享完整的下载、合并、上传和清理周期。 */
internal object WebDavTransfers {
    private val lock = ReentrantLock()

    fun <T> manual(block: () -> T): T = lock.withLock(block)

    // 广播有执行时限，已有传输时不排队，由接收器照常安排下一次闹钟。
    fun <T : Any> scheduled(block: () -> T): T? {
        if (!lock.tryLock()) return null
        return try {
            block()
        } finally {
            lock.unlock()
        }
    }
}
