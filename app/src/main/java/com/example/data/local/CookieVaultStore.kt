package com.example.data.local

import android.content.Context
import com.example.core.model.CookieItem
import com.example.core.model.CookieUndoSnapshot
import com.example.core.util.CryptoVault
import org.json.JSONArray
import org.json.JSONObject

/** Penyimpanan snapshot cookie terenkripsi AES-256-GCM (Android Keystore) untuk Undo. */
class CookieVaultStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveUndoSnapshot(snapshot: CookieUndoSnapshot) {
        val array = JSONArray()
        snapshot.cookies.forEach { cookie ->
            array.put(
                JSONObject().apply {
                    put("domain", cookie.domain)
                    put("name", cookie.name)
                    put("value", cookie.value)
                    put("path", cookie.path)
                    put("secure", cookie.secure)
                    put("httpOnly", cookie.httpOnly)
                    put("sameSite", cookie.sameSite)
                    if (cookie.expiresAt != null) put("expiresAt", cookie.expiresAt)
                    put("source", cookie.source)
                }
            )
        }
        val wrapper = JSONObject().apply {
            put("domain", snapshot.domain)
            put("createdAt", snapshot.createdAt)
            put("cookies", array)
        }
        val encrypted = CryptoVault.encrypt(wrapper.toString())
        prefs.edit().putString(KEY_LAST_SNAPSHOT, encrypted).apply()
    }

    fun loadUndoSnapshot(): CookieUndoSnapshot? {
        val encrypted = prefs.getString(KEY_LAST_SNAPSHOT, null) ?: return null
        val decrypted = CryptoVault.decrypt(encrypted) ?: return null
        return try {
            val wrapper = JSONObject(decrypted)
            val domain = wrapper.optString("domain")
            val createdAt = wrapper.optLong("createdAt", 0L)
            val arr = wrapper.optJSONArray("cookies") ?: JSONArray()
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val exp = if (obj.has("expiresAt")) obj.optLong("expiresAt") else null
                    add(
                        CookieItem(
                            domain = obj.optString("domain"),
                            name = obj.optString("name"),
                            value = obj.optString("value"),
                            path = obj.optString("path", "/"),
                            secure = obj.optBoolean("secure", false),
                            httpOnly = obj.optBoolean("httpOnly", false),
                            sameSite = obj.optString("sameSite", "Lax"),
                            expiresAt = exp,
                            source = obj.optString("source", "snapshot")
                        )
                    )
                }
            }
            CookieUndoSnapshot(domain = domain, cookies = list, createdAt = createdAt)
        } catch (_: Exception) {
            null
        }
    }

    fun clearUndoSnapshot() {
        prefs.edit().remove(KEY_LAST_SNAPSHOT).apply()
    }

    companion object {
        private const val PREFS_NAME = "nivora_cookie_vault"
        private const val KEY_LAST_SNAPSHOT = "last_undo_snapshot"
    }
}
