package com.example.core.util

import com.example.core.model.ConflictResolution
import com.example.core.model.CookieConflict
import com.example.core.model.CookieDiff
import com.example.core.model.CookieItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Hasil parsing dan normalisasi input cookie mentah tanpa logging nilai sensitif. */
data class CookieNormalizationResult(
    val normalized: List<CookieItem>,
    val expiredDropped: List<CookieItem>,
    val duplicateNotes: List<String>,
    val invalidLineCount: Int
)

/**
 * Satu-satunya parser dan normalizer cookie resmi di Nivora.
 * Tidak pernah menulis nilai cookie ke log.
 */
object CookieNormalizer {

    private val dateFormats = listOf(
        "EEE, dd MMM yyyy HH:mm:ss zzz",
        "EEE, dd-MMM-yyyy HH:mm:ss zzz",
        "EEE, dd-MMM-yy HH:mm:ss zzz",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd HH:mm:ss"
    )

    /** Mengurai teks cookie mentah (format header `a=1; b=2` atau per baris / Set-Cookie). */
    fun parseAndNormalize(
        rawInput: String,
        domain: String,
        nowMillis: Long = System.currentTimeMillis()
    ): CookieNormalizationResult {
        val cleanDomain = domain.trim().lowercase(Locale.US).removePrefix("www.")
        val normalizedMap = LinkedHashMap<Pair<String, String>, CookieItem>()
        val expiredDropped = mutableListOf<CookieItem>()
        val duplicateNotes = mutableListOf<String>()
        var invalidLines = 0

        val candidateRecords = splitCandidateRecords(rawInput)
        for (record in candidateRecords) {
            val parsed = parseSingleRecord(record, cleanDomain)
            if (parsed == null) {
                invalidLines += 1
                continue
            }

            if (parsed.expiresAt != null && parsed.expiresAt <= nowMillis) {
                expiredDropped.add(parsed)
                continue
            }

            val key = parsed.name to parsed.path
            if (normalizedMap.containsKey(key)) {
                duplicateNotes.add("Duplikat '${parsed.name}' pada path '${parsed.path}' (nilai terakhir dipakai)")
            }
            normalizedMap[key] = parsed
        }

        return CookieNormalizationResult(
            normalized = normalizedMap.values.toList(),
            expiredDropped = expiredDropped,
            duplicateNotes = duplicateNotes,
            invalidLineCount = invalidLines
        )
    }

    private fun splitCandidateRecords(rawInput: String): List<String> {
        val records = mutableListOf<String>()
        val lines = rawInput.split("\r\n", "\n", "\r")
        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) continue

            val strippedHeader = if (line.startsWith("Cookie:", ignoreCase = true)) {
                line.substringAfter(":").trim()
            } else if (line.startsWith("Set-Cookie:", ignoreCase = true)) {
                // Satu baris Set-Cookie utuh berisi atribut
                records.add(line.substringAfter(":").trim())
                continue
            } else {
                line
            }

            // Cek apakah baris adalah Netscape tab-separated (domain, flag, path, secure, exp, name, value)
            if (strippedHeader.contains('\t')) {
                val cols = strippedHeader.split('\t')
                if (cols.size >= 7) {
                    val path = cols[2].trim().ifEmpty { "/" }
                    val secure = cols[3].trim().equals("TRUE", ignoreCase = true)
                    val expSec = cols[4].trim().toLongOrNull() ?: 0L
                    val name = cols[5].trim()
                    val value = cols[6].trim()
                    val builder = StringBuilder("$name=$value; Path=$path")
                    if (secure) builder.append("; Secure")
                    if (expSec > 0L) builder.append("; ExpiresEpoch=${expSec * 1000L}")
                    records.add(builder.toString())
                    continue
                }
            }

            val segments = strippedHeader.split(';').map { it.trim() }.filter { it.isNotEmpty() }
            if (segments.isEmpty()) continue

