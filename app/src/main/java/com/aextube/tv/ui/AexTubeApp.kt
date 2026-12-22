package com.aextube.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aextube.tv.BuildConfig
import com.aextube.tv.R
import com.aextube.tv.ui.onboarding.ImportUrlDialog
import com.aextube.tv.ui.player.ActiveOverlay
import com.aextube.tv.ui.player.PlayerScreen
import com.aextube.tv.ui.player.PlayerUiState
import com.aextube.tv.ui.player.PlayerViewModel

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun AexTubeApp(
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val exoPlayer by viewModel.exoPlayer.collectAsStateWithLifecycle()

    when {
        uiState.isLoadingInitial -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        uiState.hasPlaylist -> {
            PlayerScreen(
                uiState = uiState,
                exoPlayer = exoPlayer,
                viewModel = viewModel,
            )
        }
        else -> {
            OnboardingScreen(
                uiState = uiState,
                onOpenUrlImport = viewModel::openImportUrlDialog,
                onShowComingSoon = viewModel::showToast,
                onImportUrl = viewModel::importPlaylistFromUrl,
                onDismissDialog = viewModel::closeOverlay,
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun OnboardingScreen(
    uiState: PlayerUiState,
    onOpenUrlImport: () -> Unit,
    onShowComingSoon: (String) -> Unit,
    onImportUrl: (name: String, url: String) -> Unit,
    onDismissDialog: () -> Unit,
) {
    val firstCardFocus = remember { FocusRequester() }

    LaunchedEffect(uiState.overlay) {
        if (uiState.overlay == ActiveOverlay.None) {
            runCatching { firstCardFocus.requestFocus() }
        }
    }

    BackHandler(enabled = uiState.overlay == ActiveOverlay.ImportUrlDialog) {
        onDismissDialog()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 36.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = stringResource(R.string.onboarding_title),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.onboarding_subtitle),
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                ImportOptionCard(
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(firstCardFocus),
                    icon = Icons.Rounded.Link,
                    title = stringResource(R.string.import_url),
                    description = stringResource(R.string.import_url_desc),
                    onClick = onOpenUrlImport,
                )
                ImportOptionCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.QrCode2,
                    title = stringResource(R.string.import_lan_qr),
                    description = stringResource(R.string.import_lan_qr_desc),
                    onClick = { onShowComingSoon("LAN QR Upload is coming next in M2") },
                )
                ImportOptionCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.FolderOpen,
                    title = stringResource(R.string.import_usb),
                    description = stringResource(R.string.import_usb_desc),
                    onClick = { onShowComingSoon("USB / Local File Browser is coming next in M2") },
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
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "AEXTube v${BuildConfig.VERSION_NAME} • Media3 + FFmpeg",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }

        if (uiState.overlay == ActiveOverlay.ImportUrlDialog) {
            ImportUrlDialog(
                importState = uiState.importState,
                onImport = onImportUrl,
                onDismiss = onDismissDialog,
            )
        }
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
    Card(
        onClick = onClick,
        modifier = modifier.height(210.dp),
        shape = CardDefaults.shape(shape = RoundedCornerShape(16.dp)),
        colors = CardDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surface,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        border = CardDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(3.dp, MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(16.dp),
            ),
        ),
        scale = CardDefaults.scale(focusedScale = 1.04f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp),
            )
            Column {
                Text(
                    text = title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = description,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
