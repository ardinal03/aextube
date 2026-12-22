package com.aextube.tv

import com.aextube.tv.data.prefs.PinHasher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {

    @Test
    fun validatesFourDigitPinFormat() {
        assertTrue(PinHasher.isValidPinFormat("0000"))
        assertTrue(PinHasher.isValidPinFormat("1234"))
        assertFalse(PinHasher.isValidPinFormat("123"))
        assertFalse(PinHasher.isValidPinFormat("12345"))
        assertFalse(PinHasher.isValidPinFormat("12ab"))
    }

    @Test
    fun hashesWithUniqueSaltAndVerifiesCorrectly() {
        val hash1 = PinHasher.hash("2580")
        val hash2 = PinHasher.hash("2580")
        assertNotEquals(hash1, hash2)
        assertTrue(PinHasher.verify("2580", hash1))
        assertTrue(PinHasher.verify("2580", hash2))
        assertFalse(PinHasher.verify("0000", hash1))
        assertFalse(PinHasher.verify("2581", hash1))
    }

    @Test
    fun handlesMalformedStoredHashSafely() {
        assertFalse(PinHasher.verify("1234", "corrupted-hash-without-colon"))
        assertTrue(PinHasher.verify("1234", ""))
    }
}
