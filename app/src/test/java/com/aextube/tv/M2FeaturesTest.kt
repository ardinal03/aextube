package com.aextube.tv

import com.aextube.tv.data.lan.LanUploadServer
import com.aextube.tv.data.lan.NetworkUtils
import com.aextube.tv.data.repository.ChannelHealthScanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class M2FeaturesTest {

    @Test
    fun healthScanner_classifiesHttpCodesCorrectly() {
        assertTrue(ChannelHealthScanner.isStatusConsideredAlive(200))
        assertTrue(ChannelHealthScanner.isStatusConsideredAlive(206))
        assertTrue(ChannelHealthScanner.isStatusConsideredAlive(302))
        assertFalse(ChannelHealthScanner.isStatusConsideredAlive(401))
        assertFalse(ChannelHealthScanner.isStatusConsideredAlive(403))
        assertFalse(ChannelHealthScanner.isStatusConsideredAlive(404))
        assertFalse(ChannelHealthScanner.isStatusConsideredAlive(500))
    }

    @Test
    fun networkUtils_generatesAlphanumericSessionToken() {
        val token = NetworkUtils.generateSessionToken(8)
        assertEquals(8, token.length)
        assertTrue(token.all { it in 'a'..'z' || it in '0'..'9' })
    }

    @Test
    fun lanUploadServer_embedsTokenInSelfContainedHtml() {
        val html = LanUploadServer.buildUploadHtml("abc12345")
        assertTrue(html.contains("abc12345"))
        assertTrue(html.contains("uploadFile('m3u')"))
        assertTrue(html.contains("uploadFile('epg')"))
        assertTrue(html.contains("/import/url"))
        assertFalse(html.contains("https://cdn."))
    }
}
