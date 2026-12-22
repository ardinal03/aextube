package com.aextube.tv.ui.player

import android.app.Activity
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.exoplayer.ExoPlayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.size
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aextube.tv.data.db.ChannelEntity
import com.aextube.tv.data.repository.HealthScanProgress
import com.aextube.tv.player.PlaybackStatus
import com.aextube.tv.ui.components.TvFocusCard
import com.aextube.tv.ui.epg.EpgGridOverlay
import com.aextube.tv.ui.onboarding.ImportUrlDialog
import com.aextube.tv.ui.onboarding.LanUploadOverlay
import com.aextube.tv.ui.onboarding.LocalFileBrowserDialog
import com.aextube.tv.ui.search.SearchOverlay
import com.aextube.tv.ui.settings.ParentalPinDialog
import com.aextube.tv.ui.settings.SettingsOverlay

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun PlayerScreen(
    uiState: PlayerUiState,
    exoPlayer: ExoPlayer?,
    viewModel: PlayerViewModel,
    onLaunchSystemFilePicker: () -> Unit,
) {
    val context = LocalContext.current
    val playerFocus = remember { FocusRequester() }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }

    val isErrorVisible = uiState.playbackStatus is PlaybackStatus.Error &&
        (uiState.overlay == ActiveOverlay.None || uiState.overlay == ActiveOverlay.ZapBanner)

    LaunchedEffect(uiState.overlay, isErrorVisible) {
        if (!isErrorVisible &&
            (uiState.overlay == ActiveOverlay.None || uiState.overlay == ActiveOverlay.ZapBanner)
        ) {
            runCatching { playerFocus.requestFocus() }
        }
    }

    LaunchedEffect(uiState.shouldExitForSleepTimer) {
        if (uiState.shouldExitForSleepTimer) {
            (context as? Activity)?.finish()
        }
    }

    BackHandler {
        when (uiState.overlay) {
            is ActiveOverlay.ChannelContextMenu -> viewModel.openDrawer()
            is ActiveOverlay.PinPrompt -> {
                val mode = uiState.overlay.mode
                if (mode is PinPromptMode.UnlockChannel) {
                    viewModel.closeOverlay()
                } else {
                    viewModel.openSettings()
                }
            }
            ActiveOverlay.None -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs < 2_500L) {
                    (context as? Activity)?.finish()
                } else {
                    lastBackPressMs = now
                    viewModel.showToast("Press Back again to exit")
                }
            }
            else -> viewModel.closeOverlay()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(playerFocus)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = keyEvent.nativeKeyEvent.keyCode

                // Always allow physical CH+/CH-/LAST_CHANNEL when not inside a modal dialog
                if (uiState.overlay == ActiveOverlay.None || uiState.overlay == ActiveOverlay.ZapBanner) {
                    when (code) {
                        KeyEvent.KEYCODE_CHANNEL_UP -> {
                            viewModel.zapNext()
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                            viewModel.zapPrevious()
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_GUIDE -> {
                            viewModel.openEpgGrid()
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_SEARCH -> {
                            viewModel.openSearch()
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_LAST_CHANNEL -> {
                            viewModel.quickRecall()
                            return@onPreviewKeyEvent true
                        }
                        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> {
                            val digit = ('0'.code + (code - KeyEvent.KEYCODE_0)).toChar()
                            viewModel.onNumericDigit(digit)
                            return@onPreviewKeyEvent true
                        }
                        in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> {
                            val digit = ('0'.code + (code - KeyEvent.KEYCODE_NUMPAD_0)).toChar()
                            viewModel.onNumericDigit(digit)
                            return@onPreviewKeyEvent true
                        }
                    }

                    // If user typed digits and presses OK, jump immediately
                    if (uiState.numericZapBuffer.isNotEmpty() &&
                        (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER)
                    ) {
                        viewModel.commitNumericZapNow()
                        return@onPreviewKeyEvent true
                    }

                    // Do not intercept D-Pad/OK when ErrorOverlay is showing its buttons
                    if (isErrorVisible) return@onPreviewKeyEvent false

                    when (code) {
                        KeyEvent.KEYCODE_DPAD_CENTER,
                        KeyEvent.KEYCODE_ENTER,
                        -> {
                            viewModel.openDrawer()
                            true
                        }
                        KeyEvent.KEYCODE_DPAD_UP -> {
                            viewModel.zapNext()
                            true
                        }
                        KeyEvent.KEYCODE_DPAD_DOWN -> {
                            viewModel.zapPrevious()
                            true
                        }
                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                            // 1-press Quick Recall to previous channel on any TV remote
                            viewModel.quickRecall()
                            true
                        }
                        KeyEvent.KEYCODE_DPAD_RIGHT,
                        KeyEvent.KEYCODE_MENU,
                        -> {
                            viewModel.openOsd()
                            true
                        }
                        KeyEvent.KEYCODE_INFO -> {
                            if (uiState.overlay == ActiveOverlay.ZapBanner) {
                                viewModel.closeOverlay()
                            } else {
                                viewModel.showZapBanner()
                            }
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            },
    ) {
        LiveVideoSurface(
            exoPlayer = exoPlayer,
            aspectRatioMode = uiState.aspectRatioMode,
            onPause = viewModel::onLifecyclePause,
            onResume = viewModel::onLifecycleResume,
            modifier = Modifier.pointerInput(uiState.overlay) {
                detectTapGestures { offset ->
                    when (uiState.overlay) {
                        ActiveOverlay.None, ActiveOverlay.ZapBanner -> {
                            if (offset.x < size.width / 2f) {
                                viewModel.openDrawer()
                            } else {
                                viewModel.openOsd()
                            }
                        }
                        ActiveOverlay.ChannelDrawer, ActiveOverlay.PlayerOsd -> {
                            viewModel.closeOverlay()
                        }
                        else -> Unit
                    }
                }
            },
        )

        // Playback Status Overlay:
        // - Buffering & Reconnecting stay compact in Top-End so the center video stays unobstructed
        // - Only fatal ErrorOverlay appears in the center
        if (uiState.overlay == ActiveOverlay.None || uiState.overlay == ActiveOverlay.ZapBanner) {
            when (val status = uiState.playbackStatus) {
                is PlaybackStatus.Buffering -> {
                    if (uiState.numericZapBuffer.isEmpty()) {
                        BufferingPill(
                            isSlow = status.isSlow,
                            onSkipNext = viewModel::zapNext,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(horizontal = 28.dp, vertical = 22.dp),
                        )
                    }
                }
                is PlaybackStatus.Reconnecting -> {
                    if (uiState.numericZapBuffer.isEmpty()) {
                        ReconnectingPill(
                            attempt = status.attempt,
                            maxAttempts = status.maxAttempts,
                            onSkipNext = viewModel::zapNext,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(horizontal = 28.dp, vertical = 22.dp),
                        )
                    }
                }
                is PlaybackStatus.Error -> {
                    ErrorOverlay(
                        channelName = uiState.currentChannel?.name,
                        message = status.message,
                        isLikelyDead = status.isLikelyDead,
                        autoSkipCountdownSec = uiState.autoSkipCountdownSec,
                        onCancelAutoSkip = viewModel::cancelAutoSkip,
                        onRetry = viewModel::retryPlayback,
                        onNextChannel = viewModel::zapNext,
                        onHideAndNext = viewModel::hideCurrentAndZapNext,
                        onOpenChannels = viewModel::openDrawer,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                PlaybackStatus.Idle, PlaybackStatus.Playing -> Unit
            }
        }

        // Smoothly animated primary overlays (lightweight 160ms fade/slide for 1GB STB)
        AnimatedVisibility(
            visible = uiState.overlay == ActiveOverlay.ZapBanner && uiState.currentChannel != null,
            enter = fadeIn(tween(150)) + slideInVertically(tween(160)) { it / 3 },
            exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 3 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            uiState.currentChannel?.let { channel ->
                ZapBanner(
                    channel = channel,
                    groupName = uiState.currentGroupName,
                    mediaInfo = uiState.mediaInfo,
                    nowNext = uiState.nowNext,
                )
            }
        }

        AnimatedVisibility(
            visible = uiState.overlay == ActiveOverlay.ChannelDrawer,
            enter = fadeIn(tween(140)) + slideInHorizontally(tween(160)) { -it / 3 },
            exit = fadeOut(tween(130)) + slideOutHorizontally(tween(140)) { -it / 3 },
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            ChannelDrawer(
                playlistName = uiState.activePlaylist?.name ?: "Playlist",
                groups = uiState.groups,
                selectedGroupKey = uiState.selectedGroupKey,
                channels = uiState.drawerChannels,
                currentChannelId = uiState.currentChannel?.id,
                favoriteChannelIds = uiState.favoriteChannels.map { it.id }.toSet(),
                lockedChannelIds = uiState.lockedChannelIds,
                onSelectGroup = viewModel::selectDrawerGroup,
                onSelectChannel = { viewModel.tuneChannel(it, showBanner = true) },
                onLongPressChannel = viewModel::openChannelContextMenu,
                onOpenSearch = viewModel::openSearch,
                onOpenSettings = viewModel::openSettings,
            )
        }

        AnimatedVisibility(
            visible = uiState.overlay == ActiveOverlay.PlayerOsd,
            enter = fadeIn(tween(140)) + slideInVertically(tween(160)) { it / 3 },
            exit = fadeOut(tween(130)) + slideOutVertically(tween(140)) { it / 3 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            PlayerOsd(
                channelTitle = uiState.currentChannel?.let { "${it.channelNumber}. ${it.name}" },
                sleepTimerMinutesRemaining = uiState.sleepTimerMinutesRemaining,
                aspectRatioMode = uiState.aspectRatioMode,
                bufferProfile = uiState.bufferProfile,
                audioTracks = uiState.audioTracks,
                subtitleTracks = uiState.subtitleTracks,
                subtitlesDisabled = uiState.subtitlesDisabled,
                onOpenEpgGuide = viewModel::openEpgGrid,
                onOpenSearch = viewModel::openSearch,
                onCycleAspectRatio = viewModel::cycleAspectRatio,
                onCycleBufferProfile = viewModel::cycleBufferProfile,
                onCycleSleepTimer = viewModel::cycleSleepTimer,
                onSelectAudioTrack = viewModel::selectAudioTrack,
                onSelectSubtitleTrack = viewModel::selectSubtitleTrack,
                onDisableSubtitles = viewModel::disableSubtitles,
                onOpenSettings = viewModel::openSettings,
            )
        }

        // Modal / Fullscreen Overlays
        when (val overlay = uiState.overlay) {
            ActiveOverlay.None,
            ActiveOverlay.ZapBanner,
            ActiveOverlay.ChannelDrawer,
            ActiveOverlay.PlayerOsd,
            -> Unit
            ActiveOverlay.Search -> {
                SearchOverlay(
                    channels = uiState.allVisibleChannels,
                    onSelectChannel = { viewModel.tuneChannel(it, showBanner = true) },
                    onDismiss = viewModel::closeOverlay,
                )
            }
            ActiveOverlay.Settings -> {
                SettingsOverlay(
                    playlists = uiState.playlists,
                    activePlaylistId = uiState.activePlaylist?.id,
                    allGroups = uiState.allGroups,
                    hiddenChannels = uiState.hiddenChannels,
                    bufferProfile = uiState.bufferProfile,
                    aspectRatioMode = uiState.aspectRatioMode,
                    sleepTimerMinutesRemaining = uiState.sleepTimerMinutesRemaining,
                    autoResumeLastChannel = uiState.autoResumeLastChannel,
                    autoBootEnabled = uiState.autoBootEnabled,
                    autoRefreshHours = uiState.autoRefreshHours,
                    hasParentalPin = uiState.hasParentalPin,
                    onSelectPlaylist = viewModel::switchPlaylist,
                    onDeletePlaylist = viewModel::deletePlaylist,
                    onOpenAddUrl = viewModel::openImportUrlDialog,
                    onOpenLanUpload = viewModel::openLanUpload,
                    onOpenLocalBrowser = viewModel::openLocalFileBrowser,
                    onRefreshPlaylist = viewModel::refreshActivePlaylist,
                    onScanDeadChannels = { recheck -> viewModel.toggleHealthScan(recheck) },
                    onToggleGroupHidden = viewModel::toggleGroupHidden,
                    onToggleGroupLocked = viewModel::toggleGroupLocked,
                    onUnhideChannel = viewModel::unhideChannel,
                    onUnhideAllChannels = viewModel::unhideAllChannels,
                    onCycleBufferProfile = viewModel::cycleBufferProfile,
                    onCycleAspectRatio = viewModel::cycleAspectRatio,
                    onCycleSleepTimer = viewModel::cycleSleepTimer,
                    onToggleAutoResume = viewModel::toggleAutoResume,
                    onSetAutoBoot = viewModel::setAutoBoot,
                    onCycleAutoRefreshHours = viewModel::cycleAutoRefreshHours,
                    onRequestSetPin = viewModel::requestSetOrChangePin,
                    onRequestRemovePin = viewModel::requestDisablePin,
                    onDismiss = viewModel::closeOverlay,
                )
            }
            is ActiveOverlay.PinPrompt -> {
                val (title, subtitle) = when (val mode = overlay.mode) {
                    is PinPromptMode.UnlockChannel -> "Locked Channel" to "Enter 4-digit PIN to watch ${mode.channel.name}"
                    PinPromptMode.VerifyBeforeChange -> "Current PIN" to "Enter your current 4-digit PIN"
                    PinPromptMode.VerifyBeforeDisable -> "Disable Parental PIN" to "Enter your current 4-digit PIN to disable"
                    PinPromptMode.SetNewPin -> "Set 4-Digit PIN" to "Choose a new 4-digit Parental PIN"
                    is PinPromptMode.ConfirmNewPin -> "Confirm PIN" to "Re-enter the 4-digit PIN to confirm"
                }
                ParentalPinDialog(
                    title = title,
                    subtitle = subtitle,
                    errorMessage = overlay.errorMessage,
                    onPinComplete = viewModel::onPinEntered,
                    onDismiss = {
                        if (overlay.mode is PinPromptMode.UnlockChannel) viewModel.closeOverlay()
                        else viewModel.openSettings()
                    },
                )
            }
            ActiveOverlay.EpgGrid -> {
                EpgGridOverlay(
                    channels = uiState.allVisibleChannels,
                    currentChannelId = uiState.currentChannel?.id,
                    windowStartMs = uiState.epgWindowStartMs,
                    programsByChannel = uiState.epgProgramsByChannel,
                    isSyncingEpg = uiState.isSyncingEpg,
                    hasEpgUrl = !uiState.activePlaylist?.epgUrl.isNullOrBlank(),
                    onShiftWindowHours = viewModel::shiftEpgWindow,
                    onResetToNow = viewModel::resetEpgWindowToNow,
                    onSyncEpg = viewModel::syncActiveEpg,
                    onOpenLanUpload = viewModel::openLanUpload,
                    onTuneChannel = { viewModel.tuneChannel(it, showBanner = true) },
                    onDismiss = viewModel::closeOverlay,
                )
            }
            ActiveOverlay.ImportUrlDialog -> {
                ImportUrlDialog(
                    importState = uiState.importState,
                    onImport = viewModel::importPlaylistFromUrl,
                    onDismiss = viewModel::closeOverlay,
                )
            }
            ActiveOverlay.LanUpload -> {
                LanUploadOverlay(
                    onImportUrl = viewModel::handleLanImportUrl,
                    onUploadM3u = viewModel::handleLanUploadM3u,
                    onUploadEpg = viewModel::handleLanUploadEpg,
                    onDismiss = viewModel::closeOverlay,
                )
            }
            ActiveOverlay.LocalFileBrowser -> {
                LocalFileBrowserDialog(
                    onFileSelected = viewModel::importLocalFile,
                    onOpenSystemPicker = onLaunchSystemFilePicker,
                    onDismiss = viewModel::closeOverlay,
                )
            }
            is ActiveOverlay.ChannelContextMenu -> {
                ChannelContextDialog(
                    channel = overlay.channel,
                    isFavorite = uiState.favoriteChannels.any { it.id == overlay.channel.id },
                    isLocked = overlay.channel.id in uiState.lockedChannelIds,
                    onToggleFavorite = { viewModel.toggleFavorite(overlay.channel) },
                    onToggleLock = { viewModel.toggleChannelLock(overlay.channel) },
                    onHide = { viewModel.hideChannel(overlay.channel) },
                    onDismiss = viewModel::openDrawer,
                )
            }
        }

        // Numeric 0-9 Zapping Buffer (top-right)
        if (uiState.numericZapBuffer.isNotEmpty()) {
            Text(
                text = "CH ${uiState.numericZapBuffer}_",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(horizontal = 36.dp, vertical = 28.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xE60B0F19))
                    .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }

        // Sleep Timer 60-second Warning Banner (top-center)
        val remSec = uiState.sleepTimerRemainingSeconds
        if (remSec != null && remSec in 1..60) {
            SleepTimerWarningBanner(
                remainingSeconds = remSec,
                onExtend15m = viewModel::extendSleepTimer15m,
                onCancel = viewModel::cancelSleepTimer,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp),
            )
        }

        // Floating dead-channel health scan progress indicator (top-left)
        uiState.healthScan?.takeIf { it.isRunning }?.let { scan ->
            HealthScanBanner(
                progress = scan,
                onStop = { viewModel.toggleHealthScan() },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 36.dp, vertical = 24.dp),
            )
        }

        // Non-intrusive top-center toast feedback (never collides with top-right buffering pill)
        uiState.toastMessage?.let { msg ->
            Text(
                text = msg,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xDD151C2B))
                    .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                    .padding(horizontal = 16.dp, vertical = 9.dp),
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun BufferingPill(
    isSlow: Boolean,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.foundation.layout.Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xB80B0F19))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Sync,
            contentDescription = "Buffering",
            tint = Color(0xFF38BDF8),
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = if (isSlow) "Slow" else "Loading",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFFE2E8F0),
        )
        if (isSlow) {
            TvFocusCard(
                onClick = onSkipNext,
                shape = RoundedCornerShape(14.dp),
                containerColor = Color(0xFF1E293B),
                focusedContainerColor = Color(0xFF0284C7),
                focusedScale = 1.04f,
            ) {
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Skip",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "Skip",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ReconnectingPill(
    attempt: Int,
    maxAttempts: Int,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.foundation.layout.Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xC00B0F19))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = "Reconnecting",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = "$attempt/$maxAttempts",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        TvFocusCard(
            onClick = onSkipNext,
            shape = RoundedCornerShape(14.dp),
            containerColor = Color(0xFF1E293B),
            focusedContainerColor = Color(0xFF0284C7),
            focusedScale = 1.04f,
        ) {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Skip",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "Skip",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ErrorOverlay(
    channelName: String?,
    message: String,
    isLikelyDead: Boolean,
    autoSkipCountdownSec: Int?,
    onCancelAutoSkip: () -> Unit,
    onRetry: () -> Unit,
    onNextChannel: () -> Unit,
    onHideAndNext: () -> Unit,
    onOpenChannels: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primaryFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { primaryFocus.requestFocus() } }

    Column(
        modifier = modifier
            .width(440.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xEB141A28))
            .border(1.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(16.dp))
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = channelName ?: "Playback Error",
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.error,
        )
        Text(
            text = message,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (autoSkipCountdownSec != null) {
            Text(
                text = "Auto-skip in ${autoSkipCountdownSec}s",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        CompactTvButton(
            icon = Icons.Rounded.VisibilityOff,
            label = "Hide & Next",
            onClick = onHideAndNext,
            modifier = if (isLikelyDead) Modifier.focusRequester(primaryFocus) else Modifier,
        )
        CompactTvButton(
            icon = Icons.Rounded.SkipNext,
            label = "Next Channel",
            onClick = onNextChannel,
        )
        if (autoSkipCountdownSec != null) {
            CompactTvButton(icon = Icons.Rounded.Close, label = "Stay Here", onClick = onCancelAutoSkip)
        } else {
            CompactTvButton(
                icon = Icons.Rounded.Refresh,
                label = "Retry",
                onClick = onRetry,
                modifier = if (!isLikelyDead) Modifier.focusRequester(primaryFocus) else Modifier,
            )
        }
        CompactTvButton(icon = Icons.Rounded.FormatListBulleted, label = "Channels", onClick = onOpenChannels)
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SleepTimerWarningBanner(
    remainingSeconds: Int,
    onExtend15m: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.foundation.layout.Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xF0141A28))
            .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Bedtime,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = "${remainingSeconds}s",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        TvFocusCard(
            onClick = onExtend15m,
            containerColor = Color(0xFF0284C7),
            focusedContainerColor = Color(0xFF38BDF8),
        ) {
            Text(
                text = "+15m",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF04101B),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        TvFocusCard(
            onClick = onCancel,
            containerColor = Color(0xFF334155),
            focusedContainerColor = Color(0xFF475569),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Cancel",
                tint = Color.White,
                modifier = Modifier.padding(6.dp).size(16.dp),
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ChannelContextDialog(
    channel: ChannelEntity,
    isFavorite: Boolean,
    isLocked: Boolean,
    onToggleFavorite: () -> Unit,
    onToggleLock: () -> Unit,
    onHide: () -> Unit,
    onDismiss: () -> Unit,
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { firstFocus.requestFocus() } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB306090F)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(340.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF141A28))
                .border(1.dp, Color(0xFF334155), RoundedCornerShape(16.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = channel.name,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            CompactTvButton(
                icon = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                label = if (isFavorite) "Unfavorite" else "Favorite",
                onClick = onToggleFavorite,
                modifier = Modifier.focusRequester(firstFocus),
            )
            CompactTvButton(
                icon = if (isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                label = if (isLocked) "Unlock" else "Lock (PIN)",
                onClick = onToggleLock,
            )
            CompactTvButton(icon = Icons.Rounded.VisibilityOff, label = "Hide Channel", onClick = onHide)
            CompactTvButton(icon = Icons.Rounded.ArrowBack, label = "Back", onClick = onDismiss)
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun HealthScanBanner(
    progress: HealthScanProgress,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.foundation.layout.Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xE6141A28))
            .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Sync,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = "${progress.checked}/${progress.total} • OK ${progress.aliveCount} • Dead ${progress.deadCount}",
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        TvFocusCard(
            onClick = onStop,
            shape = RoundedCornerShape(14.dp),
            containerColor = Color(0xFF7F1D1D),
            focusedContainerColor = Color(0xFFDC2626),
        ) {
            Icon(
                imageVector = Icons.Rounded.Stop,
                contentDescription = "Stop Scan",
                tint = Color.White,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp).size(15.dp),
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun CompactTvButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvFocusCard(
        onClick = onClick,
        modifier = modifier.width(260.dp),
        containerColor = Color(0xFF1E293B),
        focusedContainerColor = Color(0xFF0284C7),
        focusedScale = 1.03f,
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFFE2E8F0),
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
