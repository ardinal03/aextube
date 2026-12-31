package com.aextube.tv.ui.settings

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aextube.tv.BuildConfig
import com.aextube.tv.data.db.ChannelEntity
import com.aextube.tv.data.db.ChannelGroupEntity
import com.aextube.tv.data.db.PlaylistEntity
import com.aextube.tv.player.AspectRatioMode
import com.aextube.tv.player.BufferProfile
import com.aextube.tv.ui.components.TvFocusCard
import com.aextube.tv.ui.player.displayName
import com.aextube.tv.ui.theme.AexColors
import com.aextube.tv.ui.theme.UbuntuMonoFontFamily
import com.aextube.tv.ui.theme.aexGlassSurface

private enum class SettingsTab(val label: String, val icon: ImageVector) {
    PLAYLISTS("Playlists", Icons.AutoMirrored.Rounded.PlaylistPlay),
    GROUPS_HIDDEN("Groups & Hidden", Icons.Rounded.VisibilityOff),
    PLAYBACK_STB("Playback & STB", Icons.Rounded.Tv),
    PARENTAL("Parental PIN", Icons.Rounded.Lock),
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SettingsOverlay(
    playlists: List<PlaylistEntity>,
    activePlaylistId: Long?,
    allGroups: List<ChannelGroupEntity>,
    hiddenChannels: List<ChannelEntity>,
    bufferProfile: BufferProfile,
    aspectRatioMode: AspectRatioMode,
    sleepTimerMinutesRemaining: Int?,
    autoResumeLastChannel: Boolean,
    autoBootEnabled: Boolean,
    autoRefreshHours: Int,
    hasParentalPin: Boolean,
    onSelectPlaylist: (Long) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onOpenPlaylistHub: () -> Unit,
    onOpenAddUrl: () -> Unit,
    onOpenLanUpload: () -> Unit,
    onOpenLocalBrowser: () -> Unit,
    onRefreshPlaylist: () -> Unit,
    onScanDeadChannels: (recheckHidden: Boolean) -> Unit,
    onToggleGroupHidden: (ChannelGroupEntity) -> Unit,
    onToggleGroupLocked: (ChannelGroupEntity) -> Unit,
    onUnhideChannel: (Long) -> Unit,
    onUnhideAllChannels: () -> Unit,
    onCycleBufferProfile: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onCycleSleepTimer: () -> Unit,
    onToggleAutoResume: () -> Unit,
    onSetAutoBoot: (Boolean) -> Unit,
    onCycleAutoRefreshHours: () -> Unit,
    onRequestSetPin: () -> Unit,
    onRequestRemovePin: () -> Unit,
    onDismiss: () -> Unit,
) {
    var activeTab by remember { mutableStateOf(SettingsTab.PLAYLISTS) }
    var pendingDeleteId by remember { mutableStateOf<Long?>(null) }
    val firstTabFocus = remember { FocusRequester() }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        runCatching { firstTabFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AexColors.SlateBg.copy(alpha = 0.88f))
            .padding(horizontal = 36.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .aexGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    accentTint = AexColors.AccentBlue,
                    surfaceAlpha = 0.92f,
                )
                .pointerInput(Unit) { detectTapGestures {} }
                .padding(22.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Left Sidebar
            Column(
                modifier = Modifier
                    .width(214.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Settings",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                        color = AexColors.AccentSky,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    SettingsTab.entries.forEachIndexed { idx, tab ->
                        val selected = tab == activeTab
                        TvFocusCard(
                            onClick = { activeTab = tab },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (idx == 0) Modifier.focusRequester(firstTabFocus) else Modifier),
                            shape = RoundedCornerShape(12.dp),
                            containerColor = if (selected) AexColors.PrimaryContainer else AexColors.SlateSurface,
                            focusedContainerColor = AexColors.AccentBlue,
                            focusedScale = 1.02f,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                    tint = if (selected) AexColors.AccentSky else AexColors.TextSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = tab.label,
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = AexColors.TextPrimary,
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvFocusCard(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        containerColor = AexColors.SlateSurfaceHigh,
                        focusedContainerColor = AexColors.SlateBorder,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = AexColors.TextPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Close",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = AexColors.TextPrimary,
                            )
                        }
                    }
                    Text(
                        text = "AEXTube v${BuildConfig.VERSION_NAME}",
                        fontSize = 12.sp,
                        fontFamily = UbuntuMonoFontFamily,
                        color = AexColors.TextMuted,
                    )
                }
            }

