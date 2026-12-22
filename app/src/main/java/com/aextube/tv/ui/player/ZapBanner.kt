package com.aextube.tv.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.aextube.tv.data.db.ChannelEntity
import com.aextube.tv.data.repository.NowNextPrograms
import com.aextube.tv.player.StreamMediaInfo
import com.aextube.tv.ui.components.ChannelLogo
import com.aextube.tv.ui.theme.AexColors
import com.aextube.tv.ui.theme.UbuntuMonoFontFamily
import com.aextube.tv.ui.theme.aexGlassSurface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun ZapBanner(
    channel: ChannelEntity,
    groupName: String?,
    mediaInfo: StreamMediaInfo,
    modifier: Modifier = Modifier,
    nowNext: NowNextPrograms = NowNextPrograms(),
) {
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp, vertical = 24.dp)
            .aexGlassSurface(
                shape = RoundedCornerShape(18.dp),
                accentTint = AexColors.AccentBlue,
                surfaceAlpha = 0.86f,
            )
            .padding(horizontal = 20.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(11.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(AexColors.AccentCyan, AexColors.AccentBlue),
                    ),
                )
                .padding(horizontal = 13.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = channel.channelNumber.toString(),
                fontSize = 20.sp,
                fontFamily = UbuntuMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }

        Spacer(modifier = Modifier.width(14.dp))
        ChannelLogo(
            channelName = channel.name,
            logoUrl = channel.logoUrl,
            size = 46.dp,
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = channel.name,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
                color = AexColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            nowNext.now?.let { nowProg ->
                Text(
                    text = "${nowProg.title} (${timeFmt.format(Date(nowProg.startEpochMs))}–${timeFmt.format(Date(nowProg.endEpochMs))})",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = AexColors.AccentSky,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } ?: if (!groupName.isNullOrBlank()) {
                Text(
                    text = groupName,
                    fontSize = 13.sp,
                    color = AexColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Unit
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MicroKeyHint(Icons.AutoMirrored.Rounded.FormatListBulleted, "OK")
                MicroKeyHint(Icons.AutoMirrored.Rounded.Undo, "◀")
                MicroKeyHint(Icons.Rounded.Tune, "▶")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            mediaInfo.videoResolution?.let { res ->
                MediaBadge(icon = Icons.Rounded.Hd, text = res)
            }
            mediaInfo.audioInfo?.let { audio ->
                MediaBadge(icon = Icons.AutoMirrored.Rounded.VolumeUp, text = audio)
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun MediaBadge(
    icon: ImageVector,
    text: String,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(AexColors.SlateBg.copy(alpha = 0.72f))
            .border(1.dp, AexColors.SlateBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AexColors.AccentSky,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = text,
            fontSize = 12.sp,
            fontFamily = UbuntuMonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = AexColors.TextPrimary,
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun MicroKeyHint(
    icon: ImageVector,
    keyLabel: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AexColors.TextMuted,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = keyLabel,
            fontSize = 11.sp,
            fontFamily = UbuntuMonoFontFamily,
            color = AexColors.TextMuted,
        )
    }
}
