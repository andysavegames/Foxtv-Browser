package com.example.ui.browser

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.gecko.TvMemoryProfile
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.tv.OnScreenRemotePad
import com.example.viewmodel.BrowserPanel
import com.example.viewmodel.BrowserViewModel
import com.example.viewmodel.RemoteNavMode
import kotlinx.coroutines.flow.StateFlow
import org.mozilla.geckoview.GeckoRuntime

@Composable
fun BrowserScreen(
    geckoRuntime: GeckoRuntime,
    memoryProfile: TvMemoryProfile,
    memoryTrimEvents: StateFlow<Int>,
    viewModel: BrowserViewModel,
    onExitApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activeTab = state.activeTab

    val toolbarFocusRequester = remember { FocusRequester() }
    val webFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    // Double-back to exit protection on Android TV
    var lastBackPressMs by remember { mutableLongStateOf(0L) }
    val pressBackAgainText = stringResource(R.string.press_back_again_exit)

    // Move focus to webpage automatically when leaving Home for a website
    LaunchedEffect(activeTab.id, activeTab.isHome) {
        if (!activeTab.isHome &&
            state.activePanel == BrowserPanel.NONE &&
            !state.isEditingAddress &&
            state.pendingExtensionPrompt == null &&
            state.pendingDownload == null &&
            !state.showAddShortcutDialog
        ) {
            runCatching { webFocusRequester.requestFocus() }
        }
    }

    // Unified TV Remote Back key stack
    BackHandler {
        when {
            state.showAddShortcutDialog -> {
                viewModel.dismissShortcutDialog()
            }
            state.pendingDownload != null -> {
                viewModel.dismissPendingDownload()
            }
            state.pendingExtensionPrompt != null -> {
                state.pendingExtensionPrompt?.onRespond(false, false)
            }
            state.isFullscreenVideo -> {
                viewModel.exitFullscreenVideo()
            }
            state.activePanel != BrowserPanel.NONE -> {
                viewModel.closePanel()
                runCatching {
                    if (activeTab.isHome) toolbarFocusRequester.requestFocus()
                    else webFocusRequester.requestFocus()
                }
            }
            state.isEditingAddress -> {
                viewModel.setEditingAddress(false)
                runCatching { toolbarFocusRequester.requestFocus() }
            }
            !activeTab.isHome -> {
                viewModel.goBack()
            }
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs < 2000L) {
                    onExitApp()
                } else {
                    lastBackPressMs = now
                    viewModel.showStatus(pressBackAgainText)
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianMidnight)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyUp) return@onPreviewKeyEvent false
                when (keyEvent.key) {
                    Key.Menu, Key.Info, Key.Guide -> {
                        if (state.activePanel == BrowserPanel.NONE) {
                            viewModel.openPanel(BrowserPanel.SETTINGS)
                        } else {
                            viewModel.closePanel()
                        }
                        true
                    }
                    Key.Search -> {
                        viewModel.closePanel()
                        viewModel.setEditingAddress(true)
                        true
                    }
                    Key.ChannelUp, Key.PageUp -> {
                        if (!activeTab.isHome) {
                            viewModel.scrollWeb(-520)
                            true
                        } else false
                    }
                    Key.ChannelDown, Key.PageDown -> {
                        if (!activeTab.isHome) {
                            viewModel.scrollWeb(520)
                            true
                        } else false
                    }
                    Key.Bookmark -> {
                        viewModel.openPanel(BrowserPanel.BOOKMARKS)
                        true
                    }
                    else -> false
                }
            },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!state.isFullscreenVideo) {
                BrowserTopBar(
                    activeTab = activeTab,
                    tabCount = state.tabs.size,
                    activeExtensionsCount = state.activeExtensionsCount,
                    activeDownloadsCount = state.activeDownloadsCount,
                    addressInput = state.addressInput,
                    isEditingAddress = state.isEditingAddress,
                    isBookmarked = state.isCurrentPageBookmarked,
                    desktopMode = state.settings.desktopMode,
                    remoteNavMode = state.settings.remoteNavMode,
                    trackerShieldEnabled = state.settings.trackerShieldEnabled,
                    showRemotePad = state.showRemotePad,
                    toolbarFocusRequester = toolbarFocusRequester,
                    onAddressInputChange = viewModel::updateAddressInput,
                    onStartEditingAddress = { viewModel.setEditingAddress(true) },
                    onCancelEditingAddress = { viewModel.setEditingAddress(false) },
                    onSubmitAddress = viewModel::submitAddress,
                    onBack = viewModel::goBack,
                    onForward = viewModel::goForward,
                    onReloadOrStop = viewModel::reloadOrStop,
                    onHome = viewModel::navigateHome,
                    onToggleDesktopMode = viewModel::toggleDesktopMode,
                    onToggleMode = viewModel::toggleRemoteNavMode,
                    onToggleBookmark = viewModel::toggleBookmarkForCurrentPage,
                    onOpenPanel = viewModel::openPanel,
                    onToggleRemotePad = viewModel::toggleRemotePad,
                    onMoveFocusToWeb = {
                        runCatching { webFocusRequester.requestFocus() }
                    },
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
            ) {
                // Keep GeckoBrowserViewport persistently mounted so live tabs survive Home visits
                // and LoadUrl commands emitted from Home or TopBar are never missed.
                GeckoBrowserViewport(
                    geckoRuntime = geckoRuntime,
                    tabs = state.tabs,
                    activeTab = activeTab,
                    desktopMode = state.settings.desktopMode,
                    trackerShieldEnabled = state.settings.trackerShieldEnabled,
                    textZoomPercent = state.settings.textZoomPercent,
                    remoteNavMode = state.settings.remoteNavMode,
                    cursorXFraction = state.cursorXFraction,
                    cursorYFraction = state.cursorYFraction,
                    isWebFocused = state.isWebFocused,
                    isFullscreenVideo = state.isFullscreenVideo,
                    maxLiveTabs = memoryProfile.maxLiveTabs,
                    memoryTrimEvents = memoryTrimEvents,
                    webFocusRequester = webFocusRequester,
                    webCommands = viewModel.webCommands,
                    onWebFocusChanged = viewModel::setWebFocused,
                    onMoveCursor = viewModel::moveCursor,
                    onCursorClick = viewModel::triggerCursorClick,
                    onScrollWeb = viewModel::scrollWeb,
                    onFocusNextLink = viewModel::focusNextWebLink,
                    onFocusPrevLink = viewModel::focusPrevWebLink,
                    onClickFocusedLink = viewModel::clickFocusedWebLink,
                    onRequestToolbarFocus = {
                        runCatching { toolbarFocusRequester.requestFocus() }
                    },
                    onPageStarted = viewModel::onPageStarted,
                    onPageStopped = viewModel::onPageStopped,
                    onLocationChanged = viewModel::onLocationChanged,
                    onProgressChanged = viewModel::onProgressChanged,
                    onSecurityChanged = viewModel::onSecurityChanged,
                    onTitleReceived = viewModel::onTitleReceived,
                    onCanGoBackChanged = { tabId, canBack ->
                        viewModel.onNavigationHistoryUpdated(tabId, canGoBack = canBack)
                    },
                    onCanGoForwardChanged = { tabId, canFwd ->
                        viewModel.onNavigationHistoryUpdated(tabId, canGoForward = canFwd)
                    },
                    onFullscreenChanged = viewModel::onFullscreenChanged,
                    onTrackerBlocked = viewModel::onTrackerBlocked,
                    onRequestNewTab = { url, isPrivate ->
                        viewModel.createNewTab(isPrivate = isPrivate, initialUrl = url)
                    },
                    onSessionRecovered = viewModel::onSessionRecovered,
                    onLoadError = viewModel::onLoadError,
                    onExternalDownload = viewModel::onExternalDownloadRequested,
                )

                if (activeTab.isHome) {
                    HomeSpeedDialScreen(
                        isPrivate = activeTab.isPrivate,
                        bookmarks = state.bookmarks,
                        recentHistory = state.recentHistory,
                        settings = state.settings,
                        activeExtensionsCount = state.activeExtensionsCount,
                        activeDownloadsCount = state.activeDownloadsCount,
                        onOpenUrl = viewModel::openUrlInActiveTab,
                        onFocusSearchBar = { viewModel.setEditingAddress(true) },
                        onToggleDesktopMode = viewModel::toggleDesktopMode,
                        onNewPrivateTab = { viewModel.createNewTab(isPrivate = true) },
                        onAddShortcut = viewModel::openAddShortcutDialog,
                        onOpenPanel = viewModel::openPanel,
                    )
                }
            }
        }

        // Collapsible floating On-Screen Remote Pad for phone/emulator TV testing
        AnimatedVisibility(
            visible = state.showRemotePad && !state.isFullscreenVideo,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 52.dp),
        ) {
            OnScreenRemotePad(
                navMode = state.settings.remoteNavMode,
                onUp = {
                    if (!activeTab.isHome && state.activePanel == BrowserPanel.NONE) {
                        viewModel.setWebFocused(true)
                        if (state.settings.remoteNavMode == RemoteNavMode.CURSOR) {
                            val hitTop = viewModel.moveCursor(0, -1, 1.4f)
                            if (hitTop) runCatching { toolbarFocusRequester.requestFocus() }
                        } else {
                            viewModel.scrollWeb(-320)
                        }
                    } else {
                        focusManager.moveFocus(FocusDirection.Up)
                    }
                },
                onDown = {
                    if (!activeTab.isHome && state.activePanel == BrowserPanel.NONE) {
                        viewModel.setWebFocused(true)
                        if (state.settings.remoteNavMode == RemoteNavMode.CURSOR) {
                            viewModel.moveCursor(0, 1, 1.4f)
                        } else {
                            viewModel.scrollWeb(320)
                        }
                    } else {
                        focusManager.moveFocus(FocusDirection.Down)
                    }
                },
                onLeft = {
                    if (!activeTab.isHome && state.activePanel == BrowserPanel.NONE) {
                        viewModel.setWebFocused(true)
                        if (state.settings.remoteNavMode == RemoteNavMode.CURSOR) {
                            viewModel.moveCursor(-1, 0, 1.4f)
                        } else {
                            viewModel.focusPrevWebLink()
                        }
                    } else {
                        focusManager.moveFocus(FocusDirection.Left)
                    }
                },
                onRight = {
                    if (!activeTab.isHome && state.activePanel == BrowserPanel.NONE) {
                        viewModel.setWebFocused(true)
                        if (state.settings.remoteNavMode == RemoteNavMode.CURSOR) {
                            viewModel.moveCursor(1, 0, 1.4f)
                        } else {
                            viewModel.focusNextWebLink()
                        }
                    } else {
                        focusManager.moveFocus(FocusDirection.Right)
                    }
                },
                onCenter = {
                    if (!activeTab.isHome && state.activePanel == BrowserPanel.NONE) {
                        if (state.settings.remoteNavMode == RemoteNavMode.CURSOR) {
                            viewModel.triggerCursorClick()
                        } else {
                            viewModel.clickFocusedWebLink()
                        }
                    } else {
                        viewModel.setEditingAddress(true)
                    }
                },
                onBack = {
                    if (state.activePanel != BrowserPanel.NONE) {
                        viewModel.closePanel()
                    } else if (!activeTab.isHome) {
                        viewModel.goBack()
                    }
                },
                onMenu = { viewModel.openPanel(BrowserPanel.SETTINGS) },
                onToggleMode = viewModel::toggleRemoteNavMode,
                onClose = viewModel::toggleRemotePad,
            )
        }

        // Slide-out TV Drawer (Downloads, Customize Home, Extensions, Tabs, Bookmarks, History, Settings)
        BrowserDrawerOverlay(
            panel = state.activePanel,
            tabs = state.tabs,
            activeTabId = state.activeTabId,
            bookmarks = state.bookmarks,
            history = state.recentHistory,
            downloads = state.downloads,
            isAbdmInstalled = state.isAbdmInstalled,
            memoryProfile = memoryProfile,
            settings = state.settings,
            installedExtensions = state.installedExtensions,
            installingExtensionKeys = state.installingExtensionKeys,
            extensionError = state.extensionError,
            showRemotePad = state.showRemotePad,
            onClose = {
                viewModel.closePanel()
                runCatching {
                    if (activeTab.isHome) toolbarFocusRequester.requestFocus()
                    else webFocusRequester.requestFocus()
                }
            },
            onSwitchPanel = viewModel::openPanel,
            onSelectTab = viewModel::selectTab,
            onCloseTab = viewModel::closeTab,
            onNewTab = { isPrivate -> viewModel.createNewTab(isPrivate = isPrivate) },
            onOpenUrl = viewModel::openUrlInActiveTab,
            onBookmarkCurrentPage = viewModel::toggleBookmarkForCurrentPage,
            onDeleteBookmark = viewModel::deleteBookmark,
            onDeleteHistoryItem = viewModel::deleteHistoryItem,
            onClearHistory = viewModel::clearHistory,
            onStartManualDownload = viewModel::startManualDownload,
            onPauseDownload = viewModel::pauseDownload,
            onResumeDownload = viewModel::resumeDownload,
            onOpenDownloadedFile = viewModel::openDownloadedFile,
            onSendDownloadToAbdm = viewModel::sendDownloadToAbdm,
            onDeleteDownload = viewModel::deleteDownload,
            onClearFinishedDownloads = viewModel::clearFinishedDownloads,
            onSetDownloadHandlerMode = viewModel::setDownloadHandlerMode,
            onSetDownloadThreadCount = viewModel::setDownloadThreadCount,
            onSelectHomeWallpaper = viewModel::setHomeWallpaper,
            onToggleHomeClock = viewModel::setShowHomeClock,
            onToggleHomeQuickActions = viewModel::setShowHomeQuickActions,
            onToggleHomeRecents = viewModel::setShowHomeRecents,
            onSelectHomeCardSize = viewModel::setHomeCardSize,
            onSelectHomeGridColumns = viewModel::setHomeGridColumns,
            onAddShortcutClick = viewModel::openAddShortcutDialog,
            onEditShortcutClick = viewModel::openEditShortcutDialog,
            onInstallFeaturedExtension = viewModel::installFeaturedExtension,
            onInstallCustomExtension = viewModel::installCustomExtension,
            onToggleExtensionEnabled = viewModel::setExtensionEnabled,
            onToggleExtensionPrivate = viewModel::setExtensionAllowedInPrivate,
            onOpenExtensionOptions = viewModel::openExtensionOptions,
            onUninstallExtension = viewModel::uninstallExtension,
            onDismissExtensionError = viewModel::clearExtensionError,
            onSetRemoteNavMode = viewModel::setRemoteNavMode,
            onSetCursorSpeed = viewModel::setCursorSpeed,
            onSetSearchEngine = viewModel::setSearchEngine,
            onSetDesktopMode = viewModel::setDesktopMode,
            onSetTrackerShield = viewModel::setTrackerShield,
            onAdjustZoom = viewModel::adjustTextZoom,
            onToggleRemotePad = viewModel::toggleRemotePad,
        )

        // TV-Native Extension Permission Approval Modal
        state.pendingExtensionPrompt?.let { prompt ->
            ExtensionPermissionDialog(prompt = prompt)
        }

        // TV-Native Download Prompt Modal (FoxTV Turbo vs AB Download Manager)
        state.pendingDownload?.let { request ->
            DownloadPromptDialog(
                request = request,
                threadCount = state.settings.downloadThreadCount,
                isAbdmInstalled = state.isAbdmInstalled,
                onDownloadBuiltIn = viewModel::confirmPendingDownloadBuiltIn,
                onSendToAbdm = viewModel::confirmPendingDownloadAbdm,
                onCancel = viewModel::dismissPendingDownload,
            )
        }

        // TV-Native Add / Edit Speed Dial Shortcut Modal
        if (state.showAddShortcutDialog) {
            ShortcutEditorDialog(
                existing = state.editingShortcut,
                onSave = viewModel::saveShortcut,
                onDismiss = viewModel::dismissShortcutDialog,
            )
        }

        // Floating status pill toast
        AnimatedVisibility(
            visible = state.statusBanner != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 86.dp),
        ) {
            state.statusBanner?.let { message ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MidnightSlate.copy(alpha = 0.96f),
                    border = BorderStroke(1.5.dp, EmberOrange),
                    shadowElevation = 12.dp,
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}
