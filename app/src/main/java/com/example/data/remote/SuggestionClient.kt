package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/** Mengambil saran pencarian publik Google dengan fallback diam bila gagal/offline. */
class SuggestionClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(1500, TimeUnit.MILLISECONDS)
        .readTimeout(1500, TimeUnit.MILLISECONDS)
        .build()

    suspend fun fetchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()
        return@withContext try {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val url = "https://suggestqueries.google.com/complete/search?client=firefox&q=$encoded"
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                val body = response.body?.string().orEmpty()
                val root = JSONArray(body)
                if (root.length() < 2) return@withContext emptyList()
                val items = root.getJSONArray(1)
                buildList {
                    for (i in 0 until minOf(items.length(), 6)) {
                        val value = items.optString(i).trim()
                        if (value.isNotEmpty()) add(value)
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
