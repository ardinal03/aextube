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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.aextube.tv.data.db.ChannelEntity
import com.aextube.tv.data.db.ChannelGroupEntity
import com.aextube.tv.ui.components.TvFocusCard

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun ChannelDrawer(
    playlistName: String,
    groups: List<ChannelGroupEntity>,
    selectedGroupKey: DrawerGroupKey,
    channels: List<ChannelEntity>,
    currentChannelId: Long?,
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

    val targetChannelId = remember(channels, currentChannelId) {
        channels.firstOrNull { it.id == currentChannelId }?.id ?: channels.firstOrNull()?.id
    }

    LaunchedEffect(Unit) {
        val currentIdx = channels.indexOfFirst { it.id == currentChannelId }
        if (currentIdx > 0) {
            channelListState.scrollToItem(maxOf(0, currentIdx - 2))
        }
        if (channels.isNotEmpty()) {
            runCatching { targetChannelFocus.requestFocus() }
        } else {
            runCatching { firstGroupFocus.requestFocus() }
        }
    }

    val groupItems = remember(groups) {
        buildList {
            add(DrawerGroupKey.All to "All Channels")
            add(DrawerGroupKey.Favorites to "Favorites")
            add(DrawerGroupKey.Recent to "Recent")
            groups.forEach { add(DrawerGroupKey.Group(it.id, it.name) to it.name) }
        }
    }

    Row(
        modifier = modifier
            .fillMaxHeight()
            .width(580.dp)
            .background(Color(0xEB0B0F19))
            .pointerInput(Unit) { detectTapGestures {} }
            .padding(start = 32.dp, top = 28.dp, bottom = 28.dp, end = 20.dp),
    ) {
        // Left Column: Groups
        Column(
            modifier = Modifier
                .width(190.dp)
                .fillMaxHeight(),
        ) {
            Text(
                text = playlistName,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TvFocusCard(
                    onClick = onOpenSearch,
                    modifier = Modifier.weight(1f),
                    containerColor = Color(0xFF1E293B),
                    focusedContainerColor = Color(0xFF0284C7),
                    focusedScale = 1.02f,
                ) {
                    Text(
                        text = "Search",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
                TvFocusCard(
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f),
                    containerColor = Color(0xFF1E293B),
                    focusedContainerColor = Color(0xFF0284C7),
                    focusedScale = 1.02f,
                ) {
                    Text(
                        text = "Settings",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(groupItems, key = { it.first.toString() }) { (key, label) ->
                    val isSelected = key == selectedGroupKey
                    TvFocusCard(
                        onClick = {
                            onSelectGroup(key)
                            runCatching { targetChannelFocus.requestFocus() }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { state ->
                                // Auto-preview group channels on D-Pad focus — zero extra OK press needed
                                if (state.isFocused && key != selectedGroupKey) {
                                    onSelectGroup(key)
                                }
                            }
                            .then(
                                if (key == DrawerGroupKey.All) Modifier.focusRequester(firstGroupFocus)
                                else Modifier,
                            ),
                        containerColor = if (isSelected) Color(0xFF1E3A5F) else Color(0xFF141B29),
                        focusedContainerColor = Color(0xFF254B7A),
                        focusedScale = 1.02f,
                    ) {
                        Text(
                            text = label,
                            fontSize = 15.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        // Right Column: Channels
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            Text(
                text = "${channels.size} Channels  •  Hold OK or Menu for options",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (channels.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No channels in this list",
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            } else {
                val context = LocalContext.current
                LazyColumn(
                    state = channelListState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(channels, key = { it.id }) { channel ->
                        val isPlaying = channel.id == currentChannelId
                        val isTarget = channel.id == targetChannelId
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
                            containerColor = if (isPlaying) Color(0xFF16324F) else Color(0xFF151C2B),
                            focusedContainerColor = Color(0xFF233554),
                            focusedScale = 1.02f,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = channel.channelNumber.toString(),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.width(42.dp),
                                )

                                if (!channel.logoUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(channel.logoUrl)
                                            .size(72, 72)
                                            .build(),
                                        contentDescription = channel.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0x22FFFFFF)),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                }

                                Text(
                                    text = if (channel.id in lockedChannelIds) "🔒 ${channel.name}" else channel.name,
                                    fontSize = 16.sp,
                                    fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
