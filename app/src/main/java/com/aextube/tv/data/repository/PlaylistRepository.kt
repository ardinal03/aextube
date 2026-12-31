package com.aextube.tv.data.repository

import androidx.room.withTransaction
import com.aextube.tv.data.db.AexTubeDatabase
import com.aextube.tv.data.db.ChannelDao
import com.aextube.tv.data.db.ChannelEntity
import com.aextube.tv.data.db.ChannelGroupEntity
import com.aextube.tv.data.db.ChannelOverrideEntity
import com.aextube.tv.data.db.PlaylistDao
import com.aextube.tv.data.db.PlaylistEntity
import com.aextube.tv.data.db.WatchHistoryDao
import com.aextube.tv.data.db.WatchHistoryEntity
import com.aextube.tv.data.parser.BoundedInputStream
import com.aextube.tv.data.parser.HeaderJsonCodec
import com.aextube.tv.data.parser.M3uParser
import com.aextube.tv.data.prefs.PreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

sealed interface ImportResult {
    data class Success(
        val playlistId: Long,
        val playlistName: String,
        val channelCount: Int,
        val epgUrl: String?,
    ) : ImportResult

    data class Failure(val reason: String) : ImportResult
}

@Singleton
class PlaylistRepository @Inject constructor(
    private val database: AexTubeDatabase,
    private val playlistDao: PlaylistDao,
    private val channelDao: ChannelDao,
    private val watchHistoryDao: WatchHistoryDao,
    private val preferencesRepository: PreferencesRepository,
    private val okHttpClient: OkHttpClient,
) {
    fun observePlaylists(): Flow<List<PlaylistEntity>> = playlistDao.observeAll()

    fun observeActivePlaylist(): Flow<PlaylistEntity?> = playlistDao.observeActive()

    fun observeVisibleGroups(playlistId: Long): Flow<List<ChannelGroupEntity>> =
        channelDao.observeVisibleGroups(playlistId)

    fun observeAllGroups(playlistId: Long): Flow<List<ChannelGroupEntity>> =
        channelDao.observeAllGroups(playlistId)

    fun observeHiddenChannels(playlistId: Long): Flow<List<ChannelEntity>> =
        channelDao.observeHiddenChannels(playlistId)

    fun observeLockedChannelIds(playlistId: Long): Flow<List<Long>> =
        channelDao.observeLockedChannelIds(playlistId)

    fun observeVisibleChannelsByGroup(playlistId: Long, groupId: Long): Flow<List<ChannelEntity>> =
        channelDao.observeVisibleChannelsByGroup(playlistId, groupId)

    fun observeAllVisibleChannels(playlistId: Long): Flow<List<ChannelEntity>> =
        channelDao.observeAllVisibleChannels(playlistId)

    fun observeFavorites(playlistId: Long): Flow<List<ChannelEntity>> =
        channelDao.observeFavorites(playlistId)

    fun observeRecent(playlistId: Long): Flow<List<ChannelEntity>> =
        watchHistoryDao.observeRecent(playlistId)

    suspend fun getChannelById(channelId: Long): ChannelEntity? = channelDao.getById(channelId)

    suspend fun setActivePlaylist(playlistId: Long) {
        playlistDao.setActive(playlistId)
        preferencesRepository.setActivePlaylistId(playlistId)
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deleteById(playlistId)
        val remaining = playlistDao.count()
        if (remaining == 0) {
            preferencesRepository.setActivePlaylistId(-1L)
        }
    }

    suspend fun setGroupHidden(groupId: Long, hidden: Boolean) {
        channelDao.setGroupHidden(groupId, hidden)
    }

    suspend fun setGroupLocked(groupId: Long, locked: Boolean) {
        channelDao.setGroupLocked(groupId, locked)
    }

    suspend fun unhideChannel(channelId: Long) {
        val current = channelDao.getOverride(channelId) ?: return
        channelDao.upsertOverride(current.copy(isHidden = false))
    }

    suspend fun unhideAllChannels(playlistId: Long) {
        channelDao.unhideAllChannels(playlistId)
    }

    suspend fun toggleChannelLock(channelId: Long): Boolean {
        val current = channelDao.getOverride(channelId)
        val nextLocked = !(current?.isLocked ?: false)
        channelDao.upsertOverride(
            (current ?: ChannelOverrideEntity(channelId = channelId))
                .copy(isLocked = nextLocked),
        )
        return nextLocked
    }

    suspend fun recordWatched(channel: ChannelEntity) {
        watchHistoryDao.upsert(
            WatchHistoryEntity(
                channelId = channel.id,
                playlistId = channel.playlistId,
                lastWatchedAt = System.currentTimeMillis(),
            ),
        )
        watchHistoryDao.trimHistory(channel.playlistId, maxEntries = 50)
        preferencesRepository.recordChannelPlayed(channel.id)
    }

    suspend fun toggleFavorite(channelId: Long): Boolean {
        val current = channelDao.getOverride(channelId)
        val nextFavorite = !(current?.isFavorite ?: false)
        channelDao.upsertOverride(
            (current ?: ChannelOverrideEntity(channelId = channelId))
                .copy(isFavorite = nextFavorite),
        )
        return nextFavorite
    }

    suspend fun hideChannel(channelId: Long) {
        val current = channelDao.getOverride(channelId)
        channelDao.upsertOverride(
            (current ?: ChannelOverrideEntity(channelId = channelId))
                .copy(isHidden = true),
        )
    }

    suspend fun refreshPlaylist(playlistId: Long): ImportResult = withContext(Dispatchers.IO) {
        val playlist = playlistDao.getById(playlistId)
            ?: return@withContext ImportResult.Failure("Playlist not found")
        if (playlist.sourceType != "URL") {
            return@withContext ImportResult.Failure("Only URL playlists can be refreshed online")
        }

        val request = Request.Builder()
            .url(playlist.sourceUri)
            .header("User-Agent", "AEXTube/1.0")
            .build()

        val tempFile = File.createTempFile("aextube_refresh_", ".m3u")
        try {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext ImportResult.Failure("HTTP ${response.code}: failed to refresh playlist")
                }
                val body = response.body
                    ?: return@withContext ImportResult.Failure("Empty response from playlist URL")
                if (body.contentLength() > MAX_M3U_BYTES) {
                    return@withContext ImportResult.Failure("Playlist exceeds 50 MB size limit")
                }
                // Buffer HTTP stream to bounded temp file BEFORE acquiring Room write lock
                BoundedInputStream(body.byteStream(), MAX_M3U_BYTES).use { input ->
                    FileOutputStream(tempFile).use { output -> input.copyTo(output, 16 * 1024) }
                }
            }

            // Snapshot existing user overrides keyed by streamUrl / name before replacing
            val oldChannels = channelDao.getAllByPlaylist(playlistId)
            val oldOverrides = channelDao.getOverridesByPlaylist(playlistId).associateBy { it.channelId }
            val overrideByUrl = HashMap<String, ChannelOverrideEntity>(oldOverrides.size)
            val overrideByName = HashMap<String, ChannelOverrideEntity>(oldOverrides.size)
            oldChannels.forEach { ch ->
                val ov = oldOverrides[ch.id] ?: return@forEach
                overrideByUrl[ch.streamUrl] = ov
                overrideByName[ch.name.lowercase()] = ov
            }

            val groupIdsByName = LinkedHashMap<String, Long>()
            var nextGroupOrder = 0
            var updatedEpgUrl = playlist.epgUrl
            var clearedOldRows = false

            val parseResult = FileInputStream(tempFile).use { fileStream ->
                database.withTransaction {
                    val result = M3uParser.parseStreaming(
                        inputStream = BoundedInputStream(fileStream, MAX_M3U_BYTES),
                        batchSize = 500,
                        onHeader = { header ->
                            if (!header.epgUrl.isNullOrBlank()) {
                                updatedEpgUrl = header.epgUrl
                            }
                        },
                        onBatch = { parsedBatch ->
                            if (!clearedOldRows) {
                                // Clear old groups only once valid channels arrive; rollback restores them if parsing fails
                                channelDao.deleteGroupsByPlaylist(playlistId)
                                clearedOldRows = true
                            }

                            val missingGroups = parsedBatch
                                .map { it.groupName }
                                .distinct()
                                .filter { !groupIdsByName.containsKey(it) }

                            if (missingGroups.isNotEmpty()) {
                                val newGroups = missingGroups.map { groupName ->
                                    ChannelGroupEntity(
                                        playlistId = playlistId,
                                        name = groupName,
                                        sortOrder = nextGroupOrder++,
                                    )
                                }
                                val insertedIds = channelDao.insertGroups(newGroups)
                                missingGroups.zip(insertedIds).forEach { (gName, gId) ->
                                    groupIdsByName[gName] = gId
                                }
                            }

                            val entities = parsedBatch.map { ch ->
                                ChannelEntity(
                                    playlistId = playlistId,
                                    groupId = groupIdsByName.getValue(ch.groupName),
                                    channelNumber = ch.channelNumber,
                                    name = ch.name,
                                    streamUrl = ch.streamUrl,
                                    logoUrl = ch.logoUrl,
                                    tvgId = ch.tvgId,
                                    tvgName = ch.tvgName,
                                    tvgShiftMinutes = ch.tvgShiftMinutes,
                                    userAgent = ch.userAgent,
                                    referrer = ch.referrer,
                                    headersJson = HeaderJsonCodec.encode(ch.customHeaders),
                                    drmType = ch.drmScheme?.wireValue,
                                    drmLicenseKey = ch.drmLicenseKey,
                                    manifestType = ch.manifestType?.wireValue,
                                )
                            }
                            channelDao.insertChannels(entities)
                        },
                    )

                    if (result.totalChannels == 0) {
                        throw EmptyPlaylistException()
                    }

                    playlistDao.updateMetadata(playlistId, updatedEpgUrl, System.currentTimeMillis())

                    // Re-apply preserved favorites/locks/hides to matching refreshed channels
                    if (overrideByUrl.isNotEmpty()) {
                        val refreshedChannels = channelDao.getAllByPlaylist(playlistId)
                        val restored = refreshedChannels.mapNotNull { ch ->
                            val matched = overrideByUrl[ch.streamUrl] ?: overrideByName[ch.name.lowercase()]
                            if (matched != null && (matched.isFavorite || matched.isHidden || matched.isLocked)) {
                                matched.copy(channelId = ch.id)
                            } else {
                                null
                            }
                        }
                        if (restored.isNotEmpty()) {
                            restored.chunked(200).forEach { channelDao.upsertOverrides(it) }
                        }
                    }

                    result
                }
            }

            ImportResult.Success(
                playlistId = playlistId,
                playlistName = playlist.name,
                channelCount = parseResult.totalChannels,
                epgUrl = updatedEpgUrl,
            )
        } catch (_: EmptyPlaylistException) {
            ImportResult.Failure("Refreshed playlist contained no valid streams; kept existing channels")
        } catch (e: BoundedInputStream.PayloadTooLargeException) {
            ImportResult.Failure(e.message ?: "Playlist exceeds 50 MB size limit")
        } catch (e: IOException) {
            ImportResult.Failure("Network error: ${e.message ?: "unable to reach playlist URL"}")
        } catch (e: Exception) {
            ImportResult.Failure("Refresh failed: ${e.message ?: "unexpected error"}")
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    suspend fun importFromUrl(
        name: String,
        url: String,
    ): ImportResult = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("http://", ignoreCase = true) &&
            !cleanUrl.startsWith("https://", ignoreCase = true)
        ) {
            return@withContext ImportResult.Failure("URL must start with http:// or https://")
        }

        val request = Request.Builder()
            .url(cleanUrl)
            .header("User-Agent", "AEXTube/1.0")
            .build()

        val tempFile = File.createTempFile("aextube_import_", ".m3u")
        try {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext ImportResult.Failure("HTTP ${response.code}: failed to download playlist")
                }
                val body = response.body
                    ?: return@withContext ImportResult.Failure("Empty response body from server")
                if (body.contentLength() > MAX_M3U_BYTES) {
                    return@withContext ImportResult.Failure("Playlist exceeds 50 MB size limit")
                }
                // Buffer HTTP stream to bounded temp file BEFORE acquiring Room write lock
                BoundedInputStream(body.byteStream(), MAX_M3U_BYTES).use { input ->
                    FileOutputStream(tempFile).use { output -> input.copyTo(output, 16 * 1024) }
                }
            }

            val resolvedName = name.trim().ifBlank {
                cleanUrl.substringAfterLast('/').substringBefore('?').ifBlank { "My Playlist" }
            }
            FileInputStream(tempFile).use { fileStream ->
                importFromStream(
                    name = resolvedName,
                    sourceType = "URL",
                    sourceUri = cleanUrl,
                    inputStream = fileStream,
                )
            }
        } catch (e: BoundedInputStream.PayloadTooLargeException) {
            ImportResult.Failure(e.message ?: "Playlist exceeds 50 MB size limit")
        } catch (e: IOException) {
            ImportResult.Failure("Network error: ${e.message ?: "unable to reach server"}")
        } catch (e: Exception) {
            ImportResult.Failure("Import failed: ${e.message ?: "unexpected error"}")
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    suspend fun importFromStream(
        name: String,
        sourceType: String,
        sourceUri: String,
        inputStream: InputStream,
    ): ImportResult = withContext(Dispatchers.IO) {
        var createdPlaylistId = -1L
        var resolvedEpgUrl: String? = null
        val groupIdsByName = LinkedHashMap<String, Long>()
        var nextGroupOrder = 0

        try {
            val parseResult = database.withTransaction {
                val result = M3uParser.parseStreaming(
                    inputStream = BoundedInputStream(inputStream, MAX_M3U_BYTES),
                    batchSize = 500,
                    onHeader = { header ->
                        resolvedEpgUrl = header.epgUrl
                        createdPlaylistId = playlistDao.insert(
                            PlaylistEntity(
                                name = name,
                                sourceType = sourceType,
                                sourceUri = sourceUri,
                                epgUrl = header.epgUrl,
                                lastUpdatedAt = System.currentTimeMillis(),
                                isActive = false,
                            ),
                        )
                    },
                    onBatch = { parsedBatch ->
                        val missingGroups = parsedBatch
                            .map { it.groupName }
                            .distinct()
                            .filter { !groupIdsByName.containsKey(it) }

                        if (missingGroups.isNotEmpty()) {
                            val newGroupEntities = missingGroups.map { groupName ->
                                ChannelGroupEntity(
                                    playlistId = createdPlaylistId,
                                    name = groupName,
                                    sortOrder = nextGroupOrder++,
                                )
                            }
                            val insertedIds = channelDao.insertGroups(newGroupEntities)
                            missingGroups.zip(insertedIds).forEach { (groupName, id) ->
                                groupIdsByName[groupName] = id
                            }
                        }

                        val channelEntities = parsedBatch.map { ch ->
                            ChannelEntity(
                                playlistId = createdPlaylistId,
                                groupId = groupIdsByName.getValue(ch.groupName),
                                channelNumber = ch.channelNumber,
                                name = ch.name,
                                streamUrl = ch.streamUrl,
                                logoUrl = ch.logoUrl,
                                tvgId = ch.tvgId,
                                tvgName = ch.tvgName,
                                tvgShiftMinutes = ch.tvgShiftMinutes,
                                userAgent = ch.userAgent,
                                referrer = ch.referrer,
                                headersJson = HeaderJsonCodec.encode(ch.customHeaders),
                                drmType = ch.drmScheme?.wireValue,
                                drmLicenseKey = ch.drmLicenseKey,
                                manifestType = ch.manifestType?.wireValue,
                            )
                        }
                        channelDao.insertChannels(channelEntities)
                    },
                )

                if (result.totalChannels == 0) {
                    throw EmptyPlaylistException()
                }
                playlistDao.setActive(createdPlaylistId)
                result
            }

            preferencesRepository.setActivePlaylistId(createdPlaylistId)

            ImportResult.Success(
                playlistId = createdPlaylistId,
                playlistName = name,
                channelCount = parseResult.totalChannels,
                epgUrl = resolvedEpgUrl,
            )
        } catch (_: EmptyPlaylistException) {
            ImportResult.Failure("No valid stream URLs found in playlist")
        } catch (e: BoundedInputStream.PayloadTooLargeException) {
            ImportResult.Failure(e.message ?: "Playlist exceeds 50 MB size limit")
        } catch (e: Exception) {
            ImportResult.Failure("Parse failed: ${e.message ?: "invalid playlist"}")
        }
    }

    private class EmptyPlaylistException : RuntimeException()

    companion object {
        private const val MAX_M3U_BYTES = 50L * 1024L * 1024L
    }
}
