package com.aextube.tv.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.ExoPlayer
import com.aextube.tv.data.db.ChannelEntity
import com.aextube.tv.data.db.ChannelGroupEntity
import com.aextube.tv.data.db.PlaylistEntity
import com.aextube.tv.data.prefs.PreferencesRepository
import com.aextube.tv.data.repository.ImportResult
import com.aextube.tv.data.repository.PlaylistRepository
import com.aextube.tv.player.AspectRatioMode
import com.aextube.tv.player.BufferProfile
import com.aextube.tv.player.LivePlayerController
import com.aextube.tv.player.PlaybackStatus
import com.aextube.tv.player.StreamMediaInfo
import com.aextube.tv.player.TrackOption
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface DrawerGroupKey {
    data object All : DrawerGroupKey
    data object Favorites : DrawerGroupKey
    data object Recent : DrawerGroupKey
    data class Group(val id: Long, val name: String) : DrawerGroupKey
}

sealed interface ActiveOverlay {
    data object None : ActiveOverlay
    data object ZapBanner : ActiveOverlay
    data object ChannelDrawer : ActiveOverlay
    data object PlayerOsd : ActiveOverlay
    data object ImportUrlDialog : ActiveOverlay
    data class ChannelContextMenu(val channel: ChannelEntity) : ActiveOverlay
}

sealed interface ImportUiState {
    data object Idle : ImportUiState
    data object Importing : ImportUiState
    data class Error(val message: String) : ImportUiState
}

