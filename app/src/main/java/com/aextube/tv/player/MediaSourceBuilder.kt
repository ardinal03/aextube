package com.aextube.tv.player

import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.drm.DefaultDrmSessionManager
import androidx.media3.exoplayer.drm.DrmSessionManager
import androidx.media3.exoplayer.drm.FrameworkMediaDrm
import androidx.media3.exoplayer.drm.HttpMediaDrmCallback
import androidx.media3.exoplayer.drm.LocalMediaDrmCallback
import androidx.media3.exoplayer.hls.DefaultHlsExtractorFactory
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import com.aextube.tv.data.db.ChannelEntity
import com.aextube.tv.data.parser.ClearKeyConverter
import com.aextube.tv.data.parser.ClearKeyPayload
import com.aextube.tv.data.parser.DrmScheme
import com.aextube.tv.data.parser.HeaderJsonCodec
import com.aextube.tv.data.parser.M3uParser
import com.aextube.tv.data.parser.ManifestType
import okhttp3.OkHttpClient
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaSourceBuilder @Inject constructor(
    private val okHttpClient: OkHttpClient,
) {
    @OptIn(UnstableApi::class)
    fun build(
        channel: ChannelEntity,
    ): MediaSource {
        val headers = LinkedHashMap<String, String>()
        headers.putAll(HeaderJsonCodec.decode(channel.headersJson))
        channel.referrer?.takeIf { it.isNotBlank() }?.let { headers["Referer"] = it }

        val resolvedUserAgent = channel.userAgent
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_USER_AGENT

        val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient).apply {
            setUserAgent(resolvedUserAgent)
            if (headers.isNotEmpty()) {
                setDefaultRequestProperties(headers)
            }
        }

        val drmSessionManager = buildDrmSessionManager(channel, dataSourceFactory)
        // Let Media3 compute the safe live offset from the actual playlist window
        // (avoids starving short 9s Wowza windows), while keeping speed adjustments gentle.
        val liveConfiguration = MediaItem.LiveConfiguration.Builder()
            .setMinPlaybackSpeed(0.97f)
            .setMaxPlaybackSpeed(1.03f)
            .build()

        val mediaItem = MediaItem.Builder()
            .setUri(channel.streamUrl.toUri())
            .setMediaId(channel.id.toString())
            .setLiveConfiguration(liveConfiguration)
            .build()

        val errorPolicy = DefaultLoadErrorHandlingPolicy(/* minimumLoadableRetryCount = */ 4)

        val tsFlags = DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
            DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS

        val manifestType = ManifestType.fromRaw(channel.manifestType)
            ?: inferManifestType(channel.streamUrl)

        return when (manifestType) {
            ManifestType.HLS -> HlsMediaSource.Factory(dataSourceFactory)
                .setExtractorFactory(DefaultHlsExtractorFactory(tsFlags, /* exposeCea608WhenMissingDeclarations = */ true))
                .setPlaylistParserFactory(SmartHlsPlaylistParserFactory())
                // Always inspect first TS chunk PMT so non-compliant IPTV master manifests never drop video tracks
                .setAllowChunklessPreparation(false)
                .setLoadErrorHandlingPolicy(errorPolicy)
                .apply {
                    drmSessionManager?.let { mgr -> setDrmSessionManagerProvider { mgr } }
                }
                .createMediaSource(mediaItem)

            ManifestType.DASH -> DashMediaSource.Factory(dataSourceFactory)
                .setLoadErrorHandlingPolicy(errorPolicy)
                .apply {
                    drmSessionManager?.let { mgr -> setDrmSessionManagerProvider { mgr } }
                }
                .createMediaSource(mediaItem)

            ManifestType.PROGRESSIVE, null -> DefaultMediaSourceFactory(
                dataSourceFactory,
                DefaultExtractorsFactory().setTsExtractorFlags(tsFlags),
            )
                .setLoadErrorHandlingPolicy(errorPolicy)
                .apply {
                    drmSessionManager?.let { mgr -> setDrmSessionManagerProvider { mgr } }
                }
                .createMediaSource(mediaItem)
        }
    }

    @OptIn(UnstableApi::class)
    private fun buildDrmSessionManager(
        channel: ChannelEntity,
        dataSourceFactory: OkHttpDataSource.Factory,
    ): DrmSessionManager? {
        val scheme = DrmScheme.fromRaw(channel.drmType) ?: return null
        val rawLicenseKey = channel.drmLicenseKey?.takeIf { it.isNotBlank() } ?: return null

        return when (scheme) {
            DrmScheme.CLEARKEY -> {
                val payload = ClearKeyConverter.parse(rawLicenseKey) ?: return null
                val callback = when (payload) {
                    is ClearKeyPayload.InlineJwk -> LocalMediaDrmCallback(
                        payload.jwkJson.toByteArray(StandardCharsets.UTF_8),
                    )
                    is ClearKeyPayload.LicenseUrl -> HttpMediaDrmCallback(
                        payload.url,
                        dataSourceFactory,
                    ).apply {
                        payload.headers.forEach { (k, v) -> setKeyRequestProperty(k, v) }
                    }
                }
                DefaultDrmSessionManager.Builder()
                    .setUuidAndExoMediaDrmProvider(C.CLEARKEY_UUID, FrameworkMediaDrm.DEFAULT_PROVIDER)
                    .build(callback)
            }

            DrmScheme.WIDEVINE -> {
                val (cleanLicenseUrl, licenseHeaders) = M3uParser.splitPipeUrlAndHeaders(rawLicenseKey)
                if (!cleanLicenseUrl.startsWith("http://", ignoreCase = true) &&
                    !cleanLicenseUrl.startsWith("https://", ignoreCase = true)
                ) {
                    return null
                }
                val drmHttpFactory = OkHttpDataSource.Factory(okHttpClient).apply {
                    val ua = licenseHeaders.entries
                        .firstOrNull { it.key.equals("user-agent", ignoreCase = true) }
                        ?.value ?: channel.userAgent
                    ua?.takeIf { it.isNotBlank() }?.let { setUserAgent(it) }
                }
                val callback = HttpMediaDrmCallback(cleanLicenseUrl, drmHttpFactory).apply {
                    licenseHeaders.forEach { (k, v) ->
                        if (!k.equals("user-agent", ignoreCase = true)) {
                            setKeyRequestProperty(k, v)
                        }
                    }
                }
                DefaultDrmSessionManager.Builder()
                    .setUuidAndExoMediaDrmProvider(C.WIDEVINE_UUID, FrameworkMediaDrm.DEFAULT_PROVIDER)
                    .build(callback)
            }
        }
    }

    private fun inferManifestType(url: String): ManifestType? {
        val path = url.substringBefore('?').substringBefore('#').lowercase()
        return when {
            path.endsWith(".m3u8") -> ManifestType.HLS
            path.endsWith(".mpd") -> ManifestType.DASH
            path.endsWith(".ts") -> ManifestType.PROGRESSIVE
            else -> null
        }
    }

    companion object {
        private const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 11; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
    }
}
