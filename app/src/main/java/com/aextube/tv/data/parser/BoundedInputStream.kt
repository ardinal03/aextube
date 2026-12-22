package com.aextube.tv.data.parser

import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream

/**
 * Wraps an [InputStream] and aborts with [PayloadTooLargeException] if more than [maxBytes] are read.
 * Protects 1GB legacy STBs from accidental multi-gigabyte downloads when a user enters a wrong URL.
 */
class BoundedInputStream(
    delegate: InputStream,
    private val maxBytes: Long,
) : FilterInputStream(delegate) {

    class PayloadTooLargeException(val maxBytes: Long) :
        IOException("File exceeds maximum allowed size (${maxBytes / (1024 * 1024)} MB)")

    private var bytesRead: Long = 0L

    override fun read(): Int {
        val b = super.read()
        if (b != -1) {
            bytesRead++
            if (bytesRead > maxBytes) throw PayloadTooLargeException(maxBytes)
        }
        return b
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val count = super.read(b, off, len)
        if (count > 0) {
            bytesRead += count
            if (bytesRead > maxBytes) throw PayloadTooLargeException(maxBytes)
        }
        return count
    }
}
