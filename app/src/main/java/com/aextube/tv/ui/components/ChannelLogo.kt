package com.aextube.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.aextube.tv.ui.theme.AexColors
import kotlin.math.abs

private val MONOGRAM_PALETTE = listOf(
    Color(0xFF172742),
    Color(0xFF1E3A5F),
    Color(0xFF23325A),
    Color(0xFF133A42),
    Color(0xFF143E32),
    Color(0xFF3E243B),
    Color(0xFF2E234E),
    Color(0xFF3C2B1E),
)

/**
 * Displays a channel's PNG/WebP/SVG logo (downsampled for 1GB STBs) with a crisp
 * 2-letter monogram fallback whenever the logo URL is missing or fails to load.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun ChannelLogo(
    channelName: String,
    logoUrl: String?,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var imageLoaded by remember(logoUrl) { mutableStateOf(false) }

    val initials = remember(channelName) { extractInitials(channelName) }
    val bgColor = remember(channelName) {
        MONOGRAM_PALETTE[(channelName.hashCode() and 0x7fffffff) % MONOGRAM_PALETTE.size]
    }
    val decodePx = remember(size) { (size.value * 2).toInt().coerceIn(72, 128) }
    val imageRequest = remember(logoUrl, decodePx) {
        if (logoUrl.isNullOrBlank()) null
        else ImageRequest.Builder(context)
            .data(logoUrl)
            .size(decodePx, decodePx)
            .build()
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(if (imageLoaded) Color(0xFFE8EEF7) else bgColor)
            .border(1.dp, AexColors.SlateBorder, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (!imageLoaded) {
            Text(
                text = initials,
                fontSize = if (size >= 44.dp) 15.sp else 12.sp,
                fontWeight = FontWeight.Bold,
                color = AexColors.TextPrimary,
            )
        }

        if (imageRequest != null) {
            AsyncImage(
                model = imageRequest,
                contentDescription = channelName,
                contentScale = ContentScale.Fit,
                onSuccess = { imageLoaded = true },
                onError = { imageLoaded = false },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp),
            )
        }
    }
}

internal fun extractInitials(name: String): String {
    val cleaned = name
        .replace(Regex("\\([^)]*\\)"), " ") // strip "(720p)", "(1080p)", etc.
        .trim()
    val words = cleaned.split(Regex("[\\s\\-_/.]+")).filter { it.isNotBlank() }
    return when {
        words.isEmpty() -> "TV"
        words.size == 1 -> words[0].take(2).uppercase()
        else -> "${words[0].first()}${words[1].first()}".uppercase()
    }
}
