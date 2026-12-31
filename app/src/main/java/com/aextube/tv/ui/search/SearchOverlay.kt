package com.aextube.tv.ui.search

import android.view.KeyEvent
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aextube.tv.data.db.ChannelEntity
import com.aextube.tv.ui.components.TvFocusCard
import com.aextube.tv.ui.theme.AexColors
import com.aextube.tv.ui.theme.UbuntuFontFamily
import com.aextube.tv.ui.theme.UbuntuMonoFontFamily
import com.aextube.tv.ui.theme.aexGlassSurface

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SearchOverlay(
    channels: List<ChannelEntity>,
    onSelectChannel: (ChannelEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var isInputFocused by remember { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    val firstResultFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { searchFocus.requestFocus() }
    }

    val filtered = remember(channels, query) {
        val q = query.trim()
        if (q.isEmpty()) {
            channels.take(50)
        } else {
            channels.filter { ch ->
                ch.name.contains(q, ignoreCase = true) ||
                    ch.channelNumber.toString() == q
            }.take(80)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AexColors.SlateBg.copy(alpha = 0.85f))
            .imePadding()
            .padding(horizontal = 44.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .fillMaxHeight(0.88f)
                .aexGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    accentTint = AexColors.AccentBlue,
                    surfaceAlpha = 0.92f,
                )
                .pointerInput(Unit) { detectTapGestures {} }
                .padding(22.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AexColors.SlateBg)
                        .border(
                            width = if (isInputFocused) 2.dp else 1.dp,
                            color = if (isInputFocused) AexColors.AccentSky else AexColors.SlateBorder,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search channel name or number...",
                            fontSize = 15.sp,
                            color = AexColors.TextMuted,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                if (filtered.isNotEmpty()) {
                                    runCatching { firstResultFocus.requestFocus() }
                                }
                            },
                        ),
                        textStyle = TextStyle(
                            fontFamily = UbuntuFontFamily,
                            color = AexColors.TextPrimary,
                            fontSize = 16.sp,
                        ),
                        cursorBrush = SolidColor(AexColors.AccentSky),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(searchFocus)
                            .onFocusChanged { isInputFocused = it.isFocused }
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown &&
                                    ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN &&
                                    filtered.isNotEmpty()
                                ) {
                                    runCatching { firstResultFocus.requestFocus() }
                                    true
                                } else {
                                    false
                                }
                            },
                    )
                }

                if (query.isNotEmpty()) {
                    TvFocusCard(
                        onClick = { query = "" },
                        shape = RoundedCornerShape(12.dp),
                        containerColor = AexColors.SlateSurfaceHigh,
                        focusedContainerColor = AexColors.AccentBlue,
                    ) {
                        Text(
                            text = "Clear",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = AexColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        )
                    }
                }

                TvFocusCard(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    containerColor = AexColors.SlateSurfaceHigh,
                    focusedContainerColor = AexColors.SlateBorder,
                ) {
                    Text(
                        text = "Close",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = AexColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (query.isBlank()) "SHOWING TOP ${filtered.size} CHANNELS" else "${filtered.size} MATCHES FOR \"$query\"",
                fontSize = 11.sp,
                fontFamily = UbuntuMonoFontFamily,
                letterSpacing = 0.6.sp,
                color = AexColors.TextMuted,
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No matching channels found",
                        fontSize = 16.sp,
                        color = AexColors.TextSecondary,
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    itemsIndexed(filtered, key = { _, ch -> ch.id }) { idx, ch ->
                        TvFocusCard(
                            onClick = { onSelectChannel(ch) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (idx == 0) Modifier.focusRequester(firstResultFocus) else Modifier),
                            shape = RoundedCornerShape(12.dp),
                            containerColor = AexColors.SlateSurface,
                            focusedContainerColor = AexColors.PrimaryContainer,
                            focusedScale = 1.01f,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = ch.channelNumber.toString(),
                                    fontSize = 14.sp,
                                    fontFamily = UbuntuMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = AexColors.AccentSky,
                                    modifier = Modifier.width(48.dp),
                                )
                                Text(
                                    text = ch.name,
                                    fontSize = 15.sp,
                                    color = AexColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
