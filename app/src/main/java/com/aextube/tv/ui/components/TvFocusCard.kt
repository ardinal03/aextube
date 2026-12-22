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

/**
 * Unified TV & pointer-friendly focusable container.
 * Responds reliably to BOTH Android TV D-Pad (OK/Enter + Long-Press) AND touch / air-mouse taps.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvFocusCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(10.dp),
    containerColor: Color = Color(0xFF151C2B),
    focusedContainerColor: Color = Color(0xFF233554),
    focusedBorderColor: Color = Color(0xFF38BDF8),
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
            .then(
                if (isFocused && enabled) {
                    Modifier.border(focusedBorderWidth, focusedBorderColor, shape)
                } else {
                    Modifier
                },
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
