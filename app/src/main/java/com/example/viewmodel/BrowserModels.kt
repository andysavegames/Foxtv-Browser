package com.example.viewmodel

import com.example.data.BookmarkEntity
import com.example.data.BrowserSettings
import com.example.data.HistoryEntity
import com.example.gecko.ExtensionInstallPrompt
import com.example.gecko.InstalledExtensionUi
import com.example.remote.RemoteAction
import com.example.remote.RemotePressType
import com.example.updater.AppUpdateInfo
import java.util.UUID

enum class SearchEngine(val label: String, val searchUrlTemplate: String) {
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=%s"),
    GOOGLE("Google", "https://www.google.com/search?q=%s"),
    WIKIPEDIA("Wikipedia", "https://en.wikipedia.org/w/index.php?search=%s"),
    BING("Bing", "https://www.bing.com/search?q=%s"),
}

enum class RemoteNavMode(val label: String) {
    CURSOR("Virtual Cursor"),
    DPAD_SCROLL("D-Pad Scroll & Links"),
}

enum class CursorSpeed(val label: String, val stepFraction: Float) {
    SLOW("Precise", 0.022f),
    NORMAL("Balanced", 0.036f),
    FAST("Swift", 0.055f),
}

enum class ScreenOrientationMode(val label: String) {
    AUTO("Auto"),
    LANDSCAPE("Landscape"),
    PORTRAIT("Portrait"),
}

enum class HomeWallpaper(val label: String, val subtitle: String) {
    OBSIDIAN_PURE("Obsidian", "Pure dark calm"),
    EMBER_DUSK("Ember Dusk", "Subtle warm glow"),
    DEEP_INDIGO("Deep Indigo", "Cool midnight aura"),
    SLATE_WAVES("Slate Waves", "Minimal silk waves"),
    CINEMA_HORIZON("Horizon", "Ambient cinema art"),
}

enum class HomeCardSize(val label: String, val heightDp: Int, val iconSizeDp: Int) {
    COMPACT("Compact", 82, 36),
    BALANCED("Balanced", 104, 44),
    LARGE("Large", 128, 52),
}

enum class HomeGridColumns(val label: String, val tvColumns: Int, val compactColumns: Int) {
    AUTO("Auto", 4, 2),
    THREE("3 Cols", 3, 2),
    FOUR("4 Cols", 4, 2),
    FIVE("5 Cols", 5, 3),
}

enum class DownloadHandlerMode(val label: String) {
    ASK("Ask Each Time"),
    BUILTIN("FoxTV Turbo"),
    ABDM("AB Download Mgr"),
}

enum class DownloadDeleteBehavior(val label: String) {
    ASK("Ask"),
    HISTORY_ONLY("History Only"),
    PERMANENT("Permanent"),
}

