package com.aextube.tv.app.di

import android.content.Context
import androidx.room.Room
import com.aextube.tv.data.db.AexTubeDatabase
import com.aextube.tv.data.db.ChannelDao
import com.aextube.tv.data.db.EpgDao
import com.aextube.tv.data.db.PlaylistDao
import com.aextube.tv.data.db.WatchHistoryDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AexTubeDatabase =
        Room.databaseBuilder(
            context,
            AexTubeDatabase::class.java,
            AexTubeDatabase.DATABASE_NAME,
        ).build()

    @Provides
    fun providePlaylistDao(db: AexTubeDatabase): PlaylistDao = db.playlistDao()

    @Provides
    fun provideChannelDao(db: AexTubeDatabase): ChannelDao = db.channelDao()

    @Provides
    fun provideWatchHistoryDao(db: AexTubeDatabase): WatchHistoryDao = db.watchHistoryDao()

    @Provides
    fun provideEpgDao(db: AexTubeDatabase): EpgDao = db.epgDao()

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient =
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(4, 60, TimeUnit.SECONDS))
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
}
