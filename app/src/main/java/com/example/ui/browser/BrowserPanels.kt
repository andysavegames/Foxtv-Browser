package com.example.ui.browser

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.StayCurrentLandscape
import androidx.compose.material.icons.rounded.StayCurrentPortrait
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.example.R
import com.example.data.BookmarkEntity
import com.example.data.BrowserSettings
import com.example.data.HistoryEntity
import com.example.downloads.DownloadDestinationHelper
import com.example.downloads.FoxDownloadManager
import com.example.gecko.ExtensionCatalog
import com.example.gecko.FeaturedExtension
import com.example.gecko.InstalledExtensionUi
import com.example.gecko.TvMemoryProfile
import com.example.remote.RemotePressType
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.tv.TvActionPill
import com.example.ui.tv.TvFocusableSurface
import com.example.ui.tv.TvIconButton
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import com.example.BuildConfig
import com.example.updater.AppUpdateInfo
import com.example.viewmodel.BrowserPanel
import com.example.viewmodel.BrowserTab
import com.example.viewmodel.CursorSpeed
import com.example.viewmodel.DownloadDeleteBehavior
import com.example.viewmodel.DownloadHandlerMode
import com.example.viewmodel.DownloadUiItem
import com.example.viewmodel.HomeCardSize
import com.example.viewmodel.HomeGridColumns
import com.example.viewmodel.HomeWallpaper
import com.example.viewmodel.RemoteNavMode
import com.example.viewmodel.ScreenOrientationMode
import com.example.viewmodel.SearchEngine

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun BrowserDrawerOverlay(
    panel: BrowserPanel,
    tabs: List<BrowserTab>,
    activeTabId: String,
    bookmarks: List<BookmarkEntity>,
    history: List<HistoryEntity>,
    downloads: List<DownloadUiItem>,
    isAbdmInstalled: Boolean,
    memoryProfile: TvMemoryProfile,
    settings: BrowserSettings,
    installedExtensions: List<InstalledExtensionUi>,
    installingExtensionKeys: Set<String>,
    extensionError: String?,
    cacheSizeBytes: Long,
    isClearingStorage: Boolean,
    customCapturedKeyCodes: List<Int>,
    onClose: () -> Unit,
    onSwitchPanel: (BrowserPanel) -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: (Boolean) -> Unit,
    onOpenUrl: (String) -> Unit,
    onBookmarkCurrentPage: () -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onDeleteHistoryItem: (Long) -> Unit,
    onClearHistory: () -> Unit,
    onStartManualDownload: (String) -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (String) -> Unit,
    onOpenDownloadedFile: (DownloadUiItem) -> Unit,
    onSendDownloadToAbdm: (DownloadUiItem) -> Unit,
    onDeleteDownload: (DownloadUiItem) -> Unit,
    onClearFinishedDownloads: () -> Unit,
    onSetDownloadHandlerMode: (DownloadHandlerMode) -> Unit,
    onSetDownloadThreadCount: (Int) -> Unit,
    onSetDownloadDeleteBehavior: (DownloadDeleteBehavior) -> Unit,
    onSelectDownloadFolder: (Uri) -> Unit,
    onResetDownloadFolder: () -> Unit,
    onSetOrganizeDownloadsByCategory: (Boolean) -> Unit,
    onSelectHomeWallpaper: (HomeWallpaper) -> Unit,
    onToggleHomeClock: (Boolean) -> Unit,
    onToggleHomeQuickActions: (Boolean) -> Unit,
    onToggleHomeRecents: (Boolean) -> Unit,
    onSelectHomeCardSize: (HomeCardSize) -> Unit,
    onSelectHomeGridColumns: (HomeGridColumns) -> Unit,
    onAddShortcutClick: () -> Unit,
    onEditShortcutClick: (BookmarkEntity) -> Unit,
    onInstallFeaturedExtension: (FeaturedExtension) -> Unit,
    onInstallExtensionFile: (Uri) -> Unit,
    onInstallExtensionFolder: (Uri) -> Unit,
    onToggleExtensionEnabled: (String, Boolean) -> Unit,
    onToggleExtensionPrivate: (String, Boolean) -> Unit,
    onOpenExtensionOptions: (InstalledExtensionUi) -> Unit,
    onUninstallExtension: (String) -> Unit,
    onDismissExtensionError: () -> Unit,
    onSetRemoteNavMode: (RemoteNavMode) -> Unit,
    onSetCursorSpeed: (CursorSpeed) -> Unit,
    onSetSearchEngine: (SearchEngine) -> Unit,
    onSetDesktopMode: (Boolean) -> Unit,
    onSetTrackerShield: (Boolean) -> Unit,
    onSetFastAdBlockEnabled: (Boolean) -> Unit,
    onSwitchToFastAdBlock: () -> Unit,
    onAdjustZoom: (Int) -> Unit,
    onSetScreenOrientation: (ScreenOrientationMode) -> Unit,
    onSetAutoHideToolbar: (Boolean) -> Unit,
    onSetAutoUiScale: (Boolean) -> Unit,
    onSetUiScalePercent: (Int) -> Unit,
    onAdjustUiScale: (Int) -> Unit,
    onSetShowToolbarNavMode: (Boolean) -> Unit,
    onSetShowToolbarDesktopMode: (Boolean) -> Unit,
    onSetShowToolbarBookmark: (Boolean) -> Unit,
    onSetShowToolbarDownloads: (Boolean) -> Unit,
    onSetShowToolbarExtensions: (Boolean) -> Unit,
    onSetShowToolbarTabs: (Boolean) -> Unit,
    onClearCacheOnly: () -> Unit,
    onClearCookiesOnly: () -> Unit,
    onClearCacheAndCookies: () -> Unit,
    onStartCaptureRemoteKey: () -> Unit,
    onEditRemoteKeySlot: (Int, RemotePressType) -> Unit,
    onResetRemoteKeyBindings: () -> Unit,
    updateInfo: AppUpdateInfo?,
    isCheckingUpdate: Boolean,
    updateError: String?,
    onSetGithubVersionJsonUrl: (String) -> Unit,
    onSetBetaUpdatesEnabled: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onShowStatus: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val visible = panel != BrowserPanel.NONE

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianMidnight.copy(alpha = 0.68f))
                .pointerInput(Unit) {
                    detectTapGestures { onClose() }
                },
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInHorizontally(initialOffsetX = { it }),
                exit = slideOutHorizontally(targetOffsetX = { it }),
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                val closeFocusRequester = remember { FocusRequester() }
                var hasFocusInside by remember { mutableStateOf(false) }
                val isCursorMode = settings.remoteNavMode == RemoteNavMode.CURSOR

                LaunchedEffect(visible, panel, isCursorMode) {
                    if (visible && !isCursorMode) {
                        withFrameNanos { }
                        if (!hasFocusInside) {
                            runCatching { closeFocusRequester.requestFocus() }
                            delay(140L)
                            if (!hasFocusInside) {
                                runCatching { closeFocusRequester.requestFocus() }
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxHeight()
                        .widthIn(min = 320.dp, max = 430.dp)
                        .fillMaxWidth(0.92f)
                        .onFocusChanged { hasFocusInside = it.hasFocus }
                        .focusProperties {
                            exit = { FocusRequester.Cancel }
                        }
                        .focusGroup()
                        .pointerInput(Unit) {
                            detectTapGestures { /* consume background taps inside drawer */ }
                        }
                        .testTag("browser_panel_${panel.name.lowercase()}"),
                    color = MidnightSlate,
                    shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
                    border = BorderStroke(1.dp, BorderSubtle),
                    shadowElevation = 20.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(20.dp),
                    ) {
                        // Panel Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = when (panel) {
                                    BrowserPanel.DOWNLOADS -> stringResource(R.string.panel_downloads)
                                    BrowserPanel.CUSTOMIZE_HOME -> stringResource(R.string.panel_customize_home)
                                    BrowserPanel.EXTENSIONS -> stringResource(R.string.panel_extensions)
                                    BrowserPanel.TABS -> stringResource(R.string.panel_tabs)
                                    BrowserPanel.BOOKMARKS -> stringResource(R.string.panel_bookmarks)
                                    BrowserPanel.HISTORY -> stringResource(R.string.panel_history_storage_title)
                                    BrowserPanel.SETTINGS -> stringResource(R.string.panel_settings)
                                    BrowserPanel.REMOTE_GUIDE -> stringResource(R.string.panel_remote_guide)
                                    BrowserPanel.REMOTE_KEYMAP -> stringResource(R.string.panel_remote_keymap)
                                    BrowserPanel.NONE -> ""
                                },
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            TvIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.close_panel),
                                onClick = onClose,
                                modifier = Modifier
                                    .focusRequester(closeFocusRequester)
                                    .testTag("panel_close_button"),
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Quick Section Switcher Bar (TV D-pad friendly tabs)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            PanelTabChip(
                                icon = Icons.Rounded.Download,
                                contentDescription = stringResource(R.string.panel_downloads),
                                selected = panel == BrowserPanel.DOWNLOADS,
                                onClick = { onSwitchPanel(BrowserPanel.DOWNLOADS) },
                                modifier = Modifier.weight(1f),
                            )
                            PanelTabChip(
                                icon = Icons.Rounded.Extension,
                                contentDescription = stringResource(R.string.panel_extensions),
                                selected = panel == BrowserPanel.EXTENSIONS,
                                onClick = { onSwitchPanel(BrowserPanel.EXTENSIONS) },
                                modifier = Modifier.weight(1f),
                            )
                            PanelTabChip(
                                icon = Icons.Rounded.Tab,
                                contentDescription = stringResource(R.string.panel_tabs),
                                selected = panel == BrowserPanel.TABS,
                                onClick = { onSwitchPanel(BrowserPanel.TABS) },
                                modifier = Modifier.weight(1f),
                            )
                            PanelTabChip(
                                icon = Icons.Rounded.Bookmark,
                                contentDescription = stringResource(R.string.panel_bookmarks),
                                selected = panel == BrowserPanel.BOOKMARKS,
                                onClick = { onSwitchPanel(BrowserPanel.BOOKMARKS) },
                                modifier = Modifier.weight(1f),
                            )
                            PanelTabChip(
                                icon = Icons.Rounded.History,
                                contentDescription = stringResource(R.string.panel_history),
                                selected = panel == BrowserPanel.HISTORY,
                                onClick = { onSwitchPanel(BrowserPanel.HISTORY) },
                                modifier = Modifier.weight(1f),
                            )
                            PanelTabChip(
                                icon = Icons.Rounded.Palette,
                                contentDescription = stringResource(R.string.panel_customize_home),
                                selected = panel == BrowserPanel.CUSTOMIZE_HOME,
                                onClick = { onSwitchPanel(BrowserPanel.CUSTOMIZE_HOME) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("panel_tab_customize_home"),
                            )
                            PanelTabChip(
                                icon = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.panel_settings),
                                selected = panel == BrowserPanel.SETTINGS,
                                onClick = { onSwitchPanel(BrowserPanel.SETTINGS) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("panel_tab_settings"),
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f))
                        Spacer(modifier = Modifier.height(14.dp))

                        // Panel Body (strictly bounded height for LazyColumn stability on TV)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        ) {
                            when (panel) {
                                BrowserPanel.DOWNLOADS -> DownloadsPanelContent(
                                    downloads = downloads,
                                    threadCount = settings.downloadThreadCount,
                                    isAbdmInstalled = isAbdmInstalled,
                                    onStartManualDownload = onStartManualDownload,
                                    onPause = onPauseDownload,
                                    onResume = onResumeDownload,
                                    onOpenFile = onOpenDownloadedFile,
                                    onSendToAbdm = onSendDownloadToAbdm,
                                    onDelete = onDeleteDownload,
                                    onClearCompleted = onClearFinishedDownloads,
                                    onShowStatus = onShowStatus,
                                )
                                BrowserPanel.CUSTOMIZE_HOME -> CustomizeHomePanelContent(
                                    settings = settings,
                                    bookmarks = bookmarks,
                                    onSelectWallpaper = onSelectHomeWallpaper,
                                    onToggleClock = onToggleHomeClock,
                                    onToggleQuickActions = onToggleHomeQuickActions,
                                    onToggleRecents = onToggleHomeRecents,
                                    onSelectCardSize = onSelectHomeCardSize,
                                    onSelectGridColumns = onSelectHomeGridColumns,
                                    onAddShortcutClick = onAddShortcutClick,
                                    onEditShortcutClick = onEditShortcutClick,
                                    onDeleteShortcut = onDeleteBookmark,
                                )
                                BrowserPanel.EXTENSIONS -> ExtensionsPanelContent(
                                    installedExtensions = installedExtensions,
                                    installingKeys = installingExtensionKeys,
                                    extensionError = extensionError,
                                    isLowRamMode = memoryProfile.isLowRamMode,
                                    fastAdBlockEnabled = settings.fastAdBlockEnabled,
                                    onInstallFeatured = onInstallFeaturedExtension,
                                    onInstallExtensionFile = onInstallExtensionFile,
                                    onInstallExtensionFolder = onInstallExtensionFolder,
                                    onToggleEnabled = onToggleExtensionEnabled,
                                    onTogglePrivate = onToggleExtensionPrivate,
                                    onOpenOptions = onOpenExtensionOptions,
                                    onUninstall = onUninstallExtension,
                                    onSwitchToFastAdBlock = onSwitchToFastAdBlock,
                                    onOpenWebStore = { onOpenUrl(ExtensionCatalog.FIREFOX_WEB_STORE_URL) },
                                    onDismissError = onDismissExtensionError,
                                )
                                BrowserPanel.TABS -> TabsPanelContent(
                                    tabs = tabs,
                                    activeTabId = activeTabId,
                                    onSelectTab = onSelectTab,
                                    onCloseTab = onCloseTab,
                                    onNewTab = onNewTab,
                                )
                                BrowserPanel.BOOKMARKS -> BookmarksPanelContent(
                                    bookmarks = bookmarks,
                                    onOpenUrl = onOpenUrl,
                                    onBookmarkCurrentPage = onBookmarkCurrentPage,
                                    onDeleteBookmark = onDeleteBookmark,
                                )
                                BrowserPanel.HISTORY -> HistoryPanelContent(
                                    history = history,
                                    cacheSizeBytes = cacheSizeBytes,
                                    isClearingStorage = isClearingStorage,
                                    onOpenUrl = onOpenUrl,
                                    onDeleteHistoryItem = onDeleteHistoryItem,
                                    onClearHistory = onClearHistory,
                                    onClearCacheOnly = onClearCacheOnly,
                                    onClearCookiesOnly = onClearCookiesOnly,
                                    onClearCacheAndCookies = onClearCacheAndCookies,
                                )
                                BrowserPanel.SETTINGS -> SettingsPanelContent(
                                    settings = settings,
                                    memoryProfile = memoryProfile,
                                    isAbdmInstalled = isAbdmInstalled,
                                    onSetRemoteNavMode = onSetRemoteNavMode,
                                    onSetCursorSpeed = onSetCursorSpeed,
                                    onSetSearchEngine = onSetSearchEngine,
                                    onSetDesktopMode = onSetDesktopMode,
                                    onSetTrackerShield = onSetTrackerShield,
                                    onSetFastAdBlockEnabled = onSetFastAdBlockEnabled,
                                    onAdjustZoom = onAdjustZoom,
                                    onSetScreenOrientation = onSetScreenOrientation,
                                    onSetAutoHideToolbar = onSetAutoHideToolbar,
                                    onSetAutoUiScale = onSetAutoUiScale,
                                    onSetUiScalePercent = onSetUiScalePercent,
                                    onAdjustUiScale = onAdjustUiScale,
                                    onSetShowToolbarNavMode = onSetShowToolbarNavMode,
                                    onSetShowToolbarDesktopMode = onSetShowToolbarDesktopMode,
                                    onSetShowToolbarBookmark = onSetShowToolbarBookmark,
                                    onSetShowToolbarDownloads = onSetShowToolbarDownloads,
                                    onSetShowToolbarExtensions = onSetShowToolbarExtensions,
                                    onSetShowToolbarTabs = onSetShowToolbarTabs,
                                    onSetDownloadHandlerMode = onSetDownloadHandlerMode,
                                    onSetDownloadThreadCount = onSetDownloadThreadCount,
                                    onSetDownloadDeleteBehavior = onSetDownloadDeleteBehavior,
                                    onSelectDownloadFolder = onSelectDownloadFolder,
                                    onResetDownloadFolder = onResetDownloadFolder,
                                    onSetOrganizeDownloadsByCategory = onSetOrganizeDownloadsByCategory,
                                    onOpenCustomizeHome = { onSwitchPanel(BrowserPanel.CUSTOMIZE_HOME) },
                                    onOpenRemoteGuide = { onSwitchPanel(BrowserPanel.REMOTE_GUIDE) },
                                    onOpenRemoteKeymap = { onSwitchPanel(BrowserPanel.REMOTE_KEYMAP) },
                                    updateInfo = updateInfo,
                                    isCheckingUpdate = isCheckingUpdate,
                                    updateError = updateError,
                                    onSetGithubVersionJsonUrl = onSetGithubVersionJsonUrl,
                                    onSetBetaUpdatesEnabled = onSetBetaUpdatesEnabled,
                                    onCheckForUpdates = onCheckForUpdates,
                                    onDownloadUpdate = onDownloadUpdate,
                                )
                                BrowserPanel.REMOTE_GUIDE -> RemoteGuideContent(
                                    onOpenRemoteKeymap = { onSwitchPanel(BrowserPanel.REMOTE_KEYMAP) },
                                )
                                BrowserPanel.REMOTE_KEYMAP -> RemoteKeyRemapperPanelContent(
                                    bindings = settings.remoteKeyBindings,
                                    customCapturedKeyCodes = customCapturedKeyCodes,
                                    onStartCapture = onStartCaptureRemoteKey,
                                    onEditKeySlot = onEditRemoteKeySlot,
                                    onResetAll = onResetRemoteKeyBindings,
                                )
                                BrowserPanel.NONE -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelTabChip(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvFocusableSurface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        selected = selected,
        shape = RoundedCornerShape(14.dp),
        containerColor = ElevatedSlate.copy(alpha = 0.7f),
        focusedContainerColor = EmberOrange.copy(alpha = 0.25f),
        focusBorderColor = EmberOrange,
        focusedScale = 1.06f,
    ) { isFocused ->
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = when {
                isFocused -> Color.White
                selected -> EmberOrange
                else -> TextSecondary
            },
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun TabsPanelContent(
    tabs: List<BrowserTab>,
    activeTabId: String,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: (Boolean) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TvActionPill(
                label = stringResource(R.string.new_tab),
                icon = Icons.Rounded.Add,
                onClick = { onNewTab(false) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("panel_new_tab_button"),
            )
            TvActionPill(
                label = stringResource(R.string.new_private_tab),
                icon = Icons.Rounded.VisibilityOff,
                onClick = { onNewTab(true) },
                focusColor = AuroraViolet,
                modifier = Modifier
                    .weight(1f)
                    .testTag("panel_new_private_tab_button"),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(tabs, key = { it.id }) { tab ->
                val isSelected = tab.id == activeTabId
                val focusColor = if (tab.isPrivate) AuroraViolet else EmberOrange
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TvFocusableSurface(
                        onClick = { onSelectTab(tab.id) },
                        selected = isSelected,
                        focusBorderColor = focusColor,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier.weight(1f),
                    ) { _ ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = if (tab.isPrivate) Icons.Rounded.VisibilityOff else Icons.Rounded.Public,
                                contentDescription = null,
                                tint = focusColor,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tab.title.ifBlank { "New Tab" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (tab.isHome) "Speed Dial Home" else tab.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    TvIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close tab ${tab.title}",
                        onClick = { onCloseTab(tab.id) },
                        tint = TextSecondary,
                        focusColor = CrimsonAlert,
                    )
                }
            }
        }
    }
}

@Composable
private fun BookmarksPanelContent(
    bookmarks: List<BookmarkEntity>,
    onOpenUrl: (String) -> Unit,
    onBookmarkCurrentPage: () -> Unit,
    onDeleteBookmark: (Long) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        TvActionPill(
            label = stringResource(R.string.add_current_bookmark),
            icon = Icons.Rounded.Bookmark,
            onClick = onBookmarkCurrentPage,
            focusColor = SolarAmber,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("panel_add_bookmark_button"),
        )
        Spacer(modifier = Modifier.height(14.dp))

        if (bookmarks.isEmpty()) {
            EmptyStateBlock(
                icon = Icons.Rounded.Bookmark,
                title = stringResource(R.string.empty_bookmarks_title),
                subtitle = stringResource(R.string.empty_bookmarks_subtitle),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(bookmarks, key = { it.id }) { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TvFocusableSurface(
                            onClick = { onOpenUrl(item.url) },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier.weight(1f),
                        ) { _ ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(Color(item.accentColorArgb), RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = item.monogram,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = runCatching { Uri.parse(item.url).host }.getOrNull() ?: item.url,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        TvIconButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete bookmark ${item.title}",
                            onClick = { onDeleteBookmark(item.id) },
                            focusColor = CrimsonAlert,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryPanelContent(
    history: List<HistoryEntity>,
    cacheSizeBytes: Long,
    isClearingStorage: Boolean,
    onOpenUrl: (String) -> Unit,
    onDeleteHistoryItem: (Long) -> Unit,
    onClearHistory: () -> Unit,
    onClearCacheOnly: () -> Unit,
    onClearCookiesOnly: () -> Unit,
    onClearCacheAndCookies: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Storage & Cache Cleaner (moved into History & Cache section)
        item(key = "history_storage_privacy") {
            SectionLabel(stringResource(R.string.settings_storage_section))
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ElevatedSlate.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Cached Browser Data",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary,
                        )
                        Text(
                            text = if (cacheSizeBytes <= 0L) {
                                "Clean"
                            } else {
                                FoxDownloadManager.formatBytes(cacheSizeBytes)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (cacheSizeBytes < 20L * 1024L * 1024L) EmeraldSafe else SolarAmber,
                        )
                    }
                    Text(
                        text = stringResource(R.string.settings_storage_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )

                    if (isClearingStorage) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = EmberOrange,
                            )
                            Text(
                                text = stringResource(R.string.settings_clearing_storage),
                                style = MaterialTheme.typography.labelLarge,
                                color = EmberOrange,
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TvActionPill(
                                label = stringResource(R.string.settings_clear_cache_btn),
                                icon = Icons.Rounded.CleaningServices,
                                focusColor = EmberOrange,
                                onClick = onClearCacheOnly,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("history_clear_cache_btn"),
                            )
                            TvActionPill(
                                label = stringResource(R.string.settings_clear_cookies_btn),
                                icon = Icons.Rounded.Cookie,
                                focusColor = SolarAmber,
                                onClick = onClearCookiesOnly,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("history_clear_cookies_btn"),
                            )
                        }
                        TvActionPill(
                            label = stringResource(R.string.settings_clear_all_btn),
                            icon = Icons.Rounded.DeleteSweep,
                            focusColor = CrimsonAlert,
                            onClick = onClearCacheAndCookies,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("history_clear_all_storage_btn"),
                        )
                    }
                }
            }
        }

        item(key = "history_section_header") {
            SectionLabel(stringResource(R.string.panel_history))
            if (history.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                TvActionPill(
                    label = stringResource(R.string.clear_history),
                    icon = Icons.Rounded.DeleteOutline,
                    onClick = onClearHistory,
                    focusColor = CrimsonAlert,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("panel_clear_history_button"),
                )
            }
        }

        if (history.isEmpty()) {
            item(key = "history_empty_state") {
                EmptyStateBlock(
                    icon = Icons.Rounded.History,
                    title = stringResource(R.string.empty_history_title),
                    subtitle = stringResource(R.string.empty_history_subtitle),
                )
            }
        } else {
            items(history, key = { it.id }) { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TvFocusableSurface(
                        onClick = { onOpenUrl(item.url) },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier.weight(1f),
                    ) { _ ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.url,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    TvIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Remove history item",
                        onClick = { onDeleteHistoryItem(item.id) },
                        focusColor = CrimsonAlert,
                    )
                }
            }
        }
    }
}

private enum class SettingsGroup {
    DISPLAY,
    TOOLBAR,
    NAVIGATION,
    PRIVACY,
    DOWNLOADS,
    UPDATES,
}

@Composable
private fun SettingsPanelContent(
    settings: BrowserSettings,
    memoryProfile: TvMemoryProfile,
    isAbdmInstalled: Boolean,
    onSetRemoteNavMode: (RemoteNavMode) -> Unit,
    onSetCursorSpeed: (CursorSpeed) -> Unit,
    onSetSearchEngine: (SearchEngine) -> Unit,
    onSetDesktopMode: (Boolean) -> Unit,
    onSetTrackerShield: (Boolean) -> Unit,
    onSetFastAdBlockEnabled: (Boolean) -> Unit,
    onAdjustZoom: (Int) -> Unit,
    onSetScreenOrientation: (ScreenOrientationMode) -> Unit,
    onSetAutoHideToolbar: (Boolean) -> Unit,
    onSetAutoUiScale: (Boolean) -> Unit,
    onSetUiScalePercent: (Int) -> Unit,
    onAdjustUiScale: (Int) -> Unit,
    onSetShowToolbarNavMode: (Boolean) -> Unit,
    onSetShowToolbarDesktopMode: (Boolean) -> Unit,
    onSetShowToolbarBookmark: (Boolean) -> Unit,
    onSetShowToolbarDownloads: (Boolean) -> Unit,
    onSetShowToolbarExtensions: (Boolean) -> Unit,
    onSetShowToolbarTabs: (Boolean) -> Unit,
    onSetDownloadHandlerMode: (DownloadHandlerMode) -> Unit,
    onSetDownloadThreadCount: (Int) -> Unit,
    onSetDownloadDeleteBehavior: (DownloadDeleteBehavior) -> Unit,
    onSelectDownloadFolder: (Uri) -> Unit,
    onResetDownloadFolder: () -> Unit,
    onSetOrganizeDownloadsByCategory: (Boolean) -> Unit,
    onOpenCustomizeHome: () -> Unit,
    onOpenRemoteGuide: () -> Unit,
    onOpenRemoteKeymap: () -> Unit,
    updateInfo: AppUpdateInfo?,
    isCheckingUpdate: Boolean,
    updateError: String?,
    onSetGithubVersionJsonUrl: (String) -> Unit,
    onSetBetaUpdatesEnabled: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
) {
    var expandedGroup by remember { mutableStateOf<SettingsGroup?>(null) }
    var searchEngineDropdownExpanded by remember { mutableStateOf(false) }

    fun toggleGroup(group: SettingsGroup) {
        expandedGroup = if (expandedGroup == group) null else group
    }

    val downloadFolderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            onSelectDownloadFolder(treeUri)
        }
    }

    val visibleToolbarCount = listOf(
        settings.showToolbarNavMode,
        settings.showToolbarDesktopMode,
        settings.showToolbarDownloads,
        settings.showToolbarExtensions,
        settings.showToolbarBookmark,
        settings.showToolbarTabs,
    ).count { it }

    val customKeyCount = settings.remoteKeyBindings.values.count { it.isCustomized }
    val downloadHandlerSummary = when (settings.downloadHandlerMode) {
        DownloadHandlerMode.ASK -> "Ask"
        DownloadHandlerMode.BUILTIN -> "Turbo"
        DownloadHandlerMode.ABDM -> "ABDM"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "settings_tv_memory_profile") {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ElevatedSlate.copy(alpha = 0.78f),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (memoryProfile.isLowRamMode) EmeraldSafe.copy(alpha = 0.45f) else BorderSubtle,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = if (memoryProfile.isLowRamMode) {
                            "Low-RAM TV Mode Active"
                        } else {
                            "Standard TV Performance Mode"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = if (memoryProfile.isLowRamMode) EmeraldSafe else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${memoryProfile.totalRamMb} MB RAM • Up to ${memoryProfile.maxLiveTabs} live tabs with auto-hibernation" +
                            if (memoryProfile.isLowRamMode) " • Fast TV engine" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
            }
        }

        // Direct shortcut to Customize Home Screen from Settings
        item(key = "settings_open_customize_home") {
            TvFocusableSurface(
                onClick = onOpenCustomizeHome,
                shape = RoundedCornerShape(16.dp),
                containerColor = ElevatedSlate.copy(alpha = 0.86f),
                focusedContainerColor = EmberOrange.copy(alpha = 0.24f),
                focusBorderColor = EmberOrange,
                focusedScale = 1.02f,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_open_customize_home_btn"),
            ) { isFocused ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(
                                color = if (isFocused) EmberOrange.copy(alpha = 0.28f) else ObsidianMidnight.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(10.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = if (isFocused) Color.White else EmberOrange,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_customize_home_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isFocused) Color.White else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.settings_customize_home_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isFocused) Color.White.copy(alpha = 0.85f) else TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MidnightSlate,
                        border = BorderStroke(1.dp, if (isFocused) EmberOrange else BorderSubtle),
                    ) {
                        Text(
                            text = "Open",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isFocused) Color.White else TextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }

        // 1. Display & Interface (UI Size, Orientation, Text Scale, Desktop Mode)
        item(key = "settings_group_display") {
            val uiScaleLabel = if (settings.autoUiScale) "Auto (TV)" else "${settings.uiScalePercent}%"
            SettingsDropdownGroup(
                title = stringResource(R.string.settings_group_display),
                summary = "$uiScaleLabel UI • ${settings.screenOrientationMode.label} • ${settings.textZoomPercent}% Text",
                icon = Icons.Rounded.Tune,
                expanded = expandedGroup == SettingsGroup.DISPLAY,
                onToggle = { toggleGroup(SettingsGroup.DISPLAY) },
                testTag = "settings_group_display",
            ) {
                // Browser UI Size (Auto TV Resolution + Manual Presets 50% - 100%)
                SectionLabel("${stringResource(R.string.settings_ui_scale_title)} ($uiScaleLabel)")
                Text(
                    text = "Auto scales UI to fit your TV resolution & screen size, or pick a manual size.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TvActionPill(
                        label = "Auto",
                        selected = settings.autoUiScale,
                        onClick = { onSetAutoUiScale(true) },
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("settings_ui_scale_auto"),
                    )
                    listOf(55, 70, 85, 100).forEach { preset ->
                        TvActionPill(
                            label = "$preset%",
                            selected = !settings.autoUiScale && settings.uiScalePercent == preset,
                            onClick = { onSetUiScalePercent(preset) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_ui_scale_$preset"),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TvIconButton(
                        icon = Icons.Rounded.Remove,
                        contentDescription = "Decrease browser UI size",
                        enabled = settings.autoUiScale || settings.uiScalePercent > 30,
                        onClick = { onAdjustUiScale(-5) },
                        modifier = Modifier.testTag("settings_ui_scale_minus"),
                    )
                    Text(
                        text = uiScaleLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    TvIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Increase browser UI size",
                        enabled = settings.autoUiScale || settings.uiScalePercent < 100,
                        onClick = { onAdjustUiScale(5) },
                        modifier = Modifier.testTag("settings_ui_scale_plus"),
                    )
                }

                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.45f))

                // Screen Orientation
                SectionLabel(stringResource(R.string.settings_orientation_title))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvActionPill(
                        label = stringResource(R.string.orientation_auto),
                        icon = Icons.Rounded.ScreenRotation,
                        selected = settings.screenOrientationMode == ScreenOrientationMode.AUTO,
                        onClick = { onSetScreenOrientation(ScreenOrientationMode.AUTO) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("orientation_auto_button"),
                    )
                    TvActionPill(
                        label = stringResource(R.string.orientation_landscape),
                        icon = Icons.Rounded.StayCurrentLandscape,
                        selected = settings.screenOrientationMode == ScreenOrientationMode.LANDSCAPE,
                        onClick = { onSetScreenOrientation(ScreenOrientationMode.LANDSCAPE) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("orientation_landscape_button"),
                    )
                    TvActionPill(
                        label = stringResource(R.string.orientation_portrait),
                        icon = Icons.Rounded.StayCurrentPortrait,
                        selected = settings.screenOrientationMode == ScreenOrientationMode.PORTRAIT,
                        onClick = { onSetScreenOrientation(ScreenOrientationMode.PORTRAIT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("orientation_portrait_button"),
                    )
                }

                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.45f))

                // TV Text Scale
                SectionLabel("TV Text Scale (${settings.textZoomPercent}%)")
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TvIconButton(
                        icon = Icons.Rounded.Remove,
                        contentDescription = "Decrease text size",
                        onClick = { onAdjustZoom(-10) },
                    )
                    Text(
                        text = "${settings.textZoomPercent}%",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    TvIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Increase text size",
                        onClick = { onAdjustZoom(10) },
                    )
                }

                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.45f))

                // Widescreen Desktop Mode
                SettingsToggleRow(
                    icon = Icons.Rounded.DesktopWindows,
                    title = "Widescreen TV Desktop Mode",
                    subtitle = "Load full desktop layouts suited for large TV displays",
                    checked = settings.desktopMode,
                    onToggle = { onSetDesktopMode(!settings.desktopMode) },
                )
            }
        }

        // 2. Toolbar & Controls (Auto-Hide Toolbar + Customize Toolbar Buttons)
        item(key = "settings_group_toolbar") {
            SettingsDropdownGroup(
                title = stringResource(R.string.settings_group_toolbar),
                summary = "Auto-Hide ${if (settings.autoHideToolbar) "ON" else "OFF"} • $visibleToolbarCount buttons shown",
                icon = Icons.Rounded.Tab,
                expanded = expandedGroup == SettingsGroup.TOOLBAR,
                onToggle = { toggleGroup(SettingsGroup.TOOLBAR) },
                testTag = "settings_group_toolbar",
            ) {
                SettingsToggleRow(
                    icon = Icons.Rounded.Tune,
                    title = stringResource(R.string.settings_auto_hide_toolbar_title),
                    subtitle = stringResource(R.string.settings_auto_hide_toolbar_subtitle),
                    checked = settings.autoHideToolbar,
                    onToggle = { onSetAutoHideToolbar(!settings.autoHideToolbar) },
                )

                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.45f))

                SectionLabel(stringResource(R.string.settings_customize_toolbar_title))
                Text(
                    text = stringResource(R.string.settings_customize_toolbar_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvActionPill(
                        label = "Cursor / D-Pad",
                        icon = Icons.Rounded.Mouse,
                        selected = settings.showToolbarNavMode,
                        onClick = { onSetShowToolbarNavMode(!settings.showToolbarNavMode) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("toolbar_toggle_nav_mode"),
                    )
                    TvActionPill(
                        label = "Desktop",
                        icon = Icons.Rounded.DesktopWindows,
                        selected = settings.showToolbarDesktopMode,
                        onClick = { onSetShowToolbarDesktopMode(!settings.showToolbarDesktopMode) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("toolbar_toggle_desktop"),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvActionPill(
                        label = "Downloads",
                        icon = Icons.Rounded.Download,
                        selected = settings.showToolbarDownloads,
                        onClick = { onSetShowToolbarDownloads(!settings.showToolbarDownloads) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("toolbar_toggle_downloads"),
                    )
                    TvActionPill(
                        label = "Extensions",
                        icon = Icons.Rounded.Extension,
                        selected = settings.showToolbarExtensions,
                        onClick = { onSetShowToolbarExtensions(!settings.showToolbarExtensions) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("toolbar_toggle_extensions"),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvActionPill(
                        label = "Bookmark",
                        icon = Icons.Rounded.Bookmark,
                        selected = settings.showToolbarBookmark,
                        onClick = { onSetShowToolbarBookmark(!settings.showToolbarBookmark) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("toolbar_toggle_bookmark"),
                    )
                    TvActionPill(
                        label = "Tabs",
                        icon = Icons.Rounded.Tab,
                        selected = settings.showToolbarTabs,
                        onClick = { onSetShowToolbarTabs(!settings.showToolbarTabs) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("toolbar_toggle_tabs"),
                    )
                }
            }
        }

        // 3. Navigation & Remote (Nav Mode, Cursor Speed, Remap Remote Buttons, Guide)
        item(key = "settings_group_navigation") {
            SettingsDropdownGroup(
                title = stringResource(R.string.settings_group_navigation),
                summary = "${settings.remoteNavMode.label} • ${settings.cursorSpeed.label}" +
                    if (customKeyCount > 0) " • $customKeyCount remapped" else "",
                icon = Icons.Rounded.SettingsRemote,
                expanded = expandedGroup == SettingsGroup.NAVIGATION,
                onToggle = { toggleGroup(SettingsGroup.NAVIGATION) },
                testTag = "settings_group_navigation",
            ) {
                SectionLabel("TV Remote Navigation Mode")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvActionPill(
                        label = "Virtual Cursor",
                        icon = Icons.Rounded.Mouse,
                        selected = settings.remoteNavMode == RemoteNavMode.CURSOR,
                        onClick = { onSetRemoteNavMode(RemoteNavMode.CURSOR) },
                        modifier = Modifier.weight(1f),
                    )
                    TvActionPill(
                        label = "D-Pad Scroll",
                        icon = Icons.Rounded.SwapVert,
                        selected = settings.remoteNavMode == RemoteNavMode.DPAD_SCROLL,
                        onClick = { onSetRemoteNavMode(RemoteNavMode.DPAD_SCROLL) },
                        modifier = Modifier.weight(1f),
                    )
                }

                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.45f))

                SectionLabel("Cursor Glide Speed")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CursorSpeed.entries.forEach { speed ->
                        TvActionPill(
                            label = speed.label,
                            selected = settings.cursorSpeed == speed,
                            onClick = { onSetCursorSpeed(speed) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.45f))

                // Remap Remote Buttons entry
                TvFocusableSurface(
                    onClick = onOpenRemoteKeymap,
                    shape = RoundedCornerShape(14.dp),
                    containerColor = ElevatedSlate.copy(alpha = 0.86f),
                    focusedContainerColor = EmberOrange.copy(alpha = 0.24f),
                    focusBorderColor = EmberOrange,
                    focusedScale = 1.02f,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_open_remote_keymap_btn"),
                ) { isFocused ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SettingsRemote,
                            contentDescription = null,
                            tint = if (isFocused) Color.White else EmberOrange,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_remap_remote_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isFocused) Color.White else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.settings_remap_remote_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isFocused) Color.White.copy(alpha = 0.85f) else TextMuted,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (customKeyCount > 0) EmeraldSafe.copy(alpha = 0.18f) else MidnightSlate,
                            border = BorderStroke(
                                1.dp,
                                if (customKeyCount > 0) EmeraldSafe.copy(alpha = 0.6f) else BorderSubtle,
                            ),
                        ) {
                            Text(
                                text = if (customKeyCount > 0) "$customKeyCount custom" else "Configure",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (customKeyCount > 0) EmeraldSafe else TextSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }

                TvActionPill(
                    label = "View TV Remote Shortcuts Guide",
                    icon = Icons.Rounded.Gamepad,
                    onClick = onOpenRemoteGuide,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_open_remote_guide_btn"),
                )
            }
        }

        // 4. Search & Privacy (Search Engine Dropdown + Fast TV Ad-Blocker + Tracking Shield)
        item(key = "settings_group_privacy") {
            val privacySummary = buildString {
                append(settings.searchEngine.label)
                if (settings.fastAdBlockEnabled) {
                    append(" • Fast Ad-Block ON")
                } else {
                    append(" • Shield ")
                    append(if (settings.trackerShieldEnabled) "ON" else "OFF")
                }
            }
            SettingsDropdownGroup(
                title = stringResource(R.string.settings_group_privacy),
                summary = privacySummary,
                icon = Icons.Rounded.Shield,
                accentColor = EmeraldSafe,
                expanded = expandedGroup == SettingsGroup.PRIVACY,
                onToggle = { toggleGroup(SettingsGroup.PRIVACY) },
                testTag = "settings_group_privacy",
            ) {
                SectionLabel(stringResource(R.string.settings_search_engine_title))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TvFocusableSurface(
                        onClick = { searchEngineDropdownExpanded = !searchEngineDropdownExpanded },
                        selected = searchEngineDropdownExpanded,
                        shape = RoundedCornerShape(14.dp),
                        containerColor = ElevatedSlate.copy(alpha = 0.85f),
                        focusedContainerColor = EmberOrange.copy(alpha = 0.22f),
                        focusBorderColor = EmberOrange,
                        focusedScale = 1.02f,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_search_engine_dropdown_trigger"),
                    ) { isFocused ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = if (isFocused) Color.White else EmberOrange,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = settings.searchEngine.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isFocused) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = if (searchEngineDropdownExpanded) {
                                    Icons.Rounded.KeyboardArrowUp
                                } else {
                                    Icons.Rounded.KeyboardArrowDown
                                },
                                contentDescription = if (searchEngineDropdownExpanded) {
                                    "Collapse search engine list"
                                } else {
                                    "Expand search engine list"
                                },
                                tint = if (isFocused) Color.White else TextSecondary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    AnimatedVisibility(visible = searchEngineDropdownExpanded) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MidnightSlate.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, EmberOrange.copy(alpha = 0.45f)),
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_search_engine_dropdown_menu"),
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                SearchEngine.entries.forEach { engine ->
                                    val isSelected = settings.searchEngine == engine
                                    TvFocusableSurface(
                                        onClick = {
                                            onSetSearchEngine(engine)
                                            searchEngineDropdownExpanded = false
                                        },
                                        selected = isSelected,
                                        shape = RoundedCornerShape(12.dp),
                                        containerColor = ElevatedSlate.copy(alpha = 0.65f),
                                        focusedContainerColor = EmberOrange.copy(alpha = 0.24f),
                                        focusBorderColor = if (isSelected) EmeraldSafe else EmberOrange,
                                        focusedScale = 1.02f,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("settings_search_engine_option_${engine.name.lowercase()}"),
                                    ) { isFocused ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = engine.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (isFocused) Color.White else MaterialTheme.colorScheme.onSurface,
                                            )
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = "Selected",
                                                    tint = EmeraldSafe,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.45f))

                SettingsToggleRow(
                    icon = Icons.Rounded.Bolt,
                    title = stringResource(R.string.settings_fast_adblock_title),
                    subtitle = stringResource(R.string.settings_fast_adblock_subtitle),
                    checked = settings.fastAdBlockEnabled,
                    accentColor = EmberOrange,
                    onToggle = { onSetFastAdBlockEnabled(!settings.fastAdBlockEnabled) },
                )

                SettingsToggleRow(
                    icon = Icons.Rounded.Shield,
                    title = "Tracking Protection Shield",
                    subtitle = "Block ad trackers and analytics scripts automatically",
                    checked = settings.trackerShieldEnabled,
                    accentColor = EmeraldSafe,
                    onToggle = { onSetTrackerShield(!settings.trackerShieldEnabled) },
                )
            }
        }

        // 5. Download Manager (Folder, Category Sort, Threads, Handler, Delete Behavior)
        item(key = "settings_group_downloads") {
            SettingsDropdownGroup(
                title = stringResource(R.string.settings_group_downloads),
                summary = "${settings.downloadThreadCount} Parts • $downloadHandlerSummary",
                icon = Icons.Rounded.Download,
                expanded = expandedGroup == SettingsGroup.DOWNLOADS,
                onToggle = { toggleGroup(SettingsGroup.DOWNLOADS) },
                testTag = "settings_group_downloads",
            ) {
                val destinationPreview = DownloadDestinationHelper.formatDestinationPreview(
                    customFolderLabel = settings.downloadFolderLabel,
                    organizeByCategory = settings.organizeDownloadsByCategory,
                )
                val hasCustomFolder = settings.downloadFolderTreeUri.isNotBlank()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.settings_download_destination_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
                    )
                    Text(
                        text = if (hasCustomFolder) "Custom" else "Default",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasCustomFolder) EmeraldSafe else TextMuted,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MidnightSlate.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, BorderSubtle.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = destinationPreview,
                            style = MaterialTheme.typography.labelLarge,
                            color = EmberOrange,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("settings_download_destination_path"),
                        )
                        if (settings.organizeDownloadsByCategory) {
                            Text(
                                text = stringResource(R.string.settings_download_categories_preview),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TvActionPill(
                        label = stringResource(R.string.settings_download_choose_folder),
                        icon = Icons.Rounded.FolderOpen,
                        selected = true,
                        focusColor = EmberOrange,
                        onClick = {
                            val initialDownloadsUri = runCatching {
                                DocumentsContract.buildDocumentUri(
                                    "com.android.externalstorage.documents",
                                    "primary:Download",
                                )
                            }.getOrNull()
                            downloadFolderPickerLauncher.launch(initialDownloadsUri)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_download_choose_folder_btn"),
                    )
                    if (hasCustomFolder) {
                        TvActionPill(
                            label = stringResource(R.string.settings_download_reset_folder),
                            icon = Icons.Rounded.Restore,
                            focusColor = TextSecondary,
                            onClick = onResetDownloadFolder,
                            modifier = Modifier.testTag("settings_download_reset_folder_btn"),
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.settings_download_folder_tip),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )

                SettingsToggleRow(
                    icon = Icons.Rounded.FolderOpen,
                    title = stringResource(R.string.settings_download_categories_title),
                    subtitle = stringResource(R.string.settings_download_categories_subtitle),
                    checked = settings.organizeDownloadsByCategory,
                    onToggle = { onSetOrganizeDownloadsByCategory(!settings.organizeDownloadsByCategory) },
                    accentColor = EmeraldSafe,
                )

                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.45f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Multi-Part Threads",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
                    )
                    Text(
                        text = if (isAbdmInstalled) "ABDM Detected" else "ABDM Not Installed",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isAbdmInstalled) EmeraldSafe else TextMuted,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(2, 4, 8).forEach { count ->
                        TvActionPill(
                            label = "$count Parts",
                            selected = settings.downloadThreadCount == count,
                            onClick = { onSetDownloadThreadCount(count) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_threads_$count"),
                        )
                    }
                }

                Text(
                    text = "Download Handler",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DownloadHandlerMode.entries.forEach { mode ->
                        TvActionPill(
                            label = when (mode) {
                                DownloadHandlerMode.ASK -> "Ask"
                                DownloadHandlerMode.BUILTIN -> "Turbo"
                                DownloadHandlerMode.ABDM -> "ABDM"
                            },
                            selected = settings.downloadHandlerMode == mode,
                            onClick = { onSetDownloadHandlerMode(mode) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_dl_handler_${mode.name.lowercase()}"),
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.settings_delete_behavior_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TvActionPill(
                        label = stringResource(R.string.delete_behavior_ask),
                        selected = settings.downloadDeleteBehavior == DownloadDeleteBehavior.ASK,
                        onClick = { onSetDownloadDeleteBehavior(DownloadDeleteBehavior.ASK) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_delete_ask"),
                    )
                    TvActionPill(
                        label = stringResource(R.string.delete_behavior_history),
                        selected = settings.downloadDeleteBehavior == DownloadDeleteBehavior.HISTORY_ONLY,
                        onClick = { onSetDownloadDeleteBehavior(DownloadDeleteBehavior.HISTORY_ONLY) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_delete_history"),
                    )
                    TvActionPill(
                        label = stringResource(R.string.delete_behavior_permanent),
                        selected = settings.downloadDeleteBehavior == DownloadDeleteBehavior.PERMANENT,
                        focusColor = CrimsonAlert,
                        onClick = { onSetDownloadDeleteBehavior(DownloadDeleteBehavior.PERMANENT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_delete_permanent"),
                    )
                }
            }
        }

        // 6. App Updates & Unknown APK Install Permission (GitHub version.json)
        item(key = "settings_group_updates") {
            val context = LocalContext.current
            var versionUrlDraft by remember(settings.githubVersionJsonUrl) {
                mutableStateOf(settings.githubVersionJsonUrl)
            }
            val canInstallUnknownApks = remember(expandedGroup) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.packageManager.canRequestPackageInstalls()
                } else {
                    true
                }
            }

            SettingsDropdownGroup(
                title = "App Updates & APK Permission",
                summary = "v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE}) • " +
                    if (canInstallUnknownApks) "APK Install Allowed" else "Permission Required",
                icon = Icons.Rounded.SystemUpdate,
                accentColor = EmeraldSafe,
                expanded = expandedGroup == SettingsGroup.UPDATES,
                onToggle = { toggleGroup(SettingsGroup.UPDATES) },
                testTag = "settings_group_updates",
            ) {
                // Unknown APK Install Permission
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = if (canInstallUnknownApks) EmeraldSafe else SolarAmber,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Unknown APK Install Permission",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (canInstallUnknownApks) {
                                "Allowed — can install downloaded APKs & updates"
                            } else {
                                "Required to install APK updates from Download Manager"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (canInstallUnknownApks) EmeraldSafe else SolarAmber,
                        )
                    }
                    TvActionPill(
                        label = if (canInstallUnknownApks) "Settings" else "Allow",
                        selected = !canInstallUnknownApks,
                        focusColor = if (canInstallUnknownApks) TextSecondary else EmeraldSafe,
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(intent) }
                            }
                        },
                        modifier = Modifier.testTag("settings_unknown_apk_permission_btn"),
                    )
                }

                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.45f))

                // GitHub version.json URL + Beta toggle
                SectionLabel("GitHub version.json Raw URL")
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianMidnight.copy(alpha = 0.72f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    BasicTextField(
                        value = versionUrlDraft,
                        onValueChange = {
                            versionUrlDraft = it
                            onSetGithubVersionJsonUrl(it)
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(EmberOrange),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_version_json_url_input"),
                    )
                }

                SettingsToggleRow(
                    icon = Icons.Rounded.Bolt,
                    title = "Beta Version Channel",
                    subtitle = "Check beta pre-release updates alongside stable releases",
                    checked = settings.betaUpdatesEnabled,
                    onToggle = { onSetBetaUpdatesEnabled(!settings.betaUpdatesEnabled) },
                    accentColor = AuroraViolet,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TvActionPill(
                        label = if (isCheckingUpdate) "Checking…" else "Check for Updates",
                        icon = Icons.Rounded.SystemUpdate,
                        selected = true,
                        focusColor = EmberOrange,
                        onClick = {
                            if (!isCheckingUpdate) {
                                onSetGithubVersionJsonUrl(versionUrlDraft)
                                onCheckForUpdates()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_check_updates_btn"),
                    )
                    if (updateInfo?.isUpdateAvailable == true) {
                        TvActionPill(
                            label = "Download v${updateInfo.versionName}",
                            icon = Icons.Rounded.Download,
                            selected = true,
                            focusColor = EmeraldSafe,
                            onClick = onDownloadUpdate,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_download_update_btn"),
                        )
                    }
                }

                if (updateError != null) {
                    Text(
                        text = "Update error: $updateError",
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonAlert,
                    )
                } else if (updateInfo != null) {
                    val channelLabel = if (updateInfo.isBeta) "[BETA]" else "[STABLE]"
                    Text(
                        text = if (updateInfo.isUpdateAvailable) {
                            "$channelLabel Update v${updateInfo.versionName} available — ${updateInfo.changelog}"
                        } else {
                            "$channelLabel Up to date (v${updateInfo.versionName})"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (updateInfo.isUpdateAvailable) EmeraldSafe else TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsDropdownGroup(
    title: String,
    summary: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    accentColor: Color = EmberOrange,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        TvFocusableSurface(
            onClick = onToggle,
            selected = expanded,
            shape = RoundedCornerShape(16.dp),
            containerColor = ElevatedSlate.copy(alpha = 0.84f),
            focusedContainerColor = accentColor.copy(alpha = 0.22f),
            focusBorderColor = accentColor,
            focusedScale = 1.02f,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
        ) { isFocused ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(
                            color = if (expanded || isFocused) accentColor.copy(alpha = 0.22f) else ObsidianMidnight.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isFocused) Color.White else accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isFocused) Color.White else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isFocused) Color.White.copy(alpha = 0.82f) else TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = if (isFocused) Color.White else if (expanded) accentColor else TextSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianMidnight.copy(alpha = 0.56f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTag}_body"),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
    accentColor: Color = EmberOrange,
) {
    TvFocusableSurface(
        onClick = onToggle,
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) { _ ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) accentColor else TextSecondary,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianMidnight,
                    checkedTrackColor = accentColor,
                ),
            )
        }
    }
}

@Composable
private fun RemoteGuideContent(
    onOpenRemoteKeymap: () -> Unit,
) {
    val shortcuts = listOf(
        "D-Pad Arrows" to "Move focus across toolbar & Speed Dial, glide the Virtual Cursor on web pages, or scroll in D-Pad mode.",
        "Center / OK / Enter" to "Activate focused buttons, open bookmarks, or click links & video players under the Virtual Cursor.",
        "Push Cursor to Top Edge" to "Press Up at the top of any webpage to seamlessly jump focus back into the browser toolbar.",
        "Menu Button" to "Open TV Browser Settings, Tabs, Bookmarks, and History from anywhere.",
        "Search Key" to "Jump straight into the Address & Search Bar to type a URL or query.",
        "Voice / Mic Button" to "Press the microphone button in the search bar or your TV remote voice key to search the web by voice.",
        "Channel Up / Down" to "Quick-scroll the current webpage up or down by half a screen.",
        "Back Button" to "Close menus, exit fullscreen video, navigate browser history back, or return to Speed Dial Home.",
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "remote_guide_open_remapper") {
            TvActionPill(
                label = stringResource(R.string.settings_remap_remote_title),
                icon = Icons.Rounded.SettingsRemote,
                selected = true,
                focusColor = EmberOrange,
                onClick = onOpenRemoteKeymap,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("remote_guide_remap_btn"),
            )
        }
        items(shortcuts) { (keyLabel, description) ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ElevatedSlate.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = keyLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = EmberOrange,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = TextSecondary,
    )
}

@Composable
private fun EmptyStateBlock(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(42.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
        )
    }
}
