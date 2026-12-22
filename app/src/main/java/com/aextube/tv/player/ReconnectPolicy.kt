package com.aextube.tv.player

import androidx.media3.common.PlaybackException

enum class PlaybackErrorKind {
    BEHIND_LIVE_WINDOW,
    RECOVERABLE_NETWORK,
    FATAL,
}

class ReconnectPolicy(
    private val delaysMs: List<Long> = DEFAULT_DELAYS_MS,
) {
    private var attemptCount: Int = 0

    val maxAttempts: Int get() = delaysMs.size
    val currentAttempt: Int get() = attemptCount

    fun nextDelayMs(): Long? {
        if (attemptCount >= delaysMs.size) return null
        val delay = delaysMs[attemptCount]
        attemptCount++
        return delay
    }

    fun reset() {
        attemptCount = 0
    }

    companion object {
        val DEFAULT_DELAYS_MS = listOf(1_000L, 2_000L, 4_000L, 8_000L, 15_000L)

        fun classify(error: PlaybackException): PlaybackErrorKind =
            when (error.errorCode) {
                PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW -> {
                    PlaybackErrorKind.BEHIND_LIVE_WINDOW
                }
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
                PlaybackException.ERROR_CODE_TIMEOUT,
                PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                -> PlaybackErrorKind.RECOVERABLE_NETWORK
                else -> PlaybackErrorKind.FATAL
            }

        fun friendlyMessage(error: PlaybackException): String =
            when (error.errorCode) {
                PlaybackException.ERROR_CODE_DRM_LICENSE_ACQUISITION_FAILED,
                PlaybackException.ERROR_CODE_DRM_PROVISIONING_FAILED,
                PlaybackException.ERROR_CODE_DRM_DISALLOWED_OPERATION,
                PlaybackException.ERROR_CODE_DRM_SCHEME_UNSUPPORTED,
                -> "DRM license error (${error.errorCodeName})"
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                -> "Unsupported stream codec (${error.errorCodeName})"
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "Stream server returned an HTTP error"
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                -> "Connection lost — check network or stream URL"
                else -> error.localizedMessage ?: "Playback failed (${error.errorCodeName})"
            }
    }
}
