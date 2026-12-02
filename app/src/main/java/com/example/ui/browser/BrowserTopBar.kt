package com.example.ui.browser

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.AuroraVioletDeep
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextMuted
import com.example.ui.tv.TvActionPill
import com.example.ui.tv.TvFocusableSurface
import com.example.ui.tv.TvIconButton
import com.example.viewmodel.BrowserPanel
import com.example.viewmodel.BrowserTab
import com.example.viewmodel.RemoteNavMode

@Composable
fun BrowserTopBar(
    activeTab: BrowserTab,
    tabCount: Int,
    activeExtensionsCount: Int,
    activeDownloadsCount: Int,
    addressInput: String,
    isEditingAddress: Boolean,
    isVoiceListening: Boolean,
    isBookmarked: Boolean,
    desktopMode: Boolean,
    remoteNavMode: RemoteNavMode,
    trackerShieldEnabled: Boolean,
    showRemotePad: Boolean,
    showNavModeButton: Boolean,
    showDesktopModeButton: Boolean,
    showBookmarkButton: Boolean,
    showDownloadsButton: Boolean,
    showExtensionsButton: Boolean,
    showTabsButton: Boolean,
    showRemotePadButton: Boolean,
    toolbarFocusRequester: FocusRequester,
    onAddressInputChange: (String) -> Unit,
    onStartEditingAddress: () -> Unit,
    onCancelEditingAddress: () -> Unit,
    onSubmitAddress: (String) -> Unit,
    onVoiceSearch: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReloadOrStop: () -> Unit,
    onHome: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onToggleMode: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenPanel: (BrowserPanel) -> Unit,
    onToggleRemotePad: () -> Unit,
    onMoveFocusToWeb: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = if (activeTab.isPrivate) AuroraViolet else EmberOrange
    val surfaceBg = if (activeTab.isPrivate) {
        AuroraVioletDeep.copy(alpha = 0.85f)
    } else {
        MidnightSlate.copy(alpha = 0.96f)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("browser_top_bar"),
        color = surfaceBg,
        shadowElevation = 8.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding(),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                val isWideTvLayout = maxWidth >= 720.dp

                if (isWideTvLayout) {
                    // Single-row 10-foot Android TV / Tablet top chrome
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TvIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.nav_back),
                            onClick = onBack,
                            enabled = !activeTab.isHome,
                            focusColor = accentColor,
                            modifier = Modifier.testTag("nav_back_button"),
                        )
                        TvIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = stringResource(R.string.nav_forward),
                            onClick = onForward,
                            enabled = !activeTab.isHome && activeTab.canGoForward,
                            focusColor = accentColor,
                            modifier = Modifier.testTag("nav_forward_button"),
                        )
                        TvIconButton(
                            icon = if (activeTab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                            contentDescription = stringResource(
                                if (activeTab.isLoading) R.string.nav_stop else R.string.nav_reload
                            ),
                            onClick = onReloadOrStop,
                            enabled = !activeTab.isHome,
                            focusColor = accentColor,
                            modifier = Modifier.testTag("nav_reload_button"),
                        )
                        TvIconButton(
                            icon = Icons.Rounded.Home,
                            contentDescription = stringResource(R.string.nav_home),
                            onClick = onHome,
                            active = activeTab.isHome,
                            focusColor = accentColor,
                            modifier = Modifier.testTag("nav_home_button"),
                        )

                        AddressBarField(
                            activeTab = activeTab,
                            addressInput = addressInput,
                            isEditing = isEditingAddress,
                            trackerShieldEnabled = trackerShieldEnabled,
                            accentColor = accentColor,
                            focusRequester = toolbarFocusRequester,
                            onValueChange = onAddressInputChange,
                            onStartEditing = onStartEditingAddress,
                            onCancelEditing = onCancelEditingAddress,
                            onSubmit = onSubmitAddress,
                            onVoiceSearch = onVoiceSearch,
                            onMoveDownToWeb = onMoveFocusToWeb,
                            modifier = Modifier.weight(1f),
                        )

                        TvIconButton(
                            icon = Icons.Rounded.Mic,
                            contentDescription = stringResource(R.string.nav_voice_search),
                            onClick = onVoiceSearch,
                            active = isVoiceListening,
                            focusColor = accentColor,
                            modifier = Modifier.testTag("toolbar_voice_search_button"),
                        )

                        if (showNavModeButton) {
                            TvActionPill(
                                label = if (remoteNavMode == RemoteNavMode.CURSOR) {
                                    stringResource(R.string.mode_cursor)
                                } else {
                                    stringResource(R.string.mode_dpad)
                                },
                                icon = if (remoteNavMode == RemoteNavMode.CURSOR) {
                                    Icons.Rounded.Mouse
                                } else {
                                    Icons.Rounded.SwapVert
                                },
                                onClick = onToggleMode,
                                selected = !activeTab.isHome,
                                focusColor = accentColor,
                                modifier = Modifier.testTag("nav_mode_toggle_button"),
                            )
                        }

                        if (showDesktopModeButton) {
                            TvIconButton(
                                icon = if (desktopMode) Icons.Rounded.DesktopWindows else Icons.Rounded.Smartphone,
                                contentDescription = stringResource(
                                    if (desktopMode) R.string.nav_desktop_mode else R.string.nav_mobile_mode
                                ),
                                onClick = onToggleDesktopMode,
                                active = desktopMode,
                                tint = if (desktopMode) accentColor else null,
                                focusColor = accentColor,
                                modifier = Modifier.testTag("nav_desktop_mode_button"),
                            )
                        }

                        if (showBookmarkButton) {
                            TvIconButton(
                                icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = stringResource(R.string.nav_bookmark),
                                onClick = onToggleBookmark,
                                active = isBookmarked,
                                tint = if (isBookmarked) SolarAmber else null,
                                focusColor = accentColor,
                                modifier = Modifier.testTag("nav_bookmark_button"),
                            )
                        }

                        if (showDownloadsButton) {
                            DownloadsBadgeButton(
                                activeCount = activeDownloadsCount,
                                focusColor = accentColor,
                                onClick = { onOpenPanel(BrowserPanel.DOWNLOADS) },
                                modifier = Modifier.testTag("nav_downloads_button"),
                            )
                        }

                        if (showExtensionsButton) {
                            ExtensionsBadgeButton(
                                activeCount = activeExtensionsCount,
                                focusColor = accentColor,
                                onClick = { onOpenPanel(BrowserPanel.EXTENSIONS) },
                                modifier = Modifier.testTag("nav_extensions_button"),
                            )
                        }

                        if (showTabsButton) {
                            TabCountButton(
                                tabCount = tabCount,
                                focusColor = accentColor,
                                onClick = { onOpenPanel(BrowserPanel.TABS) },
                                modifier = Modifier.testTag("nav_tabs_button"),
                            )
                        }

                        if (showRemotePadButton) {
                            TvIconButton(
                                icon = Icons.Rounded.Gamepad,
                                contentDescription = stringResource(R.string.nav_remote_pad),
                                onClick = onToggleRemotePad,
                                active = showRemotePad,
                                focusColor = accentColor,
                                modifier = Modifier.testTag("nav_remote_pad_button"),
                            )
                        }

                        TvIconButton(
                            icon = Icons.Rounded.Menu,
                            contentDescription = stringResource(R.string.nav_menu),
                            onClick = { onOpenPanel(BrowserPanel.SETTINGS) },
                            focusColor = accentColor,
                            modifier = Modifier.testTag("nav_menu_button"),
                        )
                    }
                } else {
                    // Compact 2-row layout for narrow portrait screens (phones / portrait emulator)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AddressBarField(
                                activeTab = activeTab,
                                addressInput = addressInput,
                                isEditing = isEditingAddress,
                                trackerShieldEnabled = trackerShieldEnabled,
                                accentColor = accentColor,
                                focusRequester = toolbarFocusRequester,
                                onValueChange = onAddressInputChange,
                                onStartEditing = onStartEditingAddress,
                                onCancelEditing = onCancelEditingAddress,
                                onSubmit = onSubmitAddress,
                                onVoiceSearch = onVoiceSearch,
                                onMoveDownToWeb = onMoveFocusToWeb,
                                modifier = Modifier.weight(1f),
                            )
                            TvIconButton(
                                icon = Icons.Rounded.Mic,
                                contentDescription = stringResource(R.string.nav_voice_search),
                                onClick = onVoiceSearch,
                                active = isVoiceListening,
                                focusColor = accentColor,
                                modifier = Modifier.testTag("toolbar_voice_search_button"),
                            )
                            if (showExtensionsButton) {
                                ExtensionsBadgeButton(
                                    activeCount = activeExtensionsCount,
                                    focusColor = accentColor,
                                    onClick = { onOpenPanel(BrowserPanel.EXTENSIONS) },
                                    modifier = Modifier.testTag("nav_extensions_button"),
                                )
                            }
                            if (showTabsButton) {
                                TabCountButton(
                                    tabCount = tabCount,
                                    focusColor = accentColor,
                                    onClick = { onOpenPanel(BrowserPanel.TABS) },
                                    modifier = Modifier.testTag("nav_tabs_button"),
                                )
                            }
                            TvIconButton(
                                icon = Icons.Rounded.Menu,
                                contentDescription = stringResource(R.string.nav_menu),
                                onClick = { onOpenPanel(BrowserPanel.SETTINGS) },
                                focusColor = accentColor,
                                modifier = Modifier.testTag("nav_menu_button"),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            TvIconButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.nav_back),
                                onClick = onBack,
                                enabled = !activeTab.isHome,
                                focusColor = accentColor,
                                modifier = Modifier.testTag("nav_back_button"),
                            )
                            TvIconButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = stringResource(R.string.nav_forward),
                                onClick = onForward,
                                enabled = !activeTab.isHome && activeTab.canGoForward,
                                focusColor = accentColor,
                                modifier = Modifier.testTag("nav_forward_button"),
                            )
                            TvIconButton(
                                icon = if (activeTab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                contentDescription = stringResource(
                                    if (activeTab.isLoading) R.string.nav_stop else R.string.nav_reload
                                ),
                                onClick = onReloadOrStop,
                                enabled = !activeTab.isHome,
                                focusColor = accentColor,
                                modifier = Modifier.testTag("nav_reload_button"),
                            )
                            TvIconButton(
                                icon = Icons.Rounded.Home,
                                contentDescription = stringResource(R.string.nav_home),
                                onClick = onHome,
                                active = activeTab.isHome,
                                focusColor = accentColor,
                                modifier = Modifier.testTag("nav_home_button"),
                            )
                            if (showDesktopModeButton) {
                                TvIconButton(
                                    icon = if (desktopMode) Icons.Rounded.DesktopWindows else Icons.Rounded.Smartphone,
                                    contentDescription = stringResource(
                                        if (desktopMode) R.string.nav_desktop_mode else R.string.nav_mobile_mode
                                    ),
                                    onClick = onToggleDesktopMode,
                                    active = desktopMode,
                                    tint = if (desktopMode) accentColor else null,
                                    focusColor = accentColor,
                                    modifier = Modifier.testTag("nav_desktop_mode_button"),
                                )
                            }
                            if (showDownloadsButton) {
                                DownloadsBadgeButton(
                                    activeCount = activeDownloadsCount,
                                    focusColor = accentColor,
                                    onClick = { onOpenPanel(BrowserPanel.DOWNLOADS) },
                                    modifier = Modifier.testTag("nav_downloads_button"),
                                )
                            }
                            if (showNavModeButton) {
                                TvIconButton(
                                    icon = if (remoteNavMode == RemoteNavMode.CURSOR) Icons.Rounded.Mouse else Icons.Rounded.SwapVert,
                                    contentDescription = remoteNavMode.label,
                                    onClick = onToggleMode,
                                    active = !activeTab.isHome,
                                    focusColor = accentColor,
                                    modifier = Modifier.testTag("nav_mode_toggle_button"),
                                )
                            }
                            if (showBookmarkButton) {
                                TvIconButton(
                                    icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = stringResource(R.string.nav_bookmark),
                                    onClick = onToggleBookmark,
                                    active = isBookmarked,
                                    tint = if (isBookmarked) SolarAmber else null,
                                    focusColor = accentColor,
                                    modifier = Modifier.testTag("nav_bookmark_button"),
                                )
                            }
                            if (showRemotePadButton) {
                                TvIconButton(
                                    icon = Icons.Rounded.Gamepad,
                                    contentDescription = stringResource(R.string.nav_remote_pad),
                                    onClick = onToggleRemotePad,
                                    active = showRemotePad,
                                    focusColor = accentColor,
                                    modifier = Modifier.testTag("nav_remote_pad_button"),
                                )
                            }
                        }
                    }
                }
            }

            // Fixed 3.dp slot so GeckoView's SurfaceView never resizes between loading and idle states
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                if (activeTab.isLoading && activeTab.progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { (activeTab.progress / 100f).coerceIn(0.05f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = accentColor,
                        trackColor = ElevatedSlate,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(BorderSubtle.copy(alpha = 0.5f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun AddressBarField(
    activeTab: BrowserTab,
    addressInput: String,
    isEditing: Boolean,
    trackerShieldEnabled: Boolean,
    accentColor: Color,
    focusRequester: FocusRequester,
    onValueChange: (String) -> Unit,
    onStartEditing: () -> Unit,
    onCancelEditing: () -> Unit,
    onSubmit: (String) -> Unit,
    onVoiceSearch: () -> Unit,
    onMoveDownToWeb: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val editFieldRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    if (isEditing) {
        LaunchedEffect(Unit) {
            runCatching { editFieldRequester.requestFocus() }
            keyboardController?.show()
        }

        Surface(
            modifier = modifier
                .height(48.dp)
                .testTag("address_input_container"),
            shape = RoundedCornerShape(50),
            color = ElevatedSlate,
            border = BorderStroke(2.5.dp, accentColor),
            shadowElevation = 10.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp),
                )
                BasicTextField(
                    value = addressInput,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(accentColor),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            keyboardController?.hide()
                            onSubmit(addressInput)
                        },
                        onDone = {
                            keyboardController?.hide()
                            onSubmit(addressInput)
                        },
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(editFieldRequester)
                        .testTag("address_text_field")
                        .onPreviewKeyEvent { keyEvent ->
                            when {
                                (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter) &&
                                    keyEvent.type == KeyEventType.KeyUp -> {
                                    keyboardController?.hide()
                                    onSubmit(addressInput)
                                    true
                                }
                                keyEvent.key == Key.Escape && keyEvent.type == KeyEventType.KeyUp -> {
                                    keyboardController?.hide()
                                    onCancelEditing()
                                    true
                                }
                                else -> false
                            }
                        },
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (addressInput.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.search_or_enter_url),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            innerTextField()
                        }
                    },
                )
                if (addressInput.isNotEmpty()) {
                    TvIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Clear address",
                        onClick = { onValueChange("") },
                        size = 36.dp,
                        focusColor = accentColor,
                    )
                }
                TvIconButton(
                    icon = Icons.Rounded.Mic,
                    contentDescription = stringResource(R.string.nav_voice_search),
                    onClick = {
                        keyboardController?.hide()
                        onVoiceSearch()
                    },
                    size = 36.dp,
                    focusColor = accentColor,
                    modifier = Modifier.testTag("address_edit_voice_button"),
                )
            }
        }
    } else {
        TvFocusableSurface(
            onClick = onStartEditing,
            modifier = modifier
                .height(48.dp)
                .focusRequester(focusRequester)
                .testTag("address_bar_pill")
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.key == Key.DirectionDown &&
                        keyEvent.type == KeyEventType.KeyDown &&
                        !activeTab.isHome
                    ) {
                        onMoveDownToWeb()
                        true
                    } else {
                        false
                    }
                },
            shape = RoundedCornerShape(50),
            containerColor = ElevatedSlate,
            focusedContainerColor = ElevatedSlate.copy(alpha = 0.98f),
            focusBorderColor = accentColor,
            focusedScale = 1.015f,
            contentPadding = PaddingValues(horizontal = 16.dp),
        ) { _ ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = when {
                        activeTab.isPrivate -> Icons.Rounded.VisibilityOff
                        activeTab.isHome -> Icons.Rounded.Search
                        activeTab.isSecure -> Icons.Rounded.Lock
                        else -> Icons.Rounded.Public
                    },
                    contentDescription = null,
                    tint = when {
                        activeTab.isPrivate -> AuroraViolet
                        activeTab.isHome -> accentColor
                        activeTab.isSecure -> EmeraldSafe
                        else -> SolarAmber
                    },
                    modifier = Modifier.size(18.dp),
                )

                Text(
                    text = if (activeTab.isHome) {
                        stringResource(R.string.search_or_enter_url)
                    } else {
                        activeTab.url.ifBlank { activeTab.title }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (activeTab.isHome) TextMuted else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                if (trackerShieldEnabled && !activeTab.isHome) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .background(
                                color = EmeraldSafe.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(50),
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = stringResource(R.string.tracker_shield_cd),
                            tint = EmeraldSafe,
                            modifier = Modifier.size(14.dp),
                        )
                        if (activeTab.blockedTrackers > 0) {
                            Text(
                                text = "${activeTab.blockedTrackers}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSafe,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabCountButton(
    tabCount: Int,
    focusColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvFocusableSurface(
        onClick = onClick,
        modifier = modifier.size(48.dp),
        shape = CircleShape,
        containerColor = ElevatedSlate.copy(alpha = 0.85f),
        focusedContainerColor = focusColor.copy(alpha = 0.25f),
        focusBorderColor = focusColor,
        focusedScale = 1.1f,
    ) { isFocused ->
        Box(
            modifier = Modifier
                .size(24.dp)
                .background(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(6.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.Transparent,
                border = BorderStroke(
                    width = 1.8.dp,
                    color = if (isFocused) Color.White else MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier.size(22.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (tabCount > 99) "99" else "$tabCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isFocused) Color.White else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun ExtensionsBadgeButton(
    activeCount: Int,
    focusColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvFocusableSurface(
        onClick = onClick,
        modifier = modifier.size(48.dp),
        selected = activeCount > 0,
        shape = CircleShape,
        containerColor = if (activeCount > 0) EmeraldSafe.copy(alpha = 0.16f) else ElevatedSlate.copy(alpha = 0.85f),
        focusedContainerColor = focusColor.copy(alpha = 0.25f),
        focusBorderColor = if (activeCount > 0) EmeraldSafe else focusColor,
        focusedScale = 1.1f,
    ) { isFocused ->
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Extension,
                contentDescription = stringResource(R.string.nav_extensions),
                tint = when {
                    isFocused -> Color.White
                    activeCount > 0 -> EmeraldSafe
                    else -> MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.size(22.dp),
            )
            if (activeCount > 0) {
                Surface(
                    shape = CircleShape,
                    color = EmeraldSafe,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 6.dp)
                        .size(16.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (activeCount > 9) "9+" else "$activeCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MidnightSlate,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadsBadgeButton(
    activeCount: Int,
    focusColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvFocusableSurface(
        onClick = onClick,
        modifier = modifier.size(48.dp),
        selected = activeCount > 0,
        shape = CircleShape,
        containerColor = if (activeCount > 0) EmberOrange.copy(alpha = 0.18f) else ElevatedSlate.copy(alpha = 0.85f),
        focusedContainerColor = focusColor.copy(alpha = 0.25f),
        focusBorderColor = if (activeCount > 0) EmberOrange else focusColor,
        focusedScale = 1.1f,
    ) { isFocused ->
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = stringResource(R.string.nav_downloads),
                tint = when {
                    isFocused -> Color.White
                    activeCount > 0 -> EmberOrange
                    else -> MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.size(22.dp),
            )
            if (activeCount > 0) {
                Surface(
                    shape = CircleShape,
                    color = EmberOrange,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 6.dp)
                        .size(16.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (activeCount > 9) "9+" else "$activeCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MidnightSlate,
                        )
                    }
                }
            }
        }
    }
}
