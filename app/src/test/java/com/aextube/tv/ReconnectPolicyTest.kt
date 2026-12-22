package com.aextube.tv

import com.aextube.tv.player.ReconnectPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReconnectPolicyTest {

    @Test
    fun followsExponentialBackoffScheduleAndStopsAtMaxAttempts() {
        val policy = ReconnectPolicy()
        assertEquals(5, policy.maxAttempts)
        assertEquals(1_000L, policy.nextDelayMs())
        assertEquals(2_000L, policy.nextDelayMs())
        assertEquals(4_000L, policy.nextDelayMs())
        assertEquals(8_000L, policy.nextDelayMs())
        assertEquals(15_000L, policy.nextDelayMs())
        assertNull(policy.nextDelayMs())
    }

    @Test
    fun resetRestartsBackoffFromBeginning() {
        val policy = ReconnectPolicy()
        policy.nextDelayMs()
        policy.nextDelayMs()
        policy.reset()
        assertEquals(0, policy.currentAttempt)
        assertEquals(1_000L, policy.nextDelayMs())
    }
}
