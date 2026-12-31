package com.aextube.tv.ui.player

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.ExoPlayer
import com.aextube.tv.app.BootReceiver
import com.aextube.tv.app.worker.PlaylistRefreshWorker
import com.aextube.tv.data.db.ChannelEntity
import com.aextube.tv.data.db.ChannelGroupEntity
import com.aextube.tv.data.db.EpgProgramEntity
import com.aextube.tv.data.db.PlaylistEntity
import com.aextube.tv.data.hub.CustomHubRepo
import com.aextube.tv.data.hub.HubPlaylistItem
import com.aextube.tv.data.hub.PlaylistHubParser
import com.aextube.tv.data.hub.PlaylistHubRepository
import com.aextube.tv.data.lan.LanActionResult
import com.aextube.tv.data.prefs.PinHasher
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
import dagger.hilt.android.qualifiers.ApplicationContext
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

sealed interface PinPromptMode {
    data class UnlockChannel(val channel: ChannelEntity) : PinPromptMode
    data object VerifyBeforeChange : PinPromptMode
    data object VerifyBeforeDisable : PinPromptMode
    data object SetNewPin : PinPromptMode
    data class ConfirmNewPin(val firstPin: String) : PinPromptMode
}

sealed interface ActiveOverlay {
    data object None : ActiveOverlay
    data object ZapBanner : ActiveOverlay
    data object ChannelDrawer : ActiveOverlay
    data object PlayerOsd : ActiveOverlay
    data object EpgGrid : ActiveOverlay
    data object Search : ActiveOverlay
    data object Settings : ActiveOverlay
    data object ImportUrlDialog : ActiveOverlay
    data object LanUpload : ActiveOverlay
    data object LocalFileBrowser : ActiveOverlay
    data object PlaylistHub : ActiveOverlay
    data class ChannelContextMenu(val channel: ChannelEntity) : ActiveOverlay
    data class PinPrompt(val mode: PinPromptMode, val errorMessage: String? = null) : ActiveOverlay
}

sealed interface ImportUiState {
    data object Idle : ImportUiState
    data object Importing : ImportUiState
    data class Error(val message: String) : ImportUiState
}

