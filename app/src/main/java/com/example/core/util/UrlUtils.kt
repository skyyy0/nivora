package com.example.core.util

import com.example.core.model.BookmarkItem
import com.example.core.model.SearchEngine
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID

object UrlUtils {

    /** Menentukan apakah input omnibox berupa URL atau kata kunci pencarian. */
    fun resolveInputToUrl(
        input: String,
        activeEngine: SearchEngine
    ): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""

        val lower = trimmed.lowercase(Locale.US)
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return trimmed
        }
        if (lower.startsWith("about:") || lower.startsWith("view-source:")) {
            return trimmed
        }

        val looksLikeUrl = !trimmed.contains(' ') && (
            trimmed.contains('.') ||
                lower == "localhost" ||
                lower.startsWith("localhost:")
            )
        return if (looksLikeUrl) {
            "https://$trimmed"
        } else {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            activeEngine.urlTemplate.replace("%s", encoded)
        }
    }

    /** Mengekstrak nama host/domain bersih dari URL. */
    fun extractDomain(url: String): String {
        if (url.isBlank()) return ""
        return try {
            val uri = URI(url)
            (uri.host ?: "").lowercase(Locale.US).removePrefix("www.")
        } catch (_: Exception) {
            url.substringAfter("://", url)
                .substringBefore("/")
                .substringBefore("?")
                .substringBefore(":")
                .lowercase(Locale.US)
                .removePrefix("www.")
        }
    }

    /** Memvalidasi template URL mesin pencari (wajib mengandung `%s`). */
    fun isValidEngineTemplate(template: String): Boolean {
        val trimmed = template.trim()
        if (!trimmed.contains("%s")) return false
        return trimmed.startsWith("https://") || trimmed.startsWith("http://")
    }

    /** Mengekstrak kueri pencarian bila URL adalah halaman hasil mesin pencari. */
    fun extractSearchQuery(url: String): String? {
        if (url.isBlank()) return null
        return try {
            val uri = URI(url)
            val host = uri.host?.lowercase(Locale.US).orEmpty()
            val query = uri.rawQuery ?: return null
            val params = query.split("&").mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx <= 0) null
                else pair.substring(0, idx) to URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
            }.toMap()
            when {
                host.contains("google.") && !params["q"].isNullOrBlank() -> params["q"]
                host.contains("youtube.") && !params["search_query"].isNullOrBlank() -> params["search_query"]
                host.contains("duckduckgo.") && !params["q"].isNullOrBlank() -> params["q"]
                host.contains("bing.") && !params["q"].isNullOrBlank() -> params["q"]
                !params["q"].isNullOrBlank() -> params["q"]
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Mem-parse berkas ekspor bookmark Chrome berformat HTML. */
    fun parseChromeBookmarksHtml(html: String): Pair<List<BookmarkItem>, Int> {
        val regex = Regex(
            pattern = "<A\\s+[^>]*HREF=\"([^\"]+)\"[^>]*>(.*?)</A>",
            options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val imported = mutableListOf<BookmarkItem>()
        var failed = 0
        val now = System.currentTimeMillis()
        for (match in regex.findAll(html)) {
            val href = match.groupValues[1].trim()
            val rawTitle = match.groupValues[2].replace(Regex("<[^>]+>"), "").trim()
            val title = decodeBasicHtmlEntities(rawTitle).ifBlank { extractDomain(href).ifBlank { href } }
            if (href.startsWith("http://") || href.startsWith("https://")) {
                imported.add(
                    BookmarkItem(
                        id = "bm_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                        url = href.take(2048),
                        title = title.take(300),
                        createdAt = now,
                        updatedAt = now
                    )
                )
            } else {
                failed += 1
            }
        }
        return imported to failed
    }

    private fun decodeBasicHtmlEntities(input: String): String =
        input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")

    /** Memformat ukuran byte ke representasi ringkas. */
    fun formatBytes(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    }

    /** Membandingkan versi semver sederhana `1.0.0` vs `1.1.0`. */
    fun isNewerVersion(candidate: String, current: String): Boolean {
        val cParts = candidate.removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }
        val curParts = current.removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(cParts.size, curParts.size)
        for (i in 0 until maxLen) {
            val c = cParts.getOrElse(i) { 0 }
            val cur = curParts.getOrElse(i) { 0 }
            if (c != cur) return c > cur
        }
        return false
    }
}
