package com.example.data.remote

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import com.example.core.model.UpdateReleaseInfo
import com.example.core.util.UrlUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Pemeriksa versi melalui GitHub Releases API (aman saat offline). */
class ReleaseCheckerClient(
    private val repoOwner: String = "nivora-browser",
    private val repoName: String = "nivora-android"
) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()

    suspend fun checkLatestRelease(currentVersion: String): Result<UpdateReleaseInfo> =
        withContext(Dispatchers.IO) {
            return@withContext try {
                val url = "https://api.github.com/repos/$repoOwner/$repoName/releases/latest"
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "NivoraBrowser/$currentVersion")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("Belum ada rilis publik atau server tidak merespons (${response.code}).")
                        )
                    }
                    val body = response.body?.string().orEmpty()
                    val json = JSONObject(body)
                    val tag = json.optString("tag_name", currentVersion)
                    val htmlUrl = json.optString("html_url", "")
                    val notes = json.optString("body", "").take(600)
                    var apkUrl: String? = null
                    val assets = json.optJSONArray("assets")
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.getJSONObject(i)
                            val name = asset.optString("name", "")
                            if (name.endsWith(".apk", ignoreCase = true)) {
                                apkUrl = asset.optString("browser_download_url", "").ifBlank { null }
                                break
                            }
                        }
                    }
                    Result.success(
                        UpdateReleaseInfo(
                            latestVersion = tag.removePrefix("v"),
                            releaseUrl = htmlUrl,
                            apkDownloadUrl = apkUrl,
                            notes = notes,
                            hasUpdate = UrlUtils.isNewerVersion(tag, currentVersion)
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun enqueueApkDownload(context: Context, apkUrl: String, version: String): Long? {
        return try {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return null
            val request = DownloadManager.Request(Uri.parse(apkUrl))
                .setTitle("Nivora v$version")
                .setDescription("Mengunduh pembaruan aplikasi Nivora")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Nivora-v$version.apk")
            dm.enqueue(request)
        } catch (_: Exception) {
            null
        }
    }
}