data class PlayerUiState(
    val isLoadingInitial: Boolean = true,
    val playlists: List<PlaylistEntity> = emptyList(),
    val activePlaylist: PlaylistEntity? = null,
    val groups: List<ChannelGroupEntity> = emptyList(),
    val allGroups: List<ChannelGroupEntity> = emptyList(),
    val selectedGroupKey: DrawerGroupKey = DrawerGroupKey.All,
    val allVisibleChannels: List<ChannelEntity> = emptyList(),
    val favoriteChannels: List<ChannelEntity> = emptyList(),
    val recentChannels: List<ChannelEntity> = emptyList(),
    val hiddenChannels: List<ChannelEntity> = emptyList(),
    val lockedChannelIds: Set<Long> = emptySet(),
    val currentChannel: ChannelEntity? = null,
    val nowNext: NowNextPrograms = NowNextPrograms(),
    val epgWindowStartMs: Long = floorToHalfHour(System.currentTimeMillis()),
    val epgProgramsByChannel: Map<Long, List<EpgProgramEntity>> = emptyMap(),
    val isSyncingEpg: Boolean = false,
    val healthScan: HealthScanProgress? = null,
    val numericZapBuffer: String = "",
    val sleepTimerRemainingSeconds: Int? = null,
    val shouldExitForSleepTimer: Boolean = false,
    val autoSkipCountdownSec: Int? = null,
    val autoResumeLastChannel: Boolean = true,
    val autoBootEnabled: Boolean = false,
    val autoRefreshHours: Int = 24,
    val parentalPinHash: String = "",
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
    val hubFeatured: List<HubPlaylistItem> = emptyList(),
    val hubCountries: List<HubPlaylistItem> = emptyList(),
    val hubCategories: List<HubPlaylistItem> = emptyList(),
    val hubCustomRepos: List<CustomHubRepo> = emptyList(),
    val hubCustomRepoUrls: List<String> = emptyList(),
    val hubInstallingUrl: String? = null,
    val isLoadingHubRemote: Boolean = false,
) {
    val hasPlaylist: Boolean get() = activePlaylist != null
    val hasParentalPin: Boolean get() = parentalPinHash.isNotBlank()

    val sleepTimerMinutesRemaining: Int?
        get() = sleepTimerRemainingSeconds?.let { (it + 59) / 60 }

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
    @param:ApplicationContext private val appContext: Context,
    private val playlistRepository: PlaylistRepository,
    private val playlistHubRepository: PlaylistHubRepository,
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
    private var numericZapJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var zapDebounceJob: Job? = null
    private var autoSkipJob: Job? = null
    private var nowNextJob: Job? = null
    private var epgWindowJob: Job? = null
    private var consecutiveAutoSkips: Int = 0
    private var hasAutoTunedForPlaylistId: Long? = null
    private var parentalUnlockedUntilMs: Long = 0L
    private var zapDigitTimeoutMs: Long = 1500L
    private var parentalUnlockMinutes: Int = 30

    init {
        playerController.attachScope(viewModelScope, BufferProfile.BALANCED)

        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                zapDigitTimeoutMs = prefs.zapDigitTimeoutMs.toLong()
                parentalUnlockMinutes = prefs.parentalUnlockMinutes
                val prevBuffer = _uiState.value.bufferProfile
                _uiState.update {
                    it.copy(
                        aspectRatioMode = prefs.defaultAspectRatio,
                        bufferProfile = prefs.bufferProfile,
                        autoResumeLastChannel = prefs.autoResumeLastChannel,
                        autoBootEnabled = prefs.autoBootEnabled,
                        autoRefreshHours = prefs.epgRefreshIntervalHours,
                        parentalPinHash = prefs.parentalPinHash,
                        hubCustomRepoUrls = prefs.customHubRepoUrls,
                    )
                }
                if (prefs.bufferProfile != prevBuffer) {
                    playerController.updateBufferProfile(prefs.bufferProfile)
                }
            }
        }

        observePlayerController()
        observePlaylistsAndChannels()
        viewModelScope.launch { epgRepository.pruneExpiredOnStartup() }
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
                if (snap.status == PlaybackStatus.Playing) {
                    consecutiveAutoSkips = 0
                    autoSkipJob?.cancel()
                    _uiState.update { it.copy(autoSkipCountdownSec = null) }
                } else if (snap.status is PlaybackStatus.Error &&
                    snap.status.isLikelyDead &&
                    consecutiveAutoSkips < MAX_CONSECUTIVE_AUTO_SKIPS &&
                    _uiState.value.allVisibleChannels.size > 1
                ) {
                    scheduleAutoSkipDeadChannel()
                }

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

    private fun observePlaylistsAndChannels() {
        viewModelScope.launch {
            playlistRepository.observePlaylists().collect { list ->
                _uiState.update { it.copy(playlists = list) }
            }
        }

        viewModelScope.launch {
            playlistRepository.observeActivePlaylist()
                .flatMapLatest { playlist ->
                    if (playlist == null) {
                        flowOf(PlaylistDataBundle.empty())
                    } else {
                        val primary = combine(
                            playlistRepository.observeVisibleGroups(playlist.id),
                            playlistRepository.observeAllGroups(playlist.id),
                            playlistRepository.observeAllVisibleChannels(playlist.id),
                            playlistRepository.observeFavorites(playlist.id),
                            playlistRepository.observeRecent(playlist.id),
                        ) { visibleGroups, allGroups, allChannels, favs, recent ->
                            PrimaryChannelsBundle(visibleGroups, allGroups, allChannels, favs, recent)
                        }
                        combine(
                            primary,
                            playlistRepository.observeHiddenChannels(playlist.id),
                            playlistRepository.observeLockedChannelIds(playlist.id),
                        ) { prim, hidden, lockedIds ->
                            PlaylistDataBundle(
                                playlist = playlist,
                                visibleGroups = prim.visibleGroups,
                                allGroups = prim.allGroups,
                                allChannels = prim.allChannels,
                                favorites = prim.favorites,
                                recent = prim.recent,
                                hiddenChannels = hidden,
                                lockedChannelIds = lockedIds.toSet(),
                            )
                        }
                    }
                }
                .collect { bundle ->
                    _uiState.update {
                        it.copy(
                            isLoadingInitial = false,
                            activePlaylist = bundle.playlist,
                            groups = bundle.visibleGroups,
                            allGroups = bundle.allGroups,
                            allVisibleChannels = bundle.allChannels,
                            favoriteChannels = bundle.favorites,
                            recentChannels = bundle.recent,
                            hiddenChannels = bundle.hiddenChannels,
                            lockedChannelIds = bundle.lockedChannelIds,
                        )
                    }

                    val playlist = bundle.playlist
                    if (playlist != null &&
                        bundle.allChannels.isNotEmpty() &&
                        hasAutoTunedForPlaylistId != playlist.id
                    ) {
                        hasAutoTunedForPlaylistId = playlist.id
                        autoTuneInitialChannel(bundle.allChannels, bundle.lockedChannelIds, bundle.allGroups)
                    }
                }
        }
    }

    private suspend fun autoTuneInitialChannel(
        channels: List<ChannelEntity>,
        lockedIds: Set<Long>,
        allGroups: List<ChannelGroupEntity>,
    ) {
        val prefs = preferencesRepository.getSnapshot()
        val lockedGroupIds = allGroups.filter { it.isLocked }.map { it.id }.toSet()
        val candidate = if (prefs.autoResumeLastChannel && prefs.lastChannelId != -1L) {
            channels.firstOrNull { it.id == prefs.lastChannelId }
        } else {
            null
        }
        val safeTarget = candidate?.takeUnless {
            prefs.parentalPinHash.isNotBlank() && (it.id in lockedIds || it.groupId in lockedGroupIds)
        } ?: channels.firstOrNull {
            prefs.parentalPinHash.isBlank() || (it.id !in lockedIds && it.groupId !in lockedGroupIds)
        } ?: channels.first()

        tuneChannel(safeTarget, showBanner = true)
    }

    fun isChannelParentalLocked(channel: ChannelEntity): Boolean {
        val state = _uiState.value
        if (!state.hasParentalPin) return false
        if (System.currentTimeMillis() < parentalUnlockedUntilMs) return false
        val groupLocked = state.allGroups.firstOrNull { it.id == channel.groupId }?.isLocked == true
        return groupLocked || channel.id in state.lockedChannelIds
    }

    fun tuneChannel(
        channel: ChannelEntity,
        showBanner: Boolean = true,
        bypassPin: Boolean = false,
        debounceMs: Long = 0L,
        isAutoSkip: Boolean = false,
    ) {
        if (!bypassPin && isChannelParentalLocked(channel)) {
            zapDebounceJob?.cancel()
            autoSkipJob?.cancel()
            _uiState.update {
                it.copy(
                    autoSkipCountdownSec = null,
                    overlay = ActiveOverlay.PinPrompt(PinPromptMode.UnlockChannel(channel)),
                )
            }
            return
        }

        if (!isAutoSkip) {
            consecutiveAutoSkips = 0
        }
        autoSkipJob?.cancel()
        zapDebounceJob?.cancel()

        _uiState.update {
            it.copy(
                currentChannel = channel,
                nowNext = NowNextPrograms(),
                autoSkipCountdownSec = null,
                overlay = if (showBanner) ActiveOverlay.ZapBanner else ActiveOverlay.None,
            )
        }

        if (showBanner) {
            scheduleBannerAutoHide()
        }
        refreshNowNext(channel)

        if (debounceMs > 0L) {
            zapDebounceJob = viewModelScope.launch {
                delay(debounceMs)
                playerController.play(channel)
                scheduleWatchHistoryRecord(channel)
            }
        } else {
            playerController.play(channel)
            scheduleWatchHistoryRecord(channel)
        }
    }

    fun cancelAutoSkip() {
        autoSkipJob?.cancel()
        consecutiveAutoSkips = MAX_CONSECUTIVE_AUTO_SKIPS
        _uiState.update { it.copy(autoSkipCountdownSec = null) }
    }

    private fun scheduleAutoSkipDeadChannel() {
        if (autoSkipJob?.isActive == true) return
        autoSkipJob = viewModelScope.launch {
            for (sec in 2 downTo 1) {
                _uiState.update { it.copy(autoSkipCountdownSec = sec) }
                delay(1_000L)
            }
            _uiState.update { it.copy(autoSkipCountdownSec = null) }
            if (_uiState.value.playbackStatus is PlaybackStatus.Error &&
                (_uiState.value.overlay == ActiveOverlay.None || _uiState.value.overlay == ActiveOverlay.ZapBanner)
            ) {
                consecutiveAutoSkips++
                val channels = _uiState.value.allVisibleChannels
                if (channels.size > 1) {
                    val idx = channels.indexOfFirst { it.id == _uiState.value.currentChannel?.id }
                    val next = channels[(idx + 1).mod(channels.size)]
                    tuneChannel(next, showBanner = true, isAutoSkip = true)
                }
            }
        }
    }

    private fun refreshNowNext(channel: ChannelEntity) {
        nowNextJob?.cancel()
        nowNextJob = viewModelScope.launch {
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
        tuneChannel(nextChannel, showBanner = true, debounceMs = ZAP_DEBOUNCE_MS)
    }

    fun zapPrevious() {
        val channels = _uiState.value.allVisibleChannels
        if (channels.isEmpty()) return
        val currentIdx = channels.indexOfFirst { it.id == _uiState.value.currentChannel?.id }
        val prevIdx = if (currentIdx <= 0) channels.lastIndex else currentIdx - 1
        tuneChannel(channels[prevIdx], showBanner = true, debounceMs = ZAP_DEBOUNCE_MS)
    }

    fun onNumericDigit(digit: Char) {
        if (digit !in '0'..'9') return
        val current = _uiState.value.numericZapBuffer
        val next = (current + digit).takeLast(4)
        _uiState.update { it.copy(numericZapBuffer = next) }

        numericZapJob?.cancel()
        numericZapJob = viewModelScope.launch {
            delay(zapDigitTimeoutMs)
            commitNumericZapNow()
        }
    }

    fun commitNumericZapNow() {
        numericZapJob?.cancel()
        val raw = _uiState.value.numericZapBuffer
        if (raw.isEmpty()) return
        _uiState.update { it.copy(numericZapBuffer = "") }
        val num = raw.toIntOrNull() ?: return
        val match = _uiState.value.allVisibleChannels.firstOrNull { it.channelNumber == num }
        if (match != null) {
            tuneChannel(match, showBanner = true)
        } else {
            showToast("Channel $num not found")
        }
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

    // --- Sleep Timer ---

    fun cycleSleepTimer() {
        val currentMin = _uiState.value.sleepTimerMinutesRemaining ?: 0
        val presets = SLEEP_TIMER_PRESETS_MIN
        val nextMin = presets.firstOrNull { it > currentMin } ?: 0
        setSleepTimerMinutes(nextMin)
    }

    fun extendSleepTimer15m() {
        val remSec = _uiState.value.sleepTimerRemainingSeconds ?: 0
        startSleepTimerSeconds(remSec + 15 * 60)
        showToast("Sleep Timer extended +15 min")
    }

    fun cancelSleepTimer() {
        setSleepTimerMinutes(0)
    }

    private fun setSleepTimerMinutes(minutes: Int) {
        if (minutes <= 0) {
            sleepTimerJob?.cancel()
            sleepTimerJob = null
            _uiState.update { it.copy(sleepTimerRemainingSeconds = null) }
            showToast("Sleep Timer: Off")
            return
        }
        startSleepTimerSeconds(minutes * 60)
        showToast("Sleep Timer: $minutes min")
    }

    private fun startSleepTimerSeconds(totalSeconds: Int) {
        sleepTimerJob?.cancel()
        _uiState.update { it.copy(sleepTimerRemainingSeconds = totalSeconds) }
        sleepTimerJob = viewModelScope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                delay(1_000L)
                remaining--
                _uiState.update { it.copy(sleepTimerRemainingSeconds = remaining) }
            }
            playerController.release()
            _uiState.update {
                it.copy(
                    sleepTimerRemainingSeconds = null,
                    shouldExitForSleepTimer = true,
                )
            }
        }
    }

    // --- Parental PIN ---

    fun requestSetOrChangePin() {
        val mode = if (_uiState.value.hasParentalPin) {
            PinPromptMode.VerifyBeforeChange
        } else {
            PinPromptMode.SetNewPin
        }
        _uiState.update { it.copy(overlay = ActiveOverlay.PinPrompt(mode)) }
    }

    fun requestDisablePin() {
        if (!_uiState.value.hasParentalPin) return
        _uiState.update { it.copy(overlay = ActiveOverlay.PinPrompt(PinPromptMode.VerifyBeforeDisable)) }
    }

    fun onPinEntered(pin: String) {
        val prompt = _uiState.value.overlay as? ActiveOverlay.PinPrompt ?: return
        val storedHash = _uiState.value.parentalPinHash

        when (val mode = prompt.mode) {
            is PinPromptMode.UnlockChannel -> {
                if (PinHasher.verify(pin, storedHash)) {
                    parentalUnlockedUntilMs = System.currentTimeMillis() + parentalUnlockMinutes * 60_000L
                    showToast("Parental lock unlocked (${parentalUnlockMinutes}m)")
                    tuneChannel(mode.channel, showBanner = true, bypassPin = true)
                } else {
                    _uiState.update { it.copy(overlay = prompt.copy(errorMessage = "Incorrect PIN")) }
                }
            }
            PinPromptMode.VerifyBeforeChange -> {
                if (PinHasher.verify(pin, storedHash)) {
                    _uiState.update { it.copy(overlay = ActiveOverlay.PinPrompt(PinPromptMode.SetNewPin)) }
                } else {
                    _uiState.update { it.copy(overlay = prompt.copy(errorMessage = "Incorrect current PIN")) }
                }
            }
            PinPromptMode.VerifyBeforeDisable -> {
                if (PinHasher.verify(pin, storedHash)) {
                    viewModelScope.launch {
                        preferencesRepository.setParentalPinHash("")
                        parentalUnlockedUntilMs = 0L
                        showToast("Parental PIN disabled")
                        _uiState.update { it.copy(overlay = ActiveOverlay.Settings) }
                    }
                } else {
                    _uiState.update { it.copy(overlay = prompt.copy(errorMessage = "Incorrect PIN")) }
                }
            }
            PinPromptMode.SetNewPin -> {
                if (PinHasher.isValidPinFormat(pin)) {
                    _uiState.update {
                        it.copy(overlay = ActiveOverlay.PinPrompt(PinPromptMode.ConfirmNewPin(pin)))
                    }
                }
            }
            is PinPromptMode.ConfirmNewPin -> {
                if (pin == mode.firstPin) {
                    viewModelScope.launch {
                        preferencesRepository.setParentalPinHash(PinHasher.hash(pin))
                        showToast("Parental PIN saved")
                        _uiState.update { it.copy(overlay = ActiveOverlay.Settings) }
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            overlay = ActiveOverlay.PinPrompt(
                                mode = PinPromptMode.SetNewPin,
                                errorMessage = "PINs did not match — try again",
                            ),
                        )
                    }
                }
            }
        }
    }

    // --- Overlays & Navigation ---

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

    fun openSearch() {
        bannerAutoHideJob?.cancel()
        _uiState.update { it.copy(overlay = ActiveOverlay.Search) }
    }

    fun openSettings() {
        bannerAutoHideJob?.cancel()
        _uiState.update { it.copy(overlay = ActiveOverlay.Settings) }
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
        epgWindowJob?.cancel()
        epgWindowJob = viewModelScope.launch {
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
                is EpgSyncResult.Failure -> showToast(res.reason)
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

    // --- Playlist Hub (Copot-Pasang Hybrid Store) ---

    fun openPlaylistHub() {
        bannerAutoHideJob?.cancel()
        _uiState.update {
            it.copy(
                overlay = ActiveOverlay.PlaylistHub,
                hubFeatured = playlistHubRepository.getFeaturedPacks(),
                hubCountries = it.hubCountries.ifEmpty { playlistHubRepository.getFallbackCountries() },
                hubCategories = it.hubCategories.ifEmpty { playlistHubRepository.getFallbackCategories() },
            )
        }
        refreshPlaylistHubCatalogs(forceRefresh = false)
    }

    fun refreshPlaylistHubCatalogs(forceRefresh: Boolean = true) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingHubRemote = true) }
            val countries = playlistHubRepository.fetchCountries(forceRefresh = forceRefresh)
            val categories = playlistHubRepository.fetchCategories(forceRefresh = forceRefresh)
            val customUrls = _uiState.value.hubCustomRepoUrls
            val customRepos = customUrls.map { url ->
                playlistHubRepository.fetchCustomCatalog(url)
            }
            _uiState.update {
                it.copy(
                    hubCountries = countries,
                    hubCategories = categories,
                    hubCustomRepos = customRepos,
                    isLoadingHubRemote = false,
                )
            }
        }
    }

    fun installHubPlaylist(item: HubPlaylistItem) {
        if (_uiState.value.hubInstallingUrl != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(hubInstallingUrl = item.url) }
            when (val res = playlistRepository.importFromUrl(item.name, item.url)) {
                is ImportResult.Success -> {
                    hasAutoTunedForPlaylistId = null
                    _uiState.update {
                        it.copy(
                            hubInstallingUrl = null,
                            selectedGroupKey = DrawerGroupKey.All,
                        )
                    }
                    showToast("Installed ${item.name} (${res.channelCount} ch)")
                    val epgUrl = item.epgUrl ?: res.epgUrl
                    if (!epgUrl.isNullOrBlank()) {
                        viewModelScope.launch { epgRepository.syncFromUrl(epgUrl) }
                    }
                }
                is ImportResult.Failure -> {
                    _uiState.update { it.copy(hubInstallingUrl = null) }
                    showToast(res.reason)
                }
            }
        }
    }

    fun uninstallHubPlaylist(playlistId: Long, name: String) {
        viewModelScope.launch {
            val wasActive = _uiState.value.activePlaylist?.id == playlistId
            playlistRepository.deletePlaylist(playlistId)
            val remaining = _uiState.value.playlists.filter { it.id != playlistId }
            if (wasActive) {
                hasAutoTunedForPlaylistId = null
                val next = remaining.firstOrNull()
                if (next != null) {
                    playlistRepository.setActivePlaylist(next.id)
                } else {
                    playerController.release()
                    _uiState.update { it.copy(currentChannel = null) }
                }
            }
            showToast("Removed $name")
        }
    }

    fun addCustomHubRepo(rawUrl: String) {
        val cleaned = rawUrl.trim()
        if (!PlaylistHubParser.isAllowedHttpUrl(cleaned)) {
            showToast("Catalog URL must start with http:// or https://")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingHubRemote = true) }
            val repo = playlistHubRepository.fetchCustomCatalog(cleaned)
            if (repo.error != null) {
                _uiState.update { it.copy(isLoadingHubRemote = false) }
                showToast(repo.error)
            } else {
                preferencesRepository.addCustomHubRepoUrl(cleaned)
                _uiState.update { state ->
                    val updated = state.hubCustomRepos.filterNot { it.url == cleaned } + repo
                    state.copy(
                        hubCustomRepos = updated,
                        isLoadingHubRemote = false,
                    )
                }
                showToast("Added repo: ${repo.name} (${repo.items.size} packs)")
            }
        }
    }

    fun removeCustomHubRepo(repoUrl: String) {
        viewModelScope.launch {
            preferencesRepository.removeCustomHubRepoUrl(repoUrl)
            _uiState.update { state ->
                state.copy(hubCustomRepos = state.hubCustomRepos.filterNot { it.url == repoUrl })
            }
            showToast("Removed custom repo")
        }
    }

    // --- Settings & Channel Management ---

    fun switchPlaylist(playlistId: Long) {
        viewModelScope.launch {
            hasAutoTunedForPlaylistId = null
            playlistRepository.setActivePlaylist(playlistId)
            _uiState.update {
                it.copy(
                    selectedGroupKey = DrawerGroupKey.All,
                    overlay = ActiveOverlay.None,
                )
            }
            showToast("Switched active playlist")
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            val wasActive = _uiState.value.activePlaylist?.id == playlistId
            playlistRepository.deletePlaylist(playlistId)
            val remaining = _uiState.value.playlists.filter { it.id != playlistId }
            if (wasActive) {
                hasAutoTunedForPlaylistId = null
                val next = remaining.firstOrNull()
                if (next != null) {
                    playlistRepository.setActivePlaylist(next.id)
                } else {
                    playerController.release()
                    _uiState.update { it.copy(currentChannel = null, overlay = ActiveOverlay.None) }
                }
            }
            showToast("Playlist deleted")
        }
    }

    fun toggleGroupHidden(group: ChannelGroupEntity) {
        viewModelScope.launch {
            playlistRepository.setGroupHidden(group.id, !group.isHidden)
        }
    }

    fun toggleGroupLocked(group: ChannelGroupEntity) {
        if (!_uiState.value.hasParentalPin && !group.isLocked) {
            showToast("Set a 4-digit Parental PIN first")
            return
        }
        viewModelScope.launch {
            playlistRepository.setGroupLocked(group.id, !group.isLocked)
        }
    }

    fun unhideChannel(channelId: Long) {
        viewModelScope.launch {
            playlistRepository.unhideChannel(channelId)
            showToast("Channel restored")
        }
    }

    fun unhideAllChannels() {
        val playlistId = _uiState.value.activePlaylist?.id ?: return
        viewModelScope.launch {
            playlistRepository.unhideAllChannels(playlistId)
            showToast("All hidden channels restored")
        }
    }

    fun toggleChannelLock(channel: ChannelEntity) {
        if (!_uiState.value.hasParentalPin && channel.id !in _uiState.value.lockedChannelIds) {
            showToast("Set a Parental PIN in Settings first")
            return
        }
        viewModelScope.launch {
            val nowLocked = playlistRepository.toggleChannelLock(channel.id)
            showToast(if (nowLocked) "Locked with PIN" else "Unlocked channel")
            _uiState.update { it.copy(overlay = ActiveOverlay.ChannelDrawer) }
        }
    }

    fun toggleAutoResume() {
        val next = !_uiState.value.autoResumeLastChannel
        viewModelScope.launch {
            preferencesRepository.setAutoResumeLastChannel(next)
            showToast("Auto-Resume: ${if (next) "ON" else "OFF"}")
        }
    }

    fun setAutoBoot(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoBootEnabled(enabled)
            runCatching {
                val state = if (enabled) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                }
                appContext.packageManager.setComponentEnabledSetting(
                    ComponentName(appContext, BootReceiver::class.java),
                    state,
                    PackageManager.DONT_KILL_APP,
                )
            }
            showToast("Auto-Boot: ${if (enabled) "ON" else "OFF"}")
        }
    }

    fun cycleAutoRefreshHours() {
        val options = listOf(0, 12, 24)
        val idx = options.indexOf(_uiState.value.autoRefreshHours)
        val next = options[(idx + 1) % options.size]
        viewModelScope.launch {
            preferencesRepository.setAutoRefreshIntervalHours(next)
            PlaylistRefreshWorker.schedule(appContext, next)
            showToast(if (next == 0) "Auto-Refresh: Manual Only" else "Auto-Refresh: Every ${next}h")
        }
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
        showToast(if (includeHiddenForRecheck) "Re-checking all channels online..." else "Scanning channels online...")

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
                is ImportResult.Success -> onPlaylistImported(result)
                is ImportResult.Failure -> _uiState.update { it.copy(importState = ImportUiState.Error(result.reason)) }
            }
        }
    }

    suspend fun handleLanImportUrl(type: String, name: String, url: String): LanActionResult {
        return when (type) {
            "epg" -> when (val res = epgRepository.syncFromUrl(url)) {
                is EpgSyncResult.Success -> {
                    showToast("EPG synced (${res.programCount} programs)")
                    LanActionResult(true, "EPG synced (${res.programCount} programs)")
                }
                is EpgSyncResult.Failure -> LanActionResult(false, res.reason)
            }
            "hub" -> {
                val repo = playlistHubRepository.fetchCustomCatalog(url)
                if (repo.error != null) {
                    LanActionResult(false, repo.error)
                } else {
                    preferencesRepository.addCustomHubRepoUrl(url.trim())
                    _uiState.update { state ->
                        val updated = state.hubCustomRepos.filterNot { it.url == repo.url } + repo
                        state.copy(hubCustomRepos = updated)
                    }
                    showToast("Added Hub repo: ${repo.name}")
                    LanActionResult(true, "Added Hub repo '${repo.name}' (${repo.items.size} playlists)")
                }
            }
            else -> when (val res = playlistRepository.importFromUrl(name, url)) {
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
        autoSkipJob?.cancel()
        zapDebounceJob?.cancel()
        _uiState.update { it.copy(autoSkipCountdownSec = null) }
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
        sleepTimerJob?.cancel()
        numericZapJob?.cancel()
        zapDebounceJob?.cancel()
        autoSkipJob?.cancel()
        playerController.release()
    }

    private data class PlayerControllerSnapshot(
        val status: PlaybackStatus,
        val mediaInfo: StreamMediaInfo,
        val audioTracks: List<TrackOption>,
        val subtitleTracks: List<TrackOption>,
        val subtitlesDisabled: Boolean,
    )

    private data class PrimaryChannelsBundle(
        val visibleGroups: List<ChannelGroupEntity>,
        val allGroups: List<ChannelGroupEntity>,
        val allChannels: List<ChannelEntity>,
        val favorites: List<ChannelEntity>,
        val recent: List<ChannelEntity>,
    )

    private data class PlaylistDataBundle(
        val playlist: PlaylistEntity?,
        val visibleGroups: List<ChannelGroupEntity>,
        val allGroups: List<ChannelGroupEntity>,
        val allChannels: List<ChannelEntity>,
        val favorites: List<ChannelEntity>,
        val recent: List<ChannelEntity>,
        val hiddenChannels: List<ChannelEntity>,
        val lockedChannelIds: Set<Long>,
    ) {
        companion object {
            fun empty() = PlaylistDataBundle(
                playlist = null,
                visibleGroups = emptyList(),
                allGroups = emptyList(),
                allChannels = emptyList(),
                favorites = emptyList(),
                recent = emptyList(),
                hiddenChannels = emptyList(),
                lockedChannelIds = emptySet(),
            )
        }
    }

    companion object {
        val SLEEP_TIMER_PRESETS_MIN = listOf(15, 30, 45, 60, 90, 120)
        private const val ZAP_DEBOUNCE_MS = 220L
        private const val MAX_CONSECUTIVE_AUTO_SKIPS = 5
    }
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
