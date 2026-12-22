package com.aextube.tv.data.parser

import com.aextube.tv.data.db.EpgProgramEntity
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedInputStream
import java.io.InputStream
import java.io.PushbackInputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.zip.GZIPInputStream

/**
 * Constant-memory streaming XMLTV parser (.xml and .xml.gz auto-detected via GZIP magic bytes).
 */
object XmltvParser {

    private const val STREAM_BUFFER_BYTES = 64 * 1024
    private const val RETENTION_MS = 24L * 60L * 60L * 1000L

    data class ParseSummary(
        val channelCount: Int,
        val insertedPrograms: Int,
        val skippedExpired: Int,
    )

    suspend fun parseStreaming(
        rawStream: InputStream,
        nowEpochMs: Long = System.currentTimeMillis(),
        batchSize: Int = 500,
        onBatch: suspend (List<EpgProgramEntity>) -> Unit,
    ): ParseSummary {
        val cutoffEpochMs = nowEpochMs - RETENTION_MS
        val decodedStream = wrapGzipIfDetected(rawStream)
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
     * Parses XMLTV timestamp formats such as:
     * - "20261222210000 +0700"
     * - "20261222210000" (assumed UTC)
     */
    fun parseXmltvTimestamp(raw: String?): Long? {
        val text = raw?.trim() ?: return null
        if (text.length < 14) return null

        val parts = text.split(Regex("\\s+"))
        val digits = parts[0]
        if (digits.length < 14) return null

        val tzOffset = parts.getOrNull(1)?.takeIf { it.matches(Regex("[+-]\\d{4}")) }
        return try {
            if (tzOffset != null) {
                val fmt = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)
                fmt.parse("${digits.substring(0, 14)} $tzOffset")?.time
            } else {
                val fmt = SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                fmt.parse(digits.substring(0, 14))?.time
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readSafeText(parser: XmlPullParser): String =
        try {
            if (parser.next() == XmlPullParser.TEXT) parser.text.orEmpty().trim() else ""
        } catch (_: Exception) {
            ""
        }
}
