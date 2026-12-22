package com.aextube.tv.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        PlaylistEntity::class,
        ChannelGroupEntity::class,
        ChannelEntity::class,
        ChannelOverrideEntity::class,
        WatchHistoryEntity::class,
        EpgProgramEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AexTubeDatabase : RoomDatabase() {
    abstract fun playlistDao(): PlaylistDao
    abstract fun channelDao(): ChannelDao
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun epgDao(): EpgDao

    companion object {
        const val DATABASE_NAME = "aextube.db"
    }
}
