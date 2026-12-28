package com.example.data.repository

import com.example.core.model.BlockCategory
import com.example.core.model.BlockRule
import com.example.core.model.BlockedLogItem
import com.example.core.model.InterceptDecision
import com.example.core.util.UrlUtils
import java.util.Locale
import java.util.UUID

/** Mesin pencocokan aturan pemblokir tracker dan iklan konservatif. */
class TrackerBlocker {

    @Volatile
    private var activeRules: List<BlockRule> = defaultRules()

    @Volatile
    private var whitelistedDomains: Set<String> = emptySet()

    fun updateRules(rules: List<BlockRule>) {
        activeRules = rules.filter { it.enabled && it.deletedAt == null }
    }

    fun updateWhitelist(domains: Set<String>) {
        whitelistedDomains = domains.map { it.lowercase(Locale.US).removePrefix("www.") }.toSet()
    }

    fun isWhitelisted(pageDomain: String): Boolean {
        val clean = pageDomain.lowercase(Locale.US).removePrefix("www.")
        return whitelistedDomains.any { clean == it || clean.endsWith(".$it") }
    }

    fun evaluate(requestUrl: String, pageDomain: String): InterceptDecision {
        val cleanPage = pageDomain.lowercase(Locale.US).removePrefix("www.")
        if (cleanPage.isNotBlank() && isWhitelisted(cleanPage)) {
            return InterceptDecision(blocked = false)
        }
        val host = UrlUtils.extractDomain(requestUrl)
        if (host.isBlank() || host == cleanPage) {
            return InterceptDecision(blocked = false)
        }
        for (rule in activeRules) {
            val pattern = rule.pattern.trim().lowercase(Locale.US)
            if (pattern.isNotEmpty() && (host == pattern || host.endsWith(".$pattern") || requestUrl.lowercase(Locale.US).contains(pattern))) {
                return InterceptDecision(
                    blocked = true,
                    host = host,
                    category = rule.category,
                    reason = "Cocok aturan ${rule.category.label}: $pattern"
                )
            }
        }
        return InterceptDecision(blocked = false)
    }

    fun createLogItem(pageDomain: String, decision: InterceptDecision): BlockedLogItem =
        BlockedLogItem(
            id = "bl_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            pageDomain = pageDomain.ifBlank { "umum" },
            blockedHost = decision.host,
            category = decision.category ?: BlockCategory.PELACAK,
            reason = decision.reason,
            timestamp = System.currentTimeMillis()
        )

    companion object {
        fun defaultRules(): List<BlockRule> = listOf(
            BlockRule("rule_doubleclick", "doubleclick.net", BlockCategory.IKLAN, true, true),
            BlockRule("rule_googlesyndication", "googlesyndication.com", BlockCategory.IKLAN, true, true),
            BlockRule("rule_googleadservices", "googleadservices.com", BlockCategory.IKLAN, true, true),
            BlockRule("rule_adservice_google", "adservice.google.com", BlockCategory.IKLAN, true, true),
            BlockRule("rule_taboola", "taboola.com", BlockCategory.IKLAN, true, true),
            BlockRule("rule_outbrain", "outbrain.com", BlockCategory.IKLAN, true, true),
            BlockRule("rule_criteo", "criteo.com", BlockCategory.IKLAN, true, true),
            BlockRule("rule_pubmatic", "pubmatic.com", BlockCategory.IKLAN, true, true),
            BlockRule("rule_googletagmanager", "googletagmanager.com", BlockCategory.ANALYTICS, true, true),
            BlockRule("rule_googleanalytics", "google-analytics.com", BlockCategory.ANALYTICS, true, true),
            BlockRule("rule_hotjar", "hotjar.com", BlockCategory.ANALYTICS, true, true),
            BlockRule("rule_mixpanel", "mixpanel.com", BlockCategory.ANALYTICS, true, true),
            BlockRule("rule_segment", "segment.io", BlockCategory.ANALYTICS, true, true),
            BlockRule("rule_clarity", "clarity.ms", BlockCategory.ANALYTICS, true, true),
            BlockRule("rule_fb_pixel", "connect.facebook.net", BlockCategory.PELACAK, true, true),
            BlockRule("rule_scorecard", "scorecardresearch.com", BlockCategory.PELACAK, true, true),
            BlockRule("rule_quantserve", "quantserve.com", BlockCategory.PELACAK, true, true),
            BlockRule("rule_tiktok_analytics", "analytics.tiktok.com", BlockCategory.PELACAK, true, true),
            BlockRule("rule_branch", "app.link", BlockCategory.PELACAK, true, true),
            BlockRule("rule_chartbeat", "chartbeat.com", BlockCategory.MEDIA, true, true),
            BlockRule("rule_moat", "moatads.com", BlockCategory.CDN, true, true)
        )
    }
}
