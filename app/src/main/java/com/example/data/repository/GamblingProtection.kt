package com.example.data.repository

import com.example.core.model.GamblingDecision
import com.example.core.model.GamblingLevel
import com.example.core.util.UrlUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Mesin deteksi berjenjang Proteksi Situs Judi Nivora:
 * - Level 1: Daftar domain terverifikasi (memblokir pengalihan lintas domain saja).
 * - Level 2: Heuristik nama host & TLD berisiko (peringatan saja, tidak memblokir).
 * - Level 3: Heuristik konten halaman (peringatan saja, min 2 sinyal agar minim false positive).
 * Seluruh data disimpan di lapisan data, bukan hardcoded di Compose.
 */
class GamblingProtection {

    @Volatile
    private var enabled: Boolean = true

    @Volatile
    private var whitelist: Set<String> = emptySet()

    @Volatile
    private var sessionForceAllowed: Set<String> = emptySet()

    @Volatile
    private var warnedToday: Map<String, String> = emptyMap()

    fun setEnabled(value: Boolean) {
        enabled = value
    }

    fun isEnabled(): Boolean = enabled

    fun updateWhitelist(domains: Set<String>) {
        whitelist = domains.map { normalizeHost(it) }.filter { it.isNotBlank() }.toSet()
    }

    fun updateWarnedToday(map: Map<String, String>) {
        warnedToday = map
    }

    fun allowForSession(domain: String) {
        val clean = normalizeHost(domain)
        if (clean.isNotBlank()) {
            sessionForceAllowed = sessionForceAllowed + clean
        }
    }

    fun isWhitelisted(domain: String): Boolean {
        val clean = normalizeHost(domain)
        return whitelist.any { w -> clean == w || clean.endsWith(".$w") }
    }

    fun isSessionAllowed(domain: String): Boolean {
        val clean = normalizeHost(domain)
        return sessionForceAllowed.any { a -> clean == a || clean.endsWith(".$a") }
    }

    fun shouldShowWarningToday(domain: String, todayKey: String = todayDateKey()): Boolean {
        val clean = normalizeHost(domain)
        if (clean.isBlank() || isWhitelisted(clean) || isSessionAllowed(clean)) return false
        return warnedToday[clean] != todayKey
    }

    /** Evaluasi navigasi URL (membedakan pengalihan lintas domain vs kunjungan langsung). */
    fun evaluateNavigation(
        targetUrl: String,
        sourceUrl: String?,
        isRedirect: Boolean,
        isUserDirectInput: Boolean
    ): GamblingDecision {
        if (!enabled) return GamblingDecision(flagged = false)
        val targetHost = normalizeHost(UrlUtils.extractDomain(targetUrl))
        if (targetHost.isBlank()) return GamblingDecision(flagged = false)
        if (isWhitelisted(targetHost) || isSessionAllowed(targetHost)) {
            return GamblingDecision(flagged = false, host = targetHost)
        }

        val sourceHost = normalizeHost(UrlUtils.extractDomain(sourceUrl.orEmpty()))
        val isCrossDomain = sourceHost.isNotBlank() &&
            sourceHost != targetHost &&
            !targetHost.endsWith(".$sourceHost") &&
            !sourceHost.endsWith(".$targetHost")
        val treatAsCrossDomainRedirect = (isRedirect || isCrossDomain) && !isUserDirectInput

        // Level 1: Daftar domain terverifikasi
        val matchedL1 = VERIFIED_BLOCKED_DOMAINS.firstOrNull { blocked ->
            targetHost == blocked || targetHost.endsWith(".$blocked")
        }
        if (matchedL1 != null) {
            return if (treatAsCrossDomainRedirect) {
                GamblingDecision(
                    flagged = true,
                    shouldBlock = true,
                    host = targetHost,
                    level = GamblingLevel.LEVEL_1_VERIFIED,
                    rule = "L1: $matchedL1",
                    reason = "Pengalihan lintas domain menuju situs judi terverifikasi ($matchedL1) telah dihentikan."
                )
            } else {
                GamblingDecision(
                    flagged = true,
                    shouldBlock = false,
                    host = targetHost,
                    level = GamblingLevel.LEVEL_1_VERIFIED,
                    rule = "L1: $matchedL1",
                    reason = "Domain ini teridentifikasi dalam daftar situs judi. Risiko penipuan, pencurian data, dan setoran ilegal."
                )
            }
        }

        // Level 2: Heuristik host + TLD berisiko (hanya peringatan)
        val matchedKeyword = HOST_KEYWORDS.firstOrNull { kw -> targetHost.contains(kw) }
        val riskyTld = RISKY_TLDS.firstOrNull { tld -> targetHost.endsWith(tld) }
        if (matchedKeyword != null) {
            val strongMatch = STRONG_HOST_KEYWORDS.any { targetHost.contains(it) } || riskyTld != null
            if (strongMatch) {
                val ruleDetail = buildString {
                    append("L2: kata kunci '$matchedKeyword'")
                    if (riskyTld != null) append(" + TLD '$riskyTld'")
                }
                return GamblingDecision(
                    flagged = true,
                    shouldBlock = false,
                    host = targetHost,
                    level = GamblingLevel.LEVEL_2_HOST_HEURISTIC,
                    rule = ruleDetail,
                    reason = "Nama domain menyerupai situs perjudian daring. Waspadai penipuan, pencurian data, dan transaksi ilegal."
                )
            }
        }

        return GamblingDecision(flagged = false, host = targetHost)
    }

