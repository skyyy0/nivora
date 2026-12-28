package com.example.data.remote

import com.example.core.model.AiSummary
import com.example.data.local.AiSummaryEntity
import com.example.data.local.NivoraDao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private const val CACHE_TTL_MS = 24L * 60L * 60L * 1000L

/** Hasil ekstraksi Google AI Overview langsung dari DOM WebView (tanpa API key). */
data class ExtractedOverview(
    val title: String,
    val summary: String,
    val bullets: List<String>,
    val sourceLinks: List<Pair<String, String>>
)

sealed interface AiSummaryState {
    data object Idle : AiSummaryState
    data class Ready(val summary: AiSummary, val fromCache: Boolean) : AiSummaryState
}

/**
 * Ringkasan pencarian Nivora v1.0.1 — nol panggilan model klien, nol API key:
 * 1. Utama: Google AI Overview yang sudah dirender di DOM WebView.
 * 2. Cadangan: DuckDuckGo Instant Answer API publik (tanpa kunci).
 * 3. Terakhir: Sembunyikan panel sepenuhnya (Idle), tanpa spinner tanpa akhir.
 * Cache lokal 24 jam di Room (tanpa Firestore).
 */
class AiSummaryRepository(private val dao: NivoraDao) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .build()

    fun resolveSearchSummary(
        query: String,
        sourceUrl: String,
        extractedOverview: ExtractedOverview?,
        forceRefresh: Boolean = false
    ): Flow<AiSummaryState> = flow {
        val cleanQuery = query.trim()
        val cleanUrl = sourceUrl.trim()
        if (cleanQuery.isBlank() || cleanUrl.isBlank()) {
            emit(AiSummaryState.Idle)
            return@flow
        }

        val cacheKey = "v2|${cleanQuery.lowercase()}|${cleanUrl.substringBefore('#')}"
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            val cached = dao.getAiSummary(cacheKey)
            if (cached != null && (now - cached.createdAt) < CACHE_TTL_MS) {
                emit(AiSummaryState.Ready(summary = cached.toDomain(), fromCache = true))
                return@flow
            }
        }

        // 1. Sumber utama: Google AI Overview dari DOM WebView
        if (extractedOverview != null && (extractedOverview.summary.isNotBlank() || extractedOverview.bullets.isNotEmpty())) {
            val summary = AiSummary(
                cacheKey = cacheKey,
                query = cleanQuery,
                summary = extractedOverview.summary.trim(),
                sourceUrl = cleanUrl,
                sourceTitle = extractedOverview.title.ifBlank { "AI Overview halaman hasil" },
                bullets = extractedOverview.bullets,
                sourceLinks = extractedOverview.sourceLinks,
                providerLabel = "AI Overview Halaman",
                createdAt = now
            )
            saveCache(summary)
            emit(AiSummaryState.Ready(summary = summary, fromCache = false))
            return@flow
        }

        // 2. Sumber cadangan: DuckDuckGo Instant Answer publik (definisi/fakta/konversi, tanpa kunci)
        val ddgSummary = try {
            fetchDuckDuckGoInstantAnswer(cleanQuery, cacheKey, now)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

        if (ddgSummary != null) {
            saveCache(ddgSummary)
            emit(AiSummaryState.Ready(summary = ddgSummary, fromCache = false))
            return@flow
        }

        // 3. Cadangan terakhir: sembunyikan panel sepenuhnya
        emit(AiSummaryState.Idle)
    }

    private suspend fun fetchDuckDuckGoInstantAnswer(
        query: String,
        cacheKey: String,
        now: Long
    ): AiSummary? = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query, Charsets.UTF_8.name())
        val endpoint = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
        val request = Request.Builder()
            .url(endpoint)
            .header("User-Agent", "NivoraBrowser/1.0.1")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext null
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return@withContext null
            val json = JSONObject(body)

            val abstractText = json.optString("AbstractText").trim()
            val answer = json.optString("Answer").trim()
            val definition = json.optString("Definition").trim()
            val heading = json.optString("Heading").trim().ifBlank { query }
            val abstractUrl = json.optString("AbstractURL").trim()
            val abstractSource = json.optString("AbstractSource").trim().ifBlank { "DuckDuckGo" }

            val primaryText = when {
                answer.isNotBlank() -> answer
                abstractText.isNotBlank() -> abstractText
                definition.isNotBlank() -> definition
                else -> ""
            }
            if (primaryText.isBlank()) return@withContext null

            val relatedBullets = mutableListOf<String>()
            val links = mutableListOf<Pair<String, String>>()
            if (abstractUrl.startsWith("http")) {
                links.add(abstractSource to abstractUrl)
            }
            val topics = json.optJSONArray("RelatedTopics") ?: JSONArray()
            for (i in 0 until topics.length()) {
                if (relatedBullets.size >= 2) break
                val item = topics.optJSONObject(i) ?: continue
                val text = item.optString("Text").trim()
                val firstUrl = item.optString("FirstURL").trim()
                if (text.isNotBlank()) {
                    relatedBullets.add(text.take(120))
                }
                if (firstUrl.startsWith("http") && links.size < 2) {
                    val label = text.substringBefore(" - ").take(30).ifBlank { "Sumber" }
                    links.add(label to firstUrl)
                }
            }

            AiSummary(
                cacheKey = cacheKey,
                query = query,
                summary = primaryText.take(360),
                sourceUrl = abstractUrl.ifBlank { "https://duckduckgo.com/?q=$encoded" },
                sourceTitle = heading,
                bullets = relatedBullets,
                sourceLinks = links.distinctBy { it.second },
                providerLabel = abstractSource,
                createdAt = now
            )
        }
    }

    private suspend fun saveCache(summary: AiSummary) {
        val packed = JSONObject().apply {
            put("text", summary.summary)
            put("provider", summary.providerLabel)
            put("bullets", JSONArray(summary.bullets))
            val linksArr = JSONArray()
            summary.sourceLinks.forEach { (label, url) ->
                linksArr.put(JSONObject().put("l", label).put("u", url))
            }
            put("links", linksArr)
        }.toString()
        dao.upsertAiSummary(
            AiSummaryEntity(
                cacheKey = summary.cacheKey,
                query = summary.query,
                summary = packed,
                sourceUrl = summary.sourceUrl,
                sourceTitle = summary.sourceTitle,
                createdAt = summary.createdAt
            )
        )
    }

    private fun AiSummaryEntity.toDomain(): AiSummary {
        return try {
            val obj = JSONObject(summary)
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
            AiSummary(
                cacheKey = cacheKey,
                query = query,
                summary = obj.optString("text"),
                sourceUrl = sourceUrl,
                sourceTitle = sourceTitle,
                bullets = bullets,
                sourceLinks = links,
                providerLabel = obj.optString("provider", "Ringkasan Web"),
                createdAt = createdAt
            )
        } catch (_: Exception) {
            AiSummary(
                cacheKey = cacheKey,
                query = query,
                summary = summary,
                sourceUrl = sourceUrl,
                sourceTitle = sourceTitle,
                createdAt = createdAt
            )
        }
    }
}