data class PlayerUiState(
    val isLoadingInitial: Boolean = true,
    val activePlaylist: PlaylistEntity? = null,
    val groups: List<ChannelGroupEntity> = emptyList(),
    val selectedGroupKey: DrawerGroupKey = DrawerGroupKey.All,
    val allVisibleChannels: List<ChannelEntity> = emptyList(),
    val favoriteChannels: List<ChannelEntity> = emptyList(),
    val recentChannels: List<ChannelEntity> = emptyList(),
    val currentChannel: ChannelEntity? = null,
    val playbackStatus: PlaybackStatus = PlaybackStatus.Idle,
    val mediaInfo: StreamMediaInfo = StreamMediaInfo(),
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList(),
    val subtitlesDisabled: Boolean = false,
    val aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT,
    val bufferProfile: BufferProfile = BufferProfile.BALANCED,
    val overlay: ActiveOverlay = ActiveOverlay.None,
    val importState: ImportUiState = ImportUiState.Idle,
    val toastMessage: String? = null,
) {
    val hasPlaylist: Boolean get() = activePlaylist != null

    val drawerChannels: List<ChannelEntity>
        get() = when (val key = selectedGroupKey) {
            DrawerGroupKey.All -> allVisibleChannels
            DrawerGroupKey.Favorites -> favoriteChannels
            DrawerGroupKey.Recent -> recentChannels
            is DrawerGroupKey.Group -> allVisibleChannels.filter { it.groupId == key.id }
        }

    val currentGroupName: String?
        get() = currentChannel?.let { ch ->
            groups.firstOrNull { it.id == ch.groupId }?.name
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playlistRepository: PlaylistRepository,
    private val preferencesRepository: PreferencesRepository,
    private val playerController: LivePlayerController,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    val exoPlayer: StateFlow<ExoPlayer?> = playerController.exoPlayer

    private var bannerAutoHideJob: Job? = null
    private var watchHistoryRecordJob: Job? = null
    private var toastClearJob: Job? = null
    private var hasAutoTunedForPlaylistId: Long? = null

    init {
        // Attach scope synchronously BEFORE any playlist observer can trigger playback
        playerController.attachScope(viewModelScope, BufferProfile.BALANCED)

        viewModelScope.launch {
            val initialPrefs = preferencesRepository.getSnapshot()
            _uiState.update {
                it.copy(
                    aspectRatioMode = initialPrefs.defaultAspectRatio,
                    bufferProfile = initialPrefs.bufferProfile,
                )
            }
            if (initialPrefs.bufferProfile != BufferProfile.BALANCED) {
                playerController.updateBufferProfile(initialPrefs.bufferProfile)
            }
        }

        observePlayerController()
        observeActivePlaylistAndChannels()
    }

    private fun observePlayerController() {
        viewModelScope.launch {
            combine(
                playerController.status,
                playerController.mediaInfo,
                playerController.audioTracks,
                playerController.subtitleTracks,
                playerController.subtitlesDisabled,
            ) { status, info, audio, subs, subsOff ->
                PlayerControllerSnapshot(status, info, audio, subs, subsOff)
            }.collect { snap ->
                _uiState.update {
                    it.copy(
                        playbackStatus = snap.status,
                        mediaInfo = snap.mediaInfo,
                        audioTracks = snap.audioTracks,
                        subtitleTracks = snap.subtitleTracks,
                        subtitlesDisabled = snap.subtitlesDisabled,
                    )
                }
            }
        }
    }

    private fun observeActivePlaylistAndChannels() {
        viewModelScope.launch {
            playlistRepository.observeActivePlaylist()
                .flatMapLatest { playlist ->
                    if (playlist == null) {
                        flowOf(PlaylistDataBundle(null, emptyList(), emptyList(), emptyList(), emptyList()))
                    } else {
                        combine(
                            playlistRepository.observeVisibleGroups(playlist.id),
                            playlistRepository.observeAllVisibleChannels(playlist.id),
                            playlistRepository.observeFavorites(playlist.id),
                            playlistRepository.observeRecent(playlist.id),
                        ) { groups, all, favs, recent ->
                            PlaylistDataBundle(playlist, groups, all, favs, recent)
                        }
                    }
                }
                .collect { bundle ->
                    _uiState.update {
                        it.copy(
                            isLoadingInitial = false,
                            activePlaylist = bundle.playlist,
                            groups = bundle.groups,
                            allVisibleChannels = bundle.allChannels,
                            favoriteChannels = bundle.favorites,
                            recentChannels = bundle.recent,
                        )
                    }

                    val playlist = bundle.playlist
                    if (playlist != null &&
                        bundle.allChannels.isNotEmpty() &&
                        hasAutoTunedForPlaylistId != playlist.id
                    ) {
                        hasAutoTunedForPlaylistId = playlist.id
                        autoTuneInitialChannel(bundle.allChannels)
                    }
                }
        }
    }

    private suspend fun autoTuneInitialChannel(channels: List<ChannelEntity>) {
        val prefs = preferencesRepository.getSnapshot()
        val target = if (prefs.autoResumeLastChannel && prefs.lastChannelId != -1L) {
            channels.firstOrNull { it.id == prefs.lastChannelId } ?: channels.first()
        } else {
            channels.first()
        }
        tuneChannel(target, showBanner = true)
    }

    fun tuneChannel(channel: ChannelEntity, showBanner: Boolean = true) {
        _uiState.update {
            it.copy(
                currentChannel = channel,
                overlay = if (showBanner) ActiveOverlay.ZapBanner else ActiveOverlay.None,
            )
        }
        playerController.play(channel)
        if (showBanner) {
            scheduleBannerAutoHide()
        }
        scheduleWatchHistoryRecord(channel)
    }

    fun zapNext() {
        val channels = _uiState.value.allVisibleChannels
        if (channels.isEmpty()) return
        val currentIdx = channels.indexOfFirst { it.id == _uiState.value.currentChannel?.id }
        val nextChannel = channels[(currentIdx + 1).mod(channels.size)]
        tuneChannel(nextChannel, showBanner = true)
    }

    fun zapPrevious() {
        val channels = _uiState.value.allVisibleChannels
        if (channels.isEmpty()) return
        val currentIdx = channels.indexOfFirst { it.id == _uiState.value.currentChannel?.id }
        val prevIdx = if (currentIdx <= 0) channels.lastIndex else currentIdx - 1
        tuneChannel(channels[prevIdx], showBanner = true)
    }

    fun quickRecall() {
        viewModelScope.launch {
            val prefs = preferencesRepository.getSnapshot()
            val prevId = prefs.previousChannelId
            if (prevId == -1L) {
                showToast("No previous channel yet")
                return@launch
            }
            val prevChannel = _uiState.value.allVisibleChannels.firstOrNull { it.id == prevId }
                ?: playlistRepository.getChannelById(prevId)
            if (prevChannel != null) {
                tuneChannel(prevChannel, showBanner = true)
            }
        }
    }

    fun selectDrawerGroup(key: DrawerGroupKey) {
        _uiState.update { it.copy(selectedGroupKey = key) }
    }

    fun openDrawer() {
        bannerAutoHideJob?.cancel()
        _uiState.update { it.copy(overlay = ActiveOverlay.ChannelDrawer) }
    }

    fun openOsd() {
        bannerAutoHideJob?.cancel()
        _uiState.update { it.copy(overlay = ActiveOverlay.PlayerOsd) }
    }

    fun showZapBanner() {
        _uiState.update { it.copy(overlay = ActiveOverlay.ZapBanner) }
        scheduleBannerAutoHide()
    }

    fun openImportUrlDialog() {
        bannerAutoHideJob?.cancel()
        _uiState.update {
            it.copy(
                overlay = ActiveOverlay.ImportUrlDialog,
                importState = ImportUiState.Idle,
            )
        }
    }

    fun openChannelContextMenu(channel: ChannelEntity) {
        _uiState.update { it.copy(overlay = ActiveOverlay.ChannelContextMenu(channel)) }
    }

    fun closeOverlay() {
        bannerAutoHideJob?.cancel()
        _uiState.update { it.copy(overlay = ActiveOverlay.None) }
    }

    fun retryPlayback() {
        playerController.retry()
    }

    fun cycleAspectRatio() {
        val entries = AspectRatioMode.entries
        val next = entries[(entries.indexOf(_uiState.value.aspectRatioMode) + 1) % entries.size]
        _uiState.update { it.copy(aspectRatioMode = next) }
        viewModelScope.launch { preferencesRepository.setDefaultAspectRatio(next) }
        showToast("Aspect Ratio: ${next.displayName()}")
    }

    fun cycleBufferProfile() {
        val entries = BufferProfile.entries
        val next = entries[(entries.indexOf(_uiState.value.bufferProfile) + 1) % entries.size]
        _uiState.update { it.copy(bufferProfile = next) }
        playerController.updateBufferProfile(next)
        viewModelScope.launch { preferencesRepository.setBufferProfile(next) }
        showToast("Buffer: ${next.displayName()}")
    }

    fun selectAudioTrack(option: TrackOption) {
        playerController.selectAudioTrack(option)
        showToast("Audio: ${option.label}")
    }

    fun selectSubtitleTrack(option: TrackOption) {
        playerController.selectSubtitleTrack(option)
        showToast("Subtitle: ${option.label}")
    }

    fun disableSubtitles() {
        playerController.disableSubtitles()
        showToast("Subtitles: Off")
    }

    fun toggleFavorite(channel: ChannelEntity) {
        viewModelScope.launch {
            val isNowFav = playlistRepository.toggleFavorite(channel.id)
            showToast(if (isNowFav) "Added to Favorites" else "Removed from Favorites")
            _uiState.update { it.copy(overlay = ActiveOverlay.ChannelDrawer) }
        }
    }

    fun hideChannel(channel: ChannelEntity) {
        viewModelScope.launch {
            playlistRepository.hideChannel(channel.id)
            showToast("Hidden: ${channel.name}")
            _uiState.update { it.copy(overlay = ActiveOverlay.ChannelDrawer) }
        }
    }

    fun hideCurrentAndZapNext() {
        val current = _uiState.value.currentChannel ?: return
        val channels = _uiState.value.allVisibleChannels
        val currentIdx = channels.indexOfFirst { it.id == current.id }
        val nextChannel = channels
            .filter { it.id != current.id }
            .let { remaining ->
                if (remaining.isEmpty()) null
                else remaining[currentIdx.coerceAtLeast(0) % remaining.size]
            }

        viewModelScope.launch {
            playlistRepository.hideChannel(current.id)
            showToast("Hidden dead channel: ${current.name}")
            if (nextChannel != null) {
                tuneChannel(nextChannel, showBanner = true)
            } else {
                _uiState.update { it.copy(overlay = ActiveOverlay.ChannelDrawer) }
            }
        }
    }

    fun importPlaylistFromUrl(name: String, url: String) {
        if (_uiState.value.importState is ImportUiState.Importing) return
        viewModelScope.launch {
            _uiState.update { it.copy(importState = ImportUiState.Importing) }
            when (val result = playlistRepository.importFromUrl(name, url)) {
                is ImportResult.Success -> {
                    hasAutoTunedForPlaylistId = null
                    _uiState.update {
                        it.copy(
                            importState = ImportUiState.Idle,
                            overlay = ActiveOverlay.None,
                            selectedGroupKey = DrawerGroupKey.All,
                        )
                    }
                    showToast("Imported ${result.channelCount} channels")
                }
                is ImportResult.Failure -> {
                    _uiState.update { it.copy(importState = ImportUiState.Error(result.reason)) }
                }
            }
        }
    }

    fun showToast(message: String) {
        toastClearJob?.cancel()
        _uiState.update { it.copy(toastMessage = message) }
        toastClearJob = viewModelScope.launch {
            delay(3_000L)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    fun onLifecyclePause() {
        playerController.pause()
    }

    fun onLifecycleResume() {
        if (_uiState.value.currentChannel != null) {
            playerController.resume()
        }
    }

    private fun scheduleBannerAutoHide() {
        bannerAutoHideJob?.cancel()
        bannerAutoHideJob = viewModelScope.launch {
            delay(4_000L)
            if (_uiState.value.overlay == ActiveOverlay.ZapBanner) {
                _uiState.update { it.copy(overlay = ActiveOverlay.None) }
            }
        }
    }

    private fun scheduleWatchHistoryRecord(channel: ChannelEntity) {
        watchHistoryRecordJob?.cancel()
        watchHistoryRecordJob = viewModelScope.launch {
            delay(3_000L)
            playlistRepository.recordWatched(channel)
        }
    }

    override fun onCleared() {
        super.onCleared()
        playerController.release()
    }

    private data class PlayerControllerSnapshot(
        val status: PlaybackStatus,
        val mediaInfo: StreamMediaInfo,
        val audioTracks: List<TrackOption>,
        val subtitleTracks: List<TrackOption>,
        val subtitlesDisabled: Boolean,
    )

    private data class PlaylistDataBundle(
        val playlist: PlaylistEntity?,
        val groups: List<ChannelGroupEntity>,
        val allChannels: List<ChannelEntity>,
        val favorites: List<ChannelEntity>,
        val recent: List<ChannelEntity>,
    )
}

fun AspectRatioMode.displayName(): String = when (this) {
    AspectRatioMode.FIT -> "Fit"
    AspectRatioMode.FILL -> "Fill"
    AspectRatioMode.ZOOM -> "Zoom"
    AspectRatioMode.RATIO_16_9 -> "16:9"
    AspectRatioMode.RATIO_4_3 -> "4:3"
}

fun BufferProfile.displayName(): String = when (this) {
    BufferProfile.LOW_LATENCY -> "Low-Latency"
    BufferProfile.BALANCED -> "Balanced"
    BufferProfile.UNSTABLE_NET -> "Unstable Net"
}
