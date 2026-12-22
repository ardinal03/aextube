package com.aextube.tv.data.lan

import java.net.Inet4Address
import java.net.NetworkInterface
import java.security.SecureRandom

object NetworkUtils {

    private const val TOKEN_CHARS = "abcdefghjkmnpqrstuvwxyz23456789"
    private val random = SecureRandom()

    fun generateSessionToken(length: Int = 8): String =
        buildString(length) {
            repeat(length) {
                append(TOKEN_CHARS[random.nextInt(TOKEN_CHARS.length)])
            }
        }

    /**
     * Finds the best active non-loopback LAN IPv4 address (preferring Wi-Fi / Ethernet).
     */
    fun findLanIpv4Address(): String? {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val candidates = mutableListOf<Pair<Int, String>>()

            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                val name = iface.name.lowercase()
                val priority = when {
                    name.startsWith("wlan") || name.startsWith("wifi") -> 0
                    name.startsWith("eth") || name.startsWith("en") -> 1
                    else -> 2
                }
                for (addr in iface.inetAddresses.toList()) {
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        val ip = addr.hostAddress ?: continue
                        if (!ip.startsWith("169.254.")) {
                            candidates += priority to ip
                        }
                    }
                }
            }

            candidates.minByOrNull { it.first }?.second
        } catch (_: Exception) {
            null
        }
    }
}
