package com.aextube.tv.player

enum class BufferProfile(
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForPlaybackAfterRebufferMs: Int,
    val liveTargetOffsetMs: Long,
    val liveMinOffsetMs: Long,
) {
    LOW_LATENCY(
        minBufferMs = 15_000,
        maxBufferMs = 30_000,
        bufferForPlaybackMs = 1_000,
        bufferForPlaybackAfterRebufferMs = 2_500,
        liveTargetOffsetMs = 3_000L,
        liveMinOffsetMs = 1_500L,
    ),
    BALANCED(
        minBufferMs = 25_000,
        maxBufferMs = 50_000,
        bufferForPlaybackMs = 2_000,
        bufferForPlaybackAfterRebufferMs = 4_000,
        liveTargetOffsetMs = 6_500L,
        liveMinOffsetMs = 3_500L,
    ),
    UNSTABLE_NET(
        minBufferMs = 40_000,
        maxBufferMs = 65_000,
        bufferForPlaybackMs = 3_500,
        bufferForPlaybackAfterRebufferMs = 6_500,
        liveTargetOffsetMs = 12_000L,
        liveMinOffsetMs = 7_000L,
    );

    companion object {
        fun fromName(name: String?): BufferProfile =
            entries.firstOrNull { it.name == name } ?: BALANCED
    }
}

enum class AspectRatioMode {
    FIT,
    FILL,
    ZOOM,
    RATIO_16_9,
    RATIO_4_3;

    companion object {
        fun fromName(name: String?): AspectRatioMode =
            entries.firstOrNull { it.name == name } ?: FIT
    }
}
