package com.example.ui.browser

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.gecko.TvMemoryProfile
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.tv.OnScreenRemotePad
import com.example.ui.tv.TvActionPill
import com.example.ui.tv.TvIconButton
import com.example.remote.RemoteAction
import com.example.remote.RemotePressType
import com.example.viewmodel.BrowserPanel
import com.example.viewmodel.BrowserUiEvent
import com.example.viewmodel.BrowserViewModel
import com.example.viewmodel.DownloadPopupState
import com.example.viewmodel.RemoteNavMode
import com.example.voice.VoiceSearchController
import kotlinx.coroutines.flow.StateFlow
import org.mozilla.geckoview.GeckoRuntime

@Composable
fun BrowserScreen(
    geckoRuntime: GeckoRuntime,
    memoryProfile: TvMemoryProfile,
    memoryTrimEvents: StateFlow<Int>,
    viewModel: BrowserViewModel,
    onExitApp: () -> Unit,
    onVoiceListeningChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activeTab = state.activeTab

    val context = LocalContext.current
    val toolbarFocusRequester = remember { FocusRequester() }
    val webFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    // TV Remote & Device Microphone Voice Search controller + permission flow
    val voiceController = remember(context) { VoiceSearchController(context) }
    val voiceState by voiceController.state.collectAsStateWithLifecycle()
    LaunchedEffect(voiceState.isActive) {
        onVoiceListeningChanged(voiceState.isActive)
    }
    DisposableEffect(voiceController) {
        onDispose { voiceController.release() }
    }

    val voicePromptText = stringResource(R.string.voice_search_prompt)
    val voicePermissionDeniedText = stringResource(R.string.voice_permission_denied)
    val voiceUnavailableText = stringResource(R.string.voice_unavailable)

    val systemVoiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull { it.isNotBlank() }
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                viewModel.submitVoiceSearch(spoken)
            }
        }
    }

    fun launchSystemVoiceRecognizer() {
        voiceController.cancel()
        if (voiceController.isSystemVoiceIntentAvailable()) {
            runCatching {
                systemVoiceLauncher.launch(voiceController.createSystemVoiceIntent(voicePromptText))
            }.onFailure {
                viewModel.showStatus(voiceUnavailableText)
            }
        } else {
            viewModel.showStatus(voiceUnavailableText)
        }
    }

    fun startVoiceRecognitionSession() {
        viewModel.closePanel()
        viewModel.revealToolbar()
        if (voiceController.isDirectSpeechAvailable()) {
            voiceController.startListening(
                prompt = voicePromptText,
                onFinalResult = { spokenQuery ->
                    viewModel.submitVoiceSearch(spokenQuery)
                },
            )
        } else if (voiceController.isSystemVoiceIntentAvailable()) {
            launchSystemVoiceRecognizer()
        } else {
            viewModel.showStatus(voiceUnavailableText)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startVoiceRecognitionSession()
        } else {
            viewModel.showStatus(voicePermissionDeniedText)
        }
    }

    fun triggerVoiceSearch() {
        val hasAudioPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasAudioPermission) {
            startVoiceRecognitionSession()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(viewModel.uiEvents) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                BrowserUiEvent.TriggerVoiceSearch -> triggerVoiceSearch()
                BrowserUiEvent.FocusAddressBar -> runCatching { toolbarFocusRequester.requestFocus() }
            }
        }
    }

    // Double-back to exit protection on Android TV
    var lastBackPressMs by remember { mutableLongStateOf(0L) }
    val pressBackAgainText = stringResource(R.string.press_back_again_exit)

    // Move focus to webpage automatically when leaving Home for a website
    LaunchedEffect(activeTab.id, activeTab.isHome) {
        if (!activeTab.isHome &&
            state.activePanel == BrowserPanel.NONE &&
            !state.isEditingAddress &&
            !voiceState.isActive &&
            !state.isCapturingRemoteKey &&
            state.editingRemoteKeySlot == null &&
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
            state.isCapturingRemoteKey -> {
                viewModel.cancelCapturingRemoteKey()
            }
            state.editingRemoteKeySlot != null -> {
                viewModel.dismissRemoteActionPicker()
            }
            voiceState.isActive -> {
                voiceController.cancel()
            }
            state.showAddShortcutDialog -> {
                viewModel.dismissShortcutDialog()
            }
            state.pendingDeleteDownload != null -> {
                viewModel.dismissDeleteDownloadDialog()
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
            state.activePanel == BrowserPanel.REMOTE_KEYMAP -> {
                viewModel.openPanel(BrowserPanel.SETTINGS)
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
                    Key.VoiceAssist, Key.Assist -> {
                        triggerVoiceSearch()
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
        val hideToolbar = state.isFullscreenVideo ||
            (state.settings.autoHideToolbar &&
                state.isToolbarHidden &&
                !activeTab.isHome &&
                !state.isEditingAddress &&
                state.activePanel == BrowserPanel.NONE)

        Column(modifier = Modifier.fillMaxSize()) {
            if (!hideToolbar) {
                BrowserTopBar(
                    activeTab = activeTab,
                    tabCount = state.tabs.size,
                    activeDownloadsCount = state.activeDownloadsCount,
                    addressInput = state.addressInput,
                    isEditingAddress = state.isEditingAddress,
                    isVoiceListening = voiceState.isActive,
                    isBookmarked = state.isCurrentPageBookmarked,
                    desktopMode = state.settings.desktopMode,
                    remoteNavMode = state.settings.remoteNavMode,
                    trackerShieldEnabled = state.settings.trackerShieldEnabled,
                    showRemotePad = state.showRemotePad,
                    showNavModeButton = state.settings.showToolbarNavMode,
                    showDesktopModeButton = state.settings.showToolbarDesktopMode,
                    showBookmarkButton = state.settings.showToolbarBookmark,
                    showDownloadsButton = state.settings.showToolbarDownloads,
                    showExtensionsButton = state.settings.showToolbarExtensions,
                    showTabsButton = state.settings.showToolbarTabs,
                    showRemotePadButton = state.settings.showToolbarRemotePad,
                    toolbarFocusRequester = toolbarFocusRequester,
                    onAddressInputChange = viewModel::updateAddressInput,
                    onStartEditingAddress = { viewModel.setEditingAddress(true) },
                    onCancelEditingAddress = { viewModel.setEditingAddress(false) },
                    onSubmitAddress = viewModel::submitAddress,
                    onVoiceSearch = ::triggerVoiceSearch,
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
                    onScrollDirection = viewModel::onWebScrollDirection,
                )

                // Slim top reveal pill whenever Auto-Hide Toolbar is active and toolbar is hidden
                if (hideToolbar && !state.isFullscreenVideo) {
                    TvActionPill(
                        label = stringResource(R.string.toolbar_show_banner),
                        icon = Icons.Rounded.KeyboardArrowDown,
                        onClick = {
                            viewModel.revealToolbar()
                            runCatching { toolbarFocusRequester.requestFocus() }
                        },
                        containerColor = MidnightSlate.copy(alpha = 0.88f),
                        focusColor = EmberOrange,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 6.dp)
                            .testTag("reveal_toolbar_pill"),
                    )
                }

                if (activeTab.isHome) {
                    HomeSpeedDialScreen(
                        isPrivate = activeTab.isPrivate,
                        bookmarks = state.bookmarks,
                        recentHistory = state.recentHistory,
                        settings = state.settings,
                        activeDownloadsCount = state.activeDownloadsCount,
                        onOpenUrl = viewModel::openUrlInActiveTab,
                        onFocusSearchBar = { viewModel.setEditingAddress(true) },
                        onVoiceSearch = ::triggerVoiceSearch,
                        onToggleDesktopMode = viewModel::toggleDesktopMode,
                        onCycleOrientation = viewModel::cycleScreenOrientationMode,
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
            cacheSizeBytes = state.cacheSizeBytes,
            isClearingStorage = state.isClearingStorage,
            showRemotePad = state.showRemotePad,
            customCapturedKeyCodes = state.customCapturedKeyCodes,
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
            onSetDownloadDeleteBehavior = viewModel::setDownloadDeleteBehavior,
            onSelectDownloadFolder = viewModel::setDownloadDestinationFolder,
            onResetDownloadFolder = viewModel::resetDownloadDestinationFolder,
            onSetOrganizeDownloadsByCategory = viewModel::setOrganizeDownloadsByCategory,
            onSelectHomeWallpaper = viewModel::setHomeWallpaper,
            onToggleHomeClock = viewModel::setShowHomeClock,
            onToggleHomeQuickActions = viewModel::setShowHomeQuickActions,
            onToggleHomeRecents = viewModel::setShowHomeRecents,
            onSelectHomeCardSize = viewModel::setHomeCardSize,
            onSelectHomeGridColumns = viewModel::setHomeGridColumns,
            onAddShortcutClick = viewModel::openAddShortcutDialog,
            onEditShortcutClick = viewModel::openEditShortcutDialog,
            onInstallFeaturedExtension = viewModel::installFeaturedExtension,
            onInstallExtensionFile = viewModel::installCustomExtensionFile,
            onInstallExtensionFolder = viewModel::installCustomExtensionFolder,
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
            onSetScreenOrientation = viewModel::setScreenOrientationMode,
            onSetAutoHideToolbar = viewModel::setAutoHideToolbar,
            onSetShowToolbarNavMode = viewModel::setShowToolbarNavMode,
            onSetShowToolbarDesktopMode = viewModel::setShowToolbarDesktopMode,
            onSetShowToolbarBookmark = viewModel::setShowToolbarBookmark,
            onSetShowToolbarDownloads = viewModel::setShowToolbarDownloads,
            onSetShowToolbarExtensions = viewModel::setShowToolbarExtensions,
            onSetShowToolbarTabs = viewModel::setShowToolbarTabs,
            onSetShowToolbarRemotePad = viewModel::setShowToolbarRemotePad,
            onClearCacheOnly = viewModel::clearBrowserCacheOnly,
            onClearCookiesOnly = viewModel::clearBrowserCookiesOnly,
            onClearCacheAndCookies = viewModel::clearCacheAndCookies,
            onToggleRemotePad = viewModel::toggleRemotePad,
            onStartCaptureRemoteKey = viewModel::startCapturingRemoteKey,
            onEditRemoteKeySlot = viewModel::openRemoteActionPicker,
            onResetRemoteKeyBindings = viewModel::resetRemoteKeyBindings,
            onShowStatus = viewModel::showStatus,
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

        // TV-Native Download Delete Behavior Confirmation Modal (when set to "Ask")
        state.pendingDeleteDownload?.let { item ->
            DownloadDeleteConfirmDialog(
                item = item,
                onDeleteHistoryOnly = { viewModel.confirmDeleteDownload(deleteLocalFile = false) },
                onDeletePermanent = { viewModel.confirmDeleteDownload(deleteLocalFile = true) },
                onCancel = viewModel::dismissDeleteDownloadDialog,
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

        // TV-Native Remote Button Action Picker Modal
        state.editingRemoteKeySlot?.let { target ->
            val currentBinding = state.settings.remoteKeyBindings[target.keyCode]
            val currentAction = when (target.pressType) {
                RemotePressType.SHORT_PRESS -> currentBinding?.shortPress ?: RemoteAction.DEFAULT
                RemotePressType.LONG_PRESS -> currentBinding?.longPress ?: RemoteAction.DEFAULT
            }
            RemoteActionPickerDialog(
                target = target,
                currentAction = currentAction,
                onSelectAction = { action ->
                    viewModel.updateRemoteKeyBinding(target.keyCode, target.pressType, action)
                },
                onDismiss = viewModel::dismissRemoteActionPicker,
            )
        }

        // TV-Native Press-Any-Key Remote Capture Modal
        if (state.isCapturingRemoteKey) {
            RemoteKeyCaptureDialog(
                onCancel = viewModel::cancelCapturingRemoteKey,
            )
        }

        // TV-Native Voice-to-Text Listening Overlay
        VoiceSearchOverlay(
            voiceState = voiceState,
            isPrivate = activeTab.isPrivate,
            onRetry = ::triggerVoiceSearch,
            onSubmitPartial = {
                voiceController.submitCurrentPartial { spoken ->
                    viewModel.submitVoiceSearch(spoken)
                }
            },
            onUseSystemVoice = ::launchSystemVoiceRecognizer,
            onCancel = { voiceController.cancel() },
        )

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

        // Compact floating Download Pop-Up with "Details" button -> Downloads panel
        AnimatedVisibility(
            visible = state.downloadPopup != null &&
                state.activePanel != BrowserPanel.DOWNLOADS &&
                !state.isFullscreenVideo,
            enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 }),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 18.dp),
        ) {
            state.downloadPopup?.let { popup ->
                DownloadPopupBanner(
                    popup = popup,
                    onDetailsClick = viewModel::openDownloadsFromPopup,
                    onDismiss = viewModel::dismissDownloadPopup,
                )
            }
        }
    }
}

@Composable
private fun DownloadPopupBanner(
    popup: DownloadPopupState,
    onDetailsClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val accentColor = if (popup.isCompleted) EmeraldSafe else EmberOrange
    val primaryMessage = when {
        popup.isCompleted -> stringResource(R.string.download_popup_complete)
        popup.activeCount > 1 -> stringResource(R.string.download_popup_multi, popup.activeCount)
        else -> stringResource(R.string.download_popup_single)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MidnightSlate.copy(alpha = 0.97f),
        border = BorderStroke(1.25.dp, accentColor.copy(alpha = 0.72f)),
        shadowElevation = 14.dp,
        modifier = Modifier
            .widthIn(min = 260.dp, max = 430.dp)
            .fillMaxWidth()
            .testTag("download_popup_banner"),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(accentColor.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (popup.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = primaryMessage,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = popup.fileName,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            TvActionPill(
                label = stringResource(R.string.download_popup_details),
                onClick = onDetailsClick,
                selected = true,
                focusColor = accentColor,
                modifier = Modifier.testTag("download_popup_details_button"),
            )

            TvIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.download_popup_dismiss),
                onClick = onDismiss,
                tint = TextSecondary,
                focusColor = BorderSubtle,
                modifier = Modifier.testTag("download_popup_dismiss_button"),
            )
        }
    }
}
