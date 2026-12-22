package com.aextube.tv.ui.player

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.ExoPlayer
import com.aextube.tv.data.db.ChannelEntity
import com.aextube.tv.data.db.ChannelGroupEntity
import com.aextube.tv.data.db.EpgProgramEntity
import com.aextube.tv.data.db.PlaylistEntity
import com.aextube.tv.data.lan.LanActionResult
import com.aextube.tv.data.prefs.PreferencesRepository
import com.aextube.tv.data.repository.ChannelHealthScanner
import com.aextube.tv.data.repository.EpgRepository
import com.aextube.tv.data.repository.EpgSyncResult
import com.aextube.tv.data.repository.HealthScanProgress
import com.aextube.tv.data.repository.ImportResult
import com.aextube.tv.data.repository.NowNextPrograms
import com.aextube.tv.data.repository.PlaylistRepository
import com.aextube.tv.player.AspectRatioMode
import com.aextube.tv.player.BufferProfile
import com.aextube.tv.player.LivePlayerController
import com.aextube.tv.player.PlaybackStatus
import com.aextube.tv.player.StreamMediaInfo
import com.aextube.tv.player.TrackOption
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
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
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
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
    data object EpgGrid : ActiveOverlay
    data object ImportUrlDialog : ActiveOverlay
    data object LanUpload : ActiveOverlay
    data object LocalFileBrowser : ActiveOverlay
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
    val nowNext: NowNextPrograms = NowNextPrograms(),
    val epgWindowStartMs: Long = floorToHalfHour(System.currentTimeMillis()),
    val epgProgramsByChannel: Map<Long, List<EpgProgramEntity>> = emptyMap(),
    val isSyncingEpg: Boolean = false,
    val healthScan: HealthScanProgress? = null,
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

