package com.aextube.tv.data.repository

import com.aextube.tv.data.db.ChannelDao
import com.aextube.tv.data.db.ChannelEntity
import com.aextube.tv.data.db.ChannelOverrideEntity
import com.aextube.tv.data.parser.HeaderJsonCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

data class HealthScanProgress(
    val checked: Int,
    val total: Int,
    val aliveCount: Int,
    val deadCount: Int,
    val isRunning: Boolean,
)

/**
 * Lightweight, client-only stream health checker optimized for 1 GB RAM STBs.
 * Uses 5 fixed worker coroutines (constant memory regardless of playlist size),
 * cancellable HTTP probes with Range: bytes=0-0, and batched Room override upserts.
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

        val nextIdx = AtomicInteger(0)
        val checkedCount = AtomicInteger(0)
        val aliveCount = AtomicInteger(0)
        val deadCount = AtomicInteger(0)
        val total = targets.size
        val dbMutex = Mutex()
        val pendingWrites = ArrayList<ChannelOverrideEntity>(DB_WRITE_BATCH_SIZE)

        suspend fun flushPending(force: Boolean) {
            val batch: List<ChannelOverrideEntity> = dbMutex.withLock {
                if (pendingWrites.isEmpty() || (!force && pendingWrites.size < DB_WRITE_BATCH_SIZE)) {
                    emptyList()
                } else {
                    val copy = pendingWrites.toList()
                    pendingWrites.clear()
                    copy
                }
            }
            if (batch.isNotEmpty()) {
                channelDao.upsertOverrides(batch)
            }
        }

        onProgress(HealthScanProgress(0, total, 0, 0, isRunning = true))

        try {
            coroutineScope {
                val workerCount = minOf(MAX_CONCURRENT_PROBES, total)
                val workers = List(workerCount) {
                    launch {
                        while (true) {
                            ensureActive()
                            val idx = nextIdx.getAndIncrement()
                            if (idx >= total) break
                            val channel = targets[idx]
                            val isAlive = probeStreamCancellable(channel)

                            val existing = overridesById[channel.id]
                            var updatedOverride: ChannelOverrideEntity? = null
                            if (isAlive) {
                                aliveCount.incrementAndGet()
                                if (existing?.isHidden == true) {
                                    updatedOverride = existing.copy(isHidden = false)
                                }
                            } else {
                                deadCount.incrementAndGet()
                                updatedOverride = (existing ?: ChannelOverrideEntity(channelId = channel.id))
                                    .copy(isHidden = true)
                            }

                            if (updatedOverride != null) {
                                dbMutex.withLock { pendingWrites.add(updatedOverride) }
                                flushPending(force = false)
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
                    }
                }
                workers.joinAll()
            }
        } finally {
            flushPending(force = true)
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

    internal suspend fun probeStreamCancellable(channel: ChannelEntity): Boolean {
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
            .header("Range", "bytes=0-0")
            .header(
                "User-Agent",
                channel.userAgent?.takeIf { it.isNotBlank() } ?: DEFAULT_UA,
            )

        channel.referrer?.takeIf { it.isNotBlank() }?.let { reqBuilder.header("Referer", it) }
        HeaderJsonCodec.decode(channel.headersJson).forEach { (k, v) ->
            reqBuilder.header(k, v)
        }

        val call = probeClient.newCall(reqBuilder.build())
        return suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { runCatching { call.cancel() } }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resume(false)
                }

                override fun onResponse(call: Call, response: Response) {
                    val alive = response.use { isStatusConsideredAlive(it.code) }
                    if (cont.isActive) cont.resume(alive)
                }
            })
        }
    }

    companion object {
        private const val MAX_CONCURRENT_PROBES = 5
        private const val DB_WRITE_BATCH_SIZE = 50
        private const val DEFAULT_UA =
            "Mozilla/5.0 (Linux; Android 11; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

        fun isStatusConsideredAlive(httpCode: Int): Boolean =
            httpCode in 200..399
    }
}
