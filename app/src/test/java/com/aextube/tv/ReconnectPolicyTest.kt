package com.aextube.tv

import com.aextube.tv.player.ReconnectPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReconnectPolicyTest {

    @Test
    fun initialTune_usesFastSingleRetry() {
        val policy = ReconnectPolicy()
        policy.reset(hasPlayedSuccessfully = false)
        assertEquals(1, policy.maxAttempts)
        assertEquals(1_500L, policy.nextDelayMs())
        assertNull(policy.nextDelayMs())
    }

    @Test
    fun midPlayback_followsExponentialBackoffSchedule() {
        val policy = ReconnectPolicy()
        policy.reset(hasPlayedSuccessfully = true)
        assertEquals(4, policy.maxAttempts)
        assertEquals(1_000L, policy.nextDelayMs())
        assertEquals(2_000L, policy.nextDelayMs())
        assertEquals(4_000L, policy.nextDelayMs())
        assertEquals(8_000L, policy.nextDelayMs())
        assertNull(policy.nextDelayMs())
    }

    @Test
    fun permanentHttpStatusCodes_identifiedCorrectly() {
        assertTrue(ReconnectPolicy.isPermanentHttpCode(401))
        assertTrue(ReconnectPolicy.isPermanentHttpCode(403))
        assertTrue(ReconnectPolicy.isPermanentHttpCode(404))
        assertTrue(ReconnectPolicy.isPermanentHttpCode(410))
        assertTrue(ReconnectPolicy.isPermanentHttpCode(451))
        assertFalse(ReconnectPolicy.isPermanentHttpCode(500))
        assertFalse(ReconnectPolicy.isPermanentHttpCode(503))
        assertFalse(ReconnectPolicy.isPermanentHttpCode(null))
    }
}
