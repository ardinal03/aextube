package com.aextube.tv.data.hub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistHubParserTest {

    @Test
    fun `parses iptv-org countries JSON and sorts alphabetically`() {
        val json = """
            [
              {"name": "Japan", "code": "JP", "flag": "🇯🇵"},
              {"name": "Indonesia", "code": "id", "flag": "🇮🇩"},
              {"name": "Invalid", "code": "INVALID"}
            ]
        """.trimIndent()

        val items = PlaylistHubParser.parseIptvOrgCountries(json)
        assertEquals(2, items.size)
        assertEquals("Indonesia", items[0].name)
        assertEquals("ID", items[0].badge)
        assertEquals("https://iptv-org.github.io/iptv/countries/id.m3u", items[0].url)
        assertEquals("Japan", items[1].name)
        assertEquals("JP", items[1].badge)
    }

    @Test
    fun `parses iptv-org categories JSON and excludes adult category`() {
        val json = """
            [
              {"id": "sports", "name": "Sports"},
              {"id": "xxx", "name": "Adult"},
              {"id": "kids", "name": "Kids"}
            ]
        """.trimIndent()

        val items = PlaylistHubParser.parseIptvOrgCategories(json)
        assertEquals(2, items.size)
        assertEquals("Kids", items[0].name)
        assertEquals("https://iptv-org.github.io/iptv/categories/kids.m3u", items[0].url)
        assertEquals("Sports", items[1].name)
    }

    @Test
    fun `parses custom object catalog JSON and filters unsafe URL schemes`() {
        val json = """
            {
              "name": "AEX Community Hub",
              "playlists": [
                {
                  "id": "id-fta",
                  "name": "Indonesia FTA",
                  "description": "Public Indonesian channels",
                  "country": "id",
                  "url": "https://example.com/id.m3u8",
                  "epgUrl": "https://example.com/id.xml.gz"
                },
                {
                  "id": "bad-scheme",
                  "name": "Local Exploit",
                  "url": "file:///etc/passwd"
                }
              ]
            }
        """.trimIndent()

        val repo = PlaylistHubParser.parseCustomCatalog("https://example.com/catalog.json", json)
        assertNull(repo.error)
        assertEquals("AEX Community Hub", repo.name)
        assertEquals(1, repo.items.size)
        assertEquals("Indonesia FTA", repo.items[0].name)
        assertEquals("ID", repo.items[0].badge)
        assertEquals("https://example.com/id.xml.gz", repo.items[0].epgUrl)
    }

    @Test
    fun `parses plain JSON array custom catalog`() {
        val json = """
            [
              {"name": "News Pack", "url": "http://example.org/news.m3u", "badge": "NEWS"}
            ]
        """.trimIndent()

        val repo = PlaylistHubParser.parseCustomCatalog("https://myrepo.dev/tv.json", json)
        assertNull(repo.error)
        assertEquals(1, repo.items.size)
        assertEquals("NEWS", repo.items[0].badge)
    }

    @Test
    fun `handles malformed custom catalog safely`() {
        val repo = PlaylistHubParser.parseCustomCatalog("https://broken.dev/bad.json", "not-json")
        assertNotNull(repo.error)
        assertTrue(repo.items.isEmpty())
    }
}
