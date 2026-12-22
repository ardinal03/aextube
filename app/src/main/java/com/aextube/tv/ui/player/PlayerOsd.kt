package com.aextube.tv.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aextube.tv.player.AspectRatioMode
import com.aextube.tv.player.BufferProfile
import com.aextube.tv.player.TrackOption

private enum class OsdSubPanel {
    NONE,
    AUDIO,
    SUBTITLES,
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun PlayerOsd(
    channelTitle: String?,
    aspectRatioMode: AspectRatioMode,
    bufferProfile: BufferProfile,
    audioTracks: List<TrackOption>,
    subtitleTracks: List<TrackOption>,
    subtitlesDisabled: Boolean,
    onCycleAspectRatio: () -> Unit,
    onCycleBufferProfile: () -> Unit,
    onSelectAudioTrack: (TrackOption) -> Unit,
    onSelectSubtitleTrack: (TrackOption) -> Unit,
    onDisableSubtitles: () -> Unit,
    onQuickRecall: () -> Unit,
    onOpenAddPlaylist: () -> Unit,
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
            .padding(horizontal = 40.dp, vertical = 28.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xE60E1420))
            .padding(20.dp),
    ) {
        Text(
            text = channelTitle?.let { "$it  •  Player Controls" } ?: "Player Controls",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(12.dp))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OsdActionPill(
                    label = "Audio (${audioTracks.size})",
                    highlighted = subPanel == OsdSubPanel.AUDIO,
                    onClick = {
                        subPanel = if (subPanel == OsdSubPanel.AUDIO) OsdSubPanel.NONE else OsdSubPanel.AUDIO
                    },
                    modifier = Modifier.focusRequester(firstButtonFocus),
                )
            }
            item {
                OsdActionPill(
                    label = if (subtitlesDisabled) "Subtitles: Off" else "Subtitles (${subtitleTracks.size})",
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
                    label = "Prev Channel",
                    onClick = onQuickRecall,
                )
            }
            item {
                OsdActionPill(
                    label = "+ Add M3U URL",
                    onClick = onOpenAddPlaylist,
                )
            }
        }

        if (subPanel == OsdSubPanel.AUDIO) {
            Spacer(modifier = Modifier.height(14.dp))
            if (audioTracks.isEmpty()) {
                Text(
                    text = "No selectable audio tracks reported by stream",
                    fontSize = 14.sp,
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
            Spacer(modifier = Modifier.height(14.dp))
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
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = CardDefaults.shape(RoundedCornerShape(10.dp)),
        colors = CardDefaults.colors(
            containerColor = if (highlighted) Color(0xFF0C4A6E) else Color(0xFF1E293B),
            focusedContainerColor = Color(0xFF0369A1),
        ),
        border = CardDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(10.dp),
            ),
        ),
        scale = CardDefaults.scale(focusedScale = 1.04f),
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}