    /** Level 3: Heuristik isi halaman (hanya peringatan; butuh >= 2 sinyal berbeda). */
    fun evaluatePageContent(url: String, pageText: String): GamblingDecision {
        if (!enabled || pageText.isBlank()) return GamblingDecision(flagged = false)
        val host = normalizeHost(UrlUtils.extractDomain(url))
        if (host.isBlank() || isWhitelisted(host) || isSessionAllowed(host)) {
            return GamblingDecision(flagged = false, host = host)
        }

        val lower = pageText.lowercase(Locale.ROOT)
        val hits = CONTENT_SIGNALS.filter { signal -> signal.containsMatchIn(lower) }
        if (hits.size >= 2) {
            val label = hits.take(3).joinToString(", ") { it.pattern.replace("\\b", "") }
            return GamblingDecision(
                flagged = true,
                shouldBlock = false,
                host = host,
                level = GamblingLevel.LEVEL_3_CONTENT_HEURISTIC,
                rule = "L3: $label",
                reason = "Isi halaman mengandung indikator perjudian/setoran daring. Periksa keaslian situs sebelum memasukkan data atau melakukan transaksi."
            )
        }

        return GamblingDecision(flagged = false, host = host)
    }

    companion object {
        fun normalizeHost(raw: String): String =
            raw.trim().lowercase(Locale.ROOT).removePrefix("www.")

        fun todayDateKey(epochMillis: Long = System.currentTimeMillis()): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochMillis))

        /**
         * Daftar domain judi terverifikasi awal (Level 1) di lapisan data lokal.
         * Dapat diperluas tanpa menyentuh kode UI Compose.
         */
        val VERIFIED_BLOCKED_DOMAINS: Set<String> = setOf(
            "slot88.com",
            "slot88.site",
            "slot88.xyz",
            "slot88.top",
            "slot99.site",
            "slot99.xyz",
            "slot99.top",
            "situsjudol.com",
            "situsjudol.site",
            "situsjudol.xyz",
            "judol88.site",
            "judol88.top",
            "joker123.net",
            "joker123.site",
            "sbobet.com",
            "sbobet88.com",
            "slotgacor.xyz",
            "slotgacor.site",
            "maxwin88.xyz",
            "maxwin88.top",
            "livecasino88.xyz",
            "sportsbook88.top",
            "pokeronline88.site",
            "toto88.xyz",
            "toto99.top"
        )

        private val STRONG_HOST_KEYWORDS = listOf(
            "judol",
            "situsjudol",
            "slot88",
            "slot99",
            "slotgacor",
            "maxwin",
            "livecasino",
            "sportsbook",
            "sportsbetting",
            "pokeronline",
            "joker123",
            "sbobet",
            "togel",
            "bandarjudi"
        )

        private val HOST_KEYWORDS = STRONG_HOST_KEYWORDS + listOf(
            "casino",
            "slot",
            "joker",
            "toto",
            "poker"
        )

        private val RISKY_TLDS = listOf(".site", ".xyz", ".top", ".bet", ".vip", ".click", ".buzz")

        private val CONTENT_SIGNALS = listOf(
            Regex("\\bminimal\\s+deposit\\b"),
            Regex("\\bbonus\\s+new\\s+member\\b"),
            Regex("\\bslot\\s+gacor\\b"),
            Regex("\\bmaxwin\\b"),
            Regex("\\bjudol\\b"),
            Regex("\\bsitusjudol\\b"),
            Regex("\\bslot88\\b"),
            Regex("\\bslot99\\b"),
            Regex("\\blive\\s+casino\\b"),
            Regex("\\bsports\\s+betting\\b"),
            Regex("\\bsportsbook\\b"),
            Regex("\\bpoker\\s+online\\b"),
            Regex("\\btogel\\b"),
            Regex("\\bwithdraw\\b"),
            Regex("\\bwd\\s+cepat\\b"),
            Regex("\\bdeposit\\b")
        )
    }
}
