package com.example

import com.example.core.model.GamblingLevel
import com.example.core.model.UserRole
import com.example.core.util.RoleHelper
import com.example.data.repository.GamblingProtection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GamblingProtectionTest {

    @Test
    fun level1_crossDomainRedirect_isBlocked() {
        val protection = GamblingProtection()
        val decision = protection.evaluateNavigation(
            targetUrl = "https://slot88.xyz/promo",
            sourceUrl = "https://berita.example.com/artikel",
            isRedirect = true,
            isUserDirectInput = false
        )
        assertTrue(decision.flagged)
        assertTrue(decision.shouldBlock)
        assertEquals(GamblingLevel.LEVEL_1_VERIFIED, decision.level)
    }

    @Test
    fun level1_sameDomainOrDirectUserInput_warnsWithoutBlocking() {
        val protection = GamblingProtection()
        val direct = protection.evaluateNavigation(
            targetUrl = "https://slot88.xyz",
            sourceUrl = null,
            isRedirect = false,
            isUserDirectInput = true
        )
        assertTrue(direct.flagged)
        assertFalse(direct.shouldBlock)

        val sameDomain = protection.evaluateNavigation(
            targetUrl = "https://slot88.xyz/halaman-2",
            sourceUrl = "https://slot88.xyz/beranda",
            isRedirect = false,
            isUserDirectInput = false
        )
        assertTrue(sameDomain.flagged)
        assertFalse(sameDomain.shouldBlock)
    }

    @Test
    fun level2_hostHeuristic_warnsOnlyAndNeverBlocks() {
        val protection = GamblingProtection()
        val decision = protection.evaluateNavigation(
            targetUrl = "https://my-casino-bonus.site/landing",
            sourceUrl = "https://news.example.com",
            isRedirect = true,
            isUserDirectInput = false
        )
        assertTrue(decision.flagged)
        assertFalse(decision.shouldBlock)
        assertEquals(GamblingLevel.LEVEL_2_HOST_HEURISTIC, decision.level)
    }

    @Test
    fun level3_contentHeuristic_requiresMultipleSignals() {
        val protection = GamblingProtection()
        val singleSignal = protection.evaluatePageContent(
            url = "https://bank.example.com/faq",
            pageText = "Cara melakukan deposit tunai di ATM terdekat."
        )
        assertFalse(singleSignal.flagged)

        val multiSignal = protection.evaluatePageContent(
            url = "https://promo.example.net",
            pageText = "Daftar sekarang! Minimal deposit 10rb, bonus new member, slot gacor maxwin dan withdraw cepat."
        )
        assertTrue(multiSignal.flagged)
        assertFalse(multiSignal.shouldBlock)
        assertEquals(GamblingLevel.LEVEL_3_CONTENT_HEURISTIC, multiSignal.level)
    }

    @Test
    fun whitelist_and_dailyThrottle_and_forceAllow_work() {
        val protection = GamblingProtection()
        assertTrue(protection.shouldShowWarningToday("slot88.xyz", "2026-12-27"))

        protection.updateWarnedToday(mapOf("slot88.xyz" to "2026-12-27"))
        assertFalse(protection.shouldShowWarningToday("slot88.xyz", "2026-12-27"))
        assertTrue(protection.shouldShowWarningToday("slot88.xyz", "2026-12-28"))

        protection.updateWhitelist(setOf("slot88.xyz"))
        val afterWhitelist = protection.evaluateNavigation(
            targetUrl = "https://m.slot88.xyz/page",
            sourceUrl = "https://news.example.com",
            isRedirect = true,
            isUserDirectInput = false
        )
        assertFalse(afterWhitelist.flagged)

        val protection2 = GamblingProtection()
        protection2.allowForSession("slot99.xyz")
        val afterForce = protection2.evaluateNavigation(
            targetUrl = "https://slot99.xyz/go",
            sourceUrl = "https://news.example.com",
            isRedirect = true,
            isUserDirectInput = false
        )
        assertFalse(afterForce.flagged)
    }

    @Test
    fun roleHelper_enforcesVerifiedEmails() {
        assertEquals(UserRole.DEVELOPER, RoleHelper.resolveRole("sekay77771@gmail.com", true))
        assertEquals(UserRole.DEVELOPER, RoleHelper.resolveRole("SEKAY77771@GMAIL.COM", true))
        assertEquals(UserRole.USER, RoleHelper.resolveRole("sekay77771@gmail.com", false))

        assertEquals(UserRole.PARTNER, RoleHelper.resolveRole("ap8607345@gmail.com", true))
        assertEquals(UserRole.USER, RoleHelper.resolveRole("ap8607345@gmail.com", false))

        assertEquals(UserRole.USER, RoleHelper.resolveRole("pengguna@gmail.com", true))
        assertEquals(UserRole.USER, RoleHelper.resolveRole(null, true))
    }
}
