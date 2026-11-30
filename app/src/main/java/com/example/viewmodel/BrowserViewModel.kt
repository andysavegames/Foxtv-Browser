package com.example.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.BrowserRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BrowserViewModel(
    private val repository: BrowserRepository,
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
                            isSecure = url.startsWith("https://", ignoreCase = true),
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
                addressInput = if (editing) state.activeTab.url else state.activeTab.url,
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

    fun createNewTab(isPrivate: Boolean = false, initialUrl: String? = null) {
        val newTab = BrowserTab(
            title = if (isPrivate) "Private Tab" else "New Tab",
            url = initialUrl.orEmpty(),
            isHome = initialUrl.isNullOrBlank(),
            isPrivate = isPrivate,
            isLoading = !initialUrl.isNullOrBlank(),
        )
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs + newTab,
                activeTabId = newTab.id,
                addressInput = newTab.url,
                isEditingAddress = false,
                activePanel = BrowserPanel.NONE,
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
            )
        }
    }

    fun openPanel(panel: BrowserPanel) {
        _uiState.update { state ->
            val next = if (state.activePanel == panel) BrowserPanel.NONE else panel
            state.copy(activePanel = next, isEditingAddress = false)
        }
    }

    fun closePanel() {
        _uiState.update { it.copy(activePanel = BrowserPanel.NONE) }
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
     * Moves the virtual TV cursor and returns true if the cursor hit the top edge while moving up
     * (signaling the UI to shift focus back up to the browser toolbar).
     */
    fun moveCursor(dxSign: Int, dySign: Int, repeatBoost: Float = 1f): Boolean {
        val state = _uiState.value
        val step = state.settings.cursorSpeed.stepFraction * repeatBoost
        val currentX = state.cursorXFraction
        val currentY = state.cursorYFraction

        // If already pinned to top edge and pressing UP, transfer focus to toolbar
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

        // Smooth edge auto-scroll when cursor approaches top or bottom of webpage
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

    // Callbacks from WebView
    fun onPageStarted(tabId: String, url: String) {
        _uiState.update { state ->
            val updatedTabs = state.tabs.map { tab ->
                if (tab.id == tabId) {
                    tab.copy(
                        url = url,
                        isHome = false,
                        isLoading = true,
                        progress = 15,
                        isSecure = url.startsWith("https://", ignoreCase = true),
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

    fun onPageFinished(
        tabId: String,
        url: String,
        title: String,
        canGoBack: Boolean,
        canGoForward: Boolean,
    ) {
        val tabBefore = _uiState.value.tabs.firstOrNull { it.id == tabId }
        val cleanTitle = title.ifBlank { extractHostLabel(url) }

        _uiState.update { state ->
            val updatedTabs = state.tabs.map { tab ->
                if (tab.id == tabId) {
                    tab.copy(
                        url = url,
                        title = cleanTitle,
                        isHome = false,
                        isLoading = false,
                        progress = 100,
                        canGoBack = canGoBack,
                        canGoForward = canGoForward,
                        isSecure = url.startsWith("https://", ignoreCase = true),
                    )
                } else tab
            }
            val shouldSyncBar = state.activeTabId == tabId && !state.isEditingAddress
            state.copy(
                tabs = updatedTabs,
                addressInput = if (shouldSyncBar) url else state.addressInput,
            )
        }

        if (tabBefore != null && !tabBefore.isPrivate && url.isNotBlank()) {
            viewModelScope.launch {
                repository.recordVisit(cleanTitle, url)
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

    fun onTrackerBlocked(tabId: String) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) tab.copy(blockedTrackers = tab.blockedTrackers + 1) else tab
                }
            )
        }
    }

    fun showStatus(message: String) {
        statusJob?.cancel()
        _uiState.update { it.copy(statusBanner = message) }
        statusJob = viewModelScope.launch {
            delay(2400)
            _uiState.update { it.copy(statusBanner = null) }
        }
    }

    companion object {
        fun resolveInputToUrl(input: String, engine: SearchEngine): String {
            val trimmed = input.trim()
            if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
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

        fun factory(repository: BrowserRepository): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return BrowserViewModel(repository) as T
                }
            }
        }
    }
}