private fun floorToHalfHour(epochMs: Long): Long {
    val halfHourMs = 30L * 60L * 1000L
    return (epochMs / halfHourMs) * halfHourMs
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playlistRepository: PlaylistRepository,
    private val epgRepository: EpgRepository,
    private val channelHealthScanner: ChannelHealthScanner,
    private val preferencesRepository: PreferencesRepository,
    private val playerController: LivePlayerController,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    val exoPlayer: StateFlow<ExoPlayer?> = playerController.exoPlayer

    private var bannerAutoHideJob: Job? = null
    private var watchHistoryRecordJob: Job? = null
    private var toastClearJob: Job? = null
    private var healthScanJob: Job? = null
    private var hasAutoTunedForPlaylistId: Long? = null

    init {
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
                nowNext = NowNextPrograms(),
                overlay = if (showBanner) ActiveOverlay.ZapBanner else ActiveOverlay.None,
            )
        }
        playerController.play(channel)
        if (showBanner) {
            scheduleBannerAutoHide()
        }
        scheduleWatchHistoryRecord(channel)
        refreshNowNext(channel)
    }

    private fun refreshNowNext(channel: ChannelEntity) {
        viewModelScope.launch {
            val programs = epgRepository.getNowNext(channel)
            if (_uiState.value.currentChannel?.id == channel.id) {
                _uiState.update { it.copy(nowNext = programs) }
            }
        }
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

    fun openEpgGrid() {
        bannerAutoHideJob?.cancel()
        val startMs = floorToHalfHour(System.currentTimeMillis())
        _uiState.update {
            it.copy(
                overlay = ActiveOverlay.EpgGrid,
                epgWindowStartMs = startMs,
            )
        }
        loadEpgWindow(startMs)
    }

    fun shiftEpgWindow(deltaHours: Int) {
        val nextStart = _uiState.value.epgWindowStartMs + deltaHours * 3_600_000L
        _uiState.update { it.copy(epgWindowStartMs = nextStart) }
        loadEpgWindow(nextStart)
    }

    fun resetEpgWindowToNow() {
        val nowStart = floorToHalfHour(System.currentTimeMillis())
        _uiState.update { it.copy(epgWindowStartMs = nowStart) }
        loadEpgWindow(nowStart)
    }

    private fun loadEpgWindow(windowStartMs: Long) {
        viewModelScope.launch {
            val channels = _uiState.value.allVisibleChannels.take(150)
            val programs = epgRepository.getWindowProgramsByChannel(
                channels = channels,
                windowStartMs = windowStartMs,
                windowEndMs = windowStartMs + 3L * 3_600_000L,
            )
            _uiState.update { it.copy(epgProgramsByChannel = programs) }
        }
    }

    fun syncActiveEpg() {
        val epgUrl = _uiState.value.activePlaylist?.epgUrl
        if (epgUrl.isNullOrBlank()) {
            showToast("No EPG URL in playlist — upload XMLTV via LAN QR")
            return
        }
        if (_uiState.value.isSyncingEpg) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingEpg = true) }
            when (val res = epgRepository.syncFromUrl(epgUrl)) {
                is EpgSyncResult.Success -> {
                    showToast("EPG synced (${res.programCount} programs)")
                    loadEpgWindow(_uiState.value.epgWindowStartMs)
                    _uiState.value.currentChannel?.let { refreshNowNext(it) }
                }
                is EpgSyncResult.Failure -> {
                    showToast(res.reason)
                }
            }
            _uiState.update { it.copy(isSyncingEpg = false) }
        }
    }

    fun showZapBanner() {
        _uiState.update { it.copy(overlay = ActiveOverlay.ZapBanner) }
        _uiState.value.currentChannel?.let { refreshNowNext(it) }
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

    fun openLanUpload() {
        bannerAutoHideJob?.cancel()
        _uiState.update { it.copy(overlay = ActiveOverlay.LanUpload) }
    }

    fun openLocalFileBrowser() {
        bannerAutoHideJob?.cancel()
        _uiState.update { it.copy(overlay = ActiveOverlay.LocalFileBrowser) }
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

    fun toggleHealthScan(includeHiddenForRecheck: Boolean = false) {
        if (_uiState.value.healthScan?.isRunning == true) {
            healthScanJob?.cancel()
            healthScanJob = null
            _uiState.update { it.copy(healthScan = null) }
            showToast("Dead-channel scan stopped")
            return
        }

        val playlistId = _uiState.value.activePlaylist?.id ?: return
        _uiState.update { it.copy(overlay = ActiveOverlay.None) }
        showToast("Scanning channels online...")

        healthScanJob = viewModelScope.launch {
            try {
                val final = channelHealthScanner.scanPlaylist(
                    playlistId = playlistId,
                    includeHiddenForRecheck = includeHiddenForRecheck,
                    onProgress = { progress ->
                        _uiState.update { it.copy(healthScan = progress) }
                    },
                )
                showToast("Scan complete: ${final.aliveCount} alive, ${final.deadCount} hidden")
                delay(2_500L)
                _uiState.update { it.copy(healthScan = null) }
            } catch (_: CancellationException) {
                _uiState.update { it.copy(healthScan = null) }
            }
        }
    }

    fun refreshActivePlaylist() {
        val playlistId = _uiState.value.activePlaylist?.id ?: return
        _uiState.update { it.copy(overlay = ActiveOverlay.None) }
        showToast("Refreshing playlist online...")
        viewModelScope.launch {
            when (val res = playlistRepository.refreshPlaylist(playlistId)) {
                is ImportResult.Success -> {
                    showToast("Refreshed ${res.channelCount} channels")
                    if (!res.epgUrl.isNullOrBlank()) {
                        epgRepository.syncFromUrl(res.epgUrl)
                    }
                }
                is ImportResult.Failure -> showToast(res.reason)
            }
        }
    }

    fun importPlaylistFromUrl(name: String, url: String) {
        if (_uiState.value.importState is ImportUiState.Importing) return
        viewModelScope.launch {
            _uiState.update { it.copy(importState = ImportUiState.Importing) }
            when (val result = playlistRepository.importFromUrl(name, url)) {
                is ImportResult.Success -> {
                    onPlaylistImported(result)
                }
                is ImportResult.Failure -> {
                    _uiState.update { it.copy(importState = ImportUiState.Error(result.reason)) }
                }
            }
        }
    }

    suspend fun handleLanImportUrl(type: String, name: String, url: String): LanActionResult {
        return if (type == "epg") {
            when (val res = epgRepository.syncFromUrl(url)) {
                is EpgSyncResult.Success -> {
                    showToast("EPG synced (${res.programCount} programs)")
                    LanActionResult(true, "EPG synced (${res.programCount} programs)")
                }
                is EpgSyncResult.Failure -> LanActionResult(false, res.reason)
            }
        } else {
            when (val res = playlistRepository.importFromUrl(name, url)) {
                is ImportResult.Success -> {
                    onPlaylistImported(res)
                    LanActionResult(true, "Imported ${res.channelCount} channels!", playlistImported = true)
                }
                is ImportResult.Failure -> LanActionResult(false, res.reason)
            }
        }
    }

    suspend fun handleLanUploadM3u(name: String, stream: InputStream): LanActionResult {
        return when (
            val res = playlistRepository.importFromStream(
                name = name,
                sourceType = "LAN",
                sourceUri = "lan://$name",
                inputStream = stream,
            )
        ) {
            is ImportResult.Success -> {
                onPlaylistImported(res)
                LanActionResult(true, "Imported ${res.channelCount} channels!", playlistImported = true)
            }
            is ImportResult.Failure -> LanActionResult(false, res.reason)
        }
    }

    suspend fun handleLanUploadEpg(stream: InputStream): LanActionResult {
        return when (val res = epgRepository.importFromStream(stream)) {
            is EpgSyncResult.Success -> {
                showToast("EPG uploaded (${res.programCount} programs)")
                LanActionResult(true, "EPG loaded (${res.programCount} programs)")
            }
            is EpgSyncResult.Failure -> LanActionResult(false, res.reason)
        }
    }

    fun importLocalFile(file: File) {
        viewModelScope.launch {
            _uiState.update { it.copy(overlay = ActiveOverlay.None) }
            showToast("Importing ${file.name}...")
            val lower = file.name.lowercase()
            if (lower.endsWith(".xml") || lower.endsWith(".xml.gz")) {
                val res = withContext(Dispatchers.IO) {
                    FileInputStream(file).use { epgRepository.importFromStream(it) }
                }
                when (res) {
                    is EpgSyncResult.Success -> showToast("EPG loaded (${res.programCount} programs)")
                    is EpgSyncResult.Failure -> showToast(res.reason)
                }
            } else {
                val res = withContext(Dispatchers.IO) {
                    FileInputStream(file).use { stream ->
                        playlistRepository.importFromStream(
                            name = file.nameWithoutExtension,
                            sourceType = "LOCAL",
                            sourceUri = file.absolutePath,
                            inputStream = stream,
                        )
                    }
                }
                when (res) {
                    is ImportResult.Success -> onPlaylistImported(res)
                    is ImportResult.Failure -> showToast(res.reason)
                }
            }
        }
    }

    fun importLocalUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val fileName = resolveDisplayName(context, uri) ?: "Imported Playlist"
            _uiState.update { it.copy(overlay = ActiveOverlay.None) }
            showToast("Importing $fileName...")
            val lower = fileName.lowercase()
            val stream = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
            }
            if (stream == null) {
                showToast("Unable to read selected file")
                return@launch
            }

            if (lower.endsWith(".xml") || lower.endsWith(".xml.gz")) {
                val res = withContext(Dispatchers.IO) { stream.use { epgRepository.importFromStream(it) } }
                when (res) {
                    is EpgSyncResult.Success -> showToast("EPG loaded (${res.programCount} programs)")
                    is EpgSyncResult.Failure -> showToast(res.reason)
                }
            } else {
                val res = withContext(Dispatchers.IO) {
                    stream.use { input ->
                        playlistRepository.importFromStream(
                            name = fileName.substringBeforeLast('.').ifBlank { fileName },
                            sourceType = "LOCAL",
                            sourceUri = uri.toString(),
                            inputStream = input,
                        )
                    }
                }
                when (res) {
                    is ImportResult.Success -> onPlaylistImported(res)
                    is ImportResult.Failure -> showToast(res.reason)
                }
            }
        }
    }

    private fun onPlaylistImported(result: ImportResult.Success) {
        hasAutoTunedForPlaylistId = null
        _uiState.update {
            it.copy(
                importState = ImportUiState.Idle,
                overlay = ActiveOverlay.None,
                selectedGroupKey = DrawerGroupKey.All,
            )
        }
        showToast("Imported ${result.channelCount} channels")
        if (!result.epgUrl.isNullOrBlank()) {
            viewModelScope.launch {
                epgRepository.syncFromUrl(result.epgUrl)
            }
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment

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
        healthScanJob?.cancel()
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
