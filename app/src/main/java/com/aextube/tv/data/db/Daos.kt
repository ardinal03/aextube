package com.aextube.tv.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY id ASC")
    fun observeAll(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<PlaylistEntity?>

    @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
    suspend fun getById(playlistId: Long): PlaylistEntity?

    @Query("SELECT COUNT(*) FROM playlists")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET epgUrl = :epgUrl, lastUpdatedAt = :updatedAt WHERE id = :playlistId")
    suspend fun updateMetadata(playlistId: Long, epgUrl: String?, updatedAt: Long)

    @Query("UPDATE playlists SET isActive = (id = :playlistId)")
    suspend fun setActive(playlistId: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deleteById(playlistId: Long)
}

@Dao
interface ChannelDao {
    @Query(
        """
        SELECT * FROM channel_groups
        WHERE playlistId = :playlistId AND isHidden = 0
        ORDER BY sortOrder ASC
        """,
    )
    fun observeVisibleGroups(playlistId: Long): Flow<List<ChannelGroupEntity>>

    @Query(
        """
        SELECT c.* FROM channels c
        LEFT JOIN channel_overrides o ON c.id = o.channelId
        WHERE c.playlistId = :playlistId
          AND c.groupId = :groupId
          AND COALESCE(o.isHidden, 0) = 0
        ORDER BY c.channelNumber ASC
        """,
    )
    fun observeVisibleChannelsByGroup(
        playlistId: Long,
        groupId: Long,
    ): Flow<List<ChannelEntity>>

    @Query(
        """
        SELECT c.* FROM channels c
        INNER JOIN channel_overrides o ON c.id = o.channelId
        WHERE c.playlistId = :playlistId
          AND o.isFavorite = 1
          AND o.isHidden = 0
        ORDER BY c.channelNumber ASC
        """,
    )
    fun observeFavorites(playlistId: Long): Flow<List<ChannelEntity>>

    @Query(
        """
        SELECT c.* FROM channels c
        INNER JOIN channel_groups g ON c.groupId = g.id
        LEFT JOIN channel_overrides o ON c.id = o.channelId
        WHERE c.playlistId = :playlistId
          AND g.isHidden = 0
          AND COALESCE(o.isHidden, 0) = 0
        ORDER BY c.channelNumber ASC, c.id ASC
        """,
    )
    fun observeAllVisibleChannels(playlistId: Long): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channel_groups WHERE playlistId = :playlistId ORDER BY sortOrder ASC")
    fun observeAllGroups(playlistId: Long): Flow<List<ChannelGroupEntity>>

    @Query("UPDATE channel_groups SET isHidden = :isHidden WHERE id = :groupId")
    suspend fun setGroupHidden(groupId: Long, isHidden: Boolean)

    @Query("UPDATE channel_groups SET isLocked = :isLocked WHERE id = :groupId")
    suspend fun setGroupLocked(groupId: Long, isLocked: Boolean)

    @Query(
        """
        SELECT c.* FROM channels c
        INNER JOIN channel_overrides o ON c.id = o.channelId
        WHERE c.playlistId = :playlistId AND o.isHidden = 1
        ORDER BY c.channelNumber ASC, c.id ASC
        """,
    )
    fun observeHiddenChannels(playlistId: Long): Flow<List<ChannelEntity>>

    @Query(
        """
        SELECT channelId FROM channel_overrides
        WHERE channelId IN (SELECT id FROM channels WHERE playlistId = :playlistId)
          AND isLocked = 1
        """,
    )
    fun observeLockedChannelIds(playlistId: Long): Flow<List<Long>>

    @Query(
        """
        UPDATE channel_overrides SET isHidden = 0
        WHERE channelId IN (SELECT id FROM channels WHERE playlistId = :playlistId)
        """,
    )
    suspend fun unhideAllChannels(playlistId: Long)

    @Query("SELECT * FROM channels WHERE playlistId = :playlistId ORDER BY channelNumber ASC, id ASC")
    suspend fun getAllByPlaylist(playlistId: Long): List<ChannelEntity>

    @Query("SELECT * FROM channel_overrides WHERE channelId IN (SELECT id FROM channels WHERE playlistId = :playlistId)")
    suspend fun getOverridesByPlaylist(playlistId: Long): List<ChannelOverrideEntity>

    @Query("DELETE FROM channel_groups WHERE playlistId = :playlistId")
    suspend fun deleteGroupsByPlaylist(playlistId: Long)

    @Query("SELECT * FROM channel_overrides WHERE channelId = :channelId LIMIT 1")
    suspend fun getOverride(channelId: Long): ChannelOverrideEntity?

    @Query("SELECT * FROM channels WHERE id = :channelId LIMIT 1")
    suspend fun getById(channelId: Long): ChannelEntity?

    @Query(
        """
        SELECT * FROM channels
        WHERE playlistId = :playlistId AND channelNumber = :channelNumber
        LIMIT 1
        """,
    )
    suspend fun findByNumber(playlistId: Long, channelNumber: Int): ChannelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroups(groups: List<ChannelGroupEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannels(channels: List<ChannelEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOverride(override: ChannelOverrideEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOverrides(overrides: List<ChannelOverrideEntity>)
}

@Dao
interface WatchHistoryDao {
    @Query(
        """
        SELECT c.* FROM channels c
        INNER JOIN watch_history w ON c.id = w.channelId
        WHERE w.playlistId = :playlistId
        ORDER BY w.lastWatchedAt DESC
        LIMIT :limit
        """,
    )
    fun observeRecent(playlistId: Long, limit: Int = 30): Flow<List<ChannelEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: WatchHistoryEntity)

    @Query(
        """
        DELETE FROM watch_history
        WHERE playlistId = :playlistId
          AND channelId NOT IN (
            SELECT channelId FROM watch_history
            WHERE playlistId = :playlistId
            ORDER BY lastWatchedAt DESC
            LIMIT :maxEntries
          )
        """,
    )
    suspend fun trimHistory(playlistId: Long, maxEntries: Int = 50)
}

@Dao
interface EpgDao {
    @Query(
        """
        SELECT * FROM epg_programs
        WHERE tvgId = :tvgId
          AND endEpochMs > :windowStartMs
          AND startEpochMs < :windowEndMs
        ORDER BY startEpochMs ASC
        """,
    )
    suspend fun getProgramsInWindow(
        tvgId: String,
        windowStartMs: Long,
        windowEndMs: Long,
    ): List<EpgProgramEntity>

    @Query(
        """
        SELECT * FROM epg_programs
        WHERE tvgId IN (:normalizedTvgIds)
          AND endEpochMs > :windowStartMs
          AND startEpochMs < :windowEndMs
        ORDER BY startEpochMs ASC
        """,
    )
    suspend fun getProgramsForChannelsInWindow(
        normalizedTvgIds: List<String>,
        windowStartMs: Long,
        windowEndMs: Long,
    ): List<EpgProgramEntity>

    @Query("SELECT COUNT(*) FROM epg_programs")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBatch(programs: List<EpgProgramEntity>)

    @Query("DELETE FROM epg_programs")
    suspend fun deleteAll()

    @Query("DELETE FROM epg_programs WHERE endEpochMs < :cutoffEpochMs")
    suspend fun pruneExpired(cutoffEpochMs: Long)
}
