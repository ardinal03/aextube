package com.aextube.tv.data.parser

import com.aextube.tv.data.db.EpgProgramEntity
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedInputStream
import java.io.InputStream
import java.io.PushbackInputStream
import java.util.Locale
import java.util.zip.GZIPInputStream

/**
 * Constant-memory streaming XMLTV parser (.xml and .xml.gz auto-detected via GZIP magic bytes).
 */
object XmltvParser {

    private const val STREAM_BUFFER_BYTES = 64 * 1024
    private const val RETENTION_MS = 24L * 60L * 60L * 1000L
    private const val DEFAULT_MAX_DECODED_BYTES = 50L * 1024L * 1024L

    data class ParseSummary(
        val channelCount: Int,
        val insertedPrograms: Int,
        val skippedExpired: Int,
    )

    suspend fun parseStreaming(
        rawStream: InputStream,
        nowEpochMs: Long = System.currentTimeMillis(),
        batchSize: Int = 500,
        maxDecodedBytes: Long = DEFAULT_MAX_DECODED_BYTES,
        onBatch: suspend (List<EpgProgramEntity>) -> Unit,
    ): ParseSummary {
        val cutoffEpochMs = nowEpochMs - RETENTION_MS
        val decodedStream = BoundedInputStream(wrapGzipIfDetected(rawStream), maxDecodedBytes)
        val factory = XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = false
        }
        val parser = factory.newPullParser()
        parser.setInput(BufferedInputStream(decodedStream, STREAM_BUFFER_BYTES), "UTF-8")

        val displayNamesByChannelId = HashMap<String, String>()
        val batch = ArrayList<EpgProgramEntity>(batchSize)
        var channelCount = 0
        var insertedPrograms = 0
        var skippedExpired = 0

        var inChannel = false
        var currentChannelId: String? = null