            val hasAttributes = segments.drop(1).any { isKnownAttribute(it) }
            if (hasAttributes) {
                records.add(segments.joinToString("; "))
            } else {
                for (segment in segments) {
                    if (segment.contains('=')) {
                        records.add(segment)
                    } else {
                        invalidLinesMarker(records, segment)
                    }
                }
            }
        }
        return records
    }

    private fun invalidLinesMarker(records: MutableList<String>, segment: String) {
        if (segment.isNotBlank()) {
            records.add(segment)
        }
    }

    private fun isKnownAttribute(segment: String): Boolean {
        val attrName = segment.substringBefore('=').trim().lowercase(Locale.US)
        return attrName in setOf(
            "path",
            "domain",
            "secure",
            "httponly",
            "samesite",
            "expires",
            "max-age",
            "expiresepoch"
        )
    }

    private fun parseSingleRecord(record: String, defaultDomain: String): CookieItem? {
        val parts = record.split(';').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null

        val pair = parts.first()
        val eqIndex = pair.indexOf('=')
        if (eqIndex <= 0) return null

        val name = pair.substring(0, eqIndex).trim()
        if (name.isEmpty()) return null

        val rawValue = pair.substring(eqIndex + 1).trim()
        val cleanValue = stripWrappingQuotes(rawValue)

        var path = "/"
        var domain = defaultDomain
        var secure = false
        var httpOnly = false
        var sameSite = "Lax"
        var expiresAt: Long? = null

        for (attr in parts.drop(1)) {
            val idx = attr.indexOf('=')
            val key = if (idx >= 0) attr.substring(0, idx).trim().lowercase(Locale.US) else attr.lowercase(Locale.US)
            val value = if (idx >= 0) stripWrappingQuotes(attr.substring(idx + 1).trim()) else ""

            when (key) {
                "path" -> if (value.startsWith("/")) path = value else if (value.isNotEmpty()) path = "/$value"
                "domain" -> if (value.isNotEmpty()) domain = value.lowercase(Locale.US).removePrefix(".")
                "secure" -> secure = true
                "httponly" -> httpOnly = true
                "samesite" -> sameSite = normalizeSameSite(value)
                "expires" -> expiresAt = parseExpiryDate(value)
                "expiresepoch" -> expiresAt = value.toLongOrNull()
                "max-age" -> {
                    val seconds = value.toLongOrNull()
                    if (seconds != null) {
                        expiresAt = System.currentTimeMillis() + (seconds * 1000L)
                    }
                }
            }
        }

        return CookieItem(
            domain = domain,
            name = name,
            value = cleanValue,
            path = path,
            secure = secure,
            httpOnly = httpOnly,
            sameSite = sameSite,
            expiresAt = expiresAt,
            source = "paste"
        )
    }

    /** Menghapus tanda kutip pembungkus hanya bila sepasang (misal `"abc"` -> `abc`). */
    fun stripWrappingQuotes(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.length >= 2) {
            val first = trimmed.first()
            val last = trimmed.last()
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                return trimmed.substring(1, trimmed.length - 1).trim()
            }
        }
        return trimmed
    }

    /** Menormalisasi nilai SameSite menjadi `Strict`, `Lax`, atau `None`. */
    fun normalizeSameSite(raw: String): String = when (raw.trim().lowercase(Locale.US)) {
        "strict" -> "Strict"
        "none" -> "None"
        else -> "Lax"
    }

    /** Mem-parse string tanggal cookie (RFC1123/ISO8601) menjadi epoch millis. */
    fun parseExpiryDate(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        for (pattern in dateFormats) {
            val parser = SimpleDateFormat(pattern, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("GMT")
                isLenient = true
            }
            try {
                val date = parser.parse(trimmed)
                if (date != null) return date.time
            } catch (_: Exception) {
                continue
            }
        }
        return null
    }

    /** Menghitung pratinjau diff dan mendeteksi bentrok nama sama dengan path berbeda. */
    fun buildDiff(
        existingCookies: List<CookieItem>,
        incomingResult: CookieNormalizationResult,
        replaceMode: Boolean = false
    ): CookieDiff {
        val toAdd = mutableListOf<CookieItem>()
        val toReplace = mutableListOf<Pair<CookieItem, CookieItem>>()
        val conflicts = mutableListOf<CookieConflict>()

        val incomingKeys = incomingResult.normalized.map { it.key }.toSet()

        for (incoming in incomingResult.normalized) {
            val exactMatch = existingCookies.firstOrNull { it.name == incoming.name && it.path == incoming.path }
            if (exactMatch != null) {
                toReplace.add(exactMatch to incoming)
            } else {
                val sameNameDiffPath = existingCookies.firstOrNull {
                    it.name == incoming.name && it.path != incoming.path
                }
                if (sameNameDiffPath != null) {
                    conflicts.add(
                        CookieConflict(
                            incoming = incoming,
                            existing = sameNameDiffPath,
                            resolution = null
                        )
                    )
                } else {
                    toAdd.add(incoming)
                }
            }
        }

        val toRemove = if (replaceMode) {
            existingCookies.filter { existing -> existing.key !in incomingKeys }
        } else {
            emptyList()
        }

        val sessionCount = incomingResult.normalized.count { it.isSession }

        return CookieDiff(
            toAdd = toAdd,
            toReplace = toReplace,
            toRemove = toRemove,
            conflicts = conflicts,
            expiredDropped = incomingResult.expiredDropped,
            duplicateNotes = incomingResult.duplicateNotes,
            sessionCount = sessionCount
        )
    }

    /** Menyusun header Set-Cookie valid untuk WebView CookieManager. */
    fun toSetCookieHeader(cookie: CookieItem): String {
        val builder = StringBuilder()
        builder.append("${cookie.name}=${cookie.value}")
        builder.append("; Path=${cookie.path.ifBlank { "/" }}")
        if (cookie.secure) builder.append("; Secure")
        if (cookie.httpOnly) builder.append("; HttpOnly")
        builder.append("; SameSite=${normalizeSameSite(cookie.sameSite)}")
        val exp = cookie.expiresAt
        if (exp != null) {
            val formatter = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("GMT")
            }
            builder.append("; Expires=${formatter.format(Date(exp))}")
        }
        return builder.toString()
    }

    /** Menentukan daftar cookie akhir yang harus diterapkan berdasarkan resolusi konflik. */
    fun resolveCookiesToApply(diff: CookieDiff): Pair<List<CookieItem>, List<CookieItem>> {
        val toWrite = mutableListOf<CookieItem>()
        val toDelete = mutableListOf<CookieItem>()
        toDelete.addAll(diff.toRemove)
        toWrite.addAll(diff.toAdd)
        toWrite.addAll(diff.toReplace.map { it.second })

        for (conflict in diff.conflicts) {
            when (conflict.resolution) {
                ConflictResolution.REPLACE -> {
                    toDelete.add(conflict.existing)
                    toWrite.add(conflict.incoming)
                }
                ConflictResolution.KEEP_SEPARATE -> {
                    toWrite.add(conflict.incoming)
                }
                ConflictResolution.CANCEL, null -> Unit
            }
        }
        return toWrite to toDelete
    }

    /** Mengekspor cookie situs menjadi format teks aman atas permintaan eksplisit pengguna. */
    fun exportAsNetscapeText(domain: String, cookies: List<CookieItem>): String {
        val sb = StringBuilder()
        sb.appendLine("# Netscape HTTP Cookie File — Diekspor dari Nivora Browser ($domain)")
        sb.appendLine("# PERINGATAN: Berkas ini memuat kredensial sesi aktif.")
        for (c in cookies) {
            val expSec = c.expiresAt?.div(1000L) ?: 0L
            val flag = if (c.domain.startsWith(".")) "TRUE" else "FALSE"
            val sec = if (c.secure) "TRUE" else "FALSE"
            sb.appendLine("${c.domain}\t$flag\t${c.path}\t$sec\t$expSec\t${c.name}\t${c.value}")
        }
        return sb.toString()
    }

    /** Menyembunyikan nilai cookie untuk tampilan default. */
    fun maskValue(value: String): String {
        if (value.isEmpty()) return "••••••"
        val dotCount = value.length.coerceIn(6, 12)
        return "•".repeat(dotCount)
    }

    /** Memformat sisa masa berlaku cookie untuk label UI. */
    fun formatExpiryLabel(expiresAt: Long?): String {
        if (expiresAt == null) return "Sesi"
        val format = SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID"))
        return "Exp ${format.format(Date(expiresAt))}"
    }
}
