package com.aextube.tv.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aextube.tv.BuildConfig
import com.aextube.tv.R
import com.aextube.tv.ui.components.TvFocusCard
import com.aextube.tv.ui.hub.PlaylistHubOverlay
import com.aextube.tv.ui.onboarding.ImportUrlDialog
import com.aextube.tv.ui.onboarding.LanUploadOverlay
import com.aextube.tv.ui.onboarding.LocalFileBrowserDialog
import com.aextube.tv.ui.player.ActiveOverlay
import com.aextube.tv.ui.player.PlayerScreen
import com.aextube.tv.ui.player.PlayerUiState
import com.aextube.tv.ui.player.PlayerViewModel
import com.aextube.tv.ui.theme.AexColors
import com.aextube.tv.ui.theme.UbuntuMonoFontFamily
import com.aextube.tv.ui.theme.aexAmbientBackdrop
import com.aextube.tv.ui.theme.aexGlassSurface

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun AexTubeApp(
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val exoPlayer by viewModel.exoPlayer.collectAsStateWithLifecycle()

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importLocalUri(context, uri)
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.openLocalFileBrowser()
        } else {
            viewModel.showToast("Storage permission needed to browse USB / internal files")
            viewModel.openLocalFileBrowser()
        }
    }

    val openFallbackFileBrowserWithPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2 &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            storagePermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        } else {
            viewModel.openLocalFileBrowser()
        }
    }

    val launchSystemPickerOrFallback: () -> Unit = {
        try {
            documentPickerLauncher.launch(arrayOf("*/*"))
        } catch (_: ActivityNotFoundException) {
            openFallbackFileBrowserWithPermission()
        }
    }

    when {
        uiState.isLoadingInitial -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .aexAmbientBackdrop(),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    AexTubeBrandIcon(size = 58.dp)
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp,
                            color = AexColors.TextPrimary,
                        )
                        Text(
                            text = "LIVE TV PLAYER",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.6.sp,
                            color = AexColors.AccentSky,
                        )
                    }
                }
            }
        }
        uiState.hasPlaylist -> {
            PlayerScreen(
                uiState = uiState,
                exoPlayer = exoPlayer,
                viewModel = viewModel,
                onLaunchSystemFilePicker = launchSystemPickerOrFallback,
                onOpenLocalBrowserWithPermission = openFallbackFileBrowserWithPermission,
            )
        }
        else -> {
            OnboardingScreen(
                uiState = uiState,
                onOpenPlaylistHub = viewModel::openPlaylistHub,
                onOpenLanQr = viewModel::openLanUpload,
                onOpenUsbOrLocal = launchSystemPickerOrFallback,
                onOpenUrlImport = viewModel::openImportUrlDialog,
                onImportUrl = viewModel::importPlaylistFromUrl,
                onLanImportUrl = viewModel::handleLanImportUrl,
                onLanUploadM3u = viewModel::handleLanUploadM3u,
                onLanUploadEpg = viewModel::handleLanUploadEpg,
                onSelectLocalFile = viewModel::importLocalFile,
                onInstallHubItem = viewModel::installHubPlaylist,
                onWatchHubPlaylist = viewModel::switchPlaylist,
                onRemoveHubPlaylist = viewModel::uninstallHubPlaylist,
                onAddCustomHubRepo = viewModel::addCustomHubRepo,
                onRemoveCustomHubRepo = viewModel::removeCustomHubRepo,
                onRefreshHub = { viewModel.refreshPlaylistHubCatalogs(forceRefresh = true) },
                onDismissOverlay = viewModel::closeOverlay,
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun OnboardingScreen(
    uiState: PlayerUiState,
    onOpenPlaylistHub: () -> Unit,
    onOpenLanQr: () -> Unit,
    onOpenUsbOrLocal: () -> Unit,
    onOpenUrlImport: () -> Unit,
    onImportUrl: (name: String, url: String) -> Unit,
    onLanImportUrl: suspend (String, String, String) -> com.aextube.tv.data.lan.LanActionResult,
    onLanUploadM3u: suspend (String, java.io.InputStream) -> com.aextube.tv.data.lan.LanActionResult,
    onLanUploadEpg: suspend (java.io.InputStream) -> com.aextube.tv.data.lan.LanActionResult,
    onSelectLocalFile: (java.io.File) -> Unit,
    onInstallHubItem: (com.aextube.tv.data.hub.HubPlaylistItem) -> Unit,
    onWatchHubPlaylist: (Long) -> Unit,
    onRemoveHubPlaylist: (Long, String) -> Unit,
    onAddCustomHubRepo: (String) -> Unit,
    onRemoveCustomHubRepo: (String) -> Unit,
    onRefreshHub: () -> Unit,
    onDismissOverlay: () -> Unit,
) {
    val firstCardFocus = remember { FocusRequester() }

    LaunchedEffect(uiState.overlay) {
        if (uiState.overlay == ActiveOverlay.None) {
            runCatching { firstCardFocus.requestFocus() }
        }
    }

    BackHandler(enabled = uiState.overlay != ActiveOverlay.None) {
        onDismissOverlay()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .aexAmbientBackdrop(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 34.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                AexTubeBrandIcon(size = 56.dp)
                Column {
                    Text(
                        text = "AEX ECOSYSTEM • LIVE TV",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.4.sp,
                        color = AexColors.AccentSky,
                    )
                    Text(
                        text = stringResource(R.string.onboarding_title),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                        color = AexColors.TextPrimary,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.onboarding_subtitle),
                        fontSize = 15.sp,
                        color = AexColors.TextSecondary,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ImportOptionCard(
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(firstCardFocus),
                    icon = Icons.Rounded.Storefront,
                    title = stringResource(R.string.import_hub),
                    description = stringResource(R.string.import_hub_desc),
                    onClick = onOpenPlaylistHub,
                )
                ImportOptionCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.QrCode2,
                    title = stringResource(R.string.import_lan_qr),
                    description = stringResource(R.string.import_lan_qr_desc),
                    onClick = onOpenLanQr,
                )
                ImportOptionCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.FolderOpen,
                    title = stringResource(R.string.import_usb),
                    description = stringResource(R.string.import_usb_desc),
                    onClick = onOpenUsbOrLocal,
                )
                ImportOptionCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Link,
                    title = stringResource(R.string.import_url),
                    description = stringResource(R.string.import_url_desc),
                    onClick = onOpenUrlImport,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = uiState.toastMessage
                        ?: "Use D-Pad Left/Right and OK to select an import method",
                    fontSize = 14.sp,
                    color = AexColors.AccentSky,
                )
                Text(
                    text = "AEXTube v${BuildConfig.VERSION_NAME} • Media3 + FFmpeg",
                    fontSize = 13.sp,
                    fontFamily = UbuntuMonoFontFamily,
                    color = AexColors.TextMuted,
                )
            }
        }

        when (uiState.overlay) {
            ActiveOverlay.ImportUrlDialog -> {
                ImportUrlDialog(
                    importState = uiState.importState,
                    onImport = onImportUrl,
                    onDismiss = onDismissOverlay,
                )
            }
            ActiveOverlay.LanUpload -> {
                LanUploadOverlay(
                    onImportUrl = onLanImportUrl,
                    onUploadM3u = onLanUploadM3u,
                    onUploadEpg = onLanUploadEpg,
                    onDismiss = onDismissOverlay,
                )
            }
            ActiveOverlay.LocalFileBrowser -> {
                LocalFileBrowserDialog(
                    onFileSelected = onSelectLocalFile,
                    onOpenSystemPicker = onOpenUsbOrLocal,
                    onDismiss = onDismissOverlay,
                )
            }
            ActiveOverlay.PlaylistHub -> {
                PlaylistHubOverlay(
                    featured = uiState.hubFeatured,
                    countries = uiState.hubCountries,
                    categories = uiState.hubCategories,
                    customRepos = uiState.hubCustomRepos,
                    installedPlaylists = uiState.playlists,
                    activePlaylistId = uiState.activePlaylist?.id,
                    installingUrl = uiState.hubInstallingUrl,
                    isLoadingRemote = uiState.isLoadingHubRemote,
                    onInstallItem = onInstallHubItem,
                    onWatchPlaylist = onWatchHubPlaylist,
                    onRemovePlaylist = onRemoveHubPlaylist,
                    onAddCustomRepo = onAddCustomHubRepo,
                    onRemoveCustomRepo = onRemoveCustomHubRepo,
                    onRefreshHub = onRefreshHub,
                    onOpenLanUpload = onOpenLanQr,
                    onDismiss = onDismissOverlay,
                )
            }
            else -> Unit
        }
    }
}

@Composable
private fun AexTubeBrandIcon(size: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF141A28), Color(0xFF0D1017)),
                ),
            )
            .border(1.5.dp, Color(0xFF1F2A3E), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = "AEXTube Logo",
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ImportOptionCard(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvFocusCard(
        onClick = onClick,
        modifier = modifier.height(210.dp),
        shape = RoundedCornerShape(20.dp),
        containerColor = AexColors.SlateSurface.copy(alpha = 0.85f),
        focusedContainerColor = AexColors.PrimaryContainer,
        focusedBorderColor = AexColors.AccentSky,
        focusedBorderWidth = 2.dp,
        focusedScale = 1.03f,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .aexGlassSurface(
                    shape = RoundedCornerShape(20.dp),
                    accentTint = AexColors.AccentBlue,
                    surfaceAlpha = 0.72f,
                )
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(AexColors.AccentBlue.copy(alpha = 0.16f))
                    .border(1.dp, AexColors.AccentSky.copy(alpha = 0.25f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = AexColors.AccentSky,
                    modifier = Modifier.size(28.dp),
                )
            }
            Column {
                Text(
                    text = title,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    color = AexColors.TextPrimary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = description,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = AexColors.TextSecondary,
                )
            }
        }
    }
}
