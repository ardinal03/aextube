package com.aextube.tv.player

enum class BufferProfile(
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForPlaybackAfterRebufferMs: Int,
) {
    LOW_LATENCY(
        minBufferMs = 15_000,
        maxBufferMs = 30_000,
        bufferForPlaybackMs = 1_000,
        bufferForPlaybackAfterRebufferMs = 2_000,
    ),
    BALANCED(
        minBufferMs = 25_000,
        maxBufferMs = 50_000,
        bufferForPlaybackMs = 1_500,
        bufferForPlaybackAfterRebufferMs = 3_000,
    ),
    UNSTABLE_NET(
        minBufferMs = 40_000,
        maxBufferMs = 60_000,
        bufferForPlaybackMs = 3_000,
        bufferForPlaybackAfterRebufferMs = 5_000,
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
