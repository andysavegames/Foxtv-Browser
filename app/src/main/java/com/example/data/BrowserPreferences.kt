package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.remote.RemoteKeyBinding
import com.example.remote.RemoteKeyRegistry
import com.example.viewmodel.CursorSpeed
import com.example.viewmodel.DownloadDeleteBehavior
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
    val fastAdBlockEnabled: Boolean = true,
    val fastAdBlockConfigured: Boolean = false,
    val remoteNavMode: RemoteNavMode = RemoteNavMode.CURSOR,
    val cursorSpeed: CursorSpeed = CursorSpeed.NORMAL,
    val textZoomPercent: Int = 105,
    val ublockAutoInstallCompleted: Boolean = false,
    val defaultBookmarksCleared: Boolean = false,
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
    val downloadDeleteBehavior: DownloadDeleteBehavior = DownloadDeleteBehavior.ASK,
    val downloadFolderTreeUri: String = "",
    val downloadFolderLabel: String = "",
    val organizeDownloadsByCategory: Boolean = true,
    // Display & Toolbar Preferences
    val screenOrientationMode: ScreenOrientationMode = ScreenOrientationMode.AUTO,
    val autoHideToolbar: Boolean = false,
    val autoUiScale: Boolean = true,
    val uiScalePercent: Int = 100,
    val hasSeenWebHint: Boolean = false,
    val showToolbarNavMode: Boolean = true,
    val showToolbarDesktopMode: Boolean = true,
    val showToolbarBookmark: Boolean = true,
    val showToolbarDownloads: Boolean = true,
    val showToolbarExtensions: Boolean = true,
    val showToolbarTabs: Boolean = true,
    // Custom TV Remote Button Remappings (keyCode -> Press / Press & Hold)
    val remoteKeyBindings: Map<Int, RemoteKeyBinding> = emptyMap(),
    // GitHub App Updater
    val githubVersionJsonUrl: String = com.example.updater.GitHubUpdater.DEFAULT_VERSION_JSON_URL,
    val betaUpdatesEnabled: Boolean = false,
)

class BrowserPreferences(private val context: Context) {
    private object Keys {
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val DESKTOP_MODE = booleanPreferencesKey("desktop_mode")
        val TRACKER_SHIELD = booleanPreferencesKey("tracker_shield")
        val FAST_ADBLOCK_ENABLED = booleanPreferencesKey("fast_adblock_enabled")
        val FAST_ADBLOCK_CONFIGURED = booleanPreferencesKey("fast_adblock_configured")
        val REMOTE_NAV_MODE = stringPreferencesKey("remote_nav_mode")
        val CURSOR_SPEED = stringPreferencesKey("cursor_speed")
        val TEXT_ZOOM = intPreferencesKey("text_zoom")
        val UBLOCK_AUTO_INSTALLED = booleanPreferencesKey("ublock_auto_installed")
        val DEFAULT_BOOKMARKS_CLEARED = booleanPreferencesKey("default_bookmarks_cleared")
        val HOME_WALLPAPER = stringPreferencesKey("home_wallpaper")
        val SHOW_HOME_CLOCK = booleanPreferencesKey("show_home_clock")
        val SHOW_HOME_QUICK_ACTIONS = booleanPreferencesKey("show_home_quick_actions")
        val SHOW_HOME_RECENTS = booleanPreferencesKey("show_home_recents")
        val HOME_GRID_COLUMNS = stringPreferencesKey("home_grid_columns")
        val HOME_CARD_SIZE = stringPreferencesKey("home_card_size")
        val DOWNLOAD_HANDLER_MODE = stringPreferencesKey("download_handler_mode")
        val DOWNLOAD_THREAD_COUNT = intPreferencesKey("download_thread_count")
        val DOWNLOAD_DELETE_BEHAVIOR = stringPreferencesKey("download_delete_behavior")
        val DOWNLOAD_FOLDER_TREE_URI = stringPreferencesKey("download_folder_tree_uri")
        val DOWNLOAD_FOLDER_LABEL = stringPreferencesKey("download_folder_label")
        val ORGANIZE_DOWNLOADS_BY_CATEGORY = booleanPreferencesKey("organize_downloads_by_category")
        val SCREEN_ORIENTATION_MODE = stringPreferencesKey("screen_orientation_mode")
        val AUTO_HIDE_TOOLBAR = booleanPreferencesKey("auto_hide_toolbar")
        val AUTO_UI_SCALE = booleanPreferencesKey("auto_ui_scale")
        val UI_SCALE_PERCENT = intPreferencesKey("ui_scale_percent")
        val HAS_SEEN_WEB_HINT = booleanPreferencesKey("has_seen_web_hint")
        val SHOW_TOOLBAR_NAV_MODE = booleanPreferencesKey("show_toolbar_nav_mode")
        val SHOW_TOOLBAR_DESKTOP_MODE = booleanPreferencesKey("show_toolbar_desktop_mode")
        val SHOW_TOOLBAR_BOOKMARK = booleanPreferencesKey("show_toolbar_bookmark")
        val SHOW_TOOLBAR_DOWNLOADS = booleanPreferencesKey("show_toolbar_downloads")
        val SHOW_TOOLBAR_EXTENSIONS = booleanPreferencesKey("show_toolbar_extensions")
        val SHOW_TOOLBAR_TABS = booleanPreferencesKey("show_toolbar_tabs")
        val REMOTE_KEY_BINDINGS = stringPreferencesKey("remote_key_bindings")
        val GITHUB_VERSION_JSON_URL = stringPreferencesKey("github_version_json_url")
        val BETA_UPDATES_ENABLED = booleanPreferencesKey("beta_updates_enabled")
    }

