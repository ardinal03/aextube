package com.aextube.tv.player

enum class BufferProfile(
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForPlaybackAfterRebufferMs: Int,
    val targetBufferBytes: Int,
) {
    LOW_LATENCY(
        minBufferMs = 6_000,
        maxBufferMs = 12_000,
        bufferForPlaybackMs = 1_000,
        bufferForPlaybackAfterRebufferMs = 2_000,
        targetBufferBytes = 10 * 1024 * 1024,
    ),
    BALANCED(
        minBufferMs = 10_000,
        maxBufferMs = 20_000,
        bufferForPlaybackMs = 1_500,
        bufferForPlaybackAfterRebufferMs = 2_500,
        targetBufferBytes = 14 * 1024 * 1024,
    ),
    UNSTABLE_NET(
        minBufferMs = 15_000,
        maxBufferMs = 28_000,
        bufferForPlaybackMs = 2_500,
        bufferForPlaybackAfterRebufferMs = 4_000,
        targetBufferBytes = 20 * 1024 * 1024,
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
