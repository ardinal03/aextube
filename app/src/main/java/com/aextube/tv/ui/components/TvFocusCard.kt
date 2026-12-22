package com.aextube.tv.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aextube.tv.ui.theme.AexColors

/**
 * Unified TV & pointer-friendly focusable container styled with AEXDeck's slate/blue language.
 * Responds reliably to BOTH Android TV D-Pad (OK/Enter + Long-Press) AND touch / air-mouse taps.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvFocusCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(14.dp),
    containerColor: Color = AexColors.SlateSurface,
    focusedContainerColor: Color = AexColors.PrimaryContainer,
    unfocusedBorderColor: Color = AexColors.SlateBorder.copy(alpha = 0.65f),
    focusedBorderColor: Color = AexColors.AccentSky,
    focusedBorderWidth: Dp = 2.dp,
    focusedScale: Float = 1.03f,
    content: @Composable BoxScope.() -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .scale(if (isFocused && enabled) focusedScale else 1f)
            .clip(shape)
            .background(if (isFocused && enabled) focusedContainerColor else containerColor)
            .border(
                width = if (isFocused && enabled) focusedBorderWidth else 1.dp,
                color = if (isFocused && enabled) focusedBorderColor else unfocusedBorderColor,
                shape = shape,
            )
            .onFocusChanged { isFocused = it.isFocused }
            .combinedClickable(
                enabled = enabled,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        content = content,
    )
}
