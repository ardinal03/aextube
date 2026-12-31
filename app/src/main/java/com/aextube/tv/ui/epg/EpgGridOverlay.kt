package com.aextube.tv.ui.epg

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sync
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aextube.tv.data.db.ChannelEntity
import com.aextube.tv.data.db.EpgProgramEntity
import com.aextube.tv.ui.components.TvFocusCard
import com.aextube.tv.ui.theme.AexColors
import com.aextube.tv.ui.theme.UbuntuMonoFontFamily
import com.aextube.tv.ui.theme.aexAmbientBackdrop
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun EpgGridOverlay(
    channels: List<ChannelEntity>,
    currentChannelId: Long?,
    windowStartMs: Long,
    programsByChannel: Map<Long, List<EpgProgramEntity>>,
    isSyncingEpg: Boolean,
    hasEpgUrl: Boolean,
    onShiftWindowHours: (Int) -> Unit,
    onResetToNow: () -> Unit,
    onSyncEpg: () -> Unit,
    onOpenLanUpload: () -> Unit,
    onTuneChannel: (ChannelEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    var focusedChannel by remember {
        mutableStateOf(channels.firstOrNull { it.id == currentChannelId } ?: channels.firstOrNull())
    }
    var focusedProgram by remember { mutableStateOf<EpgProgramEntity?>(null) }
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { firstFocus.requestFocus() }
    }

    val windowEndMs = windowStartMs + 3L * 60L * 60L * 1000L
    val slotLabels = remember(windowStartMs) {
        (0..2).map { h -> timeFormat.format(Date(windowStartMs + h * 3_600_000L)) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .aexAmbientBackdrop(baseColor = AexColors.SlateBg.copy(alpha = 0.94f))
            .padding(horizontal = 36.dp, vertical = 24.dp),
    ) {
        // Top Header + Program Synopsis
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = focusedChannel?.let { "${it.channelNumber}. ${it.name}" } ?: "EPG TV Guide",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val prog = focusedProgram
                if (prog != null) {
                    Text(
                        text = "${prog.title}  (${timeFormat.format(Date(prog.startEpochMs))} - ${timeFormat.format(Date(prog.endEpochMs))})",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!prog.description.isNullOrBlank()) {
                        Text(
                            text = prog.description,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Text(
                        text = "TV Guide (${timeFormat.format(Date(windowStartMs))} – ${timeFormat.format(Date(windowEndMs))})",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (programsByChannel.isEmpty()) {
                            "No EPG loaded yet. Sync playlist EPG or upload XMLTV (.xml / .xml.gz) via LAN QR."
                        } else {
                            "Select any channel or program and press OK to watch."
                        },
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GuideToolbarButton(icon = Icons.Rounded.ChevronLeft, label = "1h", onClick = { onShiftWindowHours(-1) })
                GuideToolbarButton(icon = Icons.Rounded.Schedule, label = "Now", onClick = onResetToNow)
                GuideToolbarButton(icon = Icons.Rounded.ChevronRight, label = "1h", onClick = { onShiftWindowHours(1) })
                if (hasEpgUrl) {
                    GuideToolbarButton(
                        icon = Icons.Rounded.Sync,
                        label = if (isSyncingEpg) "..." else "Sync",
                        onClick = onSyncEpg,
                    )
                } else {
                    GuideToolbarButton(icon = Icons.Rounded.QrCode2, label = "EPG", onClick = onOpenLanUpload)
                }
                GuideToolbarButton(icon = Icons.Rounded.Close, label = "", onClick = onDismiss)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Timeline Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(AexColors.SlateSurface)
                .border(1.dp, AexColors.SlateBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "CHANNEL",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = AexColors.TextMuted,
                modifier = Modifier.width(210.dp),
            )
            slotLabels.forEach { slot ->
                Text(
                    text = slot,
                    fontSize = 13.sp,
                    fontFamily = UbuntuMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = AexColors.AccentSky,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Channel + Program Grid Rows
        val visibleChannels = remember(channels) { channels.take(150) }
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(visibleChannels, key = { it.id }) { channel ->
                val rowPrograms = programsByChannel[channel.id].orEmpty()
                val isFirst = channel.id == visibleChannels.firstOrNull()?.id
                val isPlaying = channel.id == currentChannelId

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Channel Cell
                    TvFocusCard(
                        onClick = { onTuneChannel(channel) },
                        modifier = Modifier
                            .width(210.dp)
                            .height(58.dp)
                            .then(if (isFirst) Modifier.focusRequester(firstFocus) else Modifier)
                            .onFocusChanged {
                                if (it.isFocused) {
                                    focusedChannel = channel
                                    focusedProgram = rowPrograms.firstOrNull()
                                }
                            },
                        containerColor = if (isPlaying) AexColors.PrimaryContainer else AexColors.SlateSurface,
                        focusedContainerColor = AexColors.SlateSurfaceHigh,
                        focusedScale = 1.02f,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = channel.channelNumber.toString(),
                                fontSize = 13.sp,
                                fontFamily = UbuntuMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = AexColors.AccentSky,
                                modifier = Modifier.width(34.dp),
                            )
                            Text(
                                text = channel.name,
                                fontSize = 14.sp,
                                fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Medium,
                                color = AexColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    // Program Blocks
                    if (rowPrograms.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AexColors.SlateSurface.copy(alpha = 0.7f))
                                .border(1.dp, AexColors.SlateBorderSubtle, RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                text = "No EPG information for this time window",
                                fontSize = 13.sp,
                                color = AexColors.TextMuted,
                            )
                        }
                    } else {
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(rowPrograms, key = { "${channel.id}:${it.id}:${it.startEpochMs}" }) { program ->
                                val now = System.currentTimeMillis()
                                val isLiveNow = program.startEpochMs <= now && program.endEpochMs > now
                                TvFocusCard(
                                    onClick = { onTuneChannel(channel) },
                                    modifier = Modifier
                                        .width(230.dp)
                                        .height(58.dp)
                                        .onFocusChanged {
                                            if (it.isFocused) {
                                                focusedChannel = channel
                                                focusedProgram = program
                                            }
                                        },
                                    containerColor = if (isLiveNow) AexColors.PrimaryContainer else AexColors.SlateSurface,
                                    focusedContainerColor = AexColors.AccentBlue,
                                    focusedScale = 1.02f,
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            text = program.title,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = AexColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${timeFormat.format(Date(program.startEpochMs))} - ${timeFormat.format(Date(program.endEpochMs))}",
                                            fontSize = 12.sp,
                                            fontFamily = UbuntuMonoFontFamily,
                                            color = if (isLiveNow) AexColors.AccentSky else AexColors.TextSecondary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun GuideToolbarButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    TvFocusCard(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        containerColor = AexColors.SlateSurfaceHigh,
        focusedContainerColor = AexColors.AccentBlue,
        focusedScale = 1.04f,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label.ifEmpty { "Close" },
                tint = AexColors.AccentSky,
                modifier = Modifier.size(16.dp),
            )
            if (label.isNotEmpty()) {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = AexColors.TextPrimary,
                )
            }
        }
    }
}
