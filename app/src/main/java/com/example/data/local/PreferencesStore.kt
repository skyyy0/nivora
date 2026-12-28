package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.AppSettings
import com.example.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.nivoraPrefs by preferencesDataStore(name = "nivora_preferences")

class PreferencesStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FONT_SCALE = intPreferencesKey("font_scale")
        val DESKTOP_MODE = booleanPreferencesKey("desktop_mode")
        val DEFAULT_ENGINE_ID = stringPreferencesKey("default_engine_id")
        val SITE_ENGINE_OVERRIDES = stringPreferencesKey("site_engine_overrides")
        val GAMBLING_PROTECTION_ENABLED = booleanPreferencesKey("gambling_protection_enabled")
        val PERFORMANCE_MODE = stringPreferencesKey("performance_mode")
        val HAS_CALIBRATED_DEVICE = booleanPreferencesKey("has_calibrated_device")
        val LAST_SYNC_AT = longPreferencesKey("last_sync_at")
        val LAST_UPDATE_CHECK_AT = longPreferencesKey("last_update_check_at")
    }

    val settingsFlow: Flow<AppSettings> = context.nivoraPrefs.data.map { prefs ->
        val modeName = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        val theme = ThemeMode.entries.firstOrNull { it.name == modeName } ?: ThemeMode.DARK
        val overridesJson = prefs[Keys.SITE_ENGINE_OVERRIDES].orEmpty()
        val overrides = parseOverrides(overridesJson)
        AppSettings(
            themeMode = theme,
            fontScale = prefs[Keys.FONT_SCALE] ?: 100,
            desktopMode = prefs[Keys.DESKTOP_MODE] ?: false,
            defaultEngineId = prefs[Keys.DEFAULT_ENGINE_ID] ?: "google",
            perSiteEngineOverrides = overrides,
            gamblingProtectionEnabled = prefs[Keys.GAMBLING_PROTECTION_ENABLED] ?: true,
            performanceMode = prefs[Keys.PERFORMANCE_MODE] ?: "AUTO",
            hasCalibratedDevice = prefs[Keys.HAS_CALIBRATED_DEVICE] ?: false,
            lastSyncAt = prefs[Keys.LAST_SYNC_AT],
            lastUpdateCheckAt = prefs[Keys.LAST_UPDATE_CHECK_AT]
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.nivoraPrefs.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setFontScale(scale: Int) {
        val allowed = if (scale in listOf(85, 100, 115, 130)) scale else 100
        context.nivoraPrefs.edit { it[Keys.FONT_SCALE] = allowed }
    }

    suspend fun setDesktopMode(enabled: Boolean) {
        context.nivoraPrefs.edit { it[Keys.DESKTOP_MODE] = enabled }
    }

    suspend fun setDefaultEngineId(engineId: String) {
        context.nivoraPrefs.edit { it[Keys.DEFAULT_ENGINE_ID] = engineId }
    }

    suspend fun setSiteEngineOverride(domain: String, engineId: String?) {
        context.nivoraPrefs.edit { prefs ->
            val current = parseOverrides(prefs[Keys.SITE_ENGINE_OVERRIDES].orEmpty()).toMutableMap()
            if (engineId == null) current.remove(domain) else current[domain] = engineId
            val json = JSONObject()
            current.forEach { (k, v) -> json.put(k, v) }
            prefs[Keys.SITE_ENGINE_OVERRIDES] = json.toString()
        }
    }

    suspend fun setGamblingProtectionEnabled(enabled: Boolean) {
        context.nivoraPrefs.edit { it[Keys.GAMBLING_PROTECTION_ENABLED] = enabled }
    }

    suspend fun setPerformanceMode(modeName: String) {
        context.nivoraPrefs.edit { it[Keys.PERFORMANCE_MODE] = modeName }
    }

    suspend fun setHasCalibratedDevice(calibrated: Boolean) {
        context.nivoraPrefs.edit { it[Keys.HAS_CALIBRATED_DEVICE] = calibrated }
    }

    suspend fun setLastSyncAt(epochMillis: Long) {
        context.nivoraPrefs.edit { it[Keys.LAST_SYNC_AT] = epochMillis }
    }

    suspend fun setLastUpdateCheckAt(epochMillis: Long) {
        context.nivoraPrefs.edit { it[Keys.LAST_UPDATE_CHECK_AT] = epochMillis }
    }

    private fun parseOverrides(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        return try {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { key ->
                    val value = obj.optString(key)
                    if (value.isNotBlank()) put(key, value)
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }
}
