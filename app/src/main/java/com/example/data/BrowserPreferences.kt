package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.viewmodel.CursorSpeed
import com.example.viewmodel.DownloadHandlerMode
import com.example.viewmodel.HomeCardSize
import com.example.viewmodel.HomeGridColumns
import com.example.viewmodel.HomeWallpaper
import com.example.viewmodel.RemoteNavMode
import com.example.viewmodel.ScreenOrientationMode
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
    // Home Screen Customization
    val homeWallpaper: HomeWallpaper = HomeWallpaper.SLATE_WAVES,
    val showHomeClock: Boolean = true,
    val showHomeQuickActions: Boolean = true,
    val showHomeRecents: Boolean = true,
    val homeGridColumns: HomeGridColumns = HomeGridColumns.AUTO,
    val homeCardSize: HomeCardSize = HomeCardSize.BALANCED,
    // Download Manager Preferences
    val downloadHandlerMode: DownloadHandlerMode = DownloadHandlerMode.ASK,
    val downloadThreadCount: Int = 4,
    // Display Orientation (Auto / Landscape / Portrait)
    val screenOrientationMode: ScreenOrientationMode = ScreenOrientationMode.AUTO,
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
        val HOME_WALLPAPER = stringPreferencesKey("home_wallpaper")
        val SHOW_HOME_CLOCK = booleanPreferencesKey("show_home_clock")
        val SHOW_HOME_QUICK_ACTIONS = booleanPreferencesKey("show_home_quick_actions")
        val SHOW_HOME_RECENTS = booleanPreferencesKey("show_home_recents")
        val HOME_GRID_COLUMNS = stringPreferencesKey("home_grid_columns")
        val HOME_CARD_SIZE = stringPreferencesKey("home_card_size")
        val DOWNLOAD_HANDLER_MODE = stringPreferencesKey("download_handler_mode")
        val DOWNLOAD_THREAD_COUNT = intPreferencesKey("download_thread_count")
        val SCREEN_ORIENTATION_MODE = stringPreferencesKey("screen_orientation_mode")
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
            homeWallpaper = prefs[Keys.HOME_WALLPAPER]
                ?.let { runCatching { HomeWallpaper.valueOf(it) }.getOrNull() }
                ?: HomeWallpaper.SLATE_WAVES,
            showHomeClock = prefs[Keys.SHOW_HOME_CLOCK] ?: true,
            showHomeQuickActions = prefs[Keys.SHOW_HOME_QUICK_ACTIONS] ?: true,
            showHomeRecents = prefs[Keys.SHOW_HOME_RECENTS] ?: true,
            homeGridColumns = prefs[Keys.HOME_GRID_COLUMNS]
                ?.let { runCatching { HomeGridColumns.valueOf(it) }.getOrNull() }
                ?: HomeGridColumns.AUTO,
            homeCardSize = prefs[Keys.HOME_CARD_SIZE]
                ?.let { runCatching { HomeCardSize.valueOf(it) }.getOrNull() }
                ?: HomeCardSize.BALANCED,
            downloadHandlerMode = prefs[Keys.DOWNLOAD_HANDLER_MODE]
                ?.let { runCatching { DownloadHandlerMode.valueOf(it) }.getOrNull() }
                ?: DownloadHandlerMode.ASK,
            downloadThreadCount = (prefs[Keys.DOWNLOAD_THREAD_COUNT] ?: 4).coerceIn(1, 8),
            screenOrientationMode = prefs[Keys.SCREEN_ORIENTATION_MODE]
                ?.let { runCatching { ScreenOrientationMode.valueOf(it) }.getOrNull() }
                ?: ScreenOrientationMode.AUTO,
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

    suspend fun setHomeWallpaper(wallpaper: HomeWallpaper) {
        context.browserDataStore.edit { it[Keys.HOME_WALLPAPER] = wallpaper.name }
    }

    suspend fun setShowHomeClock(show: Boolean) {
        context.browserDataStore.edit { it[Keys.SHOW_HOME_CLOCK] = show }
    }

    suspend fun setShowHomeQuickActions(show: Boolean) {
        context.browserDataStore.edit { it[Keys.SHOW_HOME_QUICK_ACTIONS] = show }
    }

    suspend fun setShowHomeRecents(show: Boolean) {
        context.browserDataStore.edit { it[Keys.SHOW_HOME_RECENTS] = show }
    }

    suspend fun setHomeGridColumns(columns: HomeGridColumns) {
        context.browserDataStore.edit { it[Keys.HOME_GRID_COLUMNS] = columns.name }
    }

    suspend fun setHomeCardSize(size: HomeCardSize) {
        context.browserDataStore.edit { it[Keys.HOME_CARD_SIZE] = size.name }
    }

    suspend fun setDownloadHandlerMode(mode: DownloadHandlerMode) {
        context.browserDataStore.edit { it[Keys.DOWNLOAD_HANDLER_MODE] = mode.name }
    }

    suspend fun setDownloadThreadCount(threads: Int) {
        context.browserDataStore.edit { it[Keys.DOWNLOAD_THREAD_COUNT] = threads.coerceIn(1, 8) }
    }

    suspend fun setScreenOrientationMode(mode: ScreenOrientationMode) {
        context.browserDataStore.edit { it[Keys.SCREEN_ORIENTATION_MODE] = mode.name }
    }
}
