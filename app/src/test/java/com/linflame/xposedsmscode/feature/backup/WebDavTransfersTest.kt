package com.linflame.xposedsmscode.feature.backup

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit.SECONDS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebDavTransfersTest {
    @Test fun alarmSkipsBusyTransferAndCanRunAgain() {
        val worker = Executors.newSingleThreadExecutor()
        try {
            WebDavTransfers.manual {
                val alarm = worker.submit<String?> { WebDavTransfers.scheduled { "ran" } }
                assertNull(alarm.get(3, SECONDS))
            }
            assertEquals("ran", worker.submit<String?> { WebDavTransfers.scheduled { "ran" } }.get(3, SECONDS))
        } finally {
            worker.shutdownNow()
        }
    }

    @Test fun manualTransferWaitsForScheduledCleanupEvenOnFailure() {
        val worker = Executors.newSingleThreadExecutor()
        val started = CountDownLatch(1)
        val cleaned = CountDownLatch(1)
        lateinit var manual: java.util.concurrent.Future<Boolean>
        try {
            val result = runCatching {
                WebDavTransfers.scheduled<Unit> {
                    manual = worker.submit<Boolean> {
                        started.countDown()
                        WebDavTransfers.manual { cleaned.count == 0L }
                    }
                    assertTrue(started.await(3, SECONDS))
                    cleaned.countDown()
                    error("simulated failure")
                }
            }
            assertEquals("simulated failure", result.exceptionOrNull()?.message)
            assertTrue(manual.get(3, SECONDS))
        } finally {
            worker.shutdownNow()
        }
    }
}
