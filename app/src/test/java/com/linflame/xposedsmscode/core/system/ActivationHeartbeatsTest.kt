package com.linflame.xposedsmscode.core.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivationHeartbeatsTest {
    private val current = HookHeartbeat(102, 49, "current", 900, 4)

    private fun snapshot(beat: HookHeartbeat, source: HeartbeatSource = HeartbeatSource.PHONE) =
        ActivationHeartbeats(mapOf(source to beat), now = 1000, bootTime = 500, bootCount = 4)

    private fun ActivationHeartbeats.status() = status(49, "current") { false }

    @Test fun incompatibleVersionsCannotActivateFromCacheOrNewMessages() {
        for (api in listOf(-1, 82, 100, 101)) {
            val incompatible = current.copy(api = api)
            val stored = snapshot(incompatible)
            assertEquals("API $api", ModuleActivationState.INACTIVE, stored.status().state)
            assertFalse(stored.accepts(HeartbeatSource.PHONE, incompatible))
            assertTrue(stored.accepts(HeartbeatSource.PHONE, current))
        }
    }

    @Test fun newerCompatibleRuntimeApiCanActivate() {
        for (api in listOf(103, 104)) {
            val newer = current.copy(api = api)
            val stored = snapshot(newer)
            val status = stored.status()
            assertEquals(ModuleActivationState.ACTIVE, status.state)
            assertEquals(api, status.apiVersion)
            assertTrue(stored.accepts(HeartbeatSource.PHONE, newer))
        }
    }

    @Test fun onlyCurrentPhoneHeartbeatConfirmsActivation() {
        val status = snapshot(current).status()
        assertEquals(ModuleActivationState.ACTIVE, status.state)
        assertEquals(102, status.apiVersion)
        for (source in listOf(HeartbeatSource.SYSTEM, HeartbeatSource.LEGACY)) {
            assertEquals(ModuleActivationState.RESTART_REQUIRED, snapshot(current, source).status().state)
        }
    }

    @Test fun unchangedAppVersionStillRequiresRestartAfterHookChanges() {
        val status = snapshot(current.copy(signature = "previous")).status()
        assertEquals(ModuleActivationState.RESTART_REQUIRED, status.state)
        assertEquals(ModuleRestartReason.HOOK_CHANGED, status.restartReason)
    }

    @Test fun previousBootAndOutOfOrderMessagesCannotReplaceCurrentStatus() {
        val stored = snapshot(current)
        assertFalse(stored.accepts(HeartbeatSource.PHONE, current.copy(bootCount = 3, timestamp = 950)))
        assertFalse(stored.accepts(HeartbeatSource.PHONE, current.copy(timestamp = 890)))
        assertFalse(stored.accepts(HeartbeatSource.PHONE, current.copy(api = 101, timestamp = 950)))
        assertTrue(stored.accepts(HeartbeatSource.PHONE, current))
    }
}
