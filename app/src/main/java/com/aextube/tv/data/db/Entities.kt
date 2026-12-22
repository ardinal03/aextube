package com.aextube.tv.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val sourceType: String, // "URL", "LOCAL", "LAN"
    val sourceUri: String,
    val epgUrl: String? = null,
    val lastUpdatedAt: Long = 0L,
    val autoRefreshHours: Int = 0,
    val isActive: Boolean = false,
)

@Entity(
    tableName = "channel_groups",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["playlistId", "sortOrder"]),
        Index(value = ["playlistId", "name"], unique = true),
    ],
)
data class ChannelGroupEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val playlistId: Long,
    val name: String,
    val sortOrder: Int = 0,
    val isHidden: Boolean = false,
    val isLocked: Boolean = false,
)

@Entity(
    tableName = "channels",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ChannelGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["playlistId", "groupId", "channelNumber"]),
        Index(value = ["playlistId", "tvgId"]),
        Index(value = ["playlistId", "name"]),
        Index(value = ["groupId"]),
    ],
)
data class ChannelEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val playlistId: Long,
    val groupId: Long,
    val channelNumber: Int,
    val name: String,
    val streamUrl: String,
    val logoUrl: String? = null,
    val tvgId: String? = null,
    val tvgName: String? = null,
    val tvgShiftMinutes: Int = 0,
    val userAgent: String? = null,
    val referrer: String? = null,
    val headersJson: String? = null,
    val drmType: String? = null,
    val drmLicenseKey: String? = null,
    val manifestType: String? = null,
)

@Entity(
    tableName = "channel_overrides",
    foreignKeys = [
        ForeignKey(
            entity = ChannelEntity::class,
            parentColumns = ["id"],
            childColumns = ["channelId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ChannelOverrideEntity(
    @PrimaryKey
    val channelId: Long,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val isLocked: Boolean = false,
)

@Entity(
    tableName = "watch_history",
    foreignKeys = [
        ForeignKey(
            entity = ChannelEntity::class,
            parentColumns = ["id"],
            childColumns = ["channelId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["playlistId", "lastWatchedAt"]),
    ],
)
data class WatchHistoryEntity(
    @PrimaryKey
    val channelId: Long,
    val playlistId: Long,
    val lastWatchedAt: Long,
)

@Entity(
    tableName = "epg_programs",
    indices = [
        Index(value = ["tvgId", "startEpochMs", "endEpochMs"]),
    ],
)
data class EpgProgramEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val tvgId: String,
    val title: String,
    val description: String? = null,
    val category: String? = null,
    val startEpochMs: Long,
    val endEpochMs: Long,
)
