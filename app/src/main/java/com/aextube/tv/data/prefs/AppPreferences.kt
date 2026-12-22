package com.aextube.tv.data.prefs

import com.aextube.tv.player.AspectRatioMode
import com.aextube.tv.player.BufferProfile

data class AppPreferences(
    val activePlaylistId: Long = -1L,
    val lastChannelId: Long = -1L,
    val previousChannelId: Long = -1L,
    val autoBootEnabled: Boolean = false,
    val autoResumeLastChannel: Boolean = true,
    val bufferProfile: BufferProfile = BufferProfile.BALANCED,
    val defaultAspectRatio: AspectRatioMode = AspectRatioMode.FIT,
    val sleepTimerDefaultMinutes: Int = 0,
    val parentalPinHash: String = "",
    val parentalUnlockMinutes: Int = 30,
    val epgRefreshIntervalHours: Int = 24,
    val zapDigitTimeoutMs: Int = 1500,
    val customHubRepoUrls: List<String> = emptyList(),
)
