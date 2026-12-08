package com.example.util

import java.net.InetAddress
import java.net.URI

/**
 * Validates custom API endpoint URLs (HTTPS-only, public non-loopback hosts)
 * and formats masked previews for user-entered API keys.
 */
object ApiSecurityValidator {

    private val IPV4_LITERAL = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")

    fun isSafeHttpsEndpoint(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return false
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return false
        }
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.trim()?.lowercase() ?: return false
        if (host.isBlank() || host == "localhost" || host.endsWith(".local")) return false
        if (host == "169.254.169.254" || host == "::1" || host == "[::1]") return false

        if (IPV4_LITERAL.matches(host)) {
            val octets = host.split(".").mapNotNull { it.toIntOrNull() }
            if (octets.size != 4 || octets.any { it !in 0..255 }) return false
            val (a, b) = octets[0] to octets[1]
            if (a == 0 || a == 10 || a == 127) return false
            if (a == 169 && b == 254) return false
            if (a == 172 && b in 16..31) return false
            if (a == 192 && b == 168) return false
        } else {
            // Best-effort check if numeric IP literal in brackets
            if (host.startsWith("[")) {
                val addr = runCatching { InetAddress.getByName(host) }.getOrNull()
                if (addr != null && (addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress)) {
                    return false
                }
            }
        }
        return true
    }

    fun normalizeBaseUrl(rawUrl: String, fallback: String): String {
        val trimmed = rawUrl.trim().trimEnd('/')
        return trimmed.ifBlank { fallback }
    }

    fun maskApiKey(apiKey: String): String {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.length <= 8) return "••••••••"
        return "${trimmed.take(4)}••••${trimmed.takeLast(4)}"
    }
}
