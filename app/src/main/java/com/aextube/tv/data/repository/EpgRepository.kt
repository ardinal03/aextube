package com.aextube.tv.data.repository

import androidx.room.withTransaction
import com.aextube.tv.data.db.AexTubeDatabase
import com.aextube.tv.data.db.ChannelEntity
import com.aextube.tv.data.db.EpgDao
import com.aextube.tv.data.db.EpgProgramEntity
import com.aextube.tv.data.parser.BoundedInputStream
import com.aextube.tv.data.parser.XmltvParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.io.InputStream
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class NowNextPrograms(
    val now: EpgProgramEntity? = null,
    val next: EpgProgramEntity? = null,
)

sealed interface EpgSyncResult {
    data class Success(val programCount: Int) : EpgSyncResult
    data class Failure(val reason: String) : EpgSyncResult
}

@Singleton
class EpgRepository @Inject constructor(
    private val database: AexTubeDatabase,
    private val epgDao: EpgDao,
    private val okHttpClient: OkHttpClient,
) {
    suspend fun syncFromUrl(url: String): EpgSyncResult = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("http://", ignoreCase = true) &&
            !cleanUrl.startsWith("https://", ignoreCase = true)
        ) {
            return@withContext EpgSyncResult.Failure("EPG URL must start with http:// or https://")
        }

        val request = Request.Builder()
            .url(cleanUrl)
            .header("User-Agent", "AEXTube/1.0")
            .build()

        try {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext EpgSyncResult.Failure("HTTP ${response.code}: failed to download EPG")
                }
                val body = response.body
                    ?: return@withContext EpgSyncResult.Failure("Empty EPG response body")
                if (body.contentLength() > MAX_EPG_BYTES) {
                    return@withContext EpgSyncResult.Failure("EPG file exceeds 150 MB size limit")
                }
                importFromStream(body.byteStream())
            }
        } catch (e: IOException) {
            EpgSyncResult.Failure("Network error: ${e.message ?: "unable to download EPG"}")
        } catch (e: Exception) {
            EpgSyncResult.Failure("EPG sync failed: ${e.message ?: "unexpected error"}")
        }
    }

    suspend fun importFromStream(inputStream: InputStream): EpgSyncResult = withContext(Dispatchers.IO) {
        try {
            val nowMs = System.currentTimeMillis()
            val summary = database.withTransaction {
                epgDao.pruneExpired(nowMs - RETENTION_MS)
                XmltvParser.parseStreaming(
                    rawStream = BoundedInputStream(inputStream, MAX_EPG_BYTES),
                    nowEpochMs = nowMs,
                    batchSize = 500,
                    onBatch = { batch -> epgDao.insertBatch(batch) },
                )
            }
            if (summary.insertedPrograms == 0) {
                EpgSyncResult.Failure("No current or upcoming EPG programs found")
            } else {
                EpgSyncResult.Success(summary.insertedPrograms)
            }
        } catch (e: BoundedInputStream.PayloadTooLargeException) {
            EpgSyncResult.Failure(e.message ?: "EPG file exceeds 150 MB size limit")
        } catch (e: Exception) {
            EpgSyncResult.Failure("Invalid XMLTV EPG file: ${e.message ?: "parse error"}")
        }
    }

    suspend fun pruneExpiredOnStartup() = withContext(Dispatchers.IO) {
        runCatching {
            epgDao.pruneExpired(System.currentTimeMillis() - RETENTION_MS)
        }
    }

    suspend fun getNowNext(
        channel: ChannelEntity,
        nowMs: Long = System.currentTimeMillis(),
    ): NowNextPrograms = withContext(Dispatchers.IO) {
        val keys = lookupKeysFor(channel)
        if (keys.isEmpty()) return@withContext NowNextPrograms()

        val shiftMs = channel.tvgShiftMinutes * 60_000L
        val shiftedNow = nowMs - shiftMs
        val windowEnd = shiftedNow + 6L * 60L * 60L * 1000L

        val programs = epgDao.getProgramsForChannelsInWindow(keys, shiftedNow, windowEnd)
            .distinctBy { it.startEpochMs to it.title }
            .sortedBy { it.startEpochMs }

        val current = programs.firstOrNull { it.startEpochMs <= shiftedNow && it.endEpochMs > shiftedNow }
        val upcoming = programs.firstOrNull { it.startEpochMs > shiftedNow }
        NowNextPrograms(
            now = current?.shiftBy(shiftMs),
            next = upcoming?.shiftBy(shiftMs),
        )
    }

    suspend fun getWindowProgramsByChannel(
        channels: List<ChannelEntity>,
        windowStartMs: Long,
        windowEndMs: Long,
    ): Map<Long, List<EpgProgramEntity>> = withContext(Dispatchers.IO) {
        if (channels.isEmpty()) return@withContext emptyMap()

        val keyToChannelIds = HashMap<String, MutableList<ChannelEntity>>()
        channels.forEach { ch ->
            lookupKeysFor(ch).forEach { key ->
                keyToChannelIds.getOrPut(key) { mutableListOf() }.add(ch)
            }
        }
        val allKeys = keyToChannelIds.keys.toList()
        if (allKeys.isEmpty()) return@withContext emptyMap()

        val result = HashMap<Long, MutableList<EpgProgramEntity>>()
        // Chunk IN() queries to stay well below SQLite's 999 bind parameter limit
        allKeys.chunked(400).forEach { keyChunk ->
            val rows = epgDao.getProgramsForChannelsInWindow(
                normalizedTvgIds = keyChunk,
                windowStartMs = windowStartMs - 12L * 60L * 60L * 1000L,
                windowEndMs = windowEndMs + 12L * 60L * 60L * 1000L,
            )
            rows.forEach { prog ->
                val matchedChannels = keyToChannelIds[prog.tvgId.lowercase(Locale.US)].orEmpty()
                matchedChannels.forEach { ch ->
                    val shiftMs = ch.tvgShiftMinutes * 60_000L
                    val shifted = prog.shiftBy(shiftMs)
                    if (shifted.endEpochMs > windowStartMs && shifted.startEpochMs < windowEndMs) {
                        result.getOrPut(ch.id) { mutableListOf() }.add(shifted)
                    }
                }
            }
        }

        result.mapValues { (_, list) ->
            list.distinctBy { it.startEpochMs to it.title }.sortedBy { it.startEpochMs }
        }
    }

    suspend fun hasEpgData(): Boolean = withContext(Dispatchers.IO) { epgDao.count() > 0 }

    private fun lookupKeysFor(channel: ChannelEntity): List<String> =
        listOfNotNull(
            channel.tvgId?.trim()?.takeIf { it.isNotEmpty() }?.lowercase(Locale.US),
            channel.tvgName?.trim()?.takeIf { it.isNotEmpty() }?.lowercase(Locale.US),
            channel.name.trim().takeIf { it.isNotEmpty() }?.lowercase(Locale.US),
        ).distinct()

    private fun EpgProgramEntity.shiftBy(shiftMs: Long): EpgProgramEntity =
        if (shiftMs == 0L) this
        else copy(startEpochMs = startEpochMs + shiftMs, endEpochMs = endEpochMs + shiftMs)

    companion object {
        private const val RETENTION_MS = 24L * 60L * 60L * 1000L
        private const val MAX_EPG_BYTES = 150L * 1024L * 1024L
    }
}
