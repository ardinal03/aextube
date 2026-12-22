package com.aextube.tv.data.parser

sealed interface ClearKeyPayload {
    data class InlineJwk(val jwkJson: String) : ClearKeyPayload
    data class LicenseUrl(val url: String, val headers: Map<String, String>) : ClearKeyPayload
}

object ClearKeyConverter {

    private val HEX_PAIR_REGEX = Regex("^[0-9a-fA-F]{16,64}:[0-9a-fA-F]{16,64}$")

    /**
     * Parses a #KODIPROP ClearKey license_key into either an inline JWK JSON payload
     * (for LocalMediaDrmCallback) or an HTTP(S) license URL (for HttpMediaDrmCallback).
     */
    fun parse(rawLicenseKey: String): ClearKeyPayload? {
        val trimmed = rawLicenseKey.trim()
        if (trimmed.isEmpty()) return null

        // 1. Remote HTTP(S) ClearKey license URL (optionally with pipe headers)
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            val (cleanUrl, headers) = M3uParser.splitPipeUrlAndHeaders(trimmed)
            return ClearKeyPayload.LicenseUrl(cleanUrl, headers)
        }

        // 2. Inline JWK JSON directly provided
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            return ClearKeyPayload.InlineJwk(trimmed)
        }

        // 3. Single or comma-separated hex pairs: kid1:key1,kid2:key2
        val pairs = trimmed.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (pairs.isEmpty()) return null

        val keyObjects = mutableListOf<String>()
        for (pair in pairs) {
            if (!HEX_PAIR_REGEX.matches(pair)) return null
            val parts = pair.split(':')
            val kidHex = parts[0]
            val keyHex = parts[1]
            if (kidHex.length % 2 != 0 || keyHex.length % 2 != 0) return null

            val kidB64 = base64UrlNoPadding(hexToBytes(kidHex))
            val keyB64 = base64UrlNoPadding(hexToBytes(keyHex))
            keyObjects += """{"kty":"oct","k":"$keyB64","kid":"$kidB64"}"""
        }

        val jwk = """{"keys":[${keyObjects.joinToString(",")}],"type":"temporary"}"""
        return ClearKeyPayload.InlineJwk(jwk)
    }

    internal fun hexToBytes(hex: String): ByteArray {
        val len = hex.length
        val out = ByteArray(len / 2)
        var i = 0
        while (i < len) {
            val hi = Character.digit(hex[i], 16)
            val lo = Character.digit(hex[i + 1], 16)
            out[i / 2] = ((hi shl 4) + lo).toByte()
            i += 2
        }
        return out
    }

    /**
     * Pure-JVM URL-safe Base64 without padding (works on Android API 23+ and local JVM unit tests).
     */
    internal fun base64UrlNoPadding(bytes: ByteArray): String {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        val sb = StringBuilder((bytes.size * 4 + 2) / 3)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0

            sb.append(alphabet[b0 ushr 2])
            sb.append(alphabet[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            if (hasB1) {
                sb.append(alphabet[((b1 and 0x0F) shl 2) or (b2 ushr 6)])
            }
            if (hasB2) {
                sb.append(alphabet[b2 and 0x3F])
            }
            i += 3
        }
        return sb.toString()
    }
}
