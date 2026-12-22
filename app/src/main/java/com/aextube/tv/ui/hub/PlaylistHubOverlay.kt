package com.aextube.tv.ui.hub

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.aextube.tv.data.db.PlaylistEntity
import com.aextube.tv.data.hub.CustomHubRepo
import com.aextube.tv.data.hub.HubPlaylistItem
import com.aextube.tv.data.hub.HubSection
import com.aextube.tv.ui.components.TvFocusCard
import com.aextube.tv.ui.theme.AexColors
import com.aextube.tv.ui.theme.UbuntuFontFamily
import com.aextube.tv.ui.theme.UbuntuMonoFontFamily
import com.aextube.tv.ui.theme.aexGlassSurface

private enum class HubTab(val label: String, val icon: ImageVector, val section: HubSection) {
    FEATURED("Featured", Icons.Rounded.AutoAwesome, HubSection.FEATURED),
    COUNTRIES("Countries", Icons.Rounded.Public, HubSection.COUNTRIES),
    CATEGORIES("Categories", Icons.Rounded.Category, HubSection.CATEGORIES),
    CUSTOM("Custom Repo", Icons.Rounded.CloudDownload, HubSection.CUSTOM),
}

/**
 * AEXDeck-styled Hybrid Playlist Hub (copot-pasang).
 * Nothing is pre-installed; channels only enter the database when the user clicks Install,
 * and any installed pack can be switched to or removed in one click.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun PlaylistHubOverlay(
    featured: List<HubPlaylistItem>,
    countries: List<HubPlaylistItem>,
    categories: List<HubPlaylistItem>,
    customRepos: List<CustomHubRepo>,
    installedPlaylists: List<PlaylistEntity>,
    activePlaylistId: Long?,
    installingUrl: String?,
    isLoadingRemote: Boolean,
    onInstallItem: (HubPlaylistItem) -> Unit,
    onWatchPlaylist: (Long) -> Unit,
    onRemovePlaylist: (playlistId: Long, name: String) -> Unit,
    onAddCustomRepo: (String) -> Unit,
    onRemoveCustomRepo: (String) -> Unit,
    onRefreshHub: () -> Unit,
    onOpenLanUpload: () -> Unit,
    onDismiss: () -> Unit,
) {
    var activeTab by remember { mutableStateOf(HubTab.FEATURED) }
    var searchQuery by remember { mutableStateOf("") }
    var customRepoInput by remember { mutableStateOf("") }
    val firstTabFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { firstTabFocus.requestFocus() }
    }

    val installedByUrl = remember(installedPlaylists) {
        installedPlaylists.associateBy { it.sourceUri.trim() }
    }

    val activeItems: List<HubPlaylistItem> = remember(
        activeTab,
        featured,
        countries,
        categories,
        customRepos,
        searchQuery,
    ) {
        val raw = when (activeTab) {
            HubTab.FEATURED -> featured
            HubTab.COUNTRIES -> countries
            HubTab.CATEGORIES -> categories
            HubTab.CUSTOM -> customRepos.flatMap { it.items }
        }
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            raw
        } else {
            raw.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.badge.contains(q, ignoreCase = true) ||
                    it.subtitle.contains(q, ignoreCase = true)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AexColors.SlateBg.copy(alpha = 0.88f))
            .imePadding()
            .padding(horizontal = 36.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .aexGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    accentTint = AexColors.AccentBlue,
                    surfaceAlpha = 0.93f,
                )
                .pointerInput(Unit) { detectTapGestures {} }
                .padding(22.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Left Sidebar Navigation
            Column(
                modifier = Modifier
                    .width(214.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "PLAYLIST HUB",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.3.sp,
                        color = AexColors.AccentSky,
                    )
                    Text(
                        text = "Public FTA & Repos",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                        color = AexColors.TextPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    HubTab.entries.forEachIndexed { idx, tab ->
                        val selected = tab == activeTab
                        TvFocusCard(
                            onClick = {
                                activeTab = tab
                                searchQuery = ""
                            },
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
                    Text(
                        text = "${installedPlaylists.size} INSTALLED",
                        fontSize = 11.sp,
                        fontFamily = UbuntuMonoFontFamily,
                        letterSpacing = 0.8.sp,
                        color = AexColors.Emerald,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TvFocusCard(
                            onClick = onRefreshHub,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(11.dp),
                            containerColor = AexColors.SlateSurfaceHigh,
                            focusedContainerColor = AexColors.AccentBlue,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 9.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh",
                                    tint = AexColors.AccentSky,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        TvFocusCard(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1.6f),
                            shape = RoundedCornerShape(11.dp),
                            containerColor = AexColors.SlateSurfaceHigh,
                            focusedContainerColor = AexColors.SlateBorder,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 9.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    tint = AexColors.TextPrimary,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = "Close",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = AexColors.TextPrimary,
                                )
                            }
                        }
                    }
                }
            }

            // Right Catalog Pane
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Filter / Search Bar (for Featured, Countries, Categories)
                if (activeTab != HubTab.CUSTOM) {
                    HubSearchInput(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = when (activeTab) {
                            HubTab.COUNTRIES -> "Filter countries (e.g. Indonesia, Japan, US)..."
                            HubTab.CATEGORIES -> "Filter categories (e.g. News, Kids, Movies)..."
                            else -> "Filter featured packs..."
                        },
                        statusBadge = if (isLoadingRemote) "SYNCING..." else "${activeItems.size} PACKS",
                    )
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    if (activeTab == HubTab.CUSTOM) {
                        item(key = "custom_repo_header") {
                            CustomRepoControlBox(
                                inputUrl = customRepoInput,
                                onInputChange = { customRepoInput = it },
                                onAddRepo = {
                                    if (customRepoInput.isNotBlank()) {
                                        onAddCustomRepo(customRepoInput)
                                        customRepoInput = ""
                                    }
                                },
                                onOpenLanQr = onOpenLanUpload,
                            )
                        }

                        if (customRepos.isNotEmpty()) {
                            items(customRepos, key = { "repo_${it.url}" }) { repo ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(AexColors.SlateSurface)
                                        .border(1.dp, AexColors.SlateBorder, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = repo.name,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = AexColors.AccentSky,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = repo.error ?: "${repo.items.size} packs • ${repo.url}",
                                            fontSize = 11.sp,
                                            fontFamily = UbuntuMonoFontFamily,
                                            color = if (repo.error != null) AexColors.OnErrorContainer else AexColors.TextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    HubActionChip(
                                        icon = Icons.Rounded.DeleteOutline,
                                        label = "Remove",
                                        destructive = true,
                                        onClick = { onRemoveCustomRepo(repo.url) },
                                    )
                                }
                            }
                        } else {
                            item(key = "custom_repo_hint") {
                                Text(
                                    text = "Add a GitHub Raw / HTTPS catalog.json URL above or push it from your phone via LAN QR. Installed packs can be added or removed anytime.",
                                    fontSize = 13.sp,
                                    color = AexColors.TextSecondary,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }
                        }
                    }

                    if (activeItems.isEmpty() && activeTab != HubTab.CUSTOM) {
                        item(key = "empty_filter") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "No matching playlists found",
                                    fontSize = 15.sp,
                                    color = AexColors.TextSecondary,
                                )
                            }
                        }
                    } else {
                        items(activeItems, key = { "${it.section.name}:${it.id}:${it.url}" }) { item ->
                            val installed = installedByUrl[item.url.trim()]
                            val isInstalling = installingUrl == item.url
                            val isActive = installed != null && installed.id == activePlaylistId
                            HubPlaylistRow(
                                item = item,
                                installedPlaylist = installed,
                                isActive = isActive,
                                isInstalling = isInstalling,
                                anyInstallRunning = installingUrl != null,
                                onInstall = { onInstallItem(item) },
                                onWatch = { installed?.let { onWatchPlaylist(it.id) } },
                                onRemove = { installed?.let { onRemovePlaylist(it.id, item.name) } },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun HubSearchInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    statusBadge: String,
) {
    var focused by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AexColors.SlateBg)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) AexColors.AccentSky else AexColors.SlateBorder,
                shape = RoundedCornerShape(12.dp),
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = AexColors.TextMuted,
            modifier = Modifier.size(18.dp),
        )
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 14.sp,
                    color = AexColors.TextMuted,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = UbuntuFontFamily,
                    fontSize = 14.sp,
                    color = AexColors.TextPrimary,
                ),
                cursorBrush = SolidColor(AexColors.AccentSky),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused },
            )
        }
        Text(
            text = statusBadge,
            fontSize = 11.sp,
            fontFamily = UbuntuMonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = AexColors.AccentSky,
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun CustomRepoControlBox(
    inputUrl: String,
    onInputChange: (String) -> Unit,
    onAddRepo: () -> Unit,
    onOpenLanQr: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(AexColors.SlateSurfaceHigh)
            .border(1.dp, AexColors.SlateBorder, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "ADD CUSTOM REPO (CATALOG.JSON)",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.0.sp,
            color = AexColors.AccentSky,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(AexColors.SlateBg)
                    .border(
                        width = if (focused) 2.dp else 1.dp,
                        color = if (focused) AexColors.AccentSky else AexColors.SlateBorder,
                        shape = RoundedCornerShape(11.dp),
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                if (inputUrl.isEmpty()) {
                    Text(
                        text = "https://.../catalog.json",
                        fontSize = 13.sp,
                        fontFamily = UbuntuMonoFontFamily,
                        color = AexColors.TextMuted,
                    )
                }
                BasicTextField(
                    value = inputUrl,
                    onValueChange = onInputChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = UbuntuMonoFontFamily,
                        fontSize = 13.sp,
                        color = AexColors.TextPrimary,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onAddRepo() }),
                    cursorBrush = SolidColor(AexColors.AccentSky),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused },
                )
            }
            HubActionChip(
                icon = Icons.Rounded.Add,
                label = "Add",
                primary = true,
                onClick = onAddRepo,
            )
            HubActionChip(
                icon = Icons.Rounded.QrCode2,
                label = "LAN QR",
                onClick = onOpenLanQr,
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun HubPlaylistRow(
    item: HubPlaylistItem,
    installedPlaylist: PlaylistEntity?,
    isActive: Boolean,
    isInstalling: Boolean,
    anyInstallRunning: Boolean,
    onInstall: () -> Unit,
    onWatch: () -> Unit,
    onRemove: () -> Unit,
) {
    val isInstalled = installedPlaylist != null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isActive) AexColors.PrimaryContainer else AexColors.SlateSurfaceHigh)
            .border(
                width = 1.dp,
                color = when {
                    isActive -> AexColors.AccentBlue.copy(alpha = 0.6f)
                    isInstalled -> AexColors.Emerald.copy(alpha = 0.4f)
                    else -> AexColors.SlateBorder
                },
                shape = RoundedCornerShape(14.dp),
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Country / Category Mono Badge
        Box(
            modifier = Modifier
                .width(54.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (isInstalled) AexColors.Emerald.copy(alpha = 0.16f) else AexColors.SlateBg)
                .border(
                    width = 1.dp,
                    color = if (isInstalled) AexColors.Emerald.copy(alpha = 0.45f) else AexColors.SlateBorder,
                    shape = RoundedCornerShape(10.dp),
                )
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = item.badge,
                fontSize = 12.sp,
                fontFamily = UbuntuMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = if (isInstalled) AexColors.Emerald else AexColors.AccentSky,
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = item.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = AexColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isInstalled) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Installed",
                        tint = AexColors.Emerald,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            Text(
                text = item.subtitle,
                fontSize = 12.sp,
                color = AexColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Right 1-Click Copot-Pasang Controls
        when {
            isInstalling -> {
                Text(
                    text = "INSTALLING...",
                    fontSize = 11.sp,
                    fontFamily = UbuntuMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = AexColors.AccentSky,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(AexColors.SlateBg)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            isInstalled -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HubActionChip(
                        icon = Icons.Rounded.PlayArrow,
                        label = if (isActive) "Active" else "Watch",
                        primary = true,
                        onClick = onWatch,
                    )
                    HubActionChip(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "",
                        destructive = true,
                        onClick = onRemove,
                    )
                }
            }
            else -> {
                HubActionChip(
                    icon = Icons.Rounded.Download,
                    label = "Install",
                    primary = true,
                    enabled = !anyInstallRunning,
                    onClick = onInstall,
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun HubActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    primary: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
) {
    TvFocusCard(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(11.dp),
        containerColor = when {
            destructive -> AexColors.ErrorContainer
            primary -> AexColors.AccentBlue
            else -> AexColors.SlateSurface
        },
        focusedContainerColor = when {
            destructive -> AexColors.RoseError
            primary -> AexColors.AccentSky
            else -> AexColors.PrimaryContainer
        },
        focusedScale = 1.04f,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (label.isEmpty()) 10.dp else 13.dp,
                vertical = 8.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label.ifEmpty { "Action" },
                tint = when {
                    destructive -> AexColors.OnErrorContainer
                    primary -> Color.White
                    else -> AexColors.AccentSky
                },
                modifier = Modifier.size(16.dp),
            )
            if (label.isNotEmpty()) {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        }
    }
}
