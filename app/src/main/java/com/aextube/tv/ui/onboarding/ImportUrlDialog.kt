package com.aextube.tv.ui.onboarding

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aextube.tv.ui.player.ImportUiState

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

    LaunchedEffect(Unit) {
        runCatching { urlFocus.requestFocus() }
    }

    val isImporting = importState is ImportUiState.Importing

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC06090F)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(620.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF151C2B))
                .border(1.dp, Color(0xFF334155), RoundedCornerShape(18.dp))
                .padding(28.dp),
        ) {
            Text(
                text = "Import M3U / M3U8 Playlist URL",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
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
                    enabled = !isImporting && playlistUrl.isNotBlank(),
                    onClick = { onImport(playlistName, playlistUrl) },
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
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0B0F19))
            .border(1.dp, Color(0xFF475569), RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                fontSize = 15.sp,
                color = Color(0xFF64748B),
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            textStyle = TextStyle(
                color = Color(0xFFF1F5F9),
                fontSize = 15.sp,
            ),
            cursorBrush = SolidColor(Color(0xFF38BDF8)),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun DialogButton(
    label: String,
    isPrimary: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Card(
        onClick = { if (enabled) onClick() },
        shape = CardDefaults.shape(RoundedCornerShape(10.dp)),
        colors = CardDefaults.colors(
            containerColor = if (isPrimary) Color(0xFF0284C7) else Color(0xFF1E293B),
            focusedContainerColor = if (isPrimary) Color(0xFF38BDF8) else Color(0xFF334155),
        ),
        border = CardDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(2.dp, Color(0xFFE0F2FE)),
                shape = RoundedCornerShape(10.dp),
            ),
        ),
        scale = CardDefaults.scale(focusedScale = 1.04f),
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isPrimary) Color(0xFF04101B) else Color(0xFFF1F5F9),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp),
        )
    }
}
