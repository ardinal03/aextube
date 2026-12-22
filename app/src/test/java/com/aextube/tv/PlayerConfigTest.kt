package com.aextube.tv

import com.aextube.tv.data.prefs.AppPreferences
import com.aextube.tv.player.AspectRatioMode
import com.aextube.tv.player.BufferProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerConfigTest {

    @Test
    fun bufferProfile_defaultsToBalanced_onUnknownName() {
        assertEquals(BufferProfile.BALANCED, BufferProfile.fromName(null))
        assertEquals(BufferProfile.BALANCED, BufferProfile.fromName("INVALID"))
        assertEquals(BufferProfile.LOW_LATENCY, BufferProfile.fromName("LOW_LATENCY"))
        assertEquals(BufferProfile.UNSTABLE_NET, BufferProfile.fromName("UNSTABLE_NET"))
    }

    @Test
    fun bufferProfile_durationsAreOrderedSensibly() {
        BufferProfile.entries.forEach { profile ->
            assertTrue(profile.bufferForPlaybackMs <= profile.bufferForPlaybackAfterRebufferMs)
            assertTrue(profile.bufferForPlaybackAfterRebufferMs <= profile.minBufferMs)
            assertTrue(profile.minBufferMs <= profile.maxBufferMs)
        }
    }

    @Test
    fun aspectRatio_defaultsToFit_onUnknownName() {
        assertEquals(AspectRatioMode.FIT, AspectRatioMode.fromName(null))
        assertEquals(AspectRatioMode.FIT, AspectRatioMode.fromName("UNKNOWN"))
        assertEquals(AspectRatioMode.RATIO_16_9, AspectRatioMode.fromName("RATIO_16_9"))
    }

    @Test
    fun appPreferences_hasSafeStbDefaults() {
        val defaults = AppPreferences()
        assertEquals(BufferProfile.BALANCED, defaults.bufferProfile)
        assertEquals(AspectRatioMode.FIT, defaults.defaultAspectRatio)
        assertEquals(false, defaults.autoBootEnabled)
        assertEquals(true, defaults.autoResumeLastChannel)
        assertEquals(1500, defaults.zapDigitTimeoutMs)
    }
}
