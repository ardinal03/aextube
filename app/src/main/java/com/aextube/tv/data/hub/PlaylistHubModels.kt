package com.aextube.tv.data.hub

enum class HubSection {
    FEATURED,
    COUNTRIES,
    CATEGORIES,
    CUSTOM,
}

data class HubPlaylistItem(
    val id: String,
    val name: String,
    val subtitle: String,
    val url: String,
    val epgUrl: String? = null,
    val badge: String = "FTA",
    val section: HubSection = HubSection.FEATURED,
)

data class CustomHubRepo(
    val url: String,
    val name: String,
    val items: List<HubPlaylistItem> = emptyList(),
    val error: String? = null,
)
