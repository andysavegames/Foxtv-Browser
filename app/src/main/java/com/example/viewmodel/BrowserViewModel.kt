package com.example.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.BrowserRepository
import com.example.gecko.FeaturedExtension
import com.example.gecko.GeckoExtensionManager
import com.example.gecko.InstalledExtensionUi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BrowserViewModel(
    private val repository: BrowserRepository,
    private val extensionManager: GeckoExtensionManager,
) : ViewModel() {

    private val initialTab = BrowserTab()
    private val _uiState = MutableStateFlow(
        BrowserUiState(
            tabs = listOf(initialTab),
            activeTabId = initialTab.id,
        )
    )
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    private val _webCommands = MutableSharedFlow<WebCommand>(extraBufferCapacity = 32)
    val webCommands: SharedFlow<WebCommand> = _webCommands.asSharedFlow()

    private var statusJob: Job? = null

    init {
        viewModelScope.launch {
            repository.seedDefaultBookmarksIfEmpty()
        }
        viewModelScope.launch {
            repository.bookmarks.collect { items ->
                _uiState.update { it.copy(bookmarks = items) }
            }
        }
        viewModelScope.launch {
            repository.recentHistory.collect { items ->
                _uiState.update { it.copy(recentHistory = items) }
            }
        }
        viewModelScope.launch {
            repository.settings.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
        viewModelScope.launch {
            extensionManager.extensions.collect { items ->
                _uiState.update { it.copy(installedExtensions = items) }
            }
        }
        viewModelScope.launch {
            extensionManager.installingKeys.collect { keys ->
                _uiState.update { it.copy(installingExtensionKeys = keys) }
            }
        }
        viewModelScope.launch {
            extensionManager.pendingPrompt.collect { prompt ->
                _uiState.update { it.copy(pendingExtensionPrompt = prompt) }
            }
        }
        viewModelScope.launch {
            extensionManager.errorMessage.collect { err ->
                _uiState.update { it.copy(extensionError = err) }
            }
        }
        // Auto-install uBlock Origin on first launch once persisted preferences load
        viewModelScope.launch {
            val initialSettings = repository.settings.first()
            extensionManager.autoInstallUblockIfNeeded(
                alreadyCompleted = initialSettings.ublockAutoInstallCompleted,
                onCompleted = {
                    viewModelScope.launch {
                        repository.setUblockAutoInstallCompleted(true)
                    }
                },
                onStatus = { msg -> showStatus(msg) },
            )
        }
    }

    fun submitAddress(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return
        val resolvedUrl = resolveInputToUrl(trimmed, _uiState.value.settings.searchEngine)
        openUrlInActiveTab(resolvedUrl)
    }

    fun openUrlInActiveTab(url: String) {
        val currentState = _uiState.value
        val activeId = currentState.activeTab.id
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == activeId) {
                        tab.copy(
                            url = url,
                            isHome = false,
                            isLoading = true,
                            progress = 15,
                            isSecure = url.startsWith("https://", ignoreCase = true) ||
                                url.startsWith("moz-extension://", ignoreCase = true),
                            blockedTrackers = 0,
                        )
                    } else tab
                },
                addressInput = url,
                isEditingAddress = false,
                activePanel = BrowserPanel.NONE,
                cursorXFraction = 0.5f,
                cursorYFraction = 0.42f,
            )
        }
        _webCommands.tryEmit(WebCommand.LoadUrl(activeId, url))
    }

    fun navigateHome() {
        val activeId = _uiState.value.activeTab.id
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == activeId) {
                        tab.copy(
                            isHome = true,
                            title = if (tab.isPrivate) "Private Tab" else "New Tab",
                            url = "",
                            isLoading = false,
                            progress = 0,
                            blockedTrackers = 0,
                        )
                    } else tab
                },
                addressInput = "",
                isEditingAddress = false,
                activePanel = BrowserPanel.NONE,
                isFullscreenVideo = false,
                isWebFocused = false,
            )
        }
    }

    fun updateAddressInput(value: String) {
        _uiState.update { it.copy(addressInput = value) }
    }

    fun setEditingAddress(editing: Boolean) {
        _uiState.update { state ->
            state.copy(
                isEditingAddress = editing,
                addressInput = state.activeTab.url,
            )
        }
    }

    fun goBack() {
        val tab = _uiState.value.activeTab
        if (tab.isHome) return
        if (tab.canGoBack) {
            _webCommands.tryEmit(WebCommand.GoBack(tab.id))
        } else {
            navigateHome()
        }
    }

    fun goForward() {
        val tab = _uiState.value.activeTab
        if (!tab.isHome && tab.canGoForward) {
            _webCommands.tryEmit(WebCommand.GoForward(tab.id))
        }
    }

    fun reloadOrStop() {
        val tab = _uiState.value.activeTab
        if (tab.isHome) return
        if (tab.isLoading) {
            _webCommands.tryEmit(WebCommand.StopLoading(tab.id))
        } else {
            _webCommands.tryEmit(WebCommand.Reload(tab.id))
        }
    }

    fun exitFullscreenVideo() {
        val tab = _uiState.value.activeTab
        _webCommands.tryEmit(WebCommand.ExitFullscreen(tab.id))
        _uiState.update { it.copy(isFullscreenVideo = false) }
    }

    fun createNewTab(isPrivate: Boolean = false, initialUrl: String? = null) {
        val newTab = BrowserTab(
            title = if (isPrivate) "Private Tab" else "New Tab",
            url = initialUrl.orEmpty(),
            isHome = initialUrl.isNullOrBlank(),
            isPrivate = isPrivate,
            isLoading = !initialUrl.isNullOrBlank(),
            isSecure = initialUrl.isNullOrBlank() ||
                initialUrl.startsWith("https://", ignoreCase = true) ||
                initialUrl.startsWith("moz-extension://", ignoreCase = true),
        )
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs + newTab,
                activeTabId = newTab.id,
                addressInput = newTab.url,
                isEditingAddress = false,
                activePanel = BrowserPanel.NONE,
                isFullscreenVideo = false,
                isWebFocused = !newTab.isHome,
            )
        }
        if (!initialUrl.isNullOrBlank()) {
            _webCommands.tryEmit(WebCommand.LoadUrl(newTab.id, initialUrl))
        }
        showStatus(if (isPrivate) "Private tab opened" else "New tab opened")
    }

    fun selectTab(tabId: String) {
        val target = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return
        _uiState.update { state ->
            state.copy(
                activeTabId = target.id,
                addressInput = target.url,
                isEditingAddress = false,
                activePanel = BrowserPanel.NONE,
                isFullscreenVideo = false,
            )
        }
    }

    fun closeTab(tabId: String) {
        val currentTabs = _uiState.value.tabs
        if (currentTabs.size <= 1) {
            navigateHome()
            return
        }
        val index = currentTabs.indexOfFirst { it.id == tabId }
        if (index == -1) return
        val remaining = currentTabs.filterNot { it.id == tabId }
        val nextActive = if (_uiState.value.activeTabId == tabId) {
            remaining[index.coerceAtMost(remaining.lastIndex)]
        } else {
            remaining.firstOrNull { it.id == _uiState.value.activeTabId } ?: remaining.first()
        }
        _uiState.update { state ->
            state.copy(
                tabs = remaining,
                activeTabId = nextActive.id,
                addressInput = nextActive.url,
                isFullscreenVideo = false,
            )
        }
    }

    fun openPanel(panel: BrowserPanel) {
        if (panel == BrowserPanel.EXTENSIONS) {
            extensionManager.refreshInstalledExtensions()
        }
        _uiState.update { state ->
            val next = if (state.activePanel == panel) BrowserPanel.NONE else panel
            state.copy(activePanel = next, isEditingAddress = false)
        }
    }

    fun closePanel() {
        _uiState.update { it.copy(activePanel = BrowserPanel.NONE) }
    }

    // Firefox Extension Management Actions
    fun installFeaturedExtension(featured: FeaturedExtension) {
        extensionManager.installExtension(
            rawInput = featured.xpiUrl,
            trackingKey = featured.id,
            onSuccess = { msg -> showStatus(msg) },
            onFailure = { msg -> showStatus(msg) },
        )
    }

    fun installCustomExtension(rawInput: String) {
        extensionManager.installExtension(
            rawInput = rawInput,
            trackingKey = "custom_install",
            onSuccess = { msg -> showStatus(msg) },
            onFailure = { msg -> showStatus(msg) },
        )
    }

    fun setExtensionEnabled(extensionId: String, enabled: Boolean) {
        extensionManager.setExtensionEnabled(extensionId, enabled) { msg ->
            showStatus(msg)
        }
    }

    fun setExtensionAllowedInPrivate(extensionId: String, allowed: Boolean) {
        extensionManager.setAllowedInPrivate(extensionId, allowed) { msg ->
            showStatus(msg)
        }
    }

    fun uninstallExtension(extensionId: String) {
        extensionManager.uninstallExtension(extensionId) { msg ->
            showStatus(msg)
        }
    }

    fun openExtensionOptions(extension: InstalledExtensionUi) {
        val optionsUrl = extension.optionsPageUrl
        if (optionsUrl.isNullOrBlank()) {
            showStatus("${extension.name} has no options page")
            return
        }
        createNewTab(isPrivate = false, initialUrl = optionsUrl)
    }

    fun clearExtensionError() {
        extensionManager.clearError()
    }

    fun toggleBookmarkForCurrentPage() {
        val state = _uiState.value
        val tab = state.activeTab
        if (tab.isHome || tab.url.isBlank()) {
            showStatus("Open a webpage first to bookmark it")
            return
        }
        val wasBookmarked = state.isCurrentPageBookmarked
        viewModelScope.launch {
            repository.toggleBookmark(tab.title, tab.url, wasBookmarked)
            showStatus(if (wasBookmarked) "Removed from Bookmarks" else "Pinned to Speed Dial")
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch {
            repository.deleteBookmark(id)
            showStatus("Bookmark removed")
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            repository.deleteHistoryItem(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            showStatus("Browsing history cleared")
        }
    }

    fun toggleRemoteNavMode() {
        val next = if (_uiState.value.settings.remoteNavMode == RemoteNavMode.CURSOR) {
            RemoteNavMode.DPAD_SCROLL
        } else {
            RemoteNavMode.CURSOR
        }
        setRemoteNavMode(next)
    }

    fun setRemoteNavMode(mode: RemoteNavMode) {
        viewModelScope.launch {
            repository.setRemoteNavMode(mode)
            showStatus("Remote mode: ${mode.label}")
        }
    }

    fun setSearchEngine(engine: SearchEngine) {
        viewModelScope.launch { repository.setSearchEngine(engine) }
    }

    fun setDesktopMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDesktopMode(enabled)
            val tab = _uiState.value.activeTab
            if (!tab.isHome) {
                _webCommands.tryEmit(WebCommand.Reload(tab.id))
            }
            showStatus(if (enabled) "TV Desktop Layout ON" else "Mobile Layout ON")
        }
    }

    fun setTrackerShield(enabled: Boolean) {
        viewModelScope.launch {
            repository.setTrackerShield(enabled)
            showStatus(if (enabled) "Tracking Shield ON" else "Tracking Shield OFF")
        }
    }

    fun setCursorSpeed(speed: CursorSpeed) {
        viewModelScope.launch { repository.setCursorSpeed(speed) }
    }

    fun adjustTextZoom(delta: Int) {
        val next = (_uiState.value.settings.textZoomPercent + delta).coerceIn(75, 160)
        viewModelScope.launch { repository.setTextZoom(next) }
    }

    fun toggleRemotePad() {
        _uiState.update { it.copy(showRemotePad = !it.showRemotePad) }
    }

    fun setWebFocused(focused: Boolean) {
        _uiState.update { it.copy(isWebFocused = focused) }
    }

    /**
     * Moves the virtual TV cursor and returns true if the cursor hit the top edge while moving up.
     */
    fun moveCursor(dxSign: Int, dySign: Int, repeatBoost: Float = 1f): Boolean {
        val state = _uiState.value
        val step = state.settings.cursorSpeed.stepFraction * repeatBoost
        val currentX = state.cursorXFraction
        val currentY = state.cursorYFraction

        if (dySign < 0 && currentY <= 0.02f) {
            return true
        }

        val nextX = (currentX + dxSign * step).coerceIn(0.01f, 0.99f)
        val nextY = (currentY + dySign * step).coerceIn(0.01f, 0.99f)

        _uiState.update {
            it.copy(
                cursorXFraction = nextX,
                cursorYFraction = nextY,
            )
        }

        val activeTab = state.activeTab
        if (!activeTab.isHome) {
            val scrollStep = (180 * repeatBoost).toInt()
            if (dySign > 0 && nextY >= 0.86f) {
                _webCommands.tryEmit(WebCommand.ScrollBy(activeTab.id, 0, scrollStep))
            } else if (dySign < 0 && nextY <= 0.14f) {
                _webCommands.tryEmit(WebCommand.ScrollBy(activeTab.id, 0, -scrollStep))
            }
        }
        return false
    }

    fun triggerCursorClick() {
        val state = _uiState.value
        val tab = state.activeTab
        if (!tab.isHome) {
            _webCommands.tryEmit(
                WebCommand.ClickAt(tab.id, state.cursorXFraction, state.cursorYFraction)
            )
        }
    }

    fun scrollWeb(dy: Int) {
        val tab = _uiState.value.activeTab
        if (!tab.isHome) {
            _webCommands.tryEmit(WebCommand.ScrollBy(tab.id, 0, dy))
        }
    }

    fun focusNextWebLink() {
        val tab = _uiState.value.activeTab
        if (!tab.isHome) {
            _webCommands.tryEmit(WebCommand.FocusNextLink(tab.id))
        }
    }

    fun focusPrevWebLink() {
        val tab = _uiState.value.activeTab
        if (!tab.isHome) {
            _webCommands.tryEmit(WebCommand.FocusPrevLink(tab.id))
        }
    }

    fun clickFocusedWebLink() {
        val tab = _uiState.value.activeTab
        if (!tab.isHome) {
            _webCommands.tryEmit(WebCommand.ClickFocusedLink(tab.id))
        }
    }

    // Callbacks from GeckoSessionPool
    fun onPageStarted(tabId: String, url: String) {
        _uiState.update { state ->
            val updatedTabs = state.tabs.map { tab ->
                if (tab.id == tabId) {
                    tab.copy(
                        url = url,
                        isHome = false,
                        isLoading = true,
                        progress = 15,
                        isSecure = url.startsWith("https://", ignoreCase = true) ||
                            url.startsWith("moz-extension://", ignoreCase = true),
                        blockedTrackers = 0,
                    )
                } else tab
            }
            val shouldSyncBar = state.activeTabId == tabId && !state.isEditingAddress
            state.copy(
                tabs = updatedTabs,
                addressInput = if (shouldSyncBar) url else state.addressInput,
            )
        }
    }

    fun onLocationChanged(tabId: String, url: String) {
        if (url.startsWith("about:blank")) return
        _uiState.update { state ->
            val updatedTabs = state.tabs.map { tab ->
                if (tab.id == tabId && !tab.isHome) {
                    tab.copy(
                        url = url,
                        isSecure = url.startsWith("https://", ignoreCase = true) ||
                            url.startsWith("moz-extension://", ignoreCase = true),
                    )
                } else tab
            }
            val shouldSyncBar = state.activeTabId == tabId && !state.isEditingAddress &&
                !state.activeTab.isHome
            state.copy(
                tabs = updatedTabs,
                addressInput = if (shouldSyncBar) url else state.addressInput,
            )
        }
    }

    fun onPageStopped(tabId: String) {
        val tabSnapshot = _uiState.value.tabs.firstOrNull { it.id == tabId }
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) {
                        tab.copy(
                            isLoading = false,
                            progress = 100,
                            title = tab.title.ifBlank { extractHostLabel(tab.url) },
                        )
                    } else tab
                }
            )
        }
        if (tabSnapshot != null &&
            !tabSnapshot.isPrivate &&
            !tabSnapshot.isHome &&
            tabSnapshot.url.isNotBlank() &&
            !tabSnapshot.url.startsWith("moz-extension://")
        ) {
            viewModelScope.launch {
                repository.recordVisit(
                    title = tabSnapshot.title.ifBlank { extractHostLabel(tabSnapshot.url) },
                    url = tabSnapshot.url,
                )
            }
        }
    }

    fun onProgressChanged(tabId: String, progress: Int) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) {
                        tab.copy(
                            progress = progress,
                            isLoading = progress in 1..99,
                        )
                    } else tab
                }
            )
        }
    }

    fun onSecurityChanged(tabId: String, isSecure: Boolean) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) tab.copy(isSecure = isSecure) else tab
                }
            )
        }
    }

    fun onTitleReceived(tabId: String, title: String) {
        if (title.isBlank()) return
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId && !tab.isHome) tab.copy(title = title) else tab
                }
            )
        }
    }

    fun onNavigationHistoryUpdated(tabId: String, canGoBack: Boolean? = null, canGoForward: Boolean? = null) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) {
                        tab.copy(
                            canGoBack = canGoBack ?: tab.canGoBack,
                            canGoForward = canGoForward ?: tab.canGoForward,
                        )
                    } else tab
                }
            )
        }
    }

    fun onFullscreenChanged(tabId: String, fullScreen: Boolean) {
        if (_uiState.value.activeTabId == tabId) {
            _uiState.update { it.copy(isFullscreenVideo = fullScreen) }
        }
    }

    fun onTrackerBlocked(tabId: String) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) tab.copy(blockedTrackers = tab.blockedTrackers + 1) else tab
                }
            )
        }
    }

    fun onSessionRecovered(tabId: String) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) tab.copy(isLoading = false, progress = 100) else tab
                }
            )
        }
        if (_uiState.value.activeTabId == tabId) {
            showStatus("Tab recovered")
        }
    }

    fun onLoadError(tabId: String, uri: String?, message: String) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) tab.copy(isLoading = false, progress = 0) else tab
                }
            )
        }
        if (_uiState.value.activeTabId == tabId && !uri.isNullOrBlank()) {
            showStatus(message)
        }
    }

    fun showStatus(message: String) {
        statusJob?.cancel()
        _uiState.update { it.copy(statusBanner = message) }
        statusJob = viewModelScope.launch {
            delay(2600)
            _uiState.update { it.copy(statusBanner = null) }
        }
    }

    companion object {
        fun resolveInputToUrl(input: String, engine: SearchEngine): String {
            val trimmed = input.trim()
            if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("moz-extension://", ignoreCase = true)
            ) {
                return trimmed
            }
            val hasNoSpaces = !trimmed.contains(" ")
            val looksLikeHost = hasNoSpaces && (
                trimmed.contains(".") ||
                    trimmed.startsWith("localhost", ignoreCase = true)
                )
            return if (looksLikeHost) {
                val scheme = if (trimmed.startsWith("localhost", ignoreCase = true) ||
                    trimmed.matches(Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+(:\\d+)?(/.*)?$"))
                ) "http://" else "https://"
                "$scheme$trimmed"
            } else {
                String.format(engine.searchUrlTemplate, Uri.encode(trimmed))
            }
        }

        private fun extractHostLabel(url: String): String {
            return runCatching { Uri.parse(url).host?.removePrefix("www.") }
                .getOrNull()
                ?.ifBlank { url }
                ?: url
        }

        fun factory(
            repository: BrowserRepository,
            extensionManager: GeckoExtensionManager,
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return BrowserViewModel(repository, extensionManager) as T
                }
            }
        }
    }
}
