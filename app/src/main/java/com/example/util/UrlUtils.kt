package com.example.util

import com.example.model.SearchEngine
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlin.math.abs

object UrlUtils {
    const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private val domainPattern =
        Regex("^(?:localhost|(?:[a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}|(?:\\d{1,3}\\.){3}\\d{1,3})(?::\\d+)?(?:/.*)?$")

    fun isHomePage(url: String?): Boolean =
        url.isNullOrBlank() || url.equals("about:blank", ignoreCase = true)

    fun isSecureUrl(url: String?): Boolean =
        url != null && url.startsWith("https://", ignoreCase = true)

    fun resolveInputToUrl(rawInput: String, searchEngine: SearchEngine): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.equals("about:blank", ignoreCase = true)) return ""

        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed
        }

        if (!trimmed.contains(' ') && domainPattern.matches(trimmed)) {
            return "https://$trimmed"
        }

        val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
        return searchEngine.searchUrlTemplate.replace("%s", encoded)
    }

    fun extractDisplayHost(url: String): String {
        if (isHomePage(url)) return ""
        return try {
            val host = URI(url).host.orEmpty()
            if (host.startsWith("www.", ignoreCase = true)) {
                host.substring(4)
            } else {
                host.ifBlank { url }
            }
        } catch (_: Exception) {
            url
        }
    }

    fun colorIndexForKey(key: String, paletteSize: Int): Int {
        if (paletteSize <= 0) return 0
        return abs(key.lowercase().hashCode()) % paletteSize
    }
}
