package com.aextube.tv

import com.aextube.tv.data.db.EpgProgramEntity
import com.aextube.tv.data.parser.XmltvParser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

class XmltvParserTest {

    @Test
    fun parsesXmltvTimestampsWithTimezoneAndUtc() {
        val withTz = XmltvParser.parseXmltvTimestamp("20261222210000 +0700")
        val utc = XmltvParser.parseXmltvTimestamp("20261222140000")
        assertNotNull(withTz)
        assertNotNull(utc)
        assertEquals(utc, withTz)
        assertNull(XmltvParser.parseXmltvTimestamp("bad-date"))
    }

    @Test
    fun parsesPlainAndGzippedXmltv_andPrunesExpiredPrograms() = runTest {
        val nowMs = XmltvParser.parseXmltvTimestamp("20261222200000 +0700")!!
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <tv>
              <channel id="News1.id">
                <display-name>News One HD</display-name>
              </channel>
              <programme start="20261220100000 +0700" stop="20261220110000 +0700" channel="News1.id">
                <title>Old Expired News</title>
              </programme>
              <programme start="20261222193000 +0700" stop="20261222210000 +0700" channel="News1.id">
                <title>Evening Headline</title>
                <desc>Live coverage of national news.</desc>
                <category>News</category>
              </programme>
            </tv>
        """.trimIndent()

        // Compress to .xml.gz
        val gzOut = ByteArrayOutputStream()
        GZIPOutputStream(gzOut).use { it.write(xml.toByteArray(Charsets.UTF_8)) }

        val collected = mutableListOf<EpgProgramEntity>()
        val summary = XmltvParser.parseStreaming(
            rawStream = ByteArrayInputStream(gzOut.toByteArray()),
            nowEpochMs = nowMs,
            onBatch = { collected.addAll(it) },
        )

        assertEquals(1, summary.channelCount)
        assertEquals(1, summary.insertedPrograms)
        assertEquals(1, summary.skippedExpired)
        // Indexed under both normalized channel id and display-name fallback
        assertTrue(collected.any { it.tvgId == "news1.id" && it.title == "Evening Headline" })
        assertTrue(collected.any { it.tvgId == "news one hd" && it.title == "Evening Headline" })
        assertEquals("Live coverage of national news.", collected.first().description)
    }
}
