package com.aextube.tv.player

enum class BufferProfile(
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForPlaybackAfterRebufferMs: Int,
) {
    LOW_LATENCY(
        minBufferMs = 12_000,
        maxBufferMs = 25_000,
        bufferForPlaybackMs = 1_000,
        bufferForPlaybackAfterRebufferMs = 2_000,
    ),
    BALANCED(
        minBufferMs = 20_000,
        maxBufferMs = 45_000,
        bufferForPlaybackMs = 1_500,
        bufferForPlaybackAfterRebufferMs = 2_500,
    ),
    UNSTABLE_NET(
        minBufferMs = 35_000,
        maxBufferMs = 60_000,
        bufferForPlaybackMs = 2_500,
        bufferForPlaybackAfterRebufferMs = 4_000,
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
