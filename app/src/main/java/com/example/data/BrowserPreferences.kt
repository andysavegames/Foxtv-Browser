package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.viewmodel.CursorSpeed
import com.example.viewmodel.RemoteNavMode
import com.example.viewmodel.SearchEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.browserDataStore by preferencesDataStore(name = "foxtv_settings")

data class BrowserSettings(
    val searchEngine: SearchEngine = SearchEngine.DUCKDUCKGO,
    val desktopMode: Boolean = true,
    val trackerShieldEnabled: Boolean = true,
    val remoteNavMode: RemoteNavMode = RemoteNavMode.CURSOR,
    val cursorSpeed: CursorSpeed = CursorSpeed.NORMAL,
    val textZoomPercent: Int = 105,
    val ublockAutoInstallCompleted: Boolean = false,
)

class BrowserPreferences(private val context: Context) {
    private object Keys {
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val DESKTOP_MODE = booleanPreferencesKey("desktop_mode")
        val TRACKER_SHIELD = booleanPreferencesKey("tracker_shield")
        val REMOTE_NAV_MODE = stringPreferencesKey("remote_nav_mode")
        val CURSOR_SPEED = stringPreferencesKey("cursor_speed")
        val TEXT_ZOOM = intPreferencesKey("text_zoom")
        val UBLOCK_AUTO_INSTALLED = booleanPreferencesKey("ublock_auto_installed")
    }

    val settingsFlow: Flow<BrowserSettings> = context.browserDataStore.data.map { prefs ->
        BrowserSettings(
            searchEngine = prefs[Keys.SEARCH_ENGINE]
                ?.let { runCatching { SearchEngine.valueOf(it) }.getOrNull() }
                ?: SearchEngine.DUCKDUCKGO,
            desktopMode = prefs[Keys.DESKTOP_MODE] ?: true,
            trackerShieldEnabled = prefs[Keys.TRACKER_SHIELD] ?: true,
            remoteNavMode = prefs[Keys.REMOTE_NAV_MODE]
                ?.let { runCatching { RemoteNavMode.valueOf(it) }.getOrNull() }
                ?: RemoteNavMode.CURSOR,
            cursorSpeed = prefs[Keys.CURSOR_SPEED]
                ?.let { runCatching { CursorSpeed.valueOf(it) }.getOrNull() }
                ?: CursorSpeed.NORMAL,
            textZoomPercent = (prefs[Keys.TEXT_ZOOM] ?: 105).coerceIn(75, 160),
            ublockAutoInstallCompleted = prefs[Keys.UBLOCK_AUTO_INSTALLED] ?: false,
        )
    }

    suspend fun setSearchEngine(engine: SearchEngine) {
        context.browserDataStore.edit { it[Keys.SEARCH_ENGINE] = engine.name }
    }

    suspend fun setDesktopMode(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.DESKTOP_MODE] = enabled }
    }

    suspend fun setTrackerShield(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.TRACKER_SHIELD] = enabled }
    }

    suspend fun setRemoteNavMode(mode: RemoteNavMode) {
        context.browserDataStore.edit { it[Keys.REMOTE_NAV_MODE] = mode.name }
    }

    suspend fun setCursorSpeed(speed: CursorSpeed) {
        context.browserDataStore.edit { it[Keys.CURSOR_SPEED] = speed.name }
    }

    suspend fun setTextZoom(percent: Int) {
        context.browserDataStore.edit { it[Keys.TEXT_ZOOM] = percent.coerceIn(75, 160) }
    }

    suspend fun setUblockAutoInstallCompleted(completed: Boolean) {
        context.browserDataStore.edit { it[Keys.UBLOCK_AUTO_INSTALLED] = completed }
    }
}
