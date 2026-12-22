package com.aextube.tv.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aextube.tv.player.AspectRatioMode
import com.aextube.tv.player.BufferProfile
import com.aextube.tv.player.TrackOption
import com.aextube.tv.ui.components.TvFocusCard

private enum class OsdSubPanel {
    NONE,
    AUDIO,
    SUBTITLES,
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun PlayerOsd(
    channelTitle: String?,
    sleepTimerMinutesRemaining: Int?,
    aspectRatioMode: AspectRatioMode,
    bufferProfile: BufferProfile,
    audioTracks: List<TrackOption>,
    subtitleTracks: List<TrackOption>,
    subtitlesDisabled: Boolean,
    onOpenEpgGuide: () -> Unit,
    onOpenSearch: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onCycleBufferProfile: () -> Unit,
    onCycleSleepTimer: () -> Unit,
    onSelectAudioTrack: (TrackOption) -> Unit,
    onSelectSubtitleTrack: (TrackOption) -> Unit,
    onDisableSubtitles: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var subPanel by remember { mutableStateOf(OsdSubPanel.NONE) }
    val firstButtonFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { firstButtonFocus.requestFocus() }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp, vertical = 24.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xE80E1420))
            .pointerInput(Unit) { detectTapGestures {} }
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Text(
            text = channelTitle ?: "Quick Controls",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(10.dp))

        // Compact 1-screen row of daily controls — zero endless horizontal scrolling
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                OsdActionPill(
                    label = "EPG Guide",
                    onClick = onOpenEpgGuide,
                    modifier = Modifier.focusRequester(firstButtonFocus),
                )
            }
            item {
                OsdActionPill(
                    label = "Search",
                    onClick = onOpenSearch,
                )
            }
            item {
                OsdActionPill(
                    label = "Audio (${audioTracks.size})",
                    highlighted = subPanel == OsdSubPanel.AUDIO,
                    onClick = {
                        subPanel = if (subPanel == OsdSubPanel.AUDIO) OsdSubPanel.NONE else OsdSubPanel.AUDIO
                    },
                )
            }
            item {
                OsdActionPill(
                    label = if (subtitlesDisabled) "Sub: Off" else "Sub (${subtitleTracks.size})",
                    highlighted = subPanel == OsdSubPanel.SUBTITLES,
                    onClick = {
                        subPanel = if (subPanel == OsdSubPanel.SUBTITLES) OsdSubPanel.NONE else OsdSubPanel.SUBTITLES
                    },
                )
            }
            item {
                OsdActionPill(
                    label = "Aspect: ${aspectRatioMode.displayName()}",
                    onClick = onCycleAspectRatio,
                )
            }
            item {
                OsdActionPill(
                    label = "Buffer: ${bufferProfile.displayName()}",
                    onClick = onCycleBufferProfile,
                )
            }
            item {
                OsdActionPill(
                    label = sleepTimerMinutesRemaining?.let { "Sleep: ${it}m" } ?: "Sleep: Off",
                    highlighted = sleepTimerMinutesRemaining != null,
                    onClick = onCycleSleepTimer,
                )
            }
            item {
                OsdActionPill(
                    label = "Settings",
                    onClick = onOpenSettings,
                )
            }
        }

        if (subPanel == OsdSubPanel.AUDIO) {
            Spacer(modifier = Modifier.height(12.dp))
            if (audioTracks.isEmpty()) {
                Text(
                    text = "No selectable audio tracks reported by stream",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.secondary,
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(audioTracks, key = { "${it.groupIndex}:${it.trackIndex}" }) { track ->
                        OsdActionPill(
                            label = if (track.isSelected) "✓ ${track.label}" else track.label,
                            highlighted = track.isSelected,
                            onClick = { onSelectAudioTrack(track) },
                        )
                    }
                }
            }
        }

        if (subPanel == OsdSubPanel.SUBTITLES) {
            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item(key = "subs_off") {
                    OsdActionPill(
                        label = if (subtitlesDisabled) "✓ Off" else "Off",
                        highlighted = subtitlesDisabled,
                        onClick = onDisableSubtitles,
                    )
                }
                items(subtitleTracks, key = { "${it.groupIndex}:${it.trackIndex}" }) { track ->
                    val selected = !subtitlesDisabled && track.isSelected
                    OsdActionPill(
                        label = if (selected) "✓ ${track.label}" else track.label,
                        highlighted = selected,
                        onClick = { onSelectSubtitleTrack(track) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun OsdActionPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    TvFocusCard(
        onClick = onClick,
        modifier = modifier,
        containerColor = if (highlighted) Color(0xFF0C4A6E) else Color(0xFF1E293B),
        focusedContainerColor = Color(0xFF0369A1),
        focusedScale = 1.04f,
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
        )
    }
}
