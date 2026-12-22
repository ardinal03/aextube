package com.aextube.tv

import com.aextube.tv.player.SmartHlsPlaylistParserFactory
import org.junit.Assert.assertEquals
import org.junit.Test

class HlsPlaylistNormalizerTest {

    @Test
    fun clampsInflatedWowzaTargetDurationToActualSegmentDuration() {
        // Trans TV real-world case: declared TARGETDURATION=10s, actual segments=3.004s -> 4s (2s reload)
        val normalized = SmartHlsPlaylistParserFactory.computeNormalizedTargetDurationUs(
            declaredTargetDurationUs = 10_000_000L,
            maxActualSegmentUs = 3_004_000L,
        )
        assertEquals(4_000_000L, normalized)
    }

    @Test
    fun leavesHonestTargetDurationUnchanged() {
        // Normal HLS stream: declared TARGETDURATION=6s, actual segments=6.0s
        val normalized = SmartHlsPlaylistParserFactory.computeNormalizedTargetDurationUs(
            declaredTargetDurationUs = 6_000_000L,
            maxActualSegmentUs = 6_000_000L,
        )
        assertEquals(6_000_000L, normalized)
    }

    @Test
    fun handlesSubThreeSecondSegmentsSafely() {
        // Declared 10s, actual 2.963s -> 3s (1.5s reload)
        val normalized = SmartHlsPlaylistParserFactory.computeNormalizedTargetDurationUs(
            declaredTargetDurationUs = 10_000_000L,
            maxActualSegmentUs = 2_963_000L,
        )
        assertEquals(3_000_000L, normalized)
    }
}
