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
import com.aextube.tv.data.parser.HeaderJsonCodec
import com.aextube.tv.data.parser.M3uParser
import com.aextube.tv.data.prefs.PreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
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

        try {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext ImportResult.Failure("HTTP ${response.code}: failed to download playlist")
                }
                val body = response.body
                    ?: return@withContext ImportResult.Failure("Empty response body from server")

                val resolvedName = name.trim().ifBlank {
                    cleanUrl.substringAfterLast('/').substringBefore('?').ifBlank { "My Playlist" }
                }
                importFromStream(
                    name = resolvedName,
                    sourceType = "URL",
                    sourceUri = cleanUrl,
                    inputStream = body.byteStream(),
                )
            }
        } catch (e: IOException) {
            ImportResult.Failure("Network error: ${e.message ?: "unable to reach server"}")
        } catch (e: Exception) {
            ImportResult.Failure("Import failed: ${e.message ?: "unexpected error"}")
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
                    inputStream = inputStream,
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
        } catch (e: Exception) {
            ImportResult.Failure("Parse failed: ${e.message ?: "invalid playlist"}")
        }
    }

    private class EmptyPlaylistException : RuntimeException()
}
