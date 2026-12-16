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
import androidx.compose.foundation.focusGroup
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.gecko.TvMemoryProfile
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.tv.TvActionPill
import com.example.ui.tv.TvIconButton
import com.example.ui.tv.VirtualCursorOverlay
import com.example.remote.RemoteAction
import com.example.remote.RemotePressType
import com.example.viewmodel.BrowserPanel
import com.example.viewmodel.BrowserUiEvent
import com.example.viewmodel.BrowserViewModel
import com.example.viewmodel.DownloadPopupState
import com.example.viewmodel.RemoteNavMode
import com.example.voice.VoiceSearchController
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import org.mozilla.geckoview.GeckoRuntime

@OptIn(ExperimentalComposeUiApi::class)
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
    val configuration = LocalConfiguration.current
    val baseDensity = LocalDensity.current
    val uiScale = remember(
        configuration.screenWidthDp,
        configuration.screenHeightDp,
        state.settings.autoUiScale,
        state.settings.uiScalePercent,
    ) {
        if (state.settings.autoUiScale) {
            val w = configuration.screenWidthDp.toFloat().coerceAtLeast(320f)
            val h = configuration.screenHeightDp.toFloat().coerceAtLeast(320f)
            if (w > h) {
                // Target ~1120x630 logical layout on landscape Android TVs regardless of OEM density
                minOf(w / 1120f, h / 630f).coerceIn(0.55f, 1.0f)
            } else {
                // Compact comfortable scale for portrait phones/tablets
                (w / 430f).coerceIn(0.82f, 0.96f)
            }
        } else {
            (state.settings.uiScalePercent / 100f).coerceIn(0.30f, 1.00f)
        }
    }
    val scaledDensity = remember(baseDensity, uiScale) {
        Density(
            density = baseDensity.density * uiScale,
            fontScale = baseDensity.fontScale,
        )
    }

    val toolbarFocusRequester = remember { FocusRequester() }
    val homeFocusRequester = remember { FocusRequester() }
    val webFocusRequester = remember { FocusRequester() }
    var isToolbarFocused by remember { mutableStateOf(false) }
    var pendingToolbarFocus by remember { mutableStateOf(false) }
    var wasBackgroundBlocked by remember { mutableStateOf(false) }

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
                BrowserUiEvent.FocusAddressBar -> {
                    viewModel.revealToolbar()
                    pendingToolbarFocus = true
                }
            }
        }
    }

    // Double-back to exit protection on Android TV
    var lastBackPressMs by remember { mutableLongStateOf(0L) }
    val pressBackAgainText = stringResource(R.string.press_back_again_exit)

    // Move focus to webpage automatically when leaving Home in D-Pad mode
    LaunchedEffect(activeTab.id, activeTab.isHome, state.settings.remoteNavMode) {
        if (state.settings.remoteNavMode != RemoteNavMode.CURSOR &&
            !activeTab.isHome &&
            state.activePanel == BrowserPanel.NONE &&
            !state.isEditingAddress &&
            !voiceState.isActive &&
            !state.isCapturingRemoteKey &&
            state.editingRemoteKeySlot == null &&
            state.pendingExtensionPrompt == null &&
            state.pendingDownload == null &&
            state.downloadPopup == null &&
            !state.showAddShortcutDialog
        ) {
            runCatching { webFocusRequester.requestFocus() }
        }
    }

    // Unified TV Remote Back key stack (shared by BackHandler and Key.Back / Key.Escape preview handler)
    fun handleBackAction() {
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
            state.activePanel == BrowserPanel.REMOTE_KEYMAP ||
                state.activePanel == BrowserPanel.REMOTE_GUIDE -> {
                viewModel.switchPanel(BrowserPanel.SETTINGS)
            }
            state.activePanel != BrowserPanel.NONE -> {
                viewModel.closePanel()
            }
            state.downloadPopup != null -> {
                viewModel.dismissDownloadPopup()
            }
            state.isEditingAddress -> {
                viewModel.setEditingAddress(false)
                pendingToolbarFocus = true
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

    BackHandler {
        handleBackAction()
    }

    val isModalBlockingDrawer = state.showAddShortcutDialog ||
        state.pendingDownload != null ||
        state.pendingDeleteDownload != null ||
        state.pendingExtensionPrompt != null ||
        state.isCapturingRemoteKey ||
        state.editingRemoteKeySlot != null ||
        voiceState.isActive
    val showDownloadPopupBanner = state.downloadPopup != null &&
        state.activePanel != BrowserPanel.DOWNLOADS &&
        !isModalBlockingDrawer &&
        !state.isFullscreenVideo
    val isDownloadPopupTakingFocus = showDownloadPopupBanner &&
        state.activePanel == BrowserPanel.NONE &&
        !state.isEditingAddress &&
        state.settings.remoteNavMode != RemoteNavMode.CURSOR
    val isBackgroundBlocked = state.activePanel != BrowserPanel.NONE ||
        isModalBlockingDrawer ||
        isDownloadPopupTakingFocus
    val isOverlayActive = isBackgroundBlocked || state.isEditingAddress

    val hideToolbar = state.isFullscreenVideo ||
        (state.isToolbarHidden &&
            !activeTab.isHome &&
            !state.isEditingAddress &&
            state.activePanel == BrowserPanel.NONE)

    LaunchedEffect(hideToolbar) {
        if (hideToolbar) {
            isToolbarFocused = false
        }
    }

    LaunchedEffect(hideToolbar, pendingToolbarFocus) {
        if (!hideToolbar && pendingToolbarFocus) {
            pendingToolbarFocus = false
            runCatching { toolbarFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(isBackgroundBlocked, state.settings.remoteNavMode) {
        if (wasBackgroundBlocked && !isBackgroundBlocked && state.settings.remoteNavMode != RemoteNavMode.CURSOR) {
            withFrameNanos { }
            runCatching {
                if (activeTab.isHome) homeFocusRequester.requestFocus()
                else webFocusRequester.requestFocus()
            }
        }
        wasBackgroundBlocked = isBackgroundBlocked
    }

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianMidnight)
            .onPreviewKeyEvent { keyEvent ->
                // Directly intercept Back & Escape whenever the hamburger drawer, modal, or fullscreen
                // overlay is open so a single remote Back press always closes it reliably.
                if ((keyEvent.key == Key.Back || keyEvent.key == Key.Escape) &&
                    (isBackgroundBlocked || state.isFullscreenVideo)
                ) {
                    if (keyEvent.type == KeyEventType.KeyUp) {
                        handleBackAction()
                    }
                    return@onPreviewKeyEvent true
                }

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
                        viewModel.revealToolbar()
                        viewModel.setEditingAddress(true)
                        pendingToolbarFocus = true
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .focusProperties {
                    canFocus = false
                    enter = { if (isBackgroundBlocked) FocusRequester.Cancel else FocusRequester.Default }
                }
                .focusGroup(),
        ) {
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
                    showNavModeButton = state.settings.showToolbarNavMode,
                    showDesktopModeButton = state.settings.showToolbarDesktopMode,
                    showBookmarkButton = state.settings.showToolbarBookmark,
                    showDownloadsButton = state.settings.showToolbarDownloads,
                    showExtensionsButton = state.settings.showToolbarExtensions,
                    showTabsButton = state.settings.showToolbarTabs,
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
                    onToolbarFocusChanged = { isToolbarFocused = it },
                    onMoveFocusToWeb = {
                        runCatching { webFocusRequester.requestFocus() }
                    },
                    onMoveFocusToHome = {
                        runCatching { homeFocusRequester.requestFocus() }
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
                    isToolbarFocused = isToolbarFocused,
                    isOverlayActive = isOverlayActive,
                    hasSeenWebHint = state.settings.hasSeenWebHint,
                    isFullscreenVideo = state.isFullscreenVideo,
                    maxLiveTabs = memoryProfile.maxLiveTabs,
                    memoryTrimEvents = memoryTrimEvents,
                    webFocusRequester = webFocusRequester,
                    webCommands = viewModel.webCommands,
                    onWebFocusChanged = viewModel::setWebFocused,
                    onMarkWebHintSeen = viewModel::markWebHintSeen,
                    onMoveCursor = viewModel::moveCursor,
                    onCursorClick = viewModel::triggerCursorClick,
                    onScrollWeb = viewModel::scrollWeb,
                    onFocusNextLink = viewModel::focusNextWebLink,
                    onFocusPrevLink = viewModel::focusPrevWebLink,
                    onClickFocusedLink = viewModel::clickFocusedWebLink,
                    onRequestToolbarFocus = {
                        viewModel.revealToolbar()
                        pendingToolbarFocus = true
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

                // Slim top reveal pill whenever toolbar is hidden on a webpage
                if (hideToolbar && !state.isFullscreenVideo) {
                    TvActionPill(
                        label = stringResource(R.string.toolbar_show_banner),
                        icon = Icons.Rounded.KeyboardArrowDown,
                        onClick = {
                            viewModel.revealToolbar()
                            pendingToolbarFocus = true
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
                        homeFocusRequester = homeFocusRequester,
                    )
                }
            }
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
            customCapturedKeyCodes = state.customCapturedKeyCodes,
            onClose = {
                viewModel.closePanel()
            },
            onSwitchPanel = viewModel::switchPanel,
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
            onSetFastAdBlockEnabled = viewModel::setFastAdBlockEnabled,
            onSwitchToFastAdBlock = viewModel::switchToFastAdBlockMode,
            onAdjustZoom = viewModel::adjustTextZoom,
            onSetAutoUiScale = viewModel::setAutoUiScale,
            onSetUiScalePercent = viewModel::setUiScalePercent,
            onAdjustUiScale = viewModel::adjustUiScale,
            onSetScreenOrientation = viewModel::setScreenOrientationMode,
            onSetAutoHideToolbar = viewModel::setAutoHideToolbar,
            onSetShowToolbarNavMode = viewModel::setShowToolbarNavMode,
            onSetShowToolbarDesktopMode = viewModel::setShowToolbarDesktopMode,
            onSetShowToolbarBookmark = viewModel::setShowToolbarBookmark,
            onSetShowToolbarDownloads = viewModel::setShowToolbarDownloads,
            onSetShowToolbarExtensions = viewModel::setShowToolbarExtensions,
            onSetShowToolbarTabs = viewModel::setShowToolbarTabs,
            onClearCacheOnly = viewModel::clearBrowserCacheOnly,
            onClearCookiesOnly = viewModel::clearBrowserCookiesOnly,
            onClearCacheAndCookies = viewModel::clearCacheAndCookies,
            onStartCaptureRemoteKey = viewModel::startCapturingRemoteKey,
            onEditRemoteKeySlot = viewModel::openRemoteActionPicker,
            onResetRemoteKeyBindings = viewModel::resetRemoteKeyBindings,
            updateInfo = state.updateInfo,
            isCheckingUpdate = state.isCheckingUpdate,
            updateError = state.updateError,
            onSetGithubVersionJsonUrl = viewModel::setGithubVersionJsonUrl,
            onSetBetaUpdatesEnabled = viewModel::setBetaUpdatesEnabled,
            onCheckForUpdates = viewModel::checkForAppUpdates,
            onDownloadUpdate = viewModel::downloadAppUpdate,
            onShowStatus = viewModel::showStatus,
            modifier = Modifier
                .focusProperties {
                    canFocus = false
                    enter = { if (isModalBlockingDrawer) FocusRequester.Cancel else FocusRequester.Default }
                }
                .focusGroup(),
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

        // Visual HUD feedback overlay confirming remapped TV remote shortcuts
        RemoteShortcutFeedbackOverlay(
            feedback = state.remoteShortcutFeedback,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // Floating status pill toast (suppressed while remote shortcut HUD is visible to avoid overlap)
        AnimatedVisibility(
            visible = state.statusBanner != null && state.remoteShortcutFeedback == null,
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

        // Compact floating Download Pop-Up with TV D-pad focusable "Details" & "Dismiss" buttons
        AnimatedVisibility(
            visible = showDownloadPopupBanner,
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
                    takeFocus = isDownloadPopupTakingFocus && state.settings.remoteNavMode != RemoteNavMode.CURSOR,
                    onDetailsClick = viewModel::openDownloadsFromPopup,
                    onDismiss = viewModel::dismissDownloadPopup,
                )
            }
        }

        // Global Virtual Mouse Cursor drawn over the entire window (Top Bar, Home, Web, and Drawers)
        val showGlobalCursor = state.settings.remoteNavMode == RemoteNavMode.CURSOR &&
            !state.isEditingAddress &&
            !isModalBlockingDrawer &&
            !state.isFullscreenVideo
        VirtualCursorOverlay(
            xFraction = state.cursorXFraction,
            yFraction = state.cursorYFraction,
            visible = showGlobalCursor,
            isPrivate = activeTab.isPrivate,
            clickSeq = state.cursorClickSeq,
            modifier = Modifier
                .fillMaxSize()
                .zIndex(100f),
        )
    }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun DownloadPopupBanner(
    popup: DownloadPopupState,
    takeFocus: Boolean,
    onDetailsClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val accentColor = if (popup.isCompleted) EmeraldSafe else EmberOrange
    val primaryMessage = when {
        popup.isCompleted -> stringResource(R.string.download_popup_complete)
        popup.activeCount > 1 -> stringResource(R.string.download_popup_multi, popup.activeCount)
        else -> stringResource(R.string.download_popup_single)
    }

    val detailsFocusRequester = remember { FocusRequester() }
    val dismissFocusRequester = remember { FocusRequester() }
    var hasFocusInside by remember { mutableStateOf(false) }

    LaunchedEffect(popup, takeFocus) {
        if (takeFocus) {
            withFrameNanos { }
            runCatching { detailsFocusRequester.requestFocus() }
            delay(160L)
            if (!hasFocusInside) {
                runCatching { detailsFocusRequester.requestFocus() }
            }
            delay(240L)
            if (!hasFocusInside) {
                runCatching { detailsFocusRequester.requestFocus() }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MidnightSlate.copy(alpha = 0.97f),
        border = BorderStroke(1.25.dp, accentColor.copy(alpha = 0.72f)),
        shadowElevation = 14.dp,
        modifier = Modifier
            .widthIn(min = 260.dp, max = 450.dp)
            .fillMaxWidth()
            .onFocusChanged { hasFocusInside = it.hasFocus }
            .focusProperties {
                exit = { if (takeFocus) FocusRequester.Cancel else FocusRequester.Default }
            }
            .focusGroup()
            .onPreviewKeyEvent { keyEvent ->
                if (!takeFocus) return@onPreviewKeyEvent false
                if (keyEvent.key == Key.Back || keyEvent.key == Key.Escape) {
                    if (keyEvent.type == KeyEventType.KeyUp) {
                        onDismiss()
                    }
                    return@onPreviewKeyEvent true
                }
                if (keyEvent.key == Key.DirectionUp && keyEvent.type == KeyEventType.KeyDown) {
                    onDismiss()
                    return@onPreviewKeyEvent true
                }
                if (!hasFocusInside && keyEvent.type == KeyEventType.KeyDown) {
                    val isDpad = keyEvent.key == Key.DirectionLeft ||
                        keyEvent.key == Key.DirectionRight ||
                        keyEvent.key == Key.DirectionDown
                    if (isDpad) {
                        runCatching { detailsFocusRequester.requestFocus() }
                        return@onPreviewKeyEvent true
                    }
                }
                false
            }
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
                modifier = Modifier
                    .focusRequester(detailsFocusRequester)
                    .focusProperties {
                        left = detailsFocusRequester
                        right = dismissFocusRequester
                        down = detailsFocusRequester
                    }
                    .testTag("download_popup_details_button"),
            )

            TvIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.download_popup_dismiss),
                onClick = onDismiss,
                tint = TextSecondary,
                focusColor = CrimsonAlert,
                modifier = Modifier
                    .focusRequester(dismissFocusRequester)
                    .focusProperties {
                        left = detailsFocusRequester
                        right = dismissFocusRequester
                        down = dismissFocusRequester
                    }
                    .testTag("download_popup_dismiss_button"),
            )
        }
    }
}
