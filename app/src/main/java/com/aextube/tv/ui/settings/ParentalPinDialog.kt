package com.aextube.tv.ui.settings

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aextube.tv.ui.components.TvFocusCard
import com.aextube.tv.ui.theme.AexColors
import com.aextube.tv.ui.theme.UbuntuMonoFontFamily
import com.aextube.tv.ui.theme.aexGlassSurface

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun ParentalPinDialog(
    title: String,
    subtitle: String,
    errorMessage: String?,
    onPinComplete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var digits by remember(title, errorMessage) { mutableStateOf("") }
    val firstKeyFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { firstKeyFocus.requestFocus() }
    }

    fun appendDigit(d: Char) {
        if (digits.length < 4) {
            val next = digits + d
            if (next.length == 4) {
                digits = ""
                onPinComplete(next)
            } else {
                digits = next
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AexColors.SlateBg.copy(alpha = 0.85f))
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = ev.nativeKeyEvent.keyCode
                when (code) {
                    in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> {
                        appendDigit(('0'.code + (code - KeyEvent.KEYCODE_0)).toChar())
                        true
                    }
                    in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> {
                        appendDigit(('0'.code + (code - KeyEvent.KEYCODE_NUMPAD_0)).toChar())
                        true
                    }
                    KeyEvent.KEYCODE_DEL -> {
                        if (digits.isNotEmpty()) digits = digits.dropLast(1)
                        true
                    }
                    else -> false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(340.dp)
                .aexGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    accentTint = AexColors.AccentBlue,
                    surfaceAlpha = 0.92f,
                )
                .pointerInput(Unit) { detectTapGestures {} }
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
                color = AexColors.TextPrimary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = AexColors.TextSecondary,
            )

            Spacer(modifier = Modifier.height(14.dp))

            // 4 PIN dots
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(4) { idx ->
                    val filled = idx < digits.length
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(AexColors.SlateBg)
                            .border(
                                width = 2.dp,
                                color = if (filled) AexColors.AccentSky else AexColors.SlateBorder,
                                shape = RoundedCornerShape(12.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (filled) "●" else "",
                            fontSize = 18.sp,
                            color = AexColors.AccentSky,
                        )
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorMessage,
                    fontSize = 13.sp,
                    color = AexColors.OnErrorContainer,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("Clear", "0", "Cancel"),
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEachIndexed { rIdx, rowKeys ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowKeys.forEachIndexed { cIdx, label ->
                            TvFocusCard(
                                onClick = {
                                    when (label) {
                                        "Clear" -> digits = ""
                                        "Cancel" -> onDismiss()
                                        else -> appendDigit(label[0])
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .then(
                                        if (rIdx == 0 && cIdx == 0) Modifier.focusRequester(firstKeyFocus)
                                        else Modifier,
                                    ),
                                shape = RoundedCornerShape(12.dp),
                                containerColor = AexColors.SlateSurfaceHigh,
                                focusedContainerColor = AexColors.AccentBlue,
                                focusedScale = 1.04f,
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = if (label.length == 1) 17.sp else 13.sp,
                                        fontFamily = if (label.length == 1) UbuntuMonoFontFamily else null,
                                        fontWeight = FontWeight.Bold,
                                        color = AexColors.TextPrimary,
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
