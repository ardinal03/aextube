package com.aextube.tv.player

import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource

enum class PlaybackErrorKind {
    BEHIND_LIVE_WINDOW,
    RECOVERABLE_NETWORK,
    FATAL,
}

class ReconnectPolicy(
    private val initialTuneDelaysMs: List<Long> = INITIAL_TUNE_DELAYS_MS,
    private val midPlaybackDelaysMs: List<Long> = MID_PLAYBACK_DELAYS_MS,
) {
    private var attemptCount: Int = 0
    private var activeSchedule: List<Long> = initialTuneDelaysMs

    val maxAttempts: Int get() = activeSchedule.size
    val currentAttempt: Int get() = attemptCount

    fun configureForChannelState(hasPlayedSuccessfully: Boolean) {
        activeSchedule = if (hasPlayedSuccessfully) midPlaybackDelaysMs else initialTuneDelaysMs
    }

    fun nextDelayMs(): Long? {
        if (attemptCount >= activeSchedule.size) return null
        val delay = activeSchedule[attemptCount]
        attemptCount++
        return delay
    }

    fun reset(hasPlayedSuccessfully: Boolean = false) {
        attemptCount = 0
        configureForChannelState(hasPlayedSuccessfully)
    }

    companion object {
        // Fast fail when a channel has never played yet (likely dead/blocked)
        val INITIAL_TUNE_DELAYS_MS = listOf(1_500L)

        // Tolerant recovery when a working stream drops mid-playback
        val MID_PLAYBACK_DELAYS_MS = listOf(1_000L, 2_000L, 4_000L, 8_000L)

        private val PERMANENT_HTTP_CODES = setOf(401, 403, 404, 410, 451)

        @OptIn(UnstableApi::class)
        fun extractHttpStatusCode(error: PlaybackException): Int? {
            var cause: Throwable? = error.cause
            var depth = 0
            while (cause != null && depth < 6) {
                if (cause is HttpDataSource.InvalidResponseCodeException) {
                    return cause.responseCode
                }
                cause = cause.cause
                depth++
            }
            return null
        }

        fun isPermanentHttpCode(code: Int?): Boolean = code != null && code in PERMANENT_HTTP_CODES

        fun classify(error: PlaybackException): PlaybackErrorKind {
            val httpCode = extractHttpStatusCode(error)
            if (isPermanentHttpCode(httpCode)) {
                return PlaybackErrorKind.FATAL
            }

            return when (error.errorCode) {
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
        }

        fun friendlyMessage(error: PlaybackException): String {
            val httpCode = extractHttpStatusCode(error)
            return when (httpCode) {
                401 -> "Stream requires authorization (HTTP 401)"
                403 -> "Channel restricted or geo-blocked (HTTP 403)"
                404, 410 -> "Channel offline or dead link (HTTP $httpCode)"
                451 -> "Channel unavailable in your region (HTTP 451)"
                in 500..599 -> "Stream server error (HTTP $httpCode)"
                else -> when (error.errorCode) {
                    PlaybackException.ERROR_CODE_DRM_LICENSE_ACQUISITION_FAILED,
                    PlaybackException.ERROR_CODE_DRM_PROVISIONING_FAILED,
                    PlaybackException.ERROR_CODE_DRM_DISALLOWED_OPERATION,
                    PlaybackException.ERROR_CODE_DRM_SCHEME_UNSUPPORTED,
                    -> "DRM license error (${error.errorCodeName})"
                    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                    PlaybackException.ERROR_CODE_DECODING_FAILED,
                    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                    -> "Unsupported video/audio codec (${error.errorCodeName})"
                    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> {
                        if (httpCode != null) "Stream server returned HTTP $httpCode"
                        else "Stream server returned an HTTP error"
                    }
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                    -> "Server unreachable or timed out"
                    else -> error.localizedMessage ?: "Playback failed (${error.errorCodeName})"
                }
            }
        }
    }
}
