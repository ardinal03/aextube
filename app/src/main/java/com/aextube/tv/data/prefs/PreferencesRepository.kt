package com.aextube.tv.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aextube.tv.player.AspectRatioMode
import com.aextube.tv.player.BufferProfile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.aexTubeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aextube_preferences",
)

@Singleton
class PreferencesRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private object Keys {
        val ACTIVE_PLAYLIST_ID = longPreferencesKey("active_playlist_id")
        val LAST_CHANNEL_ID = longPreferencesKey("last_channel_id")
        val PREVIOUS_CHANNEL_ID = longPreferencesKey("previous_channel_id")
        val AUTO_BOOT_ENABLED = booleanPreferencesKey("auto_boot_enabled")
        val AUTO_RESUME_LAST_CHANNEL = booleanPreferencesKey("auto_resume_last_channel")
        val BUFFER_PROFILE = stringPreferencesKey("buffer_profile")
        val DEFAULT_ASPECT_RATIO = stringPreferencesKey("default_aspect_ratio")
        val SLEEP_TIMER_DEFAULT_MINUTES = intPreferencesKey("sleep_timer_default_minutes")
        val PARENTAL_PIN_HASH = stringPreferencesKey("parental_pin_hash")
        val PARENTAL_UNLOCK_MINUTES = intPreferencesKey("parental_unlock_minutes")
        val EPG_REFRESH_INTERVAL_HOURS = intPreferencesKey("epg_refresh_interval_hours")
        val ZAP_DIGIT_TIMEOUT_MS = intPreferencesKey("zap_digit_timeout_ms")
        val CUSTOM_HUB_REPO_URLS = stringSetPreferencesKey("custom_hub_repo_urls")
    }

    val preferencesFlow: Flow<AppPreferences> = context.aexTubeDataStore.data.map { prefs ->
        AppPreferences(
            activePlaylistId = prefs[Keys.ACTIVE_PLAYLIST_ID] ?: -1L,
            lastChannelId = prefs[Keys.LAST_CHANNEL_ID] ?: -1L,
            previousChannelId = prefs[Keys.PREVIOUS_CHANNEL_ID] ?: -1L,
            autoBootEnabled = prefs[Keys.AUTO_BOOT_ENABLED] ?: false,
            autoResumeLastChannel = prefs[Keys.AUTO_RESUME_LAST_CHANNEL] ?: true,
            bufferProfile = BufferProfile.fromName(prefs[Keys.BUFFER_PROFILE]),
            defaultAspectRatio = AspectRatioMode.fromName(prefs[Keys.DEFAULT_ASPECT_RATIO]),
            sleepTimerDefaultMinutes = prefs[Keys.SLEEP_TIMER_DEFAULT_MINUTES] ?: 0,
            parentalPinHash = prefs[Keys.PARENTAL_PIN_HASH] ?: "",
            parentalUnlockMinutes = prefs[Keys.PARENTAL_UNLOCK_MINUTES] ?: 30,
            epgRefreshIntervalHours = prefs[Keys.EPG_REFRESH_INTERVAL_HOURS] ?: 24,
            zapDigitTimeoutMs = prefs[Keys.ZAP_DIGIT_TIMEOUT_MS] ?: 1500,
            customHubRepoUrls = prefs[Keys.CUSTOM_HUB_REPO_URLS]?.sorted().orEmpty(),
        )
    }

    suspend fun getSnapshot(): AppPreferences = preferencesFlow.first()

    suspend fun setActivePlaylistId(playlistId: Long) {
        context.aexTubeDataStore.edit { it[Keys.ACTIVE_PLAYLIST_ID] = playlistId }
    }

    suspend fun recordChannelPlayed(channelId: Long) {
        context.aexTubeDataStore.edit { prefs ->
            val currentLast = prefs[Keys.LAST_CHANNEL_ID] ?: -1L
            if (currentLast != -1L && currentLast != channelId) {
                prefs[Keys.PREVIOUS_CHANNEL_ID] = currentLast
            }
            prefs[Keys.LAST_CHANNEL_ID] = channelId
        }
    }

    suspend fun setAutoBootEnabled(enabled: Boolean) {
        context.aexTubeDataStore.edit { it[Keys.AUTO_BOOT_ENABLED] = enabled }
    }

    suspend fun setAutoResumeLastChannel(enabled: Boolean) {
        context.aexTubeDataStore.edit { it[Keys.AUTO_RESUME_LAST_CHANNEL] = enabled }
    }

    suspend fun setBufferProfile(profile: BufferProfile) {
        context.aexTubeDataStore.edit { it[Keys.BUFFER_PROFILE] = profile.name }
    }

    suspend fun setDefaultAspectRatio(mode: AspectRatioMode) {
        context.aexTubeDataStore.edit { it[Keys.DEFAULT_ASPECT_RATIO] = mode.name }
    }

    suspend fun setSleepTimerDefaultMinutes(minutes: Int) {
        context.aexTubeDataStore.edit { it[Keys.SLEEP_TIMER_DEFAULT_MINUTES] = minutes }
    }

    suspend fun setParentalPinHash(hash: String) {
        context.aexTubeDataStore.edit { it[Keys.PARENTAL_PIN_HASH] = hash }
    }

    suspend fun setAutoRefreshIntervalHours(hours: Int) {
        context.aexTubeDataStore.edit { it[Keys.EPG_REFRESH_INTERVAL_HOURS] = hours }
    }

    suspend fun addCustomHubRepoUrl(url: String) {
        val cleaned = url.trim()
        if (cleaned.isEmpty()) return
        context.aexTubeDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_HUB_REPO_URLS].orEmpty()
            prefs[Keys.CUSTOM_HUB_REPO_URLS] = current + cleaned
        }
    }

    suspend fun removeCustomHubRepoUrl(url: String) {
        context.aexTubeDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_HUB_REPO_URLS].orEmpty()
            prefs[Keys.CUSTOM_HUB_REPO_URLS] = current - url
        }
    }
}
