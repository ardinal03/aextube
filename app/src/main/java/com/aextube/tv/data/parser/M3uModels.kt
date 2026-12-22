package com.aextube.tv.data.parser

enum class DrmScheme(val wireValue: String) {
    CLEARKEY("clearkey"),
    WIDEVINE("widevine");

    companion object {
        fun fromRaw(raw: String?): DrmScheme? {
            val normalized = raw?.trim()?.lowercase() ?: return null
            return when {
                normalized.contains("clearkey") -> CLEARKEY
                normalized.contains("widevine") -> WIDEVINE
                else -> null
            }
        }
    }
}

enum class ManifestType(val wireValue: String) {
    HLS("hls"),
    DASH("dash"),
    PROGRESSIVE("progressive");

    companion object {
        fun fromRaw(raw: String?): ManifestType? {
            val normalized = raw?.trim()?.lowercase() ?: return null
            return when (normalized) {
                "hls", "m3u8" -> HLS
                "mpd", "dash" -> DASH
                "ts", "progressive" -> PROGRESSIVE
                else -> null
            }
        }
    }
}

data class ParsedPlaylistHeader(
    val epgUrl: String? = null,
    val globalShiftMinutes: Int = 0,
)

data class ParsedChannel(
    val channelNumber: Int,
    val name: String,
    val groupName: String,
    val streamUrl: String,
    val logoUrl: String? = null,
    val tvgId: String? = null,
    val tvgName: String? = null,
    val tvgShiftMinutes: Int = 0,
    val userAgent: String? = null,
    val referrer: String? = null,
    val customHeaders: Map<String, String> = emptyMap(),
    val drmScheme: DrmScheme? = null,
    val drmLicenseKey: String? = null,
    val manifestType: ManifestType? = null,
)
