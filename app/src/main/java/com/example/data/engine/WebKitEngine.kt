package com.example.data.engine

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.view.View
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.example.core.model.BlockedLogItem
import com.example.core.model.CookieItem
import com.example.core.model.DownloadRequest
import com.example.core.model.EngineState
import com.example.core.model.GamblingDecision
import com.example.core.model.InterceptDecision
import com.example.core.model.LoadMode
import com.example.core.model.SiteDataSnapshot
import com.example.core.model.StorageEntry
import com.example.core.perf.DevicePerformanceProfile
import com.example.core.util.CookieNormalizer
import com.example.core.util.UrlUtils
import com.example.data.remote.ExtractedOverview
import com.example.data.repository.GamblingProtection
import com.example.data.repository.TrackerBlocker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import kotlin.coroutines.resume
import kotlin.math.abs

/**
 * Implementasi WebView sistem (AndroidX WebKit) untuk BrowserEngine.
 * Nilai cookie tidak pernah masuk log.
 */
class WebKitEngine(
    private val context: Context,
    private val trackerBlocker: TrackerBlocker,
    private val gamblingProtection: GamblingProtection = GamblingProtection(),
    private val onBlockedRequest: (BlockedLogItem) -> Unit,
    private val onGamblingDecision: (url: String, decision: GamblingDecision) -> Unit = { _, _ -> },
    private val onDownloadRequested: (DownloadRequest, String, Long?) -> Unit,
    private val onPageCommitted: (url: String, title: String) -> Unit,
    private val onScrollChanged: (scrollY: Int, deltaY: Int) -> Unit,
    private val onErrorOccurred: (url: String, message: String) -> Unit
) : BrowserEngine {

    private val _state = MutableStateFlow(EngineState())
    override val state: StateFlow<EngineState> = _state.asStateFlow()

    private val mobileUserAgent: String = WebSettings.getDefaultUserAgent(context)
    private val desktopUserAgent: String =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    @Volatile
    private var activeDomain: String = ""
    @Volatile
    private var lastLoadedUrl: String = ""
    @Volatile
    private var pendingDirectInputUrl: String? = null
    @Volatile
    private var scrollDeltaThresholdPx: Int = 6
    @Volatile
    private var offscreenPreRasterEnabled: Boolean = true
    @Volatile
    private var darkThemeEnabled: Boolean = true
    private var attachedWebView: WebView? = null
    private val cookieManager: CookieManager = CookieManager.getInstance()

    fun updatePerformanceProfile(profile: DevicePerformanceProfile, liveWebViews: Collection<WebView>) {
        scrollDeltaThresholdPx = profile.scrollDeltaThresholdPx
        offscreenPreRasterEnabled = profile.offscreenPreRaster
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            liveWebViews.forEach { wv ->
                runCatching { wv.settings.offscreenPreRaster = offscreenPreRasterEnabled }
            }
        }
    }

    fun applyTheme(liveWebViews: Collection<WebView>, useDark: Boolean) {
        darkThemeEnabled = useDark
        liveWebViews.forEach { wv ->
            applyThemeToWebView(wv, useDark)
        }
    }

    @Suppress("DEPRECATION")
    private fun applyThemeToWebView(webView: WebView, useDark: Boolean) {
        runCatching {
            val bgColor = if (useDark) 0xFF141422.toInt() else 0xFFFFFFFF.toInt()
            webView.setBackgroundColor(bgColor)
            val s = webView.settings
            if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(s, useDark)
            } else if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
                WebSettingsCompat.setForceDark(
                    s,
                    if (useDark) WebSettingsCompat.FORCE_DARK_ON else WebSettingsCompat.FORCE_DARK_OFF
                )
            }
        }
    }

    fun markDirectUserNavigation(url: String) {
        pendingDirectInputUrl = url
    }

    init {
        cookieManager.setAcceptCookie(true)
    }

    /** Membuat dan mengonfigurasi satu instance WebView per tab. */
    @SuppressLint("SetJavaScriptEnabled")
    fun createWebView(desktopMode: Boolean, fontScalePercent: Int): WebView {
        return WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.setSupportZoom(true)
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            settings.textZoom = fontScalePercent.coerceIn(85, 130)
            settings.userAgentString = if (desktopMode) desktopUserAgent else mobileUserAgent
            cookieManager.setAcceptThirdPartyCookies(this, false)

            // LAYER_TYPE_NONE membiarkan Chromium Viz/Skia langsung menggambar ke RenderNode GPU tanpa double-copy FBO
            setLayerType(View.LAYER_TYPE_NONE, null)
            applyThemeToWebView(this, darkThemeEnabled)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                settings.offscreenPreRaster = offscreenPreRasterEnabled
            }
            isVerticalScrollBarEnabled = true
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            isScrollbarFadingEnabled = true

            setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                val delta = scrollY - oldScrollY
                if (scrollY <= 48 || abs(delta) >= scrollDeltaThresholdPx) {
                    onScrollChanged(scrollY, delta)
                }
            }

            setDownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
                val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                val req = DownloadRequest(
                    url = url,
                    userAgent = userAgent,
                    contentDisposition = contentDisposition,
                    mimeType = mimeType.ifBlank { "application/octet-stream" },
                    contentLength = contentLength
                )
                val dlId = enqueueSystemDownload(req, fileName)
                onDownloadRequested(req, fileName, dlId)
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    if (view == attachedWebView) {
                        val isLoading = newProgress in 1..99
                        val canBack = view?.canGoBack() ?: false
                        val canFwd = view?.canGoForward() ?: false
                        val cur = _state.value
                        if (
                            cur.progress != newProgress ||
                            cur.loading != isLoading ||
                            cur.canGoBack != canBack ||
                            cur.canGoForward != canFwd
                        ) {
                            _state.value = cur.copy(
                                progress = newProgress,
                                loading = isLoading,
                                canGoBack = canBack,
                                canGoForward = canFwd
                            )
                        }
                    }
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    if (view == attachedWebView && !title.isNullOrBlank()) {
                        val currentUrl = view?.url.orEmpty()
                        if (_state.value.title != title) {
                            _state.value = _state.value.copy(title = title)
                        }
                        if (currentUrl.startsWith("http")) {
                            onPageCommitted(currentUrl, title)
                        }
                    }
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val targetUrl = request?.url?.toString().orEmpty()
                    if (!targetUrl.startsWith("http://") && !targetUrl.startsWith("https://")) {
                        return false
                    }
                    val isDirect = pendingDirectInputUrl != null &&
                        UrlUtils.extractDomain(pendingDirectInputUrl.orEmpty()) == UrlUtils.extractDomain(targetUrl)
                    if (isDirect) pendingDirectInputUrl = null
                    val decision = gamblingProtection.evaluateNavigation(
                        targetUrl = targetUrl,
                        sourceUrl = view?.url ?: lastLoadedUrl,
                        isRedirect = request?.isRedirect == true,
                        isUserDirectInput = isDirect
                    )
                    if (decision.flagged) {
                        onGamblingDecision(targetUrl, decision)
                        if (decision.shouldBlock) {
                            return true
                        }
                    }
                    return false
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    if (request == null) return null
                    val reqUrl = request.url?.toString().orEmpty()
                    if (request.isForMainFrame) {
                        if (reqUrl.startsWith("http://") || reqUrl.startsWith("https://")) {
                            val isDirect = pendingDirectInputUrl != null &&
                                UrlUtils.extractDomain(pendingDirectInputUrl.orEmpty()) == UrlUtils.extractDomain(reqUrl)
                            val decision = gamblingProtection.evaluateNavigation(
                                targetUrl = reqUrl,
                                sourceUrl = lastLoadedUrl,
                                isRedirect = request.isRedirect,
                                isUserDirectInput = isDirect
                            )
                            if (decision.flagged && decision.shouldBlock) {
                                onGamblingDecision(reqUrl, decision)
                                return WebResourceResponse(
                                    "text/html",
                                    "utf-8",
                                    403,
                                    "Blocked by Nivora",
                                    emptyMap(),
                                    ByteArrayInputStream(ByteArray(0))
                                )
                            }
                        }
                        return null
                    }
                    val decision = shouldIntercept(request)
                    if (decision.blocked) {
                        onBlockedRequest(trackerBlocker.createLogItem(activeDomain, decision))
                        return WebResourceResponse(
                            "text/plain",
                            "utf-8",
                            204,
                            "No Content",
                            emptyMap(),
                            ByteArrayInputStream(ByteArray(0))
                        )
                    }
                    return super.shouldInterceptRequest(view, request)
                }

                override fun onPageStarted(
                    view: WebView?,
                    url: String?,
                    favicon: android.graphics.Bitmap?
                ) {
                    val safeUrl = url.orEmpty()
                    if (safeUrl.startsWith("http")) lastLoadedUrl = safeUrl
                    activeDomain = UrlUtils.extractDomain(safeUrl)
                    if (view == attachedWebView) {
                        _state.value = _state.value.copy(
                            url = safeUrl,
                            loading = true,
                            progress = 12,
                            errorMessage = null,
                            canGoBack = view?.canGoBack() ?: false,
                            canGoForward = view?.canGoForward() ?: false
                        )
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    val safeUrl = url.orEmpty()
                    activeDomain = UrlUtils.extractDomain(safeUrl)
                    val safeTitle = view?.title?.takeIf { it.isNotBlank() } ?: activeDomain
                    if (view == attachedWebView) {
                        _state.value = _state.value.copy(
                            url = safeUrl,
                            title = safeTitle,
                            loading = false,
                            progress = 100,
                            canGoBack = view?.canGoBack() ?: false,
                            canGoForward = view?.canGoForward() ?: false
                        )
                    }
                    if (safeUrl.startsWith("http")) {
                        cookieManager.flush()
                        onPageCommitted(safeUrl, safeTitle)
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        val failedUrl = request.url?.toString().orEmpty()
                        val msg = error?.description?.toString().orEmpty()
                            .ifBlank { "Halaman gagal dimuat." }
                        if (view == attachedWebView) {
                            _state.value = _state.value.copy(
                                loading = false,
                                errorMessage = msg
                            )
                        }
                        onErrorOccurred(failedUrl, msg)
                    }
                }
            }
        }
    }

    fun attachWebView(webView: WebView?) {
        attachedWebView = webView
        if (webView != null) {
            val url = webView.url.orEmpty()
            activeDomain = UrlUtils.extractDomain(url)
            _state.value = _state.value.copy(
                url = url,
                title = webView.title.orEmpty(),
                canGoBack = webView.canGoBack(),
                canGoForward = webView.canGoForward()
            )
        }
    }

    fun applyAppearance(webView: WebView?, desktopMode: Boolean, fontScalePercent: Int) {
        if (webView == null) return
        webView.settings.textZoom = fontScalePercent.coerceIn(85, 130)
        val targetUa = if (desktopMode) desktopUserAgent else mobileUserAgent
        val uaChanged = webView.settings.userAgentString != targetUa
        webView.settings.userAgentString = targetUa
        webView.settings.useWideViewPort = true
        webView.settings.loadWithOverviewMode = true
        if (uaChanged) {
            val viewportMeta = if (desktopMode) {
                "width=1280, initial-scale=0.65"
            } else {
                "width=device-width, initial-scale=1.0"
            }
            webView.evaluateJavascript(
                "(function(){var m=document.querySelector('meta[name=viewport]');if(!m){m=document.createElement('meta');m.name='viewport';document.head.appendChild(m);}m.setAttribute('content','$viewportMeta');})();",
                null
            )
            webView.reload()
        }
    }

    override suspend fun load(url: String, mode: LoadMode) = withContext(Dispatchers.Main) {
        val webView = attachedWebView ?: return@withContext
        when (mode) {
            LoadMode.RELOAD -> webView.reload()
            LoadMode.DESKTOP -> {
                applyAppearance(webView, desktopMode = true, fontScalePercent = webView.settings.textZoom)
                if (url.isNotBlank()) webView.loadUrl(url)
            }
            LoadMode.MOBILE -> {
                applyAppearance(webView, desktopMode = false, fontScalePercent = webView.settings.textZoom)
                if (url.isNotBlank()) webView.loadUrl(url)
            }
            LoadMode.STANDARD -> {
                activeDomain = UrlUtils.extractDomain(url)
                webView.loadUrl(url)
            }
        }
    }

    override suspend fun evaluate(script: String): String = withContext(Dispatchers.Main) {
        val webView = attachedWebView ?: return@withContext ""
        suspendCancellableCoroutine { cont ->
            webView.evaluateJavascript(script) { result ->
                if (cont.isActive) {
                    cont.resume(result ?: "")
                }
            }
        }
    }

    override suspend fun cookiesFor(domain: String): List<CookieItem> = withContext(Dispatchers.Main) {
        val cleanDomain = domain.trim().lowercase().removePrefix("www.")
        if (cleanDomain.isBlank()) return@withContext emptyList()
        val url = "https://$cleanDomain"
        val raw = cookieManager.getCookie(url).orEmpty()
        if (raw.isBlank()) return@withContext emptyList()
        CookieNormalizer.parseAndNormalize(raw, cleanDomain).normalized.map {
            it.copy(source = "webview")
        }
    }

    override suspend fun setCookie(domain: String, cookie: CookieItem): Result<Unit> =
        withContext(Dispatchers.Main) {
            return@withContext try {
                val cleanDomain = domain.trim().lowercase().removePrefix("www.")
                val url = "https://$cleanDomain"
                val header = CookieNormalizer.toSetCookieHeader(cookie)
                cookieManager.setCookie(url, header)
                cookieManager.flush()
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun removeCookie(domain: String, name: String, path: String): Result<Unit> =
        withContext(Dispatchers.Main) {
            return@withContext try {
                val cleanDomain = domain.trim().lowercase().removePrefix("www.")
                val url = "https://$cleanDomain"
                val safePath = path.ifBlank { "/" }
                cookieManager.setCookie(
                    url,
                    "$name=; Path=$safePath; Expires=Thu, 01 Jan 1970 00:00:00 GMT"
                )
                cookieManager.flush()
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun clearCookies(domain: String?): Result<Unit> =
        withContext(Dispatchers.Main) {
            return@withContext try {
                if (domain.isNullOrBlank()) {
                    cookieManager.removeAllCookies(null)
                    cookieManager.flush()
                } else {
                    val existing = cookiesFor(domain)
                    for (cookie in existing) {
                        removeCookie(domain, cookie.name, cookie.path)
                    }
                    cookieManager.flush()
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun siteData(domain: String): SiteDataSnapshot {
        val cookies = cookiesFor(domain)
        val rawStorage = evaluate(
            """
            (function() {
              try {
                var ls = [];
                for (var i = 0; i < localStorage.length; i++) {
                  var k = localStorage.key(i);
                  ls.push({k: k, v: String(localStorage.getItem(k) || '')});
                }
                var ss = [];
                for (var j = 0; j < sessionStorage.length; j++) {
                  var sk = sessionStorage.key(j);
                  ss.push({k: sk, v: String(sessionStorage.getItem(sk) || '')});
                }
                return JSON.stringify({ls: ls, ss: ss});
              } catch (e) {
                return JSON.stringify({ls: [], ss: []});
              }
            })();
            """.trimIndent()
        )
        val unescaped = unquoteJsResult(rawStorage)
        val localEntries = mutableListOf<StorageEntry>()
        val sessionEntries = mutableListOf<StorageEntry>()
        var approxBytes = cookies.sumOf { (it.name.length + it.value.length).toLong() }

        try {
            val obj = JSONObject(unescaped)
            val lsArr = obj.optJSONArray("ls") ?: JSONArray()
            for (i in 0 until lsArr.length()) {
                val item = lsArr.getJSONObject(i)
                val entry = StorageEntry(item.optString("k"), item.optString("v"))
                localEntries.add(entry)
                approxBytes += entry.key.length + entry.value.length
            }
            val ssArr = obj.optJSONArray("ss") ?: JSONArray()
            for (i in 0 until ssArr.length()) {
                val item = ssArr.getJSONObject(i)
                val entry = StorageEntry(item.optString("k"), item.optString("v"))
                sessionEntries.add(entry)
                approxBytes += entry.key.length + entry.value.length
            }
        } catch (_: Exception) {
            // Abaikan error parsing jika halaman belum siap atau bukan origin HTTP
        }

        return SiteDataSnapshot(
            domain = domain,
            cookies = cookies,
            localStorage = localEntries,
            sessionStorage = sessionEntries,
            indexedDbNames = emptyList(),
            cacheEntryCount = localEntries.size + sessionEntries.size + cookies.size,
            approxBytes = approxBytes,
            lastSeenAt = System.currentTimeMillis()
        )
    }

    suspend fun removeLocalStorageKey(key: String) {
        val escaped = JSONObject.quote(key)
        evaluate("try { localStorage.removeItem($escaped); } catch(e) {}")
    }

    suspend fun clearLocalStorage() {
        evaluate("try { localStorage.clear(); } catch(e) {}")
    }

    suspend fun clearSessionStorage() {
        evaluate("try { sessionStorage.clear(); } catch(e) {}")
    }

    override suspend fun clearSiteData(domain: String): Result<Unit> =
        withContext(Dispatchers.Main) {
            return@withContext try {
                clearCookies(domain)
                clearLocalStorage()
                clearSessionStorage()
                WebStorage.getInstance().deleteOrigin("https://$domain")
                attachedWebView?.clearCache(false)
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override fun shouldIntercept(request: WebResourceRequest): InterceptDecision {
        val url = request.url?.toString().orEmpty()
        return trackerBlocker.evaluate(url, activeDomain)
    }

    override suspend fun download(request: DownloadRequest): Result<Unit> {
        val fileName = URLUtil.guessFileName(
            request.url,
            request.contentDisposition,
            request.mimeType
        )
        val id = enqueueSystemDownload(request, fileName)
        return if (id != null) {
            onDownloadRequested(request, fileName, id)
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException("Gagal menjadwalkan unduhan."))
        }
    }

    private fun enqueueSystemDownload(request: DownloadRequest, fileName: String): Long? {
        return try {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return null
            val dmRequest = DownloadManager.Request(Uri.parse(request.url))
                .setTitle(fileName)
                .setDescription("Mengunduh melalui Nivora Browser")
                .setMimeType(request.mimeType)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            dm.enqueue(dmRequest)
        } catch (_: Exception) {
            null
        }
    }

    /** Mengekstrak cuplikan teks DOM untuk Level 3 heuristik konten judi. */
    suspend fun extractPageTextForGamblingScan(): String {
        val raw = evaluate(
            """
            (function() {
              try {
                var txt = (document.body && document.body.innerText) ? document.body.innerText : '';
                return txt.slice(0, 4000);
              } catch (e) {
                return '';
              }
            })();
            """.trimIndent()
        )
        return unquoteJsResult(raw).trim()
    }

    /**
     * Mengekstrak blok AI Overview yang sudah dirender Google pada DOM WebView
     * tanpa memanggil API model dari sisi klien.
     */
    suspend fun extractGoogleAiOverview(): ExtractedOverview? {
        val raw = evaluate(
            """
            (function() {
              try {
                var root = document.querySelector('[data-attrid="wa:/description"], [jsname="oZ8Jyc"], [data-md="50"], .ILxcde, .WaaZC, .FzvWSb, .LT6XE');
                if (!root) {
                  var heads = document.querySelectorAll('h1, h2, h3, div, span');
                  for (var i = 0; i < heads.length; i++) {
                    var label = (heads[i].innerText || '').trim().toLowerCase();
                    if (label === 'ai overview' || label === 'ringkasan ai') {
                      root = heads[i].closest('div[data-hveid], section, .MjjYud') || heads[i].parentElement;
                      break;
                    }
                  }
                }
                if (!root) return '';
                var paragraphs = [];
                var pNodes = root.querySelectorAll('p, div[role="heading"]');
                for (var p = 0; p < pNodes.length && paragraphs.join(' ').length < 520; p++) {
                  var pt = (pNodes[p].innerText || '').trim();
                  if (pt.length > 25 && pt.toLowerCase() !== 'ai overview' && pt.toLowerCase() !== 'ringkasan ai') {
                    paragraphs.push(pt);
                  }
                }
                var bullets = [];
                var liNodes = root.querySelectorAll('li');
                for (var b = 0; b < liNodes.length && bullets.length < 4; b++) {
                  var bt = (liNodes[b].innerText || '').trim();
                  if (bt.length > 10) bullets.push(bt.slice(0, 180));
                }
                var links = [];
                var aNodes = root.querySelectorAll('a[href^="http"]');
                for (var a = 0; a < aNodes.length && links.length < 3; a++) {
                  var href = aNodes[a].href || '';
                  if (href.indexOf('google.com/search') === -1 && href.indexOf('policies.google.com') === -1) {
                    var title = (aNodes[a].innerText || '').trim().slice(0, 48);
                    links.push({l: title || href, u: href});
                  }
                }
                var summaryText = paragraphs.join(' ').slice(0, 620);
                if (!summaryText && bullets.length === 0) return '';
                return JSON.stringify({
                  title: 'AI Overview',
                  summary: summaryText,
                  bullets: bullets,
                  links: links
                });
              } catch (e) {
                return '';
              }
            })();
            """.trimIndent()
        )
        val unescaped = unquoteJsResult(raw).trim()
        if (unescaped.isBlank() || !unescaped.startsWith("{")) return null
        return try {
            val obj = JSONObject(unescaped)
            val bulletsArr = obj.optJSONArray("bullets") ?: JSONArray()
            val bullets = buildList {
                for (i in 0 until bulletsArr.length()) {
                    val s = bulletsArr.optString(i).trim()
                    if (s.isNotBlank()) add(s)
                }
            }
            val linksArr = obj.optJSONArray("links") ?: JSONArray()
            val links = buildList {
                for (i in 0 until linksArr.length()) {
                    val item = linksArr.optJSONObject(i) ?: continue
                    val u = item.optString("u").trim()
                    if (u.startsWith("http")) {
                        add(item.optString("l").ifBlank { u } to u)
                    }
                }
            }
            ExtractedOverview(
                title = obj.optString("title", "AI Overview"),
                summary = obj.optString("summary").trim(),
                bullets = bullets,
                sourceLinks = links.distinctBy { it.second }
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun unquoteJsResult(raw: String): String {
        if (raw.length >= 2 && raw.startsWith("\"") && raw.endsWith("\"")) {
            return try {
                JSONArray("[$raw]").getString(0)
            } catch (_: Exception) {
                raw.trim('"')
            }
        }
        return raw
    }
}
