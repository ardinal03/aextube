package com.aextube.tv

import com.aextube.tv.data.parser.ClearKeyConverter
import com.aextube.tv.data.parser.ClearKeyPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClearKeyConverterTest {

    @Test
    fun convertsSingleHexPairToJwkJson() {
        val payload = ClearKeyConverter.parse(
            "00112233445566778899aabbccddeeff:ffeeddccbbaa99887766554433221100",
        )
        assertTrue(payload is ClearKeyPayload.InlineJwk)
        val jwk = (payload as ClearKeyPayload.InlineJwk).jwkJson
        assertTrue(jwk.contains(""""kty":"oct""""))
        assertTrue(jwk.contains(""""kid":"ABEiM0RVZneImaq7zN3u_w""""))
        assertTrue(jwk.contains(""""k":"_-7dzLuqmYh3ZlVEMyIRAA""""))
        assertTrue(jwk.contains(""""type":"temporary""""))
    }

    @Test
    fun convertsMultiKeyHexPairsToJwkJson() {
        val payload = ClearKeyConverter.parse(
            "00112233445566778899aabbccddeeff:ffeeddccbbaa99887766554433221100,11111111111111111111111111111111:22222222222222222222222222222222",
        )
        assertTrue(payload is ClearKeyPayload.InlineJwk)
        val jwk = (payload as ClearKeyPayload.InlineJwk).jwkJson
        assertEquals(2, Regex(""""kty":"oct"""").findAll(jwk).count())
    }

    @Test
    fun passesInlineJwkDirectly() {
        val raw = """{"keys":[{"kty":"oct","k":"abc","kid":"def"}],"type":"temporary"}"""
        val payload = ClearKeyConverter.parse(raw)
        assertEquals(ClearKeyPayload.InlineJwk(raw), payload)
    }

    @Test
    fun parsesRemoteClearKeyLicenseUrlWithPipeHeaders() {
        val payload = ClearKeyConverter.parse("https://keys.example.com/ck|Authorization=Bearer%20xyz")
        assertTrue(payload is ClearKeyPayload.LicenseUrl)
        val remote = payload as ClearKeyPayload.LicenseUrl
        assertEquals("https://keys.example.com/ck", remote.url)
        assertEquals("Bearer xyz", remote.headers["Authorization"])
    }

    @Test
    fun returnsNullOnMalformedInput() {
        assertNull(ClearKeyConverter.parse(""))
        assertNull(ClearKeyConverter.parse("not-a-hex-key"))
        assertNull(ClearKeyConverter.parse("123:456"))
    }
}
