package com.aextube.tv

import com.aextube.tv.data.parser.DrmScheme
import com.aextube.tv.data.parser.M3uParser
import com.aextube.tv.data.parser.ManifestType
import com.aextube.tv.data.parser.ParsedChannel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream

class M3uParserTest {

    @Test
    fun parsesExtInf_ExtGrp_ExtVlcOpt_KodiProp_andPipeHeaderOverride() = runTest {
        val m3u = """
            #EXTM3U url-tvg="https://epg.example.com/guide.xml.gz,https://backup.example.com/epg.xml" tvg-shift="2"
            #EXTINF:-1 tvg-id="ch1.id" tvg-name="News One" tvg-logo="https://img.example.com/1.png" group-title="News" tvg-chno="101",News One HD
            #EXTVLCOPT:http-user-agent=VlcAgent/1.0
            #EXTVLCOPT:http-referrer=https://vlc-ref.example.com
            https://stream.example.com/live/ch1.m3u8|User-Agent=PipeAgent%2F2.0&Cookie=sid%3Dabc123

            #EXTINF:-1 tvg-id="sports1" tvg-shift="-1",Sports Dash DRM
            #EXTGRP:Sports
            #KODIPROP:inputstream.adaptive.manifest_type=mpd
            #KODIPROP:inputstream.adaptive.license_type=org.w3.clearkey
            #KODIPROP:inputstream.adaptive.license_key=1234567890abcdef1234567890abcdef:fedcba0987654321fedcba0987654321
            #KODIPROP:inputstream.adaptive.stream_headers=Origin=https%3A%2F%2Fplayer.example.com
            https://cdn.example.com/sports/manifest.mpd

            #EXTINF:-1 group-title="Movies",Widevine Cinema
            #KODIPROP:inputstream.adaptive.manifest_type=dash
            #KODIPROP:inputstream.adaptive.license_type=com.widevine.alpha
            #KODIPROP:inputstream.adaptive.license_key=https://lic.example.com/wv|Authorization=Bearer%20tok123
            https://cdn.example.com/movies/index.mpd
        """.trimIndent()

        val channels = mutableListOf<ParsedChannel>()
        val result = M3uParser.parseStreaming(
            inputStream = ByteArrayInputStream(m3u.toByteArray()),
            batchSize = 2,
            onBatch = { channels.addAll(it) },
        )

        assertEquals("https://epg.example.com/guide.xml.gz", result.header.epgUrl)
        assertEquals(120, result.header.globalShiftMinutes)
        assertEquals(3, result.totalChannels)
        assertEquals(3, channels.size)

        // Channel 1: Pipe User-Agent overrides #EXTVLCOPT, preserves #EXTVLCOPT Referer, merges Cookie
        val ch1 = channels[0]
        assertEquals(101, ch1.channelNumber)
        assertEquals("News One HD", ch1.name)
        assertEquals("News", ch1.groupName)
        assertEquals("ch1.id", ch1.tvgId)
        assertEquals("https://img.example.com/1.png", ch1.logoUrl)
        assertEquals("https://stream.example.com/live/ch1.m3u8", ch1.streamUrl)
        assertEquals("PipeAgent/2.0", ch1.userAgent)
        assertEquals("https://vlc-ref.example.com", ch1.referrer)
        assertEquals("sid=abc123", ch1.customHeaders["Cookie"])
        assertEquals(120, ch1.tvgShiftMinutes)

        // Channel 2: #EXTGRP fallback, #KODIPROP ClearKey + MPD + stream_headers
        val ch2 = channels[1]
        assertEquals(102, ch2.channelNumber)
        assertEquals("Sports Dash DRM", ch2.name)
        assertEquals("Sports", ch2.groupName)
        assertEquals(-60, ch2.tvgShiftMinutes)
        assertEquals(ManifestType.DASH, ch2.manifestType)
        assertEquals(DrmScheme.CLEARKEY, ch2.drmScheme)
        assertEquals(
            "1234567890abcdef1234567890abcdef:fedcba0987654321fedcba0987654321",
            ch2.drmLicenseKey,
        )
        assertEquals("https://player.example.com", ch2.customHeaders["Origin"])

        // Channel 3: Widevine DRM with pipe-delimited license headers preserved on drmLicenseKey
        val ch3 = channels[2]
        assertEquals(DrmScheme.WIDEVINE, ch3.drmScheme)
        assertEquals("https://lic.example.com/wv|Authorization=Bearer%20tok123", ch3.drmLicenseKey)
    }

    @Test
    fun toleratesMalformedLinesAndHandlesEmptyPlaylist() = runTest {
        val malformed = """
            #EXTM3U
            garbage line without protocol
            #EXTINF:invalid,Broken
            not-a-valid-url
        """.trimIndent()

        val channels = mutableListOf<ParsedChannel>()
        val result = M3uParser.parseStreaming(
            inputStream = ByteArrayInputStream(malformed.toByteArray()),
            onBatch = { channels.addAll(it) },
        )

        assertEquals(0, result.totalChannels)
        assertEquals(0, channels.size)
        assertEquals(2, result.skippedLines)
        assertNull(result.header.epgUrl)
    }

    @Test
    fun streamsTenThousandChannelsInChunks() = runTest {
        val sb = StringBuilder("#EXTM3U\n")
        repeat(10_000) { idx ->
            sb.append("#EXTINF:-1 group-title=\"Group ${idx % 20}\",Channel ${idx + 1}\n")
            sb.append("https://stream.example.com/ch${idx + 1}.ts\n")
        }

        var batchCount = 0
        var total = 0
        val result = M3uParser.parseStreaming(
            inputStream = ByteArrayInputStream(sb.toString().toByteArray()),
            batchSize = 500,
            onBatch = { batch ->
                batchCount++
                total += batch.size
            },
        )

        assertEquals(10_000, result.totalChannels)
        assertEquals(10_000, total)
        assertEquals(20, batchCount)
    }
}