    val settingsFlow: Flow<BrowserSettings> = context.browserDataStore.data.map { prefs ->
        BrowserSettings(
            searchEngine = prefs[Keys.SEARCH_ENGINE]
                ?.let { runCatching { SearchEngine.valueOf(it) }.getOrNull() }
                ?: SearchEngine.DUCKDUCKGO,
            desktopMode = prefs[Keys.DESKTOP_MODE] ?: true,
            trackerShieldEnabled = prefs[Keys.TRACKER_SHIELD] ?: true,
            fastAdBlockEnabled = prefs[Keys.FAST_ADBLOCK_ENABLED] ?: true,
            fastAdBlockConfigured = prefs[Keys.FAST_ADBLOCK_CONFIGURED] ?: false,
            remoteNavMode = prefs[Keys.REMOTE_NAV_MODE]
                ?.let { runCatching { RemoteNavMode.valueOf(it) }.getOrNull() }
                ?: RemoteNavMode.CURSOR,
            cursorSpeed = prefs[Keys.CURSOR_SPEED]
                ?.let { runCatching { CursorSpeed.valueOf(it) }.getOrNull() }
                ?: CursorSpeed.NORMAL,
            textZoomPercent = (prefs[Keys.TEXT_ZOOM] ?: 105).coerceIn(75, 160),
            ublockAutoInstallCompleted = prefs[Keys.UBLOCK_AUTO_INSTALLED] ?: false,
            defaultBookmarksCleared = prefs[Keys.DEFAULT_BOOKMARKS_CLEARED] ?: false,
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
            downloadDeleteBehavior = prefs[Keys.DOWNLOAD_DELETE_BEHAVIOR]
                ?.let { runCatching { DownloadDeleteBehavior.valueOf(it) }.getOrNull() }
                ?: DownloadDeleteBehavior.ASK,
            downloadFolderTreeUri = prefs[Keys.DOWNLOAD_FOLDER_TREE_URI].orEmpty(),
            downloadFolderLabel = prefs[Keys.DOWNLOAD_FOLDER_LABEL].orEmpty(),
            organizeDownloadsByCategory = prefs[Keys.ORGANIZE_DOWNLOADS_BY_CATEGORY] ?: true,
            screenOrientationMode = prefs[Keys.SCREEN_ORIENTATION_MODE]
                ?.let { runCatching { ScreenOrientationMode.valueOf(it) }.getOrNull() }
                ?: ScreenOrientationMode.AUTO,
            autoHideToolbar = prefs[Keys.AUTO_HIDE_TOOLBAR] ?: false,
            autoUiScale = prefs[Keys.AUTO_UI_SCALE] ?: true,
            uiScalePercent = (prefs[Keys.UI_SCALE_PERCENT] ?: 100).coerceIn(30, 100),
            hasSeenWebHint = prefs[Keys.HAS_SEEN_WEB_HINT] ?: false,
            showToolbarNavMode = prefs[Keys.SHOW_TOOLBAR_NAV_MODE] ?: true,
            showToolbarDesktopMode = prefs[Keys.SHOW_TOOLBAR_DESKTOP_MODE] ?: true,
            showToolbarBookmark = prefs[Keys.SHOW_TOOLBAR_BOOKMARK] ?: true,
            showToolbarDownloads = prefs[Keys.SHOW_TOOLBAR_DOWNLOADS] ?: true,
            showToolbarExtensions = prefs[Keys.SHOW_TOOLBAR_EXTENSIONS] ?: true,
            showToolbarTabs = prefs[Keys.SHOW_TOOLBAR_TABS] ?: true,
            remoteKeyBindings = RemoteKeyRegistry.decodeBindings(prefs[Keys.REMOTE_KEY_BINDINGS].orEmpty()),
            githubVersionJsonUrl = prefs[Keys.GITHUB_VERSION_JSON_URL]
                ?.takeIf { it.isNotBlank() }
                ?: com.example.updater.GitHubUpdater.DEFAULT_VERSION_JSON_URL,
            betaUpdatesEnabled = prefs[Keys.BETA_UPDATES_ENABLED] ?: false,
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

    suspend fun setFastAdBlockEnabled(enabled: Boolean) {
        context.browserDataStore.edit {
            it[Keys.FAST_ADBLOCK_ENABLED] = enabled
            it[Keys.FAST_ADBLOCK_CONFIGURED] = true
        }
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

    suspend fun setDefaultBookmarksCleared(cleared: Boolean) {
        context.browserDataStore.edit { it[Keys.DEFAULT_BOOKMARKS_CLEARED] = cleared }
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

    suspend fun setDownloadDeleteBehavior(behavior: DownloadDeleteBehavior) {
        context.browserDataStore.edit { it[Keys.DOWNLOAD_DELETE_BEHAVIOR] = behavior.name }
    }

    suspend fun setDownloadFolder(treeUri: String, displayLabel: String) {
        context.browserDataStore.edit {
            it[Keys.DOWNLOAD_FOLDER_TREE_URI] = treeUri
            it[Keys.DOWNLOAD_FOLDER_LABEL] = displayLabel
        }
    }

    suspend fun setOrganizeDownloadsByCategory(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.ORGANIZE_DOWNLOADS_BY_CATEGORY] = enabled }
    }

    suspend fun setAutoHideToolbar(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.AUTO_HIDE_TOOLBAR] = enabled }
    }

