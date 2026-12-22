package com.aextube.tv

import com.aextube.tv.data.parser.BoundedInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream

class BoundedInputStreamTest {

    @Test
    fun readsWithinLimitSuccessfully() {
        val data = "Hello AEXTube".toByteArray()
        val bounded = BoundedInputStream(ByteArrayInputStream(data), maxBytes = data.size.toLong())
        val read = bounded.readBytes()
        assertEquals("Hello AEXTube", String(read))
    }

    @Test
    fun throwsPayloadTooLargeWhenExceedingLimit() {
        val data = ByteArray(1024) { 1 }
        val bounded = BoundedInputStream(ByteArrayInputStream(data), maxBytes = 512L)
        assertThrows(BoundedInputStream.PayloadTooLargeException::class.java) {
            bounded.readBytes()
        }
    }
}
