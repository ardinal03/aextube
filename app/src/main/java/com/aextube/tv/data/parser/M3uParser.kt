package com.aextube.tv.data.parser

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Tolerant, constant-memory streaming M3U/M3U8 parser.
 * Supports #EXTM3U, #EXTINF, #EXTGRP, #EXTVLCOPT, #KODIPROP, and pipe-delimited URL headers.
 */
object M3uParser {

    private const val READER_BUFFER_BYTES = 64 * 1024
    private const val MAX_LINE_LENGTH = 16 * 1024
    private const val DEFAULT_GROUP = "Uncategorized"
    private val ATTR_REGEX = Regex("""([a-zA-Z0-9_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s,]+))""")

    data class ParseResult(
        val header: ParsedPlaylistHeader,
        val totalChannels: Int,
        val skippedLines: Int,
    )

    private class PendingChannel {
        var displayName: String = ""
        var tvgId: String? = null
        var tvgName: String? = null
        var tvgLogo: String? = null
        var groupTitle: String? = null
        var extGrp: String? = null
        var tvgChno: Int? = null
        var tvgShiftMinutes: Int? = null
        var userAgent: String? = null
        var referrer: String? = null
        val customHeaders: LinkedHashMap<String, String> = linkedMapOf()
        var drmScheme: DrmScheme? = null
        var drmLicenseKey: String? = null
        var manifestType: ManifestType? = null

        fun reset() {
            displayName = ""
            tvgId = null
            tvgName = null
            tvgLogo = null
            groupTitle = null
            extGrp = null
            tvgChno = null
            tvgShiftMinutes = null
            userAgent = null
            referrer = null
            customHeaders.clear()
            drmScheme = null
            drmLicenseKey = null
            manifestType = null
        }
    }