    suspend fun setShowToolbarNavMode(show: Boolean) {
        context.browserDataStore.edit { it[Keys.SHOW_TOOLBAR_NAV_MODE] = show }
    }

    suspend fun setShowToolbarDesktopMode(show: Boolean) {
        context.browserDataStore.edit { it[Keys.SHOW_TOOLBAR_DESKTOP_MODE] = show }
    }

    suspend fun setShowToolbarBookmark(show: Boolean) {
        context.browserDataStore.edit { it[Keys.SHOW_TOOLBAR_BOOKMARK] = show }
    }

    suspend fun setShowToolbarDownloads(show: Boolean) {
        context.browserDataStore.edit { it[Keys.SHOW_TOOLBAR_DOWNLOADS] = show }
    }

    suspend fun setShowToolbarExtensions(show: Boolean) {
        context.browserDataStore.edit { it[Keys.SHOW_TOOLBAR_EXTENSIONS] = show }
    }

    suspend fun setShowToolbarTabs(show: Boolean) {
        context.browserDataStore.edit { it[Keys.SHOW_TOOLBAR_TABS] = show }
    }

    suspend fun setAutoUiScale(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.AUTO_UI_SCALE] = enabled }
    }

    suspend fun setUiScalePercent(percent: Int) {
        context.browserDataStore.edit {
            it[Keys.AUTO_UI_SCALE] = false
            it[Keys.UI_SCALE_PERCENT] = percent.coerceIn(30, 100)
        }
    }

    suspend fun setHasSeenWebHint(seen: Boolean) {
        context.browserDataStore.edit { it[Keys.HAS_SEEN_WEB_HINT] = seen }
    }

    suspend fun setRemoteKeyBindings(bindings: Map<Int, RemoteKeyBinding>) {
        context.browserDataStore.edit {
            it[Keys.REMOTE_KEY_BINDINGS] = RemoteKeyRegistry.encodeBindings(bindings)
        }
    }

    suspend fun setGithubVersionJsonUrl(url: String) {
        context.browserDataStore.edit {
            it[Keys.GITHUB_VERSION_JSON_URL] = url.trim().ifBlank {
                com.example.updater.GitHubUpdater.DEFAULT_VERSION_JSON_URL
            }
        }
    }

    suspend fun setBetaUpdatesEnabled(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.BETA_UPDATES_ENABLED] = enabled }
    }
}
