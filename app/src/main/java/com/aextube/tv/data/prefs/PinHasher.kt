package com.aextube.tv.data.prefs

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Salted SHA-256 helper for 4-digit Parental Control PINs.
 * Format: "<hex-salt>:<hex-sha256(salt + ':' + pin)>"
 */
object PinHasher {

    private val random = SecureRandom()

    fun isValidPinFormat(pin: String): Boolean =
        pin.length == 4 && pin.all { it in '0'..'9' }

    fun hash(pin: String): String {
        val saltBytes = ByteArray(16)
        random.nextBytes(saltBytes)
        val saltHex = bytesToHex(saltBytes)
        val digestHex = sha256Hex("$saltHex:$pin")
        return "$saltHex:$digestHex"
    }

    fun verify(pin: String, storedHash: String): Boolean {
        if (storedHash.isBlank()) return true
        val parts = storedHash.split(':')
        if (parts.size != 2) return false
        val expected = sha256Hex("${parts[0]}:$pin")
        return constantTimeEquals(expected, parts[1])
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytesToHex(digest)
    }

    private fun bytesToHex(bytes: ByteArray): String =
        buildString(bytes.size * 2) {
            bytes.forEach { b ->
                val v = b.toInt() and 0xFF
                append("0123456789abcdef"[v ushr 4])
                append("0123456789abcdef"[v and 0x0F])
            }
        }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].code xor b[i].code)
        }
        return diff == 0
    }
}
