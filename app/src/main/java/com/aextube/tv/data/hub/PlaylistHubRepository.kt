package com.aextube.tv.data.hub

import com.aextube.tv.data.parser.BoundedInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hybrid Playlist Hub repository:
 * - Instant built-in curated iptv-org FTA packs (zero pre-installed bloat in Room DB)
 * - Live remote sync of iptv-org countries & categories (cached in memory per session)
 * - Custom user-added JSON catalog repos (AEXDeck registry style)
 */
@Singleton
class PlaylistHubRepository @Inject constructor(
    private val okHttpClient: OkHttpClient,
) {
    @Volatile
    private var cachedCountries: List<HubPlaylistItem>? = null

    @Volatile
    private var cachedCategories: List<HubPlaylistItem>? = null

    fun getFeaturedPacks(): List<HubPlaylistItem> = FEATURED_PACKS

    fun getFallbackCountries(): List<HubPlaylistItem> = cachedCountries ?: FALLBACK_COUNTRIES

    fun getFallbackCategories(): List<HubPlaylistItem> = cachedCategories ?: FALLBACK_CATEGORIES

    suspend fun fetchCountries(forceRefresh: Boolean = false): List<HubPlaylistItem> {
        if (!forceRefresh) {
            cachedCountries?.let { return it }
        }
        val body = fetchJson(IPTV_ORG_COUNTRIES_API) ?: return FALLBACK_COUNTRIES
        val parsed = PlaylistHubParser.parseIptvOrgCountries(body)
        return if (parsed.isNotEmpty()) {
            cachedCountries = parsed
            parsed
        } else {
            FALLBACK_COUNTRIES
        }
    }

    suspend fun fetchCategories(forceRefresh: Boolean = false): List<HubPlaylistItem> {
        if (!forceRefresh) {
            cachedCategories?.let { return it }
        }
        val body = fetchJson(IPTV_ORG_CATEGORIES_API) ?: return FALLBACK_CATEGORIES
        val parsed = PlaylistHubParser.parseIptvOrgCategories(body)
        return if (parsed.isNotEmpty()) {
            cachedCategories = parsed
            parsed
        } else {
            FALLBACK_CATEGORIES
        }
    }

    suspend fun fetchCustomCatalog(repoUrl: String): CustomHubRepo {
        val normalized = repoUrl.trim()
        if (!PlaylistHubParser.isAllowedHttpUrl(normalized)) {
            return CustomHubRepo(
                url = normalized,
                name = "Invalid URL",
                error = "Catalog URL must start with http:// or https://",
            )
        }
        val body = fetchJson(normalized)
            ?: return CustomHubRepo(
                url = normalized,
                name = normalized.removePrefix("https://").removePrefix("http://").substringBefore("/"),
                error = "Unable to download catalog JSON",
            )
        return PlaylistHubParser.parseCustomCatalog(normalized, body)
    }

    private val catalogClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .callTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private suspend fun fetchJson(url: String): String? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "AEXTube/1.0")
            .header("Accept", "application/json, text/plain;q=0.9")
            .build()
        runCatching {
            catalogClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val stream = response.body?.byteStream() ?: return@use null
                BoundedInputStream(stream, MAX_CATALOG_BYTES).bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
        }.getOrNull()
    }

    companion object {
        private const val MAX_CATALOG_BYTES = 2L * 1024L * 1024L // 2 MB cap for 1GB STB safety
        private const val IPTV_ORG_COUNTRIES_API = "https://iptv-org.github.io/api/countries.json"
        private const val IPTV_ORG_CATEGORIES_API = "https://iptv-org.github.io/api/categories.json"

        private val FEATURED_PACKS = listOf(
            HubPlaylistItem(
                id = "feat_id",
                name = "Indonesia Live TV",
                subtitle = "National & regional FTA channels (iptv-org)",
                url = "https://iptv-org.github.io/iptv/countries/id.m3u",
                badge = "ID",
                section = HubSection.FEATURED,
            ),
            HubPlaylistItem(
                id = "feat_my",
                name = "Malaysia Live TV",
                subtitle = "Public FTA channels from Malaysia (iptv-org)",
                url = "https://iptv-org.github.io/iptv/countries/my.m3u",
                badge = "MY",
                section = HubSection.FEATURED,
            ),
            HubPlaylistItem(
                id = "feat_sg",
                name = "Singapore Live TV",
                subtitle = "Public FTA channels from Singapore (iptv-org)",
                url = "https://iptv-org.github.io/iptv/countries/sg.m3u",
                badge = "SG",
                section = HubSection.FEATURED,
            ),
            HubPlaylistItem(
                id = "feat_news",
                name = "World News",
                subtitle = "24/7 international news streams (iptv-org)",
                url = "https://iptv-org.github.io/iptv/categories/news.m3u",
                badge = "NEWS",
                section = HubSection.FEATURED,
            ),
            HubPlaylistItem(
                id = "feat_movies",
                name = "Movies & Cinema",
                subtitle = "Free public movie channels (iptv-org)",
                url = "https://iptv-org.github.io/iptv/categories/movies.m3u",
                badge = "FILM",
                section = HubSection.FEATURED,
            ),
            HubPlaylistItem(
                id = "feat_kids",
                name = "Kids & Family",
                subtitle = "Family & cartoon FTA channels (iptv-org)",
                url = "https://iptv-org.github.io/iptv/categories/kids.m3u",
                badge = "KIDS",
                section = HubSection.FEATURED,
            ),
            HubPlaylistItem(
                id = "feat_sports",
                name = "Sports FTA",
                subtitle = "Public sports & highlights channels (iptv-org)",
                url = "https://iptv-org.github.io/iptv/categories/sports.m3u",
                badge = "SPORT",
                section = HubSection.FEATURED,
            ),
            HubPlaylistItem(
                id = "feat_music",
                name = "Music TV",
                subtitle = "Live music video channels (iptv-org)",
                url = "https://iptv-org.github.io/iptv/categories/music.m3u",
                badge = "MUSIC",
                section = HubSection.FEATURED,
            ),
            HubPlaylistItem(
                id = "feat_doc",
                name = "Documentary",
                subtitle = "Science, nature & culture FTA (iptv-org)",
                url = "https://iptv-org.github.io/iptv/categories/documentary.m3u",
                badge = "DOC",
                section = HubSection.FEATURED,
            ),
            HubPlaylistItem(
                id = "feat_jp",
                name = "Japan Live TV",
                subtitle = "Public FTA channels from Japan (iptv-org)",
                url = "https://iptv-org.github.io/iptv/countries/jp.m3u",
                badge = "JP",
                section = HubSection.FEATURED,
            ),
            HubPlaylistItem(
                id = "feat_kr",
                name = "South Korea Live TV",
                subtitle = "Public FTA channels from Korea (iptv-org)",
                url = "https://iptv-org.github.io/iptv/countries/kr.m3u",
                badge = "KR",
                section = HubSection.FEATURED,
            ),
            HubPlaylistItem(
                id = "feat_us",
                name = "United States FTA",
                subtitle = "Public US news & entertainment (iptv-org)",
                url = "https://iptv-org.github.io/iptv/countries/us.m3u",
                badge = "US",
                section = HubSection.FEATURED,
            ),
        )

        private val FALLBACK_COUNTRIES = listOf(
            "ID" to "Indonesia",
            "MY" to "Malaysia",
            "SG" to "Singapore",
            "TH" to "Thailand",
            "PH" to "Philippines",
            "VN" to "Vietnam",
            "JP" to "Japan",
            "KR" to "South Korea",
            "AU" to "Australia",
            "GB" to "United Kingdom",
            "US" to "United States",
            "DE" to "Germany",
            "FR" to "France",
            "SA" to "Saudi Arabia",
            "TR" to "Turkey",
            "IN" to "India",
        ).map { (code, name) ->
            val lower = code.lowercase()
            HubPlaylistItem(
                id = "country_$lower",
                name = name,
                subtitle = "iptv-org • Public Free-to-Air ($code)",
                url = "https://iptv-org.github.io/iptv/countries/$lower.m3u",
                badge = code,
                section = HubSection.COUNTRIES,
            )
        }

        private val FALLBACK_CATEGORIES = listOf(
            "news" to "News",
            "entertainment" to "Entertainment",
            "movies" to "Movies",
            "kids" to "Kids",
            "sports" to "Sports",
            "music" to "Music",
            "documentary" to "Documentary",
            "education" to "Education",
            "science" to "Science",
            "lifestyle" to "Lifestyle",
            "religious" to "Religious",
            "travel" to "Travel",
            "animation" to "Animation",
            "comedy" to "Comedy",
            "cooking" to "Cooking",
            "general" to "General",
        ).map { (id, name) ->
            HubPlaylistItem(
                id = "cat_$id",
                name = name,
                subtitle = "iptv-org • Category ($id.m3u)",
                url = "https://iptv-org.github.io/iptv/categories/$id.m3u",
                badge = "CAT",
                section = HubSection.CATEGORIES,
            )
        }
    }
}
