package com.example.data.engine

import com.example.core.model.CookieItem
import com.example.core.model.DownloadRequest
import com.example.core.model.EngineState
import com.example.core.model.InterceptDecision
import com.example.core.model.LoadMode
import com.example.core.model.SiteDataSnapshot
import android.webkit.WebResourceRequest
import kotlinx.coroutines.flow.StateFlow

/** Kontrak inti abstraksi mesin browser Nivora. */
interface BrowserEngine {
    val state: StateFlow<EngineState>
    suspend fun load(url: String, mode: LoadMode)
    suspend fun evaluate(script: String): String
    suspend fun cookiesFor(domain: String): List<CookieItem>
    suspend fun setCookie(domain: String, cookie: CookieItem): Result<Unit>
    suspend fun removeCookie(domain: String, name: String, path: String): Result<Unit>
    suspend fun clearCookies(domain: String?): Result<Unit>
    suspend fun siteData(domain: String): SiteDataSnapshot
    suspend fun clearSiteData(domain: String): Result<Unit>
    fun shouldIntercept(request: WebResourceRequest): InterceptDecision
    suspend fun download(request: DownloadRequest): Result<Unit>
}