            // Right Content Pane
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (activeTab) {
                    SettingsTab.PLAYLISTS -> {
                        item(key = "pl_actions") {
                            SectionTitle("Add or Maintain Playlists")
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                item(key = "btn_hub") { SmallSettingButton("Hub", icon = Icons.Rounded.Storefront, onClick = onOpenPlaylistHub) }
                                item(key = "btn_url") { SmallSettingButton("URL", icon = Icons.Rounded.Link, onClick = onOpenAddUrl) }
                                item(key = "btn_lan") { SmallSettingButton("LAN QR", icon = Icons.Rounded.QrCode2, onClick = onOpenLanUpload) }
                                item(key = "btn_usb") { SmallSettingButton("USB", icon = Icons.Rounded.FolderOpen, onClick = onOpenLocalBrowser) }
                                item(key = "btn_ref") { SmallSettingButton("Refresh", icon = Icons.Rounded.Refresh, onClick = onRefreshPlaylist) }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SmallSettingButton(
                                    label = "Scan Dead",
                                    icon = Icons.Rounded.CleaningServices,
                                    onClick = { onScanDeadChannels(false) },
                                )
                                SmallSettingButton(
                                    label = "Re-check Hidden",
                                    icon = Icons.Rounded.Restore,
                                    onClick = { onScanDeadChannels(true) },
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            SectionTitle("Saved Playlists (${playlists.size})")
                        }

                        items(playlists, key = { "pl_${it.id}" }) { pl ->
                            val isActive = pl.id == activePlaylistId
                            val confirmDelete = pendingDeleteId == pl.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isActive) AexColors.PrimaryContainer else AexColors.SlateSurfaceHigh)
                                    .border(1.dp, if (isActive) AexColors.AccentBlue.copy(alpha = 0.5f) else AexColors.SlateBorder, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isActive) "${pl.name}  (Active)" else pl.name,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AexColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${pl.sourceType} • ${pl.sourceUri}",
                                        fontSize = 12.sp,
                                        fontFamily = UbuntuMonoFontFamily,
                                        color = AexColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (!isActive) {
                                    SmallSettingButton("Use", onClick = { onSelectPlaylist(pl.id) })
                                }
                                SmallSettingButton(
                                    label = if (confirmDelete) "Confirm" else "Delete",
                                    icon = Icons.Rounded.DeleteOutline,
                                    destructive = confirmDelete,
                                    onClick = {
                                        if (confirmDelete) {
                                            pendingDeleteId = null
                                            onDeletePlaylist(pl.id)
                                        } else {
                                            pendingDeleteId = pl.id
                                        }
                                    },
                                )
                            }
                        }
                    }

                    SettingsTab.GROUPS_HIDDEN -> {
                        item(key = "grp_hdr") {
                            SectionTitle("Channel Groups (${allGroups.size})")
                        }
                        items(allGroups, key = { "grp_${it.id}" }) { grp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(AexColors.SlateSurfaceHigh)
                                    .border(1.dp, AexColors.SlateBorder, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = grp.name,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (grp.isHidden) AexColors.TextMuted else AexColors.TextPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                SmallSettingButton(
                                    label = if (grp.isHidden) "Hidden" else "Visible",
                                    icon = if (grp.isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    onClick = { onToggleGroupHidden(grp) },
                                )
                                SmallSettingButton(
                                    label = if (grp.isLocked) "Locked" else "Open",
                                    icon = if (grp.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                    onClick = { onToggleGroupLocked(grp) },
                                )
                            }
                        }

                        item(key = "hid_hdr") {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SectionTitle("Hidden Channels (${hiddenChannels.size})")
                                if (hiddenChannels.isNotEmpty()) {
                                    SmallSettingButton("Unhide All", onClick = onUnhideAllChannels)
                                }
                            }
                        }

                        if (hiddenChannels.isEmpty()) {
                            item(key = "hid_empty") {
                                Text(
                                    text = "No hidden channels in the active playlist.",
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        } else {
                            items(hiddenChannels.take(100), key = { "hid_${it.id}" }) { ch ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(AexColors.SlateSurfaceHigh)
                                        .border(1.dp, AexColors.SlateBorder, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${ch.channelNumber}. ${ch.name}",
                                        fontSize = 14.sp,
                                        color = AexColors.TextSecondary,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    SmallSettingButton("Unhide", onClick = { onUnhideChannel(ch.id) })
                                }
                            }
                        }
                    }

                    SettingsTab.PLAYBACK_STB -> {
                        item(key = "pb_items") {
                            SectionTitle("Playback & STB Startup")
                            Spacer(modifier = Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SettingRowCard(
                                    title = "Buffer Profile",
                                    subtitle = "Higher buffer helps unstable Wi-Fi; lower buffer speeds up zapping",
                                    valueText = bufferProfile.displayName(),
                                    onClick = onCycleBufferProfile,
                                )
                                SettingRowCard(
                                    title = "Default Aspect Ratio",
                                    subtitle = "Video scaling mode for fullscreen Live TV",
                                    valueText = aspectRatioMode.displayName(),
                                    onClick = onCycleAspectRatio,
                                )
                                SettingRowCard(
                                    title = "Sleep Timer",
                                    subtitle = "Automatically stop playback and exit after countdown",
                                    valueText = sleepTimerMinutesRemaining?.let { "${it}m left" } ?: "Off",
                                    onClick = onCycleSleepTimer,
                                )
                                SettingRowCard(
                                    title = "Auto-Resume Last Channel",
                                    subtitle = "Immediately play the last watched channel on app launch",
                                    valueText = if (autoResumeLastChannel) "ON" else "OFF",
                                    onClick = onToggleAutoResume,
                                )
                                SettingRowCard(
                                    title = "Auto-Boot on STB Startup",
                                    subtitle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                        "Launch AEXTube when TV box powers on (requires 'Display over other apps' on Android 10+)"
                                    } else {
                                        "Launch AEXTube automatically when STB finishes booting"
                                    },
                                    valueText = if (autoBootEnabled) "ON" else "OFF",
                                    onClick = {
                                        if (!autoBootEnabled &&
                                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                                            !Settings.canDrawOverlays(context)
                                        ) {
                                            runCatching {
                                                val intent = Intent(
                                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                    "package:${context.packageName}".toUri(),
                                                )
                                                context.startActivity(intent)
                                            }
                                        }
                                        onSetAutoBoot(!autoBootEnabled)
                                    },
                                )
                                SettingRowCard(
                                    title = "Auto-Refresh Playlist URL",
                                    subtitle = "Periodically refresh URL playlists in background when connected to internet",
                                    valueText = if (autoRefreshHours <= 0) "Manual Only" else "Every ${autoRefreshHours}h",
                                    onClick = onCycleAutoRefreshHours,
                                )
                            }
                        }
                    }

                    SettingsTab.PARENTAL -> {
                        item(key = "pin_items") {
                            SectionTitle("Parental Control PIN")
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (hasParentalPin) {
                                    "Status: Active (4-digit PIN set). Lock channels from Channel Drawer (Hold OK) or lock entire groups in Groups & Hidden."
                                } else {
                                    "Status: Disabled. Set a 4-digit PIN to restrict specific groups or channels."
                                },
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                SmallSettingButton(
                                    label = if (hasParentalPin) "Change 4-Digit PIN" else "Set 4-Digit PIN",
                                    onClick = onRequestSetPin,
                                )
                                if (hasParentalPin) {
                                    SmallSettingButton(
                                        label = "Disable PIN",
                                        destructive = true,
                                        onClick = onRequestRemovePin,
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

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.1.sp,
        color = AexColors.AccentSky,
    )
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SettingRowCard(
    title: String,
    subtitle: String,
    valueText: String,
    onClick: () -> Unit,
) {
    TvFocusCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        containerColor = AexColors.SlateSurfaceHigh,
        focusedContainerColor = AexColors.PrimaryContainer,
        focusedScale = 1.01f,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = AexColors.TextPrimary,
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = AexColors.TextSecondary,
                )
            }
            Text(
                text = valueText,
                fontSize = 13.sp,
                fontFamily = UbuntuMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = AexColors.AccentSky,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(AexColors.SlateBg)
                    .border(1.dp, AexColors.SlateBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SmallSettingButton(
    label: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    destructive: Boolean = false,
) {
    TvFocusCard(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        containerColor = if (destructive) AexColors.ErrorContainer else AexColors.SlateSurfaceHigh,
        focusedContainerColor = if (destructive) AexColors.RoseError else AexColors.AccentBlue,
        focusedScale = 1.03f,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (destructive) AexColors.OnErrorContainer else AexColors.AccentSky,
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
