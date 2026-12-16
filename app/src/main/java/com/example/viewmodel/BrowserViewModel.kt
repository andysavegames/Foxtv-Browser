package com.example.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.BookmarkEntity
import com.example.data.BrowserRepository
import com.example.data.DownloadEntity
import com.example.downloads.FoxDownloadManager
import com.example.downloads.LiveTransferMetrics
import com.example.gecko.ExtensionCatalog
import com.example.gecko.FeaturedExtension
import com.example.gecko.GeckoExtensionManager
import com.example.gecko.GeckoStorageCleaner
import com.example.gecko.InstalledExtensionUi
import com.example.remote.RemoteAction
import com.example.remote.RemoteKeyBinding
import com.example.remote.RemoteKeyRegistry
import com.example.remote.RemotePressType
import com.example.updater.GitHubUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.InetAddress

class BrowserViewModel(
    private val repository: BrowserRepository,
    private val extensionManager: GeckoExtensionManager,
    private val downloadManager: FoxDownloadManager,
    private val storageCleaner: GeckoStorageCleaner,
    private val isLowRamMode: Boolean = false,
) : ViewModel() {

    private val initialTab = BrowserTab()
    private val _uiState = MutableStateFlow(
        BrowserUiState(
            tabs = listOf(initialTab),
            activeTabId = initialTab.id,
            isAbdmInstalled = downloadManager.isAbDownloadManagerInstalled(),
        )
    )
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    private val _webCommands = MutableSharedFlow<WebCommand>(extraBufferCapacity = 32)
    val webCommands: SharedFlow<WebCommand> = _webCommands.asSharedFlow()

    private val _uiEvents = MutableSharedFlow<BrowserUiEvent>(extraBufferCapacity = 16)
    val uiEvents: SharedFlow<BrowserUiEvent> = _uiEvents.asSharedFlow()

    private var statusJob: Job? = null
    private var downloadPopupJob: Job? = null
    private var remoteFeedbackJob: Job? = null
    private var lastToolbarToggleMs: Long = 0L
    private var activeDownloadIdsSnapshot: Set<String> = emptySet()

    init {
        viewModelScope.launch {
            repository.removeSeededDefaultBookmarksIfNeeded()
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
            combine(
                repository.downloads,
                downloadManager.liveMetrics,
            ) { entities, liveMap ->
                entities.map { entity -> entity.toUiModel(liveMap[entity.id]) }
            }.collect { items ->
                val currentActiveIds = items
                    .filter { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
                    .map { it.id }
                    .toSet()
                val newlyCompleted = items.firstOrNull {
                    it.id in activeDownloadIdsSnapshot && it.status == DownloadStatus.COMPLETED
                }
                activeDownloadIdsSnapshot = currentActiveIds

                _uiState.update { state ->
                    val updatedPopup = state.downloadPopup?.let { existing ->
                        if (!existing.isCompleted && currentActiveIds.isNotEmpty()) {
                            existing.copy(activeCount = currentActiveIds.size)
                        } else {
                            existing
                        }
                    }
                    state.copy(downloads = items, downloadPopup = updatedPopup)
                }

                if (newlyCompleted != null && _uiState.value.activePanel != BrowserPanel.DOWNLOADS) {
                    showDownloadPopup(
                        fileName = newlyCompleted.fileName,
                        activeCount = currentActiveIds.size,
                        isCompleted = currentActiveIds.isEmpty(),
                    )
                }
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
        // Pre-resolve active search engine DNS, sync built-in Fast TV Ad-Blocker, and avoid heavy
        // uBlock auto-install on 2GB TVs (auto-enabling zero-JS Fast TV Ad-Blocker instead).
        viewModelScope.launch {
            val initialSettings = repository.settings.first()
            prewarmSearchEngineDns(initialSettings.searchEngine)
            val effectiveFastAdBlock = if (!initialSettings.fastAdBlockConfigured) {
                repository.setFastAdBlockEnabled(isLowRamMode)
                isLowRamMode
            } else {
                initialSettings.fastAdBlockEnabled
            }
            extensionManager.syncFastAdBlocker(effectiveFastAdBlock)
            if (!isLowRamMode) {
                delay(4000L)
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
    }

    private fun prewarmSearchEngineDns(engine: SearchEngine) {
        val host = runCatching { Uri.parse(engine.searchUrlTemplate.replace("%s", "a")).host }
            .getOrNull()
            ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { InetAddress.getAllByName(host) }
        }
    }

    override fun onCleared() {
        downloadManager.shutdown()
        super.onCleared()
    }

    fun submitAddress(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return
        val resolvedUrl = resolveInputToUrl(trimmed, _uiState.value.settings.searchEngine)
        openUrlInActiveTab(resolvedUrl)
    }

    fun submitVoiceSearch(spokenQuery: String) {
        val trimmed = spokenQuery.trim()
        if (trimmed.isEmpty()) return
        showStatus("Voice search: \"$trimmed\"")
        submitAddress(trimmed)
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
                isToolbarHidden = false,
                cursorXFraction = 0.5f,
                cursorYFraction = 0.42f,
            )
        }
        lastToolbarToggleMs = System.currentTimeMillis()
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
                isToolbarHidden = false,
                isWebFocused = false,
            )
        }
    }

    fun updateAddressInput(value: String) {
        _uiState.update { it.copy(addressInput = value) }
    }

    fun setEditingAddress(editing: Boolean) {
        if (editing) {
            prewarmSearchEngineDns(_uiState.value.settings.searchEngine)
        }
        _uiState.update { state ->
            state.copy(
                isEditingAddress = editing,
                isToolbarHidden = if (editing) false else state.isToolbarHidden,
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
                isToolbarHidden = false,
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
                isToolbarHidden = false,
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
                isToolbarHidden = false,
            )
        }
    }

    fun openPanel(panel: BrowserPanel) {
        preparePanelData(panel)
        _uiState.update { state ->
            val next = if (state.activePanel == panel) BrowserPanel.NONE else panel
            state.copy(
                activePanel = next,
                isEditingAddress = false,
                isToolbarHidden = if (next != BrowserPanel.NONE) false else state.isToolbarHidden,
            )
        }
    }

    fun switchPanel(panel: BrowserPanel) {
        if (panel == BrowserPanel.NONE) {
            closePanel()
            return
        }
        preparePanelData(panel)
        _uiState.update { state ->
            state.copy(
                activePanel = panel,
                isEditingAddress = false,
                isToolbarHidden = false,
            )
        }
    }

    private fun preparePanelData(panel: BrowserPanel) {
        if (panel == BrowserPanel.EXTENSIONS) {
            extensionManager.refreshInstalledExtensions()
        }
        if (panel == BrowserPanel.DOWNLOADS) {
            downloadPopupJob?.cancel()
            _uiState.update {
                it.copy(
                    isAbdmInstalled = downloadManager.isAbDownloadManagerInstalled(),
                    downloadPopup = null,
                )
            }
        }
        if (panel == BrowserPanel.HISTORY) {
            refreshCacheSize()
        }
    }

    fun closePanel() {
        _uiState.update { it.copy(activePanel = BrowserPanel.NONE) }
    }

    // Download Manager & AB Download Manager Handoff
    fun onExternalDownloadRequested(request: PendingDownloadRequest) {
        val isXpiExtension = request.mimeType.equals("application/x-xpinstall", ignoreCase = true) ||
            request.url.substringBefore("?").endsWith(".xpi", ignoreCase = true) ||
            request.fileName.endsWith(".xpi", ignoreCase = true)
        if (isXpiExtension) {
            showStatus("Preparing extension install…")
            extensionManager.installExtension(
                rawInput = request.url,
                trackingKey = request.url,
                onSuccess = { msg -> showStatus(msg) },
                onFailure = { msg -> showStatus(msg) },
            )
            return
        }

        val abdmInstalled = downloadManager.isAbDownloadManagerInstalled()
        _uiState.update { it.copy(isAbdmInstalled = abdmInstalled) }
        val settings = _uiState.value.settings
        when (settings.downloadHandlerMode) {
            DownloadHandlerMode.BUILTIN -> {
                startBuiltInDownload(request)
            }
            DownloadHandlerMode.ABDM -> {
                val handedOff = downloadManager.sendToAbDownloadManager(
                    url = request.url,
                    suggestedFileName = request.fileName,
                    mimeType = request.mimeType,
                )
                if (handedOff) {
                    showStatus("Sent ${request.fileName} to AB Download Manager")
                } else {
                    _uiState.update { it.copy(pendingDownload = request) }
                    showStatus("AB Download Manager not installed — choose FoxTV Turbo")
                }
            }
            DownloadHandlerMode.ASK -> {
                _uiState.update { it.copy(pendingDownload = request) }
            }
        }
    }

    fun confirmPendingDownloadBuiltIn() {
        val pending = _uiState.value.pendingDownload ?: return
        _uiState.update { it.copy(pendingDownload = null) }
        startBuiltInDownload(pending)
    }

    fun confirmPendingDownloadAbdm() {
        val pending = _uiState.value.pendingDownload ?: return
        val handedOff = downloadManager.sendToAbDownloadManager(
            url = pending.url,
            suggestedFileName = pending.fileName,
            mimeType = pending.mimeType,
        )
        if (handedOff) {
            _uiState.update { it.copy(pendingDownload = null) }
            showStatus("Sent ${pending.fileName} to AB Download Manager")
        } else {
            showStatus("AB Download Manager app is not installed on this device")
        }
    }

    fun dismissPendingDownload() {
        _uiState.update { it.copy(pendingDownload = null) }
    }

    fun startManualDownload(rawUrl: String) {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return
        val normalized = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val fileName = FoxDownloadManager.guessFileNameFromUrl(normalized)
        val mime = FoxDownloadManager.guessMimeType(fileName)
        startBuiltInDownload(
            PendingDownloadRequest(
                url = normalized,
                fileName = fileName,
                mimeType = mime,
                contentLength = -1L,
            )
        )
    }

    private fun startBuiltInDownload(request: PendingDownloadRequest) {
        val settings = _uiState.value.settings
        downloadManager.enqueueDownload(
            url = request.url,
            suggestedFileName = request.fileName,
            mimeType = request.mimeType,
            contentLength = request.contentLength,
            threadCount = settings.downloadThreadCount,
            customFolderTreeUri = settings.downloadFolderTreeUri,
            organizeByCategory = settings.organizeDownloadsByCategory,
        )
        if (_uiState.value.activePanel != BrowserPanel.DOWNLOADS) {
            val activeCount = (_uiState.value.activeDownloadsCount + 1).coerceAtLeast(1)
            showDownloadPopup(
                fileName = request.fileName,
                activeCount = activeCount,
                isCompleted = false,
            )
        }
    }

    fun openDownloadsFromPopup() {
        downloadPopupJob?.cancel()
        _uiState.update {
            it.copy(
                downloadPopup = null,
                isAbdmInstalled = downloadManager.isAbDownloadManagerInstalled(),
                activePanel = BrowserPanel.DOWNLOADS,
                isEditingAddress = false,
            )
        }
    }

    fun dismissDownloadPopup() {
        downloadPopupJob?.cancel()
        _uiState.update { it.copy(downloadPopup = null) }
    }

    private fun showDownloadPopup(
        fileName: String,
        activeCount: Int,
        isCompleted: Boolean,
    ) {
        downloadPopupJob?.cancel()
        val compactName = abbreviateFileName(fileName)
        _uiState.update {
            it.copy(
                downloadPopup = DownloadPopupState(
                    fileName = compactName,
                    activeCount = activeCount,
                    isCompleted = isCompleted,
                )
            )
        }
        downloadPopupJob = viewModelScope.launch {
            delay(8000L)
            _uiState.update { it.copy(downloadPopup = null) }
        }
    }

    fun pauseDownload(id: String) {
        downloadManager.pauseDownload(id)
        showStatus("Download paused")
    }

    fun resumeDownload(id: String) {
        val settings = _uiState.value.settings
        downloadManager.resumeDownload(
            id = id,
            preferredThreads = settings.downloadThreadCount,
            customFolderTreeUri = settings.downloadFolderTreeUri,
            organizeByCategory = settings.organizeDownloadsByCategory,
        )
        showStatus("Resuming download…")
    }

    fun openDownloadedFile(item: DownloadUiItem) {
        val opened = downloadManager.openDownloadedFile(item)
        if (!opened) {
            showStatus("No app found on TV to open ${item.fileName}")
        }
    }

    fun sendDownloadToAbdm(item: DownloadUiItem) {
        val handedOff = downloadManager.sendToAbDownloadManager(
            url = item.url,
            suggestedFileName = item.fileName,
            mimeType = item.mimeType,
        )
        showStatus(
            if (handedOff) "Sent ${item.fileName} to AB Download Manager"
            else "AB Download Manager is not installed on this device"
        )
    }

    fun deleteDownload(item: DownloadUiItem) {
        when (_uiState.value.settings.downloadDeleteBehavior) {
            DownloadDeleteBehavior.ASK -> {
                _uiState.update { it.copy(pendingDeleteDownload = item) }
            }
            DownloadDeleteBehavior.HISTORY_ONLY -> {
                downloadManager.deleteDownload(item, deleteLocalFile = false)
                showStatus("Removed from history (file kept)")
            }
            DownloadDeleteBehavior.PERMANENT -> {
                downloadManager.deleteDownload(item, deleteLocalFile = true)
                showStatus("Deleted ${abbreviateFileName(item.fileName)}")
            }
        }
    }

    fun confirmDeleteDownload(deleteLocalFile: Boolean) {
        val item = _uiState.value.pendingDeleteDownload ?: return
        _uiState.update { it.copy(pendingDeleteDownload = null) }
        downloadManager.deleteDownload(item, deleteLocalFile = deleteLocalFile)
        showStatus(
            if (deleteLocalFile) "Permanently deleted ${abbreviateFileName(item.fileName)}"
            else "Removed from history (file kept)"
        )
    }

    fun dismissDeleteDownloadDialog() {
        _uiState.update { it.copy(pendingDeleteDownload = null) }
    }

    fun clearFinishedDownloads() {
        viewModelScope.launch {
            repository.clearFinishedDownloads()
            showStatus("Cleared finished downloads")
        }
    }

    fun setDownloadHandlerMode(mode: DownloadHandlerMode) {
        viewModelScope.launch { repository.setDownloadHandlerMode(mode) }
    }

    fun setDownloadThreadCount(threads: Int) {
        viewModelScope.launch { repository.setDownloadThreadCount(threads) }
    }

    fun setDownloadDeleteBehavior(behavior: DownloadDeleteBehavior) {
        viewModelScope.launch {
            repository.setDownloadDeleteBehavior(behavior)
            showStatus("Delete mode: ${behavior.label}")
        }
    }

    fun setDownloadDestinationFolder(treeUri: Uri) {
        val organize = _uiState.value.settings.organizeDownloadsByCategory
        downloadManager.configureDestinationFolder(
            treeUri = treeUri,
            organizeByCategory = organize,
        ) { success, displayLabel ->
            viewModelScope.launch {
                if (success) {
                    repository.setDownloadFolder(treeUri.toString(), displayLabel)
                    showStatus("Download folder set: $displayLabel / FoxTV")
                } else {
                    showStatus("Could not write to selected folder. Try another location.")
                }
            }
        }
    }

    fun resetDownloadDestinationFolder() {
        viewModelScope.launch {
            repository.setDownloadFolder("", "")
            showStatus("Download folder reset to Downloads / FoxTV")
        }
    }

    fun setOrganizeDownloadsByCategory(enabled: Boolean) {
        viewModelScope.launch {
            repository.setOrganizeDownloadsByCategory(enabled)
            val customUri = _uiState.value.settings.downloadFolderTreeUri
            if (enabled && customUri.isNotBlank()) {
                runCatching { Uri.parse(customUri) }.getOrNull()?.let { uri ->
                    downloadManager.configureDestinationFolder(uri, organizeByCategory = true) { _, _ -> }
                }
            }
            showStatus(
                if (enabled) "Auto-sorting into FoxTV / Video, Audio, Images…"
                else "Saving directly inside FoxTV folder"
            )
        }
    }

    // Home Customization & Shortcut Management
    fun openAddShortcutDialog() {
        _uiState.update { it.copy(showAddShortcutDialog = true, editingShortcut = null) }
    }

    fun openEditShortcutDialog(bookmark: BookmarkEntity) {
        _uiState.update { it.copy(showAddShortcutDialog = true, editingShortcut = bookmark) }
    }

    fun dismissShortcutDialog() {
        _uiState.update { it.copy(showAddShortcutDialog = false, editingShortcut = null) }
    }

    fun saveShortcut(title: String, rawUrl: String, accentColorArgb: Long) {
        val editing = _uiState.value.editingShortcut
        _uiState.update { it.copy(showAddShortcutDialog = false, editingShortcut = null) }
        viewModelScope.launch {
            if (editing == null) {
                repository.addCustomShortcut(title, rawUrl, accentColorArgb)
                showStatus("Shortcut added to Home")
            } else {
                repository.updateShortcut(editing, title, rawUrl, accentColorArgb)
                showStatus("Shortcut updated")
            }
        }
    }

    fun setHomeWallpaper(wallpaper: HomeWallpaper) {
        viewModelScope.launch { repository.setHomeWallpaper(wallpaper) }
    }

    fun setShowHomeClock(show: Boolean) {
        viewModelScope.launch { repository.setShowHomeClock(show) }
    }

    fun setShowHomeQuickActions(show: Boolean) {
        viewModelScope.launch { repository.setShowHomeQuickActions(show) }
    }

    fun setShowHomeRecents(show: Boolean) {
        viewModelScope.launch { repository.setShowHomeRecents(show) }
    }

    fun setHomeGridColumns(columns: HomeGridColumns) {
        viewModelScope.launch { repository.setHomeGridColumns(columns) }
    }

    fun setHomeCardSize(size: HomeCardSize) {
        viewModelScope.launch { repository.setHomeCardSize(size) }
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

    fun installCustomExtensionFile(uri: Uri) {
        extensionManager.installFromLocalFile(
            uri = uri,
            onSuccess = { msg -> showStatus(msg) },
            onFailure = { msg -> showStatus(msg) },
        )
    }

    fun installCustomExtensionFolder(treeUri: Uri) {
        extensionManager.installFromLocalFolder(
            treeUri = treeUri,
            onSuccess = { msg -> showStatus(msg) },
            onFailure = { msg -> showStatus(msg) },
        )
    }

    fun setExtensionEnabled(extensionId: String, enabled: Boolean) {
        if (extensionId.equals(ExtensionCatalog.FAST_ADBLOCK_ID, ignoreCase = true)) {
            setFastAdBlockEnabled(enabled)
            return
        }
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
            showStatus("Shortcut removed")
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
        prewarmSearchEngineDns(engine)
        viewModelScope.launch { repository.setSearchEngine(engine) }
    }

    fun toggleDesktopMode() {
        setDesktopMode(!_uiState.value.settings.desktopMode)
    }

    fun setDesktopMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDesktopMode(enabled)
            val tab = _uiState.value.activeTab
            if (!tab.isHome) {
                _webCommands.tryEmit(WebCommand.Reload(tab.id))
            }
            showStatus(if (enabled) "Desktop Mode ON" else "Mobile Mode ON")
        }
    }

    fun setTrackerShield(enabled: Boolean) {
        viewModelScope.launch {
            repository.setTrackerShield(enabled)
            showStatus(if (enabled) "Tracking Shield ON" else "Tracking Shield OFF")
        }
    }

    fun setFastAdBlockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setFastAdBlockEnabled(enabled)
            extensionManager.syncFastAdBlocker(enabled)
            showStatus(
                if (enabled) "Fast TV Ad-Blocker ON (Zero-JS)"
                else "Fast TV Ad-Blocker OFF"
            )
        }
    }

    fun switchToFastAdBlockMode() {
        viewModelScope.launch {
            repository.setTrackerShield(true)
            repository.setFastAdBlockEnabled(true)
            val ublockActive = _uiState.value.installedExtensions.any {
                it.id.equals(ExtensionCatalog.UBLOCK_ORIGIN_ID, ignoreCase = true) && it.enabled
            }
            if (ublockActive) {
                extensionManager.setExtensionEnabled(ExtensionCatalog.UBLOCK_ORIGIN_ID, false) {}
            }
            extensionManager.syncFastAdBlocker(true)
            showStatus("Switched to Fast TV Ad-Blocker")
        }
    }

    fun setCursorSpeed(speed: CursorSpeed) {
        viewModelScope.launch { repository.setCursorSpeed(speed) }
    }

    fun adjustTextZoom(delta: Int) {
        val next = (_uiState.value.settings.textZoomPercent + delta).coerceIn(75, 160)
        viewModelScope.launch { repository.setTextZoom(next) }
    }

    fun setScreenOrientationMode(mode: ScreenOrientationMode) {
        viewModelScope.launch {
            repository.setScreenOrientationMode(mode)
            showStatus("Orientation: ${mode.label}")
        }
    }

    fun cycleScreenOrientationMode() {
        val next = when (_uiState.value.settings.screenOrientationMode) {
            ScreenOrientationMode.AUTO -> ScreenOrientationMode.LANDSCAPE
            ScreenOrientationMode.LANDSCAPE -> ScreenOrientationMode.PORTRAIT
            ScreenOrientationMode.PORTRAIT -> ScreenOrientationMode.AUTO
        }
        setScreenOrientationMode(next)
    }

    fun setAutoHideToolbar(enabled: Boolean) {
        lastToolbarToggleMs = System.currentTimeMillis()
        _uiState.update { it.copy(isToolbarHidden = false) }
        viewModelScope.launch {
            repository.setAutoHideToolbar(enabled)
            showStatus(if (enabled) "Auto-Hide Toolbar ON" else "Auto-Hide Toolbar OFF")
        }
    }

    fun setAutoUiScale(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoUiScale(enabled)
            showStatus(if (enabled) "Browser UI Size: Auto (TV Screen)" else "Browser UI Size: Manual")
        }
    }

    fun setGithubVersionJsonUrl(url: String) {
        viewModelScope.launch {
            repository.setGithubVersionJsonUrl(url)
        }
    }

    fun setBetaUpdatesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setBetaUpdatesEnabled(enabled)
            showStatus(if (enabled) "Beta Update Channel ON" else "Stable Update Channel")
        }
    }

    fun checkForAppUpdates() {
        val currentSettings = _uiState.value.settings
        _uiState.update { it.copy(isCheckingUpdate = true, updateError = null) }
        viewModelScope.launch {
            GitHubUpdater.checkForUpdate(
                versionJsonUrl = currentSettings.githubVersionJsonUrl,
                includeBeta = currentSettings.betaUpdatesEnabled,
            ).onSuccess { info ->
                _uiState.update {
                    it.copy(
                        isCheckingUpdate = false,
                        updateInfo = info,
                        updateError = null,
                    )
                }
                if (!info.isUpdateAvailable) {
                    showStatus("Already on latest version (${info.versionName})")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isCheckingUpdate = false,
                        updateError = err.message ?: "Failed to check updates",
                    )
                }
            }
        }
    }

    fun downloadAppUpdate() {
        val info = _uiState.value.updateInfo ?: return
        startBuiltInDownload(
            PendingDownloadRequest(
                url = info.apkUrl,
                fileName = "FoxTV-v${info.versionName}.apk",
                mimeType = "application/vnd.android.package-archive",
                contentLength = -1L,
            )
        )
        _uiState.update { it.copy(activePanel = BrowserPanel.DOWNLOADS) }
        showStatus("Downloading FoxTV v${info.versionName}…")
    }

    fun setUiScalePercent(percent: Int) {
        val clamped = percent.coerceIn(30, 100)
        viewModelScope.launch {
            repository.setUiScalePercent(clamped)
            showStatus("Browser UI Size: $clamped%")
        }
    }

    fun adjustUiScale(delta: Int) {
        val current = _uiState.value.settings
        val base = if (current.autoUiScale) 75 else current.uiScalePercent
        val next = (base + delta).coerceIn(30, 100)
        setUiScalePercent(next)
    }

    fun markWebHintSeen() {
        if (_uiState.value.settings.hasSeenWebHint) return
        viewModelScope.launch {
            repository.setHasSeenWebHint(true)
        }
    }

    fun revealToolbar() {
        if (_uiState.value.isToolbarHidden) {
            lastToolbarToggleMs = System.currentTimeMillis()
            _uiState.update { it.copy(isToolbarHidden = false) }
        }
    }

    fun onWebScrollDirection(tabId: String, scrollingDown: Boolean) {
        val state = _uiState.value
        if (!state.settings.autoHideToolbar) return
        if (state.activeTabId != tabId || state.activeTab.isHome) return
        if (state.isEditingAddress || state.activePanel != BrowserPanel.NONE) return
        if (state.isToolbarHidden == scrollingDown) return
        // Debounce rapid bounces caused by GeckoView viewport height resizing when toolbar toggles
        val now = System.currentTimeMillis()
        if (now - lastToolbarToggleMs < 450L) return
        lastToolbarToggleMs = now
        _uiState.update { it.copy(isToolbarHidden = scrollingDown) }
    }

    fun setShowToolbarNavMode(show: Boolean) {
        viewModelScope.launch { repository.setShowToolbarNavMode(show) }
    }

    fun setShowToolbarDesktopMode(show: Boolean) {
        viewModelScope.launch { repository.setShowToolbarDesktopMode(show) }
    }

    fun setShowToolbarBookmark(show: Boolean) {
        viewModelScope.launch { repository.setShowToolbarBookmark(show) }
    }

    fun setShowToolbarDownloads(show: Boolean) {
        viewModelScope.launch { repository.setShowToolbarDownloads(show) }
    }

    fun setShowToolbarExtensions(show: Boolean) {
        viewModelScope.launch { repository.setShowToolbarExtensions(show) }
    }

    fun setShowToolbarTabs(show: Boolean) {
        viewModelScope.launch { repository.setShowToolbarTabs(show) }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            val bytes = storageCleaner.measureCacheBytes()
            _uiState.update { it.copy(cacheSizeBytes = bytes) }
        }
    }

    fun clearBrowserCacheOnly() {
        if (_uiState.value.isClearingStorage) return
        _uiState.update { it.copy(isClearingStorage = true) }
        storageCleaner.clearCacheOnly { success ->
            viewModelScope.launch {
                val remaining = storageCleaner.measureCacheBytes()
                _uiState.update { it.copy(isClearingStorage = false, cacheSizeBytes = remaining) }
                showStatus(if (success) "Browser cache cleared" else "Cache cleanup completed with warnings")
            }
        }
    }

    fun clearBrowserCookiesOnly() {
        if (_uiState.value.isClearingStorage) return
        _uiState.update { it.copy(isClearingStorage = true) }
        storageCleaner.clearCookiesAndSiteData { success ->
            viewModelScope.launch {
                val remaining = storageCleaner.measureCacheBytes()
                _uiState.update { it.copy(isClearingStorage = false, cacheSizeBytes = remaining) }
                showStatus(if (success) "Cookies & site data cleared" else "Could not clear all cookies")
            }
        }
    }

    fun clearCacheAndCookies() {
        if (_uiState.value.isClearingStorage) return
        _uiState.update { it.copy(isClearingStorage = true) }
        storageCleaner.clearCacheAndCookies { success ->
            viewModelScope.launch {
                val remaining = storageCleaner.measureCacheBytes()
                _uiState.update { it.copy(isClearingStorage = false, cacheSizeBytes = remaining) }
                showStatus(if (success) "Cache & cookies cleared" else "Storage cleanup completed with warnings")
            }
        }
    }

    // TV Remote Button Remapper (Press & Press-and-Hold)
    fun startCapturingRemoteKey() {
        _uiState.update { it.copy(isCapturingRemoteKey = true, editingRemoteKeySlot = null) }
    }

    fun cancelCapturingRemoteKey() {
        _uiState.update { it.copy(isCapturingRemoteKey = false) }
    }

    fun onRemoteKeyCaptured(keyCode: Int) {
        val label = RemoteKeyRegistry.labelForKeyCode(keyCode)
        val isPreset = RemoteKeyRegistry.presetKeys.any { it.keyCode == keyCode }
        _uiState.update { state ->
            val updatedCustom = if (!isPreset && keyCode !in state.customCapturedKeyCodes) {
                listOf(keyCode) + state.customCapturedKeyCodes
            } else {
                state.customCapturedKeyCodes
            }
            state.copy(
                isCapturingRemoteKey = false,
                customCapturedKeyCodes = updatedCustom,
                editingRemoteKeySlot = RemoteKeyEditTarget(keyCode, RemotePressType.SHORT_PRESS),
            )
        }
        showStatus("Captured: $label")
    }

    fun openRemoteActionPicker(keyCode: Int, pressType: RemotePressType) {
        _uiState.update {
            it.copy(
                isCapturingRemoteKey = false,
                editingRemoteKeySlot = RemoteKeyEditTarget(keyCode, pressType),
            )
        }
    }

    fun dismissRemoteActionPicker() {
        _uiState.update { it.copy(editingRemoteKeySlot = null) }
    }

    fun updateRemoteKeyBinding(keyCode: Int, pressType: RemotePressType, action: RemoteAction) {
        val currentMap = _uiState.value.settings.remoteKeyBindings.toMutableMap()
        val existing = currentMap[keyCode] ?: RemoteKeyBinding(keyCode)
        val updated = when (pressType) {
            RemotePressType.SHORT_PRESS -> existing.copy(shortPress = action)
            RemotePressType.LONG_PRESS -> existing.copy(longPress = action)
        }
        if (updated.isCustomized) {
            currentMap[keyCode] = updated
        } else {
            currentMap.remove(keyCode)
        }
        _uiState.update { it.copy(editingRemoteKeySlot = null) }
        viewModelScope.launch {
            repository.setRemoteKeyBindings(currentMap)
            val keyLabel = RemoteKeyRegistry.labelForKeyCode(keyCode)
            val slotLabel = if (pressType == RemotePressType.LONG_PRESS) "Hold" else "Press"
            showStatus("$slotLabel $keyLabel → ${action.label}")
        }
    }

    fun resetRemoteKeyBindings() {
        _uiState.update {
            it.copy(
                isCapturingRemoteKey = false,
                editingRemoteKeySlot = null,
                customCapturedKeyCodes = emptyList(),
            )
        }
        viewModelScope.launch {
            repository.setRemoteKeyBindings(emptyMap())
            showStatus("Remote shortcuts reset to defaults")
        }
    }

    fun switchToNextTab() {
        val state = _uiState.value
        if (state.tabs.size <= 1) {
            showStatus("Only 1 tab open")
            return
        }
        val currentIdx = state.tabs.indexOfFirst { it.id == state.activeTabId }.coerceAtLeast(0)
        val nextTab = state.tabs[(currentIdx + 1) % state.tabs.size]
        selectTab(nextTab.id)
        showStatus("Tab: ${nextTab.title.ifBlank { "New Tab" }}")
    }

    fun toggleToolbarVisibility() {
        val state = _uiState.value
        if (state.activeTab.isHome) {
            revealToolbar()
            return
        }
        val nextHidden = !state.isToolbarHidden
        lastToolbarToggleMs = System.currentTimeMillis()
        _uiState.update { it.copy(isToolbarHidden = nextHidden) }
        showStatus(if (nextHidden) "Toolbar hidden" else "Toolbar shown")
    }

    fun scrollWebToTop() {
        val tab = _uiState.value.activeTab
        if (!tab.isHome) {
            revealToolbar()
            _webCommands.tryEmit(WebCommand.ScrollToTop(tab.id))
        }
    }

    fun executeRemoteAction(action: RemoteAction, keyCode: Int, isLongPress: Boolean) {
        if (action == RemoteAction.DEFAULT || action == RemoteAction.NONE) return
        val stateBefore = _uiState.value
        val activeTab = stateBefore.activeTab
        val keyLabel = RemoteKeyRegistry.labelForKeyCode(keyCode)

        val feedbackMessage: String = when (action) {
            RemoteAction.GO_BACK -> {
                if (stateBefore.activePanel != BrowserPanel.NONE) {
                    closePanel()
                    "Closing Panel"
                } else if (!activeTab.isHome && activeTab.canGoBack) {
                    goBack()
                    "Going Back"
                } else if (!activeTab.isHome) {
                    goBack()
                    "Returning Home"
                } else {
                    "Already on Home"
                }
            }
            RemoteAction.GO_FORWARD -> {
                goForward()
                if (!activeTab.isHome && activeTab.canGoForward) "Going Forward" else "No Forward Page"
            }
            RemoteAction.RELOAD_OR_STOP -> {
                val wasLoading = activeTab.isLoading
                reloadOrStop()
                when {
                    activeTab.isHome -> "On Home Screen"
                    wasLoading -> "Stopping Page Load"
                    else -> "Refreshing Page"
                }
            }
            RemoteAction.GO_HOME -> {
                navigateHome()
                "Going Home"
            }
            RemoteAction.FOCUS_ADDRESS -> {
                closePanel()
                revealToolbar()
                setEditingAddress(true)
                _uiEvents.tryEmit(BrowserUiEvent.FocusAddressBar)
                "Focusing Address Bar"
            }
            RemoteAction.VOICE_SEARCH -> {
                closePanel()
                revealToolbar()
                _uiEvents.tryEmit(BrowserUiEvent.TriggerVoiceSearch)
                "Starting Voice Search"
            }
            RemoteAction.OPEN_TABS -> {
                openPanel(BrowserPanel.TABS)
                "Opening Tabs"
            }
            RemoteAction.NEW_TAB -> {
                createNewTab(isPrivate = false)
                "Opened New Tab"
            }
            RemoteAction.NEW_PRIVATE_TAB -> {
                createNewTab(isPrivate = true)
                "Opened Private Tab"
            }
            RemoteAction.CLOSE_TAB -> {
                closeTab(activeTab.id)
                "Closing Tab"
            }
            RemoteAction.NEXT_TAB -> {
                val tabs = stateBefore.tabs
                if (tabs.size <= 1) {
                    "Only 1 Tab Open"
                } else {
                    val currentIdx = tabs.indexOfFirst { it.id == stateBefore.activeTabId }.coerceAtLeast(0)
                    val nextTab = tabs[(currentIdx + 1) % tabs.size]
                    selectTab(nextTab.id)
                    "Next Tab: ${nextTab.title.ifBlank { "New Tab" }.take(20)}"
                }
            }
            RemoteAction.OPEN_BOOKMARKS -> {
                openPanel(BrowserPanel.BOOKMARKS)
                "Opening Bookmarks"
            }
            RemoteAction.TOGGLE_BOOKMARK -> {
                val wasBookmarked = stateBefore.isCurrentPageBookmarked
                toggleBookmarkForCurrentPage()
                when {
                    activeTab.isHome || activeTab.url.isBlank() -> "Open a Page to Bookmark"
                    wasBookmarked -> "Removed Bookmark"
                    else -> "Page Bookmarked"
                }
            }
            RemoteAction.OPEN_DOWNLOADS -> {
                openPanel(BrowserPanel.DOWNLOADS)
                "Opening Downloads"
            }
            RemoteAction.OPEN_EXTENSIONS -> {
                openPanel(BrowserPanel.EXTENSIONS)
                "Opening Extensions"
            }
            RemoteAction.OPEN_HISTORY -> {
                openPanel(BrowserPanel.HISTORY)
                "Opening History"
            }
            RemoteAction.OPEN_SETTINGS -> {
                openPanel(BrowserPanel.SETTINGS)
                "Opening Settings"
            }
            RemoteAction.TOGGLE_NAV_MODE -> {
                val next = if (stateBefore.settings.remoteNavMode == RemoteNavMode.CURSOR) {
                    RemoteNavMode.DPAD_SCROLL
                } else {
                    RemoteNavMode.CURSOR
                }
                toggleRemoteNavMode()
                next.label
            }
            RemoteAction.TOGGLE_DESKTOP_MODE -> {
                val nextDesktop = !stateBefore.settings.desktopMode
                toggleDesktopMode()
                if (nextDesktop) "Desktop Mode ON" else "Mobile Mode ON"
            }
            RemoteAction.TOGGLE_TOOLBAR -> {
                val willHide = !activeTab.isHome && !stateBefore.isToolbarHidden
                toggleToolbarVisibility()
                if (willHide) "Toolbar Hidden" else "Toolbar Shown"
            }
            RemoteAction.SCROLL_UP -> {
                if (!activeTab.isHome) {
                    scrollWeb(-520)
                    "Scrolling Up"
                } else {
                    "Scroll Up"
                }
            }
            RemoteAction.SCROLL_DOWN -> {
                if (!activeTab.isHome) {
                    scrollWeb(520)
                    "Scrolling Down"
                } else {
                    "Scroll Down"
                }
            }
            RemoteAction.SCROLL_TOP -> {
                scrollWebToTop()
                "Scrolling to Top"
            }
            RemoteAction.ZOOM_IN -> {
                val nextZoom = (stateBefore.settings.textZoomPercent + 10).coerceAtMost(160)
                adjustTextZoom(10)
                "Zoom In ($nextZoom%)"
            }
            RemoteAction.ZOOM_OUT -> {
                val nextZoom = (stateBefore.settings.textZoomPercent - 10).coerceAtLeast(75)
                adjustTextZoom(-10)
                "Zoom Out ($nextZoom%)"
            }
            RemoteAction.CYCLE_ORIENTATION -> {
                val next = when (stateBefore.settings.screenOrientationMode) {
                    ScreenOrientationMode.AUTO -> ScreenOrientationMode.LANDSCAPE
                    ScreenOrientationMode.LANDSCAPE -> ScreenOrientationMode.PORTRAIT
                    ScreenOrientationMode.PORTRAIT -> ScreenOrientationMode.AUTO
                }
                cycleScreenOrientationMode()
                "Orientation: ${next.label}"
            }
            RemoteAction.DEFAULT, RemoteAction.NONE -> return
        }

        showRemoteShortcutFeedback(
            action = action,
            message = feedbackMessage,
            keyLabel = keyLabel,
            isLongPress = isLongPress,
        )
    }

    private fun showRemoteShortcutFeedback(
        action: RemoteAction,
        message: String,
        keyLabel: String,
        isLongPress: Boolean,
    ) {
        remoteFeedbackJob?.cancel()
        val feedback = RemoteShortcutFeedback(
            action = action,
            message = message,
            keyLabel = keyLabel,
            isLongPress = isLongPress,
            timestampMs = System.currentTimeMillis(),
        )
        _uiState.update {
            it.copy(
                remoteShortcutFeedback = feedback,
                statusBanner = null,
            )
        }
        remoteFeedbackJob = viewModelScope.launch {
            delay(1800L)
            _uiState.update { state ->
                if (state.remoteShortcutFeedback?.timestampMs == feedback.timestampMs) {
                    state.copy(remoteShortcutFeedback = null)
                } else {
                    state
                }
            }
        }
    }

    fun setWebFocused(focused: Boolean) {
        _uiState.update { it.copy(isWebFocused = focused) }
    }

    fun moveCursor(dxSign: Int, dySign: Int, repeatBoost: Float = 1f): Boolean {
        val state = _uiState.value
        val step = state.settings.cursorSpeed.stepFraction * repeatBoost
        val currentX = state.cursorXFraction
        val currentY = state.cursorYFraction

        if (dySign < 0 && currentY <= 0.02f && state.isToolbarHidden) {
            lastToolbarToggleMs = System.currentTimeMillis()
            _uiState.update { it.copy(isToolbarHidden = false) }
        }

        val nextX = (currentX + dxSign * step).coerceIn(0.008f, 0.992f)
        val nextY = (currentY + dySign * step).coerceIn(0.008f, 0.992f)

        _uiState.update {
            it.copy(
                cursorXFraction = nextX,
                cursorYFraction = nextY,
            )
        }

        val activeTab = state.activeTab
        val onWebpage = !activeTab.isHome && state.activePanel == BrowserPanel.NONE
        if (onWebpage) {
            val scrollStep = (180 * repeatBoost).toInt()
            if (dySign > 0 && nextY >= 0.88f) {
                if (state.settings.autoHideToolbar && !state.isToolbarHidden) {
                    val now = System.currentTimeMillis()
                    if (now - lastToolbarToggleMs >= 450L) {
                        lastToolbarToggleMs = now
                        _uiState.update { it.copy(isToolbarHidden = true) }
                    }
                }
                _webCommands.tryEmit(WebCommand.ScrollBy(activeTab.id, 0, scrollStep))
            } else if (dySign < 0 && nextY <= 0.14f && nextY >= 0.08f) {
                if (state.settings.autoHideToolbar && state.isToolbarHidden) {
                    val now = System.currentTimeMillis()
                    if (now - lastToolbarToggleMs >= 450L) {
                        lastToolbarToggleMs = now
                        _uiState.update { it.copy(isToolbarHidden = false) }
                    }
                }
                _webCommands.tryEmit(WebCommand.ScrollBy(activeTab.id, 0, -scrollStep))
            }
        }
        return false
    }

    fun notifyCursorClicked() {
        _uiState.update { it.copy(cursorClickSeq = it.cursorClickSeq + 1) }
    }

    fun triggerCursorClick() {
        val state = _uiState.value
        val tab = state.activeTab
        notifyCursorClicked()
        if (!tab.isHome) {
            _webCommands.tryEmit(
                WebCommand.ClickAt(tab.id, state.cursorXFraction, state.cursorYFraction)
            )
        }
    }

    fun scrollWeb(dy: Int) {
        val state = _uiState.value
        val tab = state.activeTab
        if (!tab.isHome) {
            if (state.settings.autoHideToolbar) {
                val now = System.currentTimeMillis()
                if (now - lastToolbarToggleMs >= 450L) {
                    if (dy > 40 && !state.isToolbarHidden) {
                        lastToolbarToggleMs = now
                        _uiState.update { it.copy(isToolbarHidden = true) }
                    } else if (dy < -40 && state.isToolbarHidden) {
                        lastToolbarToggleMs = now
                        _uiState.update { it.copy(isToolbarHidden = false) }
                    }
                }
            }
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

    private fun DownloadEntity.toUiModel(live: LiveTransferMetrics?): DownloadUiItem {
        val parsedStatus = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.FAILED)
        return DownloadUiItem(
            id = id,
            url = url,
            fileName = fileName,
            mimeType = mimeType,
            totalBytes = live?.totalBytes?.takeIf { it > 0L } ?: totalBytes,
            downloadedBytes = live?.downloadedBytes ?: downloadedBytes,
            status = parsedStatus,
            partCount = live?.partCount ?: partCount,
            supportsRange = supportsRange,
            localPath = localPath,
            publicUri = publicUri,
            errorMessage = errorMessage,
            speedBytesPerSec = live?.speedBytesPerSec ?: 0L,
            createdAt = createdAt,
        )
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

        fun abbreviateFileName(rawName: String, maxLen: Int = 22): String {
            val clean = rawName.trim().ifBlank { "file" }
            if (clean.length <= maxLen) return clean
            val dotIndex = clean.lastIndexOf('.')
            if (dotIndex in 1 until clean.lastIndex) {
                val ext = clean.substring(dotIndex)
                if (ext.length <= 6 && maxLen - ext.length >= 6) {
                    val stemLen = maxLen - ext.length - 1
                    return "${clean.take(stemLen)}…$ext"
                }
            }
            return "${clean.take(maxLen - 1)}…"
        }

        fun factory(
            repository: BrowserRepository,
            extensionManager: GeckoExtensionManager,
            downloadManager: FoxDownloadManager,
            storageCleaner: GeckoStorageCleaner,
            isLowRamMode: Boolean = false,
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return BrowserViewModel(
                        repository = repository,
                        extensionManager = extensionManager,
                        downloadManager = downloadManager,
                        storageCleaner = storageCleaner,
                        isLowRamMode = isLowRamMode,
                    ) as T
                }
            }
        }
    }
}
