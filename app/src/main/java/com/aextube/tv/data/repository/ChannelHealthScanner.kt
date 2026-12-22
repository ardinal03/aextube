package com.aextube.tv.data.repository

import com.aextube.tv.data.db.ChannelDao
import com.aextube.tv.data.db.ChannelEntity
import com.aextube.tv.data.db.ChannelOverrideEntity
import com.aextube.tv.data.parser.HeaderJsonCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

data class HealthScanProgress(
    val checked: Int,
    val total: Int,
    val aliveCount: Int,
    val deadCount: Int,
    val isRunning: Boolean,
)

/**
 * Lightweight, client-only stream health checker.
 * Probes each channel URL with low concurrency (5 parallel) and short timeouts (3.5s/4s),
 * automatically hiding dead/geo-blocked channels and unhiding channels that come back online.
 */
@Singleton
class ChannelHealthScanner @Inject constructor(
    private val channelDao: ChannelDao,
    baseOkHttpClient: OkHttpClient,
) {
    private val probeClient: OkHttpClient = baseOkHttpClient.newBuilder()
        .connectTimeout(3500, TimeUnit.MILLISECONDS)
        .readTimeout(4000, TimeUnit.MILLISECONDS)
        .callTimeout(5500, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(false)
        .build()

    suspend fun scanPlaylist(
        playlistId: Long,
        includeHiddenForRecheck: Boolean = false,
        onProgress: (HealthScanProgress) -> Unit,
    ): HealthScanProgress = withContext(Dispatchers.IO) {
        val allChannels = channelDao.getAllByPlaylist(playlistId)
        val overridesById = channelDao.getOverridesByPlaylist(playlistId).associateBy { it.channelId }

        val targets = if (includeHiddenForRecheck) {
            allChannels
        } else {
            allChannels.filter { ch -> !(overridesById[ch.id]?.isHidden ?: false) }
        }

        if (targets.isEmpty()) {
            val done = HealthScanProgress(0, 0, 0, 0, isRunning = false)
            onProgress(done)
            return@withContext done
        }

        val semaphore = Semaphore(MAX_CONCURRENT_PROBES)
        val checkedCount = AtomicInteger(0)
        val aliveCount = AtomicInteger(0)
        val deadCount = AtomicInteger(0)
        val total = targets.size

        onProgress(HealthScanProgress(0, total, 0, 0, isRunning = true))

        coroutineScope {
            targets.map { channel ->
                async {
                    ensureActive()
                    val isAlive = semaphore.withPermit {
                        ensureActive()
                        probeStream(channel)
                    }

                    val existing = overridesById[channel.id]
                    if (isAlive) {
                        aliveCount.incrementAndGet()
                        if (existing?.isHidden == true) {
                            channelDao.upsertOverride(existing.copy(isHidden = false))
                        }
                    } else {
                        deadCount.incrementAndGet()
                        channelDao.upsertOverride(
                            (existing ?: ChannelOverrideEntity(channelId = channel.id))
                                .copy(isHidden = true),
                        )
                    }

                    val doneNow = checkedCount.incrementAndGet()
                    onProgress(
                        HealthScanProgress(
                            checked = doneNow,
                            total = total,
                            aliveCount = aliveCount.get(),
                            deadCount = deadCount.get(),
                            isRunning = doneNow < total,
                        ),
                    )
                }
            }.awaitAll()
        }

        val finalState = HealthScanProgress(
            checked = checkedCount.get(),
            total = total,
            aliveCount = aliveCount.get(),
            deadCount = deadCount.get(),
            isRunning = false,
        )
        onProgress(finalState)
        finalState
    }

    internal fun probeStream(channel: ChannelEntity): Boolean {
        val url = channel.streamUrl.trim()
        if (!url.startsWith("http://", ignoreCase = true) &&
            !url.startsWith("https://", ignoreCase = true)
        ) {
            // Non-HTTP protocols (rtmp/rtsp/udp) cannot be HTTP-probed; assume alive
            return true
        }

        val reqBuilder = Request.Builder()
            .url(url)
            .get()
            .header(
                "User-Agent",
                channel.userAgent?.takeIf { it.isNotBlank() } ?: DEFAULT_UA,
            )

        channel.referrer?.takeIf { it.isNotBlank() }?.let { reqBuilder.header("Referer", it) }
        HeaderJsonCodec.decode(channel.headersJson).forEach { (k, v) ->
            reqBuilder.header(k, v)
        }

        return try {
            probeClient.newCall(reqBuilder.build()).execute().use { response ->
                isStatusConsideredAlive(response.code)
            }
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val MAX_CONCURRENT_PROBES = 5
        private const val DEFAULT_UA =
            "Mozilla/5.0 (Linux; Android 11; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

        fun isStatusConsideredAlive(httpCode: Int): Boolean =
            httpCode in 200..399
    }
}
