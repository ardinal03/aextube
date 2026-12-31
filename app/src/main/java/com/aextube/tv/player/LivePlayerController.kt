package com.aextube.tv.player

import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.aextube.tv.data.db.ChannelEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

class LivePlayerController @Inject constructor(
    private val playerFactory: Media3PlayerFactory,
    private val mediaSourceBuilder: MediaSourceBuilder,
) {
    private val reconnectPolicy = ReconnectPolicy()
    private var reconnectJob: Job? = null
    private var bufferingWatchdogJob: Job? = null
    private var midPlaybackBufferDelayJob: Job? = null
    private var controllerScope: CoroutineScope? = null
    private var activeChannel: ChannelEntity? = null
    private var activeBufferProfile: BufferProfile = BufferProfile.BALANCED
    private var hasPlayedCurrentChannel: Boolean = false

    private val _exoPlayer = MutableStateFlow<ExoPlayer?>(null)
    val exoPlayer: StateFlow<ExoPlayer?> = _exoPlayer.asStateFlow()

    private val _status = MutableStateFlow<PlaybackStatus>(PlaybackStatus.Idle)
    val status: StateFlow<PlaybackStatus> = _status.asStateFlow()

    private val _audioTracks = MutableStateFlow<List<TrackOption>>(emptyList())
    val audioTracks: StateFlow<List<TrackOption>> = _audioTracks.asStateFlow()

    private val _subtitleTracks = MutableStateFlow<List<TrackOption>>(emptyList())
    val subtitleTracks: StateFlow<List<TrackOption>> = _subtitleTracks.asStateFlow()

    private val _subtitlesDisabled = MutableStateFlow(false)
    val subtitlesDisabled: StateFlow<Boolean> = _subtitlesDisabled.asStateFlow()

    private val _mediaInfo = MutableStateFlow(StreamMediaInfo())
    val mediaInfo: StateFlow<StreamMediaInfo> = _mediaInfo.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    if (_status.value !is PlaybackStatus.Reconnecting) {
                        if (hasPlayedCurrentChannel) {
                            // Debounce brief mid-playback micro-stalls so the UI doesn't flicker
                            midPlaybackBufferDelayJob?.cancel()
                            midPlaybackBufferDelayJob = controllerScope?.launch {
                                delay(MID_PLAYBACK_BUFFER_DEBOUNCE_MS)
                                val p = _exoPlayer.value
                                if (p != null && p.playbackState == Player.STATE_BUFFERING &&
                                    _status.value !is PlaybackStatus.Reconnecting
                                ) {
                                    _status.value = PlaybackStatus.Buffering(isSlow = false)
                                }
                            }
                        } else {
                            _status.value = PlaybackStatus.Buffering(isSlow = false)
                        }
                    }
                    startBufferingWatchdog()
                }
                Player.STATE_READY -> {
                    midPlaybackBufferDelayJob?.cancel()
                    bufferingWatchdogJob?.cancel()
                    hasPlayedCurrentChannel = true
                    reconnectPolicy.reset(hasPlayedSuccessfully = true)
                    reconnectJob?.cancel()
                    _status.value = PlaybackStatus.Playing
                }
                Player.STATE_ENDED -> {
                    midPlaybackBufferDelayJob?.cancel()
                    bufferingWatchdogJob?.cancel()
                    scheduleReconnect("Stream ended unexpectedly")
                }
                Player.STATE_IDLE -> {
                    midPlaybackBufferDelayJob?.cancel()
                    bufferingWatchdogJob?.cancel()
                }
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            refreshTracks(tracks)
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                _mediaInfo.value = _mediaInfo.value.copy(
                    videoResolution = "${videoSize.width}x${videoSize.height}",
                )
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            bufferingWatchdogJob?.cancel()
            Log.w(TAG, "Playback error on ${activeChannel?.name}: ${error.errorCodeName}", error)
            val player = _exoPlayer.value ?: return
            when (ReconnectPolicy.classify(error)) {
                PlaybackErrorKind.BEHIND_LIVE_WINDOW -> {
                    _status.value = PlaybackStatus.Buffering(isSlow = false)
                    player.seekToDefaultPosition()
                    player.prepare()
                    startBufferingWatchdog()
                }
                PlaybackErrorKind.RECOVERABLE_NETWORK -> {
                    scheduleReconnect(ReconnectPolicy.friendlyMessage(error))
                }
                PlaybackErrorKind.FATAL -> {
                    reconnectJob?.cancel()
                    _status.value = PlaybackStatus.Error(
                        message = ReconnectPolicy.friendlyMessage(error),
                        isLikelyDead = true,
                    )
                }
            }
        }
    }

    fun attachScope(scope: CoroutineScope, initialBufferProfile: BufferProfile) {
        controllerScope = scope
        activeBufferProfile = initialBufferProfile
    }

    @OptIn(UnstableApi::class)
    fun play(channel: ChannelEntity) {
        activeChannel = channel
        hasPlayedCurrentChannel = false
        midPlaybackBufferDelayJob?.cancel()
        reconnectJob?.cancel()
        bufferingWatchdogJob?.cancel()
        reconnectPolicy.reset(hasPlayedSuccessfully = false)
        _mediaInfo.value = StreamMediaInfo()
        _audioTracks.value = emptyList()
        _subtitleTracks.value = emptyList()
        _status.value = PlaybackStatus.Buffering(isSlow = false)

        val player = ensurePlayer()
        try {
            player.stop()
            player.clearMediaItems()
            val source = mediaSourceBuilder.build(channel)
            player.setMediaSource(source)
            player.prepare()
            player.playWhenReady = true
            startBufferingWatchdog()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start channel ${channel.name}", e)
            _status.value = PlaybackStatus.Error(
                message = e.message ?: "Unable to initialize stream",
                isLikelyDead = true,
            )
        }
    }

    fun retry() {
        val channel = activeChannel ?: return
        play(channel)
    }

    fun updateBufferProfile(profile: BufferProfile) {
        if (profile == activeBufferProfile) return
        activeBufferProfile = profile
        releasePlayerOnly()
        ensurePlayer()
        activeChannel?.let { play(it) }
    }

    fun selectAudioTrack(option: TrackOption) {
        val player = _exoPlayer.value ?: return
        val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
    }

    fun selectSubtitleTrack(option: TrackOption) {
        val player = _exoPlayer.value ?: return
        val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        _subtitlesDisabled.value = false
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
    }

    fun disableSubtitles() {
        val player = _exoPlayer.value ?: return
        _subtitlesDisabled.value = true
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
    }

    fun pause() {
        midPlaybackBufferDelayJob?.cancel()
        reconnectJob?.cancel()
        bufferingWatchdogJob?.cancel()
        releasePlayerOnly()
        _status.value = PlaybackStatus.Idle
    }

    fun resume() {
        val existing = _exoPlayer.value
        if (existing != null) {
            existing.playWhenReady = true
            if (existing.playbackState == Player.STATE_BUFFERING) {
                startBufferingWatchdog()
            }
        } else {
            activeChannel?.let { play(it) }
        }
    }

    fun release() {
        midPlaybackBufferDelayJob?.cancel()
        reconnectJob?.cancel()
        bufferingWatchdogJob?.cancel()
        releasePlayerOnly()
        _status.value = PlaybackStatus.Idle
    }

    private fun ensurePlayer(): ExoPlayer {
        _exoPlayer.value?.let { return it }
        val created = playerFactory.create(activeBufferProfile).apply {
            addListener(playerListener)
        }
        _exoPlayer.value = created
        return created
    }

    private fun releasePlayerOnly() {
        _exoPlayer.value?.let { player ->
            player.removeListener(playerListener)
            player.release()
        }
        _exoPlayer.value = null
    }

    private fun startBufferingWatchdog() {
        val scope = controllerScope ?: return
        bufferingWatchdogJob?.cancel()
        val totalTimeoutMs = if (hasPlayedCurrentChannel) {
            MID_PLAYBACK_BUFFER_TIMEOUT_MS
        } else {
            INITIAL_TUNE_BUFFER_TIMEOUT_MS
        }

        bufferingWatchdogJob = scope.launch {
            delay(SLOW_BUFFER_HINT_MS)
            val playerAfterHint = _exoPlayer.value ?: return@launch
            if (playerAfterHint.playbackState == Player.STATE_BUFFERING &&
                playerAfterHint.playWhenReady &&
                _status.value is PlaybackStatus.Buffering
            ) {
                _status.value = PlaybackStatus.Buffering(isSlow = true)
            }

            delay((totalTimeoutMs - SLOW_BUFFER_HINT_MS).coerceAtLeast(1_000L))
            val player = _exoPlayer.value ?: return@launch
            if (player.playbackState == Player.STATE_BUFFERING && player.playWhenReady) {
                Log.w(TAG, "Buffering watchdog triggered for ${activeChannel?.name}")
                player.stop()
                scheduleReconnect("Server too slow or channel offline")
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun scheduleReconnect(fallbackMessage: String) {
        val channel = activeChannel ?: return
        val scope = controllerScope
        val isLikelyDead = !hasPlayedCurrentChannel
        if (scope == null) {
            _status.value = PlaybackStatus.Error(fallbackMessage, isLikelyDead = isLikelyDead)
            return
        }
        reconnectPolicy.configureForChannelState(hasPlayedCurrentChannel)
        val delayMs = reconnectPolicy.nextDelayMs()
        if (delayMs == null) {
            _status.value = PlaybackStatus.Error(fallbackMessage, isLikelyDead = isLikelyDead)
            return
        }

        val attempt = reconnectPolicy.currentAttempt
        _status.value = PlaybackStatus.Reconnecting(attempt, reconnectPolicy.maxAttempts)
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(delayMs)
            val player = _exoPlayer.value ?: return@launch
            try {
                player.stop()
                val source = mediaSourceBuilder.build(channel)
                player.setMediaSource(source)
                player.prepare()
                player.playWhenReady = true
                startBufferingWatchdog()
            } catch (e: Exception) {
                _status.value = PlaybackStatus.Error(
                    message = e.message ?: fallbackMessage,
                    isLikelyDead = isLikelyDead,
                )
            }
        }
    }

    private fun refreshTracks(tracks: Tracks) {
        val audios = mutableListOf<TrackOption>()
        val subs = mutableListOf<TrackOption>()
        var activeAudioSummary: String? = null
        var hasSupportedVideo = false
        var unsupportedVideoMime: String? = null

        tracks.groups.forEachIndexed { groupIdx, group ->
            for (trackIdx in 0 until group.length) {
                val format = group.getTrackFormat(trackIdx)
                if (group.type == C.TRACK_TYPE_VIDEO) {
                    if (group.isTrackSupported(trackIdx) || group.isTrackSelected(trackIdx)) {
                        hasSupportedVideo = true
                    } else if (unsupportedVideoMime == null) {
                        unsupportedVideoMime = format.sampleMimeType ?: format.codecs ?: "unknown"
                    }
                    continue
                }
                if (!group.isTrackSupported(trackIdx)) continue
                val selected = group.isTrackSelected(trackIdx)

                when (group.type) {
                    C.TRACK_TYPE_AUDIO -> {
                        val label = buildAudioLabel(format, audios.size + 1)
                        audios += TrackOption(groupIdx, trackIdx, label, selected)
                        if (selected) {
                            activeAudioSummary = buildAudioBadge(format)
                        }
                    }
                    C.TRACK_TYPE_TEXT -> {
                        val label = buildSubtitleLabel(format, subs.size + 1)
                        subs += TrackOption(groupIdx, trackIdx, label, selected)
                    }
                }
            }
        }

        val videoUnavailableReason = when {
            hasSupportedVideo -> null
            unsupportedVideoMime != null -> "Video codec unsupported (${shortCodecName(unsupportedVideoMime) ?: unsupportedVideoMime})"
            audios.isNotEmpty() -> "Audio-only stream"
            else -> null
        }

        _audioTracks.value = audios
        _subtitleTracks.value = subs
        _mediaInfo.value = _mediaInfo.value.copy(
            audioInfo = activeAudioSummary,
            videoUnavailableReason = videoUnavailableReason,
        )
    }

    private fun buildAudioLabel(format: Format, fallbackIndex: Int): String {
        val parts = mutableListOf<String>()
        format.label?.takeIf { it.isNotBlank() }?.let { parts += it }
            ?: format.language?.takeIf { it.isNotBlank() && it != "und" }?.uppercase()?.let { parts += it }
            ?: run { parts += "Audio $fallbackIndex" }

        shortCodecName(format.sampleMimeType)?.let { parts += it }
        if (format.channelCount > 0) {
            parts += when (format.channelCount) {
                1 -> "Mono"
                2 -> "2.0"
                6 -> "5.1"
                8 -> "7.1"
                else -> "${format.channelCount}ch"
            }
        }
        return parts.joinToString(" • ")
    }

    private fun buildAudioBadge(format: Format): String? {
        val codec = shortCodecName(format.sampleMimeType)
        val ch = when (format.channelCount) {
            2 -> "2.0"
            6 -> "5.1"
            8 -> "7.1"
            else -> null
        }
        return listOfNotNull(codec, ch).joinToString(" ").ifBlank { null }
    }

    private fun buildSubtitleLabel(format: Format, fallbackIndex: Int): String =
        format.label?.takeIf { it.isNotBlank() }
            ?: format.language?.takeIf { it.isNotBlank() && it != "und" }?.uppercase()
            ?: "Subtitle $fallbackIndex"

    private fun shortCodecName(mimeType: String?): String? =
        when (mimeType?.lowercase()) {
            "audio/mp4a-latm" -> "AAC"
            "audio/ac3" -> "AC3"
            "audio/eac3", "audio/eac3-joc" -> "E-AC3"
            "audio/vnd.dts", "audio/vnd.dts.hd" -> "DTS"
            "audio/mpeg", "audio/mpeg-l2" -> "MP2/MP3"
            "audio/opus" -> "Opus"
            "audio/flac" -> "FLAC"
            else -> null
        }

    companion object {
        private const val TAG = "LivePlayerController"
        private const val MID_PLAYBACK_BUFFER_DEBOUNCE_MS = 650L
        private const val SLOW_BUFFER_HINT_MS = 4_000L
        private const val INITIAL_TUNE_BUFFER_TIMEOUT_MS = 10_000L
        private const val MID_PLAYBACK_BUFFER_TIMEOUT_MS = 15_000L
    }
}
