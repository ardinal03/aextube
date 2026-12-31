package com.aextube.tv.ui.player

import android.view.KeyEvent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aextube.tv.data.db.ChannelEntity
import com.aextube.tv.data.db.ChannelGroupEntity
import com.aextube.tv.ui.components.ChannelLogo
import com.aextube.tv.ui.components.TvFocusCard
import com.aextube.tv.ui.theme.AexColors
import com.aextube.tv.ui.theme.UbuntuMonoFontFamily
import com.aextube.tv.ui.theme.aexGlassSurface

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun ChannelDrawer(
    playlistName: String,
    groups: List<ChannelGroupEntity>,
    selectedGroupKey: DrawerGroupKey,
    channels: List<ChannelEntity>,
    currentChannelId: Long?,
    favoriteChannelIds: Set<Long>,
    lockedChannelIds: Set<Long>,
    onSelectGroup: (DrawerGroupKey) -> Unit,
    onSelectChannel: (ChannelEntity) -> Unit,
    onLongPressChannel: (ChannelEntity) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val targetChannelFocus = remember { FocusRequester() }
    val firstGroupFocus = remember { FocusRequester() }
    val channelListState = rememberLazyListState()
    var pendingChannelFocus by remember { mutableStateOf(false) }

    val targetChannelId = remember(channels, currentChannelId) {
        channels.firstOrNull { it.id == currentChannelId }?.id ?: channels.firstOrNull()?.id
    }

    LaunchedEffect(Unit) {
        val currentIdx = channels.indexOfFirst { it.id == currentChannelId }
        if (currentIdx > 0) {
            channelListState.scrollToItem(maxOf(0, currentIdx - 2))
        }
        withFrameNanos {}
        if (channels.isNotEmpty()) {
            runCatching { targetChannelFocus.requestFocus() }
        } else {
            runCatching { firstGroupFocus.requestFocus() }
        }
    }

    LaunchedEffect(selectedGroupKey, pendingChannelFocus) {
        if (pendingChannelFocus) {
            pendingChannelFocus = false
            withFrameNanos {}
            if (channels.isNotEmpty()) {
                runCatching { targetChannelFocus.requestFocus() }
            }
        }
    }

    val groupItems: List<Triple<DrawerGroupKey, String, ImageVector>> = remember(groups) {
        buildList {
            add(Triple(DrawerGroupKey.All, "All", Icons.Rounded.LiveTv))
            add(Triple(DrawerGroupKey.Favorites, "Favorites", Icons.Rounded.Star))
            add(Triple(DrawerGroupKey.Recent, "Recent", Icons.Rounded.History))
            groups.forEach { add(Triple(DrawerGroupKey.Group(it.id, it.name), it.name, Icons.Rounded.Folder)) }
        }
    }

    Row(
        modifier = modifier
            .fillMaxHeight()
            .width(580.dp)
            .aexGlassSurface(
                shape = RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp),
                accentTint = AexColors.AccentBlue,
                surfaceAlpha = 0.90f,
            )
            .pointerInput(Unit) { detectTapGestures {} }
            .padding(start = 26.dp, top = 24.dp, bottom = 24.dp, end = 20.dp),
    ) {
        // Left Column: Quick Icon Actions + Groups
        Column(
            modifier = Modifier
                .width(196.dp)
                .fillMaxHeight(),
        ) {
            Text(
                text = playlistName,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
                color = AexColors.AccentSky,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DrawerQuickIconBtn(
                    icon = Icons.Rounded.Search,
                    label = "Search",
                    onClick = onOpenSearch,
                    modifier = Modifier.weight(1f),
                )
                DrawerQuickIconBtn(
                    icon = Icons.Rounded.Settings,
                    label = "Settings",
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(groupItems, key = { it.first.toString() }) { (key, label, icon) ->
                    val isSelected = key == selectedGroupKey
                    TvFocusCard(
                        onClick = {
                            onSelectGroup(key)
                            pendingChannelFocus = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { state ->
                                if (state.isFocused && key != selectedGroupKey) {
                                    onSelectGroup(key)
                                }
                            }
                            .then(
                                if (key == DrawerGroupKey.All) Modifier.focusRequester(firstGroupFocus)
                                else Modifier,
                            ),
                        containerColor = if (isSelected) AexColors.PrimaryContainer else AexColors.SlateSurface,
                        focusedContainerColor = AexColors.AccentBlue,
                        focusedScale = 1.02f,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = when {
                                    key == DrawerGroupKey.Favorites -> AexColors.Amber
                                    isSelected -> AexColors.AccentSky
                                    else -> AexColors.TextSecondary
                                },
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = label,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = AexColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        // Right Column: Channels
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            Text(
                text = "${channels.size} CHANNELS • HOLD OK FOR OPTIONS",
                fontSize = 11.sp,
                fontFamily = UbuntuMonoFontFamily,
                letterSpacing = 0.6.sp,
                color = AexColors.TextMuted,
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (channels.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Empty list",
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            } else {
                LazyColumn(
                    state = channelListState,
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(channels, key = { it.id }) { channel ->
                        val isPlaying = channel.id == currentChannelId
                        val isTarget = channel.id == targetChannelId
                        val isFav = channel.id in favoriteChannelIds
                        val isLocked = channel.id in lockedChannelIds

                        TvFocusCard(
                            onClick = { onSelectChannel(channel) },
                            onLongClick = { onLongPressChannel(channel) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (isTarget) Modifier.focusRequester(targetChannelFocus) else Modifier)
                                .onPreviewKeyEvent { keyEvent ->
                                    if (keyEvent.type == KeyEventType.KeyDown &&
                                        keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_MENU
                                    ) {
                                        onLongPressChannel(channel)
                                        true
                                    } else {
                                        false
                                    }
                                },
                            containerColor = if (isPlaying) AexColors.PrimaryContainer else AexColors.SlateSurface,
                            focusedContainerColor = AexColors.SlateSurfaceHigh,
                            focusedScale = 1.02f,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = channel.channelNumber.toString(),
                                    fontSize = 13.sp,
                                    fontFamily = UbuntuMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPlaying) AexColors.AccentSky else AexColors.TextSecondary,
                                    modifier = Modifier.width(38.dp),
                                )

                                ChannelLogo(
                                    channelName = channel.name,
                                    logoUrl = channel.logoUrl,
                                    size = 34.dp,
                                )
                                Spacer(modifier = Modifier.width(10.dp))

                                Text(
                                    text = channel.name,
                                    fontSize = 15.sp,
                                    fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Normal,
                                    color = AexColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (isFav) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = "Favorite",
                                            tint = AexColors.Amber,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    if (isLocked) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Locked",
                                            tint = AexColors.RoseError,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                    if (isPlaying) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Playing",
                                            tint = AexColors.AccentSky,
                                            modifier = Modifier.size(18.dp),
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
private fun DrawerQuickIconBtn(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvFocusCard(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        containerColor = AexColors.SlateSurfaceHigh,
        focusedContainerColor = AexColors.AccentBlue,
        focusedScale = 1.03f,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = AexColors.AccentSky,
                modifier = Modifier.size(16.dp),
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
