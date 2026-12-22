package com.aextube.tv.data.hub

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Pure JSON parsers for iptv-org public FTA indexes and custom AEXTube catalog.json repos.
 */
object PlaylistHubParser {

    private const val IPTV_ORG_COUNTRIES_BASE = "https://iptv-org.github.io/iptv/countries/"
    private const val IPTV_ORG_CATEGORIES_BASE = "https://iptv-org.github.io/iptv/categories/"
    private const val MAX_CUSTOM_ITEMS = 500

    fun parseIptvOrgCountries(jsonText: String): List<HubPlaylistItem> {
        val arr = runCatching { JSONArray(jsonText) }.getOrNull() ?: return emptyList()
        val result = ArrayList<HubPlaylistItem>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val code = obj.optString("code").trim().uppercase(Locale.ROOT)
            val name = obj.optString("name").trim()
            if (code.length != 2 || name.isEmpty()) continue
            val lower = code.lowercase(Locale.ROOT)
            result.add(
                HubPlaylistItem(
                    id = "country_$lower",
                    name = name,
                    subtitle = "iptv-org • Public Free-to-Air ($code)",
                    url = "$IPTV_ORG_COUNTRIES_BASE$lower.m3u",
                    badge = code,
                    section = HubSection.COUNTRIES,
                ),
            )
        }
        return result.sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    fun parseIptvOrgCategories(jsonText: String): List<HubPlaylistItem> {
        val arr = runCatching { JSONArray(jsonText) }.getOrNull() ?: return emptyList()
        val result = ArrayList<HubPlaylistItem>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim().lowercase(Locale.ROOT)
            val name = obj.optString("name").trim()
            if (id.isEmpty() || name.isEmpty() || id == "xxx") continue
            result.add(
                HubPlaylistItem(
                    id = "cat_$id",
                    name = name,
                    subtitle = "iptv-org • Category ($id.m3u)",
                    url = "$IPTV_ORG_CATEGORIES_BASE$id.m3u",
                    badge = "CAT",
                    section = HubSection.CATEGORIES,
                ),
            )
        }
        return result.sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    /**
     * Parses a custom catalog JSON repo. Supports either:
     * 1) { "name": "My Repo", "playlists": [ { "id": "...", "name": "...", "url": "...", "epgUrl": "...", "badge": "...", "description": "..." } ] }
     * 2) [ { "name": "...", "url": "..." } ]
     */
    fun parseCustomCatalog(repoUrl: String, jsonText: String): CustomHubRepo {
        val trimmed = jsonText.trim()
        if (trimmed.isEmpty()) {
            return CustomHubRepo(url = repoUrl, name = deriveRepoTitle(repoUrl), error = "Empty catalog response")
        }

        val repoName: String
        val array: JSONArray?
        if (trimmed.startsWith("{")) {
            val root = runCatching { JSONObject(trimmed) }.getOrNull()
                ?: return CustomHubRepo(url = repoUrl, name = deriveRepoTitle(repoUrl), error = "Invalid JSON catalog")
            repoName = root.optString("name").trim().ifBlank { deriveRepoTitle(repoUrl) }
            array = root.optJSONArray("playlists") ?: root.optJSONArray("items")
        } else if (trimmed.startsWith("[")) {
            repoName = deriveRepoTitle(repoUrl)
            array = runCatching { JSONArray(trimmed) }.getOrNull()
        } else {
            return CustomHubRepo(url = repoUrl, name = deriveRepoTitle(repoUrl), error = "Catalog must be a JSON object or array")
        }

        if (array == null) {
            return CustomHubRepo(url = repoUrl, name = repoName, error = "Missing 'playlists' array in catalog")
        }

        val cap = minOf(array.length(), MAX_CUSTOM_ITEMS)
        val items = ArrayList<HubPlaylistItem>(cap)
        for (i in 0 until cap) {
            val obj = array.optJSONObject(i) ?: continue
            val name = obj.optString("name").trim()
            val url = obj.optString("url").trim()
            if (name.isEmpty() || !isAllowedHttpUrl(url)) continue
            val epgUrl = obj.optString("epgUrl").trim().takeIf { isAllowedHttpUrl(it) }
            val badge = obj.optString("badge").trim()
                .ifBlank { obj.optString("country").trim() }
                .ifBlank { "REPO" }
                .uppercase(Locale.ROOT)
                .take(6)
            val description = obj.optString("description").trim()
                .ifBlank { obj.optString("category").trim() }
                .ifBlank { repoName }
            val id = obj.optString("id").trim().ifBlank { "custom_${repoUrl.hashCode()}_$i" }

            items.add(
                HubPlaylistItem(
                    id = id,
                    name = name,
                    subtitle = description,
                    url = url,
                    epgUrl = epgUrl,
                    badge = badge,
                    section = HubSection.CUSTOM,
                ),
            )
        }

        return CustomHubRepo(
            url = repoUrl,
            name = repoName,
            items = items,
            error = if (items.isEmpty()) "No valid http/https playlists found in catalog" else null,
        )
    }

    fun isAllowedHttpUrl(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.ROOT)
        return lower.startsWith("https://") || lower.startsWith("http://")
    }

    private fun deriveRepoTitle(url: String): String {
        val cleaned = url.removePrefix("https://").removePrefix("http://")
        val host = cleaned.substringBefore("/")
        val tail = cleaned.substringAfterLast("/").substringBefore("?").removeSuffix(".json")
        return if (tail.isNotBlank() && tail != host) "$host/$tail" else host.ifBlank { "Custom Repo" }
    }
}