        var inProgramme = false
        var progChannelId: String? = null
        var progStartMs: Long? = null
        var progStopMs: Long? = null
        var progTitle: String? = null
        var progDesc: String? = null
        var progCategory: String? = null

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.lowercase(Locale.US)) {
                        "channel" -> {
                            inChannel = true
                            currentChannelId = parser.getAttributeValue(null, "id")?.trim()
                            if (!currentChannelId.isNullOrEmpty()) {
                                channelCount++
                            }
                        }
                        "display-name" -> {
                            val chId = currentChannelId
                            if (inChannel && !chId.isNullOrEmpty()) {
                                val displayName = readSafeText(parser)
                                if (displayName.isNotBlank() && !displayNamesByChannelId.containsKey(chId)) {
                                    displayNamesByChannelId[chId] = displayName
                                }
                            }
                        }
                        "programme" -> {
                            inProgramme = true
                            progChannelId = parser.getAttributeValue(null, "channel")?.trim()
                            progStartMs = parseXmltvTimestamp(parser.getAttributeValue(null, "start"))
                            progStopMs = parseXmltvTimestamp(parser.getAttributeValue(null, "stop"))
                            progTitle = null
                            progDesc = null
                            progCategory = null
                        }
                        "title" -> if (inProgramme && progTitle == null) {
                            progTitle = readSafeText(parser).takeIf { it.isNotBlank() }
                        }
                        "desc" -> if (inProgramme && progDesc == null) {
                            progDesc = readSafeText(parser).takeIf { it.isNotBlank() }
                        }
                        "category" -> if (inProgramme && progCategory == null) {
                            progCategory = readSafeText(parser).takeIf { it.isNotBlank() }
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    when (parser.name.lowercase(Locale.US)) {
                        "channel" -> {
                            inChannel = false
                            currentChannelId = null
                        }
                        "programme" -> {
                            val chId = progChannelId
                            val startMs = progStartMs
                            val stopMs = progStopMs ?: startMs?.plus(30L * 60L * 1000L)
                            val title = progTitle

                            if (!chId.isNullOrEmpty() && startMs != null && stopMs != null && !title.isNullOrEmpty()) {
                                if (stopMs < cutoffEpochMs) {
                                    skippedExpired++
                                } else {
                                    batch.add(
                                        EpgProgramEntity(
                                            tvgId = chId.lowercase(Locale.US),
                                            title = title,
                                            description = progDesc,
                                            category = progCategory,
                                            startEpochMs = startMs,
                                            endEpochMs = stopMs,
                                        ),
                                    )
                                    // Also index by normalized display-name if different, for fallback matching
                                    val fallbackName = displayNamesByChannelId[chId]?.lowercase(Locale.US)
                                    if (!fallbackName.isNullOrBlank() && fallbackName != chId.lowercase(Locale.US)) {
                                        batch.add(
                                            EpgProgramEntity(
                                                tvgId = fallbackName,
                                                title = title,
                                                description = progDesc,
                                                category = progCategory,
                                                startEpochMs = startMs,
                                                endEpochMs = stopMs,
                                            ),
                                        )
                                    }
                                    insertedPrograms++

                                    if (batch.size >= batchSize) {
                                        onBatch(batch.toList())
                                        batch.clear()
                                    }
                                }
                            }
                            inProgramme = false
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        if (batch.isNotEmpty()) {
            onBatch(batch.toList())
            batch.clear()
        }

        return ParseSummary(
            channelCount = channelCount,
            insertedPrograms = insertedPrograms,
            skippedExpired = skippedExpired,
        )
    }

    internal fun wrapGzipIfDetected(input: InputStream): InputStream {
        val pb = PushbackInputStream(input, 2)
        val signature = ByteArray(2)
        val read = pb.read(signature)
        if (read > 0) {
            pb.unread(signature, 0, read)
        }
        val isGzip = read == 2 &&
            (signature[0].toInt() and 0xFF) == 0x1F &&
            (signature[1].toInt() and 0xFF) == 0x8B
        return if (isGzip) GZIPInputStream(pb, STREAM_BUFFER_BYTES) else pb
    }

    /**
     * Zero-allocation XMLTV timestamp parser supporting:
     * - "20261222210000 +0700"
     * - "20261222210000" (assumed UTC)
     */
    fun parseXmltvTimestamp(raw: String?): Long? {
        val text = raw?.trim() ?: return null
        if (text.length < 14) return null

        val year = parseDigits(text, 0, 4) ?: return null
        val month = parseDigits(text, 4, 2) ?: return null
        val day = parseDigits(text, 6, 2) ?: return null
        val hour = parseDigits(text, 8, 2) ?: return null
        val minute = parseDigits(text, 10, 2) ?: return null
        val second = parseDigits(text, 12, 2) ?: return null
        if (month !in 1..12 || day !in 1..31 || hour !in 0..23 || minute !in 0..59 || second !in 0..59) {
            return null
        }

        // Parse optional "[+/-]HHMM" timezone offset after whitespace
        var offsetSeconds = 0L
        var idx = 14
        while (idx < text.length && text[idx] <= ' ') idx++
        if (idx + 5 <= text.length && (text[idx] == '+' || text[idx] == '-')) {
            val sign = if (text[idx] == '+') 1L else -1L
            val tzH = parseDigits(text, idx + 1, 2)
            val tzM = parseDigits(text, idx + 3, 2)
            if (tzH != null && tzM != null && tzH <= 23 && tzM <= 59) {
                offsetSeconds = sign * (tzH * 3600L + tzM * 60L)
            }
        }

        // Howard Hinnant civil-from-days formula (exact UTC epoch seconds, zero allocations)
        val y = year - if (month <= 2) 1 else 0
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val doy = (153 * (month + if (month > 2) -3 else 9) + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        val daysSinceEpoch = era * 146097L + doe - 719468L
        val utcSeconds = daysSinceEpoch * 86400L + hour * 3600L + minute * 60L + second
        return (utcSeconds - offsetSeconds) * 1000L
    }

    private fun parseDigits(s: String, start: Int, count: Int): Int? {
        var acc = 0
        for (i in start until start + count) {
            val c = s[i]
            if (c !in '0'..'9') return null
            acc = acc * 10 + (c - '0')
        }
        return acc
    }

    private fun readSafeText(parser: XmlPullParser): String =
        try {
            if (parser.next() == XmlPullParser.TEXT) parser.text.orEmpty().trim() else ""
        } catch (_: Exception) {
            ""
        }
}