enum class DownloadStatus(val label: String) {
    QUEUED("Queued"),
    DOWNLOADING("Downloading"),
    PAUSED("Paused"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    SENT_TO_ABDM("Sent to ABDM"),
}

data class DownloadUiItem(
    val id: String,
    val url: String,
    val fileName: String,
    val mimeType: String,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val status: DownloadStatus,
    val partCount: Int,
    val supportsRange: Boolean,
    val localPath: String,
    val publicUri: String?,
    val errorMessage: String?,
    val speedBytesPerSec: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val progressFraction: Float
        get() = when {
            status == DownloadStatus.COMPLETED -> 1f
            totalBytes > 0L -> (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }
}

data class PendingDownloadRequest(
    val url: String,
    val fileName: String,
    val mimeType: String,
    val contentLength: Long,
)

data class DownloadPopupState(
    val fileName: String,
    val activeCount: Int,
    val isCompleted: Boolean = false,
)

enum class BrowserPanel {
    NONE,
    DOWNLOADS,
    CUSTOMIZE_HOME,
    EXTENSIONS,
    TABS,
    BOOKMARKS,
    HISTORY,
    SETTINGS,
    REMOTE_GUIDE,
    REMOTE_KEYMAP,
}

data class RemoteKeyEditTarget(
    val keyCode: Int,
    val pressType: RemotePressType,
)

data class RemoteShortcutFeedback(
    val action: RemoteAction,
    val message: String,
    val keyLabel: String,
    val isLongPress: Boolean,
    val timestampMs: Long = System.currentTimeMillis(),
)

sealed interface BrowserUiEvent {
    data object TriggerVoiceSearch : BrowserUiEvent
    data object FocusAddressBar : BrowserUiEvent
}

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "New Tab",
    val url: String = "",
    val isHome: Boolean = true,
    val isPrivate: Boolean = false,
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecure: Boolean = true,
    val blockedTrackers: Int = 0,
)

data class BrowserUiState(
    val tabs: List<BrowserTab> = listOf(BrowserTab()),
    val activeTabId: String = "",
    val addressInput: String = "",
    val isEditingAddress: Boolean = false,
    val activePanel: BrowserPanel = BrowserPanel.NONE,
    val bookmarks: List<BookmarkEntity> = emptyList(),
    val recentHistory: List<HistoryEntity> = emptyList(),
    val downloads: List<DownloadUiItem> = emptyList(),
    val pendingDownload: PendingDownloadRequest? = null,
    val pendingDeleteDownload: DownloadUiItem? = null,
    val isAbdmInstalled: Boolean = false,
    val editingShortcut: BookmarkEntity? = null,
    val showAddShortcutDialog: Boolean = false,
    val settings: BrowserSettings = BrowserSettings(),
    val installedExtensions: List<InstalledExtensionUi> = emptyList(),
    val installingExtensionKeys: Set<String> = emptySet(),
    val pendingExtensionPrompt: ExtensionInstallPrompt? = null,
    val extensionError: String? = null,
    val isFullscreenVideo: Boolean = false,
    val isToolbarHidden: Boolean = false,
    val cursorXFraction: Float = 0.5f,
    val cursorYFraction: Float = 0.45f,
    val cursorClickSeq: Int = 0,
    val isWebFocused: Boolean = false,
    val statusBanner: String? = null,
    val downloadPopup: DownloadPopupState? = null,
    val cacheSizeBytes: Long = 0L,
    val isClearingStorage: Boolean = false,
    val isCapturingRemoteKey: Boolean = false,
    val editingRemoteKeySlot: RemoteKeyEditTarget? = null,
    val customCapturedKeyCodes: List<Int> = emptyList(),
    val remoteShortcutFeedback: RemoteShortcutFeedback? = null,
    val updateInfo: AppUpdateInfo? = null,
    val isCheckingUpdate: Boolean = false,
    val updateError: String? = null,
) {
    val activeTab: BrowserTab
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

    val activeExtensionsCount: Int
        get() = installedExtensions.count { it.enabled }

    val activeDownloadsCount: Int
        get() = downloads.count {
            it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
        }

    val isCurrentPageBookmarked: Boolean
        get() {
            val currentUrl = activeTab.url.trimEnd('/')
            if (currentUrl.isEmpty() || activeTab.isHome) return false
            return bookmarks.any { it.url.trimEnd('/').equals(currentUrl, ignoreCase = true) }
        }
}

sealed interface WebCommand {
    val tabId: String

    data class LoadUrl(override val tabId: String, val url: String) : WebCommand
    data class GoBack(override val tabId: String) : WebCommand
    data class GoForward(override val tabId: String) : WebCommand
    data class Reload(override val tabId: String) : WebCommand
    data class StopLoading(override val tabId: String) : WebCommand
    data class ClickAt(override val tabId: String, val xFraction: Float, val yFraction: Float) : WebCommand
    data class ScrollBy(override val tabId: String, val dx: Int, val dy: Int) : WebCommand
    data class FocusNextLink(override val tabId: String) : WebCommand
    data class FocusPrevLink(override val tabId: String) : WebCommand
    data class ClickFocusedLink(override val tabId: String) : WebCommand
    data class ExitFullscreen(override val tabId: String) : WebCommand
    data class ScrollToTop(override val tabId: String) : WebCommand
}