    /**
     * Streams M3U lines from [inputStream] and delivers parsed channels in chunks of [batchSize].
     */
    suspend fun parseStreaming(
        inputStream: InputStream,
        batchSize: Int = 500,
        onHeader: suspend (ParsedPlaylistHeader) -> Unit = {},
        onBatch: suspend (List<ParsedChannel>) -> Unit,
    ): ParseResult {
        var header = ParsedPlaylistHeader()
        var headerEmitted = false
        var autoNumber = 1
        var totalChannels = 0
        var skippedLines = 0
        val pending = PendingChannel()
        val batch = ArrayList<ParsedChannel>(batchSize)

        BufferedReader(InputStreamReader(inputStream, StandardCharsets.UTF_8), READER_BUFFER_BYTES).use { reader ->
            var rawLine: String? = reader.readLine()
            var isFirstLine = true
            while (rawLine != null) {
                if (rawLine.length > MAX_LINE_LENGTH) {
                    skippedLines++
                    rawLine = reader.readLine()
                    continue
                }
                var line = rawLine.trim()
                if (isFirstLine) {
                    line = line.removePrefix("\uFEFF")
                    isFirstLine = false
                }

                when {
                    line.isEmpty() -> Unit
                    line.startsWith("#EXTM3U", ignoreCase = true) -> {
                        header = parseHeader(line)
                        onHeader(header)
                        headerEmitted = true
                    }
                    line.startsWith("#EXTINF:", ignoreCase = true) -> {
                        parseExtInf(line, pending)
                    }
                    line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                        val grp = line.substringAfter(':', "").trim()
                        if (grp.isNotEmpty()) pending.extGrp = grp
                    }
                    line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                        parseExtVlcOpt(line.substringAfter(':', ""), pending)
                    }
                    line.startsWith("#KODIPROP:", ignoreCase = true) -> {
                        parseKodiProp(line.substringAfter(':', ""), pending)
                    }
                    line.startsWith("#") -> {
                        // Ignore unknown comments/tags safely
                    }
                    isSupportedStreamUri(line) -> {
                        if (!headerEmitted) {
                            onHeader(header)
                            headerEmitted = true
                        }
                        val (cleanUrl, pipeHeaders) = splitPipeUrlAndHeaders(line)
                        val mergedHeaders = LinkedHashMap<String, String>(pending.customHeaders)
                        var finalUa = pending.userAgent
                        var finalRef = pending.referrer

                        for ((k, v) in pipeHeaders) {
                            when {
                                k.equals("user-agent", ignoreCase = true) -> finalUa = v
                                k.equals("referer", ignoreCase = true) ||
                                    k.equals("referrer", ignoreCase = true) -> finalRef = v
                                else -> mergedHeaders[k] = v
                            }
                        }

                        val number = pending.tvgChno ?: autoNumber
                        autoNumber = maxOf(autoNumber + 1, number + 1)

                        val resolvedName = pending.displayName.ifBlank {
                            pending.tvgName.orEmpty().ifBlank { "Channel $number" }
                        }
                        val resolvedGroup = pending.groupTitle
                            ?.takeIf { it.isNotBlank() }
                            ?: pending.extGrp?.takeIf { it.isNotBlank() }
                            ?: DEFAULT_GROUP

                        batch.add(
                            ParsedChannel(
                                channelNumber = number,
                                name = resolvedName,
                                groupName = resolvedGroup,
                                streamUrl = cleanUrl,
                                logoUrl = pending.tvgLogo?.takeIf { it.isNotBlank() },
                                tvgId = pending.tvgId?.takeIf { it.isNotBlank() },
                                tvgName = pending.tvgName?.takeIf { it.isNotBlank() },
                                tvgShiftMinutes = pending.tvgShiftMinutes ?: header.globalShiftMinutes,
                                userAgent = finalUa?.takeIf { it.isNotBlank() },
                                referrer = finalRef?.takeIf { it.isNotBlank() },
                                customHeaders = mergedHeaders,
                                drmScheme = pending.drmScheme,
                                drmLicenseKey = pending.drmLicenseKey?.takeIf { it.isNotBlank() },
                                manifestType = pending.manifestType,
                            ),
                        )
                        totalChannels++
                        pending.reset()

                        if (batch.size >= batchSize) {
                            onBatch(batch.toList())
                            batch.clear()
                        }
                    }
                    else -> {
                        skippedLines++
                    }
                }

                rawLine = reader.readLine()
            }
        }

        if (!headerEmitted) {
            onHeader(header)
        }
        if (batch.isNotEmpty()) {
            onBatch(batch.toList())
            batch.clear()
        }

        return ParseResult(
            header = header,
            totalChannels = totalChannels,
            skippedLines = skippedLines,
        )
    }

    private fun parseHeader(line: String): ParsedPlaylistHeader {
        val attrs = extractAttributes(line)
        val rawEpg = attrs["url-tvg"] ?: attrs["x-tvg-url"]
        // Keep it simple: pick the first URL if comma-separated
        val firstEpgUrl = rawEpg
            ?.split(',')
            ?.map { it.trim() }
            ?.firstOrNull { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }

        val shiftMinutes = parseShiftToMinutes(attrs["tvg-shift"])
        return ParsedPlaylistHeader(
            epgUrl = firstEpgUrl,
            globalShiftMinutes = shiftMinutes,
        )
    }

    private fun parseExtInf(line: String, pending: PendingChannel) {
        // Find the comma outside quoted attribute values
        val commaIndex = findTopLevelComma(line)
        val metaPart = if (commaIndex >= 0) line.substring(0, commaIndex) else line
        val trailingName = if (commaIndex >= 0) line.substring(commaIndex + 1).trim() else ""

        val attrs = extractAttributes(metaPart)
        pending.tvgId = attrs["tvg-id"]
        pending.tvgName = attrs["tvg-name"]
        pending.tvgLogo = attrs["tvg-logo"]
        pending.groupTitle = attrs["group-title"]
        pending.tvgChno = attrs["tvg-chno"]?.toIntOrNull()?.takeIf { it > 0 }
        pending.tvgShiftMinutes = attrs["tvg-shift"]?.let { parseShiftToMinutes(it) }
        pending.displayName = trailingName.ifBlank { attrs["tvg-name"].orEmpty() }
    }

    private fun parseExtVlcOpt(raw: String, pending: PendingChannel) {
        val eqIdx = raw.indexOf('=')
        if (eqIdx <= 0) return
        val key = raw.substring(0, eqIdx).trim().lowercase()
        val value = raw.substring(eqIdx + 1).trim()
        if (value.isEmpty()) return

        when (key) {
            "http-user-agent" -> pending.userAgent = value
            "http-referrer", "http-referer" -> pending.referrer = value
        }
    }

    private fun parseKodiProp(raw: String, pending: PendingChannel) {
        val eqIdx = raw.indexOf('=')
        if (eqIdx <= 0) return
        val key = raw.substring(0, eqIdx).trim().lowercase()
        val value = raw.substring(eqIdx + 1).trim()
        if (value.isEmpty()) return

        when (key) {
            "inputstream.adaptive.manifest_type" -> {
                pending.manifestType = ManifestType.fromRaw(value)
            }
            "inputstream.adaptive.license_type" -> {
                pending.drmScheme = DrmScheme.fromRaw(value)
            }
            "inputstream.adaptive.license_key" -> {
                pending.drmLicenseKey = value
            }
            "inputstream.adaptive.stream_headers" -> {
                val headers = parseHeaderQueryString(value)
                for ((hk, hv) in headers) {
                    when {
                        hk.equals("user-agent", ignoreCase = true) -> pending.userAgent = hv
                        hk.equals("referer", ignoreCase = true) ||
                            hk.equals("referrer", ignoreCase = true) -> pending.referrer = hv
                        else -> pending.customHeaders[hk] = hv
                    }
                }
            }
        }
    }

    fun splitPipeUrlAndHeaders(rawUrl: String): Pair<String, Map<String, String>> {
        val pipeIdx = rawUrl.indexOf('|')
        if (pipeIdx < 0) return rawUrl.trim() to emptyMap()
        val url = rawUrl.substring(0, pipeIdx).trim()
        val headerPart = rawUrl.substring(pipeIdx + 1).trim()
        return url to parseHeaderQueryString(headerPart)
    }

    internal fun parseHeaderQueryString(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        val map = LinkedHashMap<String, String>()
        query.split('&').forEach { pair ->
            val eqIdx = pair.indexOf('=')
            if (eqIdx > 0) {
                val k = safeUrlDecode(pair.substring(0, eqIdx)).trim()
                val v = safeUrlDecode(pair.substring(eqIdx + 1)).trim()
                if (k.isNotEmpty() && v.isNotEmpty()) {
                    map[k] = v
                }
            }
        }
        return map
    }

    private fun extractAttributes(text: String): Map<String, String> {
        val map = HashMap<String, String>()
        ATTR_REGEX.findAll(text).forEach { match ->
            val key = match.groupValues[1].lowercase()
            val value = match.groupValues[2].ifEmpty {
                match.groupValues[3].ifEmpty { match.groupValues[4] }
            }
            map[key] = value
        }
        return map
    }

    private fun findTopLevelComma(line: String): Int {
        var inDoubleQuote = false
        var inSingleQuote = false
        for (i in line.indices) {
            when (line[i]) {
                '"' -> if (!inSingleQuote) inDoubleQuote = !inDoubleQuote
                '\'' -> if (!inDoubleQuote) inSingleQuote = !inSingleQuote
                ',' -> if (!inDoubleQuote && !inSingleQuote) return i
            }
        }
        return -1
    }

    private fun parseShiftToMinutes(raw: String?): Int {
        val hours = raw?.trim()?.toDoubleOrNull() ?: return 0
        return (hours * 60.0).toInt()
    }

    private fun isSupportedStreamUri(line: String): Boolean {
        val lower = line.lowercase()
        return lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("rtmp://") ||
            lower.startsWith("rtsp://") ||
            lower.startsWith("udp://") ||
            lower.startsWith("rtp://")
    }

    private fun safeUrlDecode(raw: String): String =
        try {
            URLDecoder.decode(raw, StandardCharsets.UTF_8.name())
        } catch (_: Exception) {
            raw
        }
}
