package com.aextube.tv.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.ViewTimeline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aextube.tv.player.AspectRatioMode
import com.aextube.tv.player.BufferProfile
import com.aextube.tv.player.TrackOption
import com.aextube.tv.ui.components.TvFocusCard
import com.aextube.tv.ui.theme.AexColors
import com.aextube.tv.ui.theme.aexGlassSurface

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
            .padding(horizontal = 36.dp, vertical = 22.dp)
            .aexGlassSurface(
                shape = RoundedCornerShape(20.dp),
                accentTint = AexColors.AccentBlue,
                surfaceAlpha = 0.88f,
            )
            .pointerInput(Unit) { detectTapGestures {} }
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        if (!channelTitle.isNullOrBlank()) {
            Text(
                text = channelTitle,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.15).sp,
                color = AexColors.AccentSky,
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Sleek icon-first control dock: instant visual scanning from 3 meters away
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                OsdIconTile(
                    icon = Icons.Rounded.ViewTimeline,
                    label = "Guide",
                    onClick = onOpenEpgGuide,
                    modifier = Modifier.focusRequester(firstButtonFocus),
                )
            }
            item {
                OsdIconTile(
                    icon = Icons.Rounded.Search,
                    label = "Search",
                    onClick = onOpenSearch,
                )
            }
            item {
                OsdIconTile(
                    icon = Icons.Rounded.RecordVoiceOver,
                    label = if (audioTracks.size > 1) "Audio (${audioTracks.size})" else "Audio",
                    highlighted = subPanel == OsdSubPanel.AUDIO,
                    onClick = {
                        subPanel = if (subPanel == OsdSubPanel.AUDIO) OsdSubPanel.NONE else OsdSubPanel.AUDIO
                    },
                )
            }
            item {
                OsdIconTile(
                    icon = Icons.Rounded.ClosedCaption,
                    label = if (subtitlesDisabled) "Sub Off" else "Sub",
                    highlighted = subPanel == OsdSubPanel.SUBTITLES,
                    onClick = {
                        subPanel = if (subPanel == OsdSubPanel.SUBTITLES) OsdSubPanel.NONE else OsdSubPanel.SUBTITLES
                    },
                )
            }
            item {
                OsdIconTile(
                    icon = Icons.Rounded.AspectRatio,
                    label = aspectRatioMode.displayName(),
                    onClick = onCycleAspectRatio,
                )
            }
            item {
                val shortBuffer = when (bufferProfile) {
                    BufferProfile.LOW_LATENCY -> "Fast"
                    BufferProfile.BALANCED -> "Balanced"
                    BufferProfile.UNSTABLE_NET -> "Stable"
                }
                OsdIconTile(
                    icon = Icons.Rounded.Speed,
                    label = shortBuffer,
                    onClick = onCycleBufferProfile,
                )
            }
            item {
                OsdIconTile(
                    icon = Icons.Rounded.Bedtime,
                    label = sleepTimerMinutesRemaining?.let { "${it}m" } ?: "Sleep",
                    highlighted = sleepTimerMinutesRemaining != null,
                    onClick = onCycleSleepTimer,
                )
            }
            item {
                OsdIconTile(
                    icon = Icons.Rounded.Settings,
                    label = "Settings",
                    onClick = onOpenSettings,
                )
            }
        }

        if (subPanel == OsdSubPanel.AUDIO) {
            Spacer(modifier = Modifier.height(12.dp))
            if (audioTracks.isEmpty()) {
                Text(
                    text = "Single audio track",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.secondary,
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(audioTracks, key = { "${it.groupIndex}:${it.trackIndex}" }) { track ->
                        TrackChoicePill(
                            label = track.label,
                            selected = track.isSelected,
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
                    TrackChoicePill(
                        label = "Off",
                        selected = subtitlesDisabled,
                        onClick = onDisableSubtitles,
                    )
                }
                items(subtitleTracks, key = { "${it.groupIndex}:${it.trackIndex}" }) { track ->
                    TrackChoicePill(
                        label = track.label,
                        selected = !subtitlesDisabled && track.isSelected,
                        onClick = { onSelectSubtitleTrack(track) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun OsdIconTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    TvFocusCard(
        onClick = onClick,
        modifier = modifier.widthIn(min = 84.dp),
        shape = RoundedCornerShape(14.dp),
        containerColor = if (highlighted) AexColors.PrimaryContainer else AexColors.SlateSurfaceHigh,
        focusedContainerColor = AexColors.AccentBlue,
        focusedBorderColor = AexColors.AccentSky,
        focusedScale = 1.05f,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) AexColors.AccentSky else AexColors.TextPrimary,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = AexColors.TextPrimary,
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TrackChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    TvFocusCard(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        containerColor = if (selected) AexColors.PrimaryContainer else AexColors.SlateSurfaceHigh,
        focusedContainerColor = AexColors.AccentBlue,
        focusedScale = 1.04f,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = AexColors.AccentSky,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = AexColors.TextPrimary,
            )
        }
    }
}
