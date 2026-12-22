package com.aextube.tv.player

data class TrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val isSelected: Boolean,
)

data class StreamMediaInfo(
    val videoResolution: String? = null,
    val audioInfo: String? = null,
    val videoUnavailableReason: String? = null,
)

sealed interface PlaybackStatus {
    data object Idle : PlaybackStatus
    data class Buffering(val isSlow: Boolean = false) : PlaybackStatus
    data object Playing : PlaybackStatus
    data class Reconnecting(val attempt: Int, val maxAttempts: Int) : PlaybackStatus
    data class Error(
        val message: String,
        val isLikelyDead: Boolean = false,
    ) : PlaybackStatus
}
