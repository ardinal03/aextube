package com.aextube.tv.ui.onboarding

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aextube.tv.ui.components.TvFocusCard
import com.aextube.tv.ui.player.ImportUiState
import com.aextube.tv.ui.theme.AexColors
import com.aextube.tv.ui.theme.UbuntuFontFamily
import com.aextube.tv.ui.theme.aexGlassSurface

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun ImportUrlDialog(
    importState: ImportUiState,
    onImport: (name: String, url: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var playlistName by remember { mutableStateOf("My Live TV") }
    var playlistUrl by remember { mutableStateOf("") }
    val urlFocus = remember { FocusRequester() }
    val importBtnFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { urlFocus.requestFocus() }
    }

    val isImporting = importState is ImportUiState.Importing
    val canSubmit = !isImporting && playlistUrl.isNotBlank()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AexColors.SlateBg.copy(alpha = 0.85f))
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(600.dp)
                .aexGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    accentTint = AexColors.AccentBlue,
                    surfaceAlpha = 0.92f,
                )
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        ) {
            Text(
                text = "Import M3U / M3U8 Playlist URL",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
                color = AexColors.TextPrimary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Enter a direct HTTP/HTTPS playlist link. Supports #EXTINF, #EXTVLCOPT, #KODIPROP, and DRM keys.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Playlist Name",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            TvTextInput(
                value = playlistName,
                onValueChange = { playlistName = it },
                placeholder = "e.g. Living Room TV",
                enabled = !isImporting,
                imeAction = ImeAction.Next,
                onImeAction = { runCatching { urlFocus.requestFocus() } },
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "M3U / M3U8 URL",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            TvTextInput(
                value = playlistUrl,
                onValueChange = { playlistUrl = it },
                placeholder = "https://example.com/playlist.m3u8",
                enabled = !isImporting,
                imeAction = ImeAction.Done,
                onImeAction = {
                    if (canSubmit) {
                        onImport(playlistName, playlistUrl)
                    } else {
                        runCatching { importBtnFocus.requestFocus() }
                    }
                },
                modifier = Modifier.focusRequester(urlFocus),
            )

            if (importState is ImportUiState.Error) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = importState.message,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (isImporting) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Downloading & parsing playlist...",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            ) {
                DialogButton(
                    label = "Cancel",
                    isPrimary = false,
                    enabled = !isImporting,
                    onClick = onDismiss,
                )
                DialogButton(
                    label = if (isImporting) "Importing..." else "Import Playlist",
                    isPrimary = true,
                    enabled = canSubmit,
                    onClick = { onImport(playlistName, playlistUrl) },
                    modifier = Modifier.focusRequester(importBtnFocus),
                )
            }
        }
    }
}

@Composable
private fun TvTextInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    enabled: Boolean,
    imeAction: ImeAction,
    onImeAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AexColors.SlateBg)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) AexColors.AccentSky else AexColors.SlateBorder,
                shape = RoundedCornerShape(12.dp),
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                fontSize = 15.sp,
                color = AexColors.TextMuted,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            textStyle = TextStyle(
                fontFamily = UbuntuFontFamily,
                color = AexColors.TextPrimary,
                fontSize = 15.sp,
            ),
            keyboardOptions = KeyboardOptions(imeAction = imeAction),
            keyboardActions = KeyboardActions(
                onNext = { onImeAction() },
                onDone = { onImeAction() },
            ),
            cursorBrush = SolidColor(AexColors.AccentSky),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { isFocused = it.isFocused },
        )
    }
}

@Composable
private fun DialogButton(
    label: String,
    isPrimary: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvFocusCard(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.alpha(if (enabled) 1f else 0.45f),
        containerColor = if (isPrimary) AexColors.AccentBlue else AexColors.SlateSurfaceHigh,
        focusedContainerColor = if (isPrimary) AexColors.AccentSky else AexColors.SlateBorder,
        focusedBorderColor = AexColors.AccentSky,
        focusedScale = 1.04f,
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp),
        )
    }
}
