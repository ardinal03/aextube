package com.aextube.tv.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.hls.playlist.DefaultHlsPlaylistParserFactory
import androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsMultivariantPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsPlaylistParserFactory
import androidx.media3.exoplayer.upstream.ParsingLoadable
import java.io.InputStream
import kotlin.math.ceil

/**
 * Fixes misconfigured Wowza / CDN HLS live streams (e.g. Trans TV) that advertise an inflated
 * #EXT-X-TARGETDURATION (such as 10s) while only publishing 3-second segments in a 9-second window.
 *
 * Without normalization, Media3 sleeps for targetDuration/2 (5s) on playlist reloads, starving
 * short live windows and causing constant 1-second micro-buffering.
 */
@OptIn(UnstableApi::class)
class SmartHlsPlaylistParserFactory(
    private val delegate: HlsPlaylistParserFactory = DefaultHlsPlaylistParserFactory(),
) : HlsPlaylistParserFactory {

    override fun createPlaylistParser(): ParsingLoadable.Parser<HlsPlaylist> =
        NormalizingParser(delegate.createPlaylistParser())

    override fun createPlaylistParser(
        multivariantPlaylist: HlsMultivariantPlaylist,
        previousMediaPlaylist: HlsMediaPlaylist?,
    ): ParsingLoadable.Parser<HlsPlaylist> =
        NormalizingParser(delegate.createPlaylistParser(multivariantPlaylist, previousMediaPlaylist))

    private class NormalizingParser(
        private val inner: ParsingLoadable.Parser<HlsPlaylist>,
    ) : ParsingLoadable.Parser<HlsPlaylist> {
        override fun parse(uri: Uri, inputStream: InputStream): HlsPlaylist {
            val parsed = inner.parse(uri, inputStream)
            if (parsed !is HlsMediaPlaylist || parsed.hasEndTag || parsed.segments.isEmpty()) {
                return parsed
            }
            val maxSegmentUs = parsed.segments.maxOf { it.durationUs }
            val normalizedTargetUs = computeNormalizedTargetDurationUs(
                declaredTargetDurationUs = parsed.targetDurationUs,
                maxActualSegmentUs = maxSegmentUs,
            )
            if (normalizedTargetUs == parsed.targetDurationUs) {
                return parsed
            }
            return HlsMediaPlaylist(
                parsed.playlistType,
                parsed.baseUri,
                parsed.tags,
                parsed.startOffsetUs,
                parsed.preciseStart,
                parsed.startTimeUs,
                parsed.hasDiscontinuitySequence,
                parsed.discontinuitySequence,
                parsed.mediaSequence,
                parsed.version,
                normalizedTargetUs,
                parsed.partTargetDurationUs,
                parsed.hasIndependentSegments,
                parsed.hasEndTag,
                parsed.hasProgramDateTime,
                parsed.protectionSchemes,
                parsed.segments,
                parsed.trailingParts,
                parsed.serverControl,
                parsed.renditionReports,
                parsed.interstitials,
            )
        }
    }

    companion object {
        private const val ONE_SECOND_US = 1_000_000L

        /**
         * If declared targetDurationUs is > 1.5x the longest actual segment duration (e.g. 10s vs 3s),
         * clamp it to ceil(maxActualSegmentSeconds) + 1s so Media3 polls live playlists on time.
         */
        fun computeNormalizedTargetDurationUs(
            declaredTargetDurationUs: Long,
            maxActualSegmentUs: Long,
        ): Long {
            if (maxActualSegmentUs <= 0L || declaredTargetDurationUs <= 0L) {
                return declaredTargetDurationUs
            }
            if (declaredTargetDurationUs > (maxActualSegmentUs * 3L) / 2L) {
                val ceilSec = ceil(maxActualSegmentUs.toDouble() / ONE_SECOND_US.toDouble()).toLong()
                val safeTargetUs = ceilSec.coerceAtLeast(2L) * ONE_SECOND_US
                return minOf(declaredTargetDurationUs, safeTargetUs)
            }
            return declaredTargetDurationUs
        }
    }
}
