package com.example

import com.example.core.model.ConflictResolution
import com.example.core.model.CookieItem
import com.example.core.model.SearchEngine
import com.example.core.util.CookieNormalizer
import com.example.core.util.UrlUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CookieNormalizerTest {

    @Test
    fun dedupes_lastWins_andAddsDuplicateNote() {
        val result = CookieNormalizer.parseAndNormalize("a=1; b=2; a=3", "example.com")
        assertEquals(2, result.normalized.size)
        assertEquals("3", result.normalized.first { it.name == "a" }.value)
        assertEquals("2", result.normalized.first { it.name == "b" }.value)
        assertEquals(1, result.duplicateNotes.size)
    }

    @Test
    fun trimsWhitespaceAroundNameAndValue() {
        val result = CookieNormalizer.parseAndNormalize("  a =  1  ", "example.com")
        assertEquals(1, result.normalized.size)
        assertEquals("a", result.normalized[0].name)
        assertEquals("1", result.normalized[0].value)
    }

    @Test
    fun stripsMatchingWrappingQuotesOnly() {
        assertEquals("abc", CookieNormalizer.stripWrappingQuotes("\"abc\""))
        assertEquals("xyz", CookieNormalizer.stripWrappingQuotes("'xyz'"))
        assertEquals("\"abc", CookieNormalizer.stripWrappingQuotes("\"abc"))
    }

    @Test
    fun ignoresBlankLinesAndComments() {
        val raw = """
            # komentar pertama
            // komentar kedua

            sid=token123
        """.trimIndent()
        val result = CookieNormalizer.parseAndNormalize(raw, "example.com")
        assertEquals(1, result.normalized.size)
        assertEquals("sid", result.normalized[0].name)
    }

    @Test
    fun dropsExpiredCookies() {
        val now = 1_700_000_000_000L
        val raw = "Set-Cookie: old=1; Path=/; Expires=Thu, 01 Jan 1970 00:00:00 GMT"
        val result = CookieNormalizer.parseAndNormalize(raw, "example.com", nowMillis = now)
        assertEquals(0, result.normalized.size)
        assertEquals(1, result.expiredDropped.size)
    }

    @Test
    fun normalizesSameSiteValues() {
        assertEquals("Strict", CookieNormalizer.normalizeSameSite("strict"))
        assertEquals("None", CookieNormalizer.normalizeSameSite("NONE"))
        assertEquals("Lax", CookieNormalizer.normalizeSameSite("weird"))
    }

    @Test
    fun marksSessionCookiesProperly() {
        val result = CookieNormalizer.parseAndNormalize("session=abc", "example.com")
        assertTrue(result.normalized[0].isSession)
        assertEquals("Sesi", CookieNormalizer.formatExpiryLabel(result.normalized[0].expiresAt))
    }

    @Test
    fun detectsSameNameDifferentPathConflictWithoutSilentOverwrite() {
        val existing = listOf(CookieItem(domain = "example.com", name = "tok", value = "old", path = "/"))
        val incoming = CookieNormalizer.parseAndNormalize("Set-Cookie: tok=new; Path=/admin", "example.com")
        val diff = CookieNormalizer.buildDiff(existing, incoming)
        assertEquals(1, diff.conflicts.size)
        assertEquals(0, diff.toReplace.size)
        assertEquals(0, diff.toAdd.size)
    }

    @Test
    fun resolvesKeepSeparateConflictCorrectly() {
        val existing = listOf(CookieItem(domain = "example.com", name = "tok", value = "old", path = "/"))
        val incoming = CookieNormalizer.parseAndNormalize("Set-Cookie: tok=new; Path=/admin", "example.com")
        val diff = CookieNormalizer.buildDiff(existing, incoming)
        val resolved = diff.copy(
            conflicts = diff.conflicts.map { it.copy(resolution = ConflictResolution.KEEP_SEPARATE) }
        )
        val (toWrite, toDelete) = CookieNormalizer.resolveCookiesToApply(resolved)
        assertEquals(1, toWrite.size)
        assertEquals(0, toDelete.size)
        assertEquals("/admin", toWrite[0].path)
    }

    @Test
    fun replaceModeQueuesUnlistedCookiesForDeletion() {
        val existing = listOf(
            CookieItem("example.com", "a", "1"),
            CookieItem("example.com", "b", "2")
        )
        val incoming = CookieNormalizer.parseAndNormalize("a=9", "example.com")
        val diff = CookieNormalizer.buildDiff(existing, incoming, replaceMode = true)
        assertEquals(1, diff.toReplace.size)
        assertEquals(1, diff.toRemove.size)
        assertEquals("b", diff.toRemove[0].name)
    }

    @Test
    fun parsesNetscapeTabSeparatedFormat() {
        val raw = ".example.com\tTRUE\t/\tTRUE\t1999999999\tauth\tsecretVal"
        val result = CookieNormalizer.parseAndNormalize(raw, "example.com", nowMillis = 1_700_000_000_000L)
        assertEquals(1, result.normalized.size)
        assertEquals("auth", result.normalized[0].name)
        assertTrue(result.normalized[0].secure)
    }

    @Test
    fun masksValuesAndExportsNetscapeFormat() {
        val cookie = CookieItem("example.com", "sid", "supersecret", "/", secure = true)
        val masked = CookieNormalizer.maskValue(cookie.value)
        assertFalse(masked.contains("super"))
        val exportText = CookieNormalizer.exportAsNetscapeText("example.com", listOf(cookie))
        assertTrue(exportText.contains("sid\tsupersecret"))
    }

    @Test
    fun urlUtilsResolvesQueryVsUrlAndValidatesEngineTemplate() {
        val engine = SearchEngine("google", "Google", "https://www.google.com/search?q=%s")
        assertEquals("https://kompas.com", UrlUtils.resolveInputToUrl("kompas.com", engine))
        assertEquals("https://www.google.com/search?q=android+compose", UrlUtils.resolveInputToUrl("android compose", engine))
        assertTrue(UrlUtils.isValidEngineTemplate("https://duckduckgo.com/?q=%s"))
        assertFalse(UrlUtils.isValidEngineTemplate("https://duckduckgo.com/?q=missing"))
    }

    @Test
    fun parsesChromeBookmarksHtmlCorrectly() {
        val html = """
            <DL><p>
                <DT><A HREF="https://developer.android.com">Android Docs</A>
                <DT><A HREF="javascript:void(0)">Invalid</A>
            </DL><p>
        """.trimIndent()
        val (items, failed) = UrlUtils.parseChromeBookmarksHtml(html)
        assertEquals(1, items.size)
        assertEquals(1, failed)
        assertEquals("Android Docs", items[0].title)
    }
}
