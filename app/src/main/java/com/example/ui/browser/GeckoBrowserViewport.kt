package com.example.ui.browser

import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.gecko.GeckoSessionCallbacks
import com.example.gecko.GeckoSessionPool
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.TextSecondary
import com.example.ui.tv.VirtualCursorOverlay
import com.example.viewmodel.BrowserTab
import com.example.viewmodel.PendingDownloadRequest
import com.example.viewmodel.RemoteNavMode
import com.example.viewmodel.WebCommand
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.PanZoomController
import org.mozilla.geckoview.ScreenLength

@Composable
fun GeckoBrowserViewport(
    geckoRuntime: GeckoRuntime,
    tabs: List<BrowserTab>,
    activeTab: BrowserTab,
    desktopMode: Boolean,
    trackerShieldEnabled: Boolean,
    textZoomPercent: Int,
    remoteNavMode: RemoteNavMode,
    cursorXFraction: Float,
    cursorYFraction: Float,
    isToolbarFocused: Boolean,
    isOverlayActive: Boolean,
    hasSeenWebHint: Boolean,
    isFullscreenVideo: Boolean,
    maxLiveTabs: Int,
    memoryTrimEvents: StateFlow<Int>,
    webFocusRequester: FocusRequester,
    webCommands: SharedFlow<WebCommand>,
    onWebFocusChanged: (Boolean) -> Unit,
    onMarkWebHintSeen: () -> Unit,
    onMoveCursor: (dxSign: Int, dySign: Int, repeatBoost: Float) -> Boolean,
    onCursorClick: () -> Unit,
    onScrollWeb: (dy: Int) -> Unit,
    onFocusNextLink: () -> Unit,
    onFocusPrevLink: () -> Unit,
    onClickFocusedLink: () -> Unit,
    onRequestToolbarFocus: () -> Unit,
    onPageStarted: (tabId: String, url: String) -> Unit,
    onPageStopped: (tabId: String) -> Unit,
    onLocationChanged: (tabId: String, url: String) -> Unit,
    onProgressChanged: (tabId: String, progress: Int) -> Unit,
    onSecurityChanged: (tabId: String, isSecure: Boolean) -> Unit,
    onTitleReceived: (tabId: String, title: String) -> Unit,
    onCanGoBackChanged: (tabId: String, canGoBack: Boolean) -> Unit,
    onCanGoForwardChanged: (tabId: String, canGoForward: Boolean) -> Unit,
    onFullscreenChanged: (tabId: String, fullScreen: Boolean) -> Unit,
    onTrackerBlocked: (tabId: String) -> Unit,
    onRequestNewTab: (url: String, isPrivate: Boolean) -> Unit,
    onSessionRecovered: (tabId: String) -> Unit,
    onLoadError: (tabId: String, uri: String?, message: String) -> Unit,
    onExternalDownload: (PendingDownloadRequest) -> Unit,
    onScrollDirection: (tabId: String, scrollingDown: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestDesktopMode by rememberUpdatedState(desktopMode)
    val latestTrackerShield by rememberUpdatedState(trackerShieldEnabled)
    val latestActiveTab by rememberUpdatedState(activeTab)
    val latestNavMode by rememberUpdatedState(remoteNavMode)
    val latestIsOverlayActive by rememberUpdatedState(isOverlayActive)
    val latestIsToolbarFocused by rememberUpdatedState(isToolbarFocused)
    val latestIsFullscreenVideo by rememberUpdatedState(isFullscreenVideo)

    val sessionPool = remember(geckoRuntime, maxLiveTabs) {
        GeckoSessionPool(
            runtime = geckoRuntime,
            maxLiveSessions = maxLiveTabs,
            callbacks = object : GeckoSessionCallbacks {
                override fun onPageStart(tabId: String, url: String) = onPageStarted(tabId, url)
                override fun onPageStop(tabId: String, success: Boolean) = onPageStopped(tabId)
                override fun onProgress(tabId: String, progress: Int) = onProgressChanged(tabId, progress)
                override fun onLocationChange(tabId: String, url: String) = onLocationChanged(tabId, url)
                override fun onSecurityChange(tabId: String, isSecure: Boolean) = onSecurityChanged(tabId, isSecure)
                override fun onTitleChange(tabId: String, title: String) = onTitleReceived(tabId, title)
                override fun onCanGoBack(tabId: String, canGoBack: Boolean) = onCanGoBackChanged(tabId, canGoBack)
                override fun onCanGoForward(tabId: String, canGoForward: Boolean) =
                    onCanGoForwardChanged(tabId, canGoForward)
                override fun onFullScreen(tabId: String, fullScreen: Boolean) =
                    onFullscreenChanged(tabId, fullScreen)
                override fun onTrackerBlocked(tabId: String) = onTrackerBlocked(tabId)
                override fun onRequestNewTab(url: String, isPrivate: Boolean) =
                    onRequestNewTab(url, isPrivate)
                override fun onSessionRecovered(tabId: String) = onSessionRecovered(tabId)
                override fun onLoadError(tabId: String, uri: String?, message: String) =
                    onLoadError(tabId, uri, message)
                override fun onExternalDownload(request: PendingDownloadRequest) =
                    onExternalDownload(request)
                override fun onScrollDirection(tabId: String, scrollingDown: Boolean) =
                    onScrollDirection(tabId, scrollingDown)
            },
        )
    }

    var geckoViewRef by remember { mutableStateOf<GeckoView?>(null) }

    // Smooth hold acceleration tracking for TV remote D-pad arrows
    var lastDpadTimeMs by remember { mutableLongStateOf(0L) }
    var repeatStreak by remember { mutableLongStateOf(0L) }

    // Only create/attach a live GeckoSession when the active tab is browsing a real webpage
    val activeSession = remember(activeTab.id, activeTab.isHome) {
        if (activeTab.isHome) {
            null
        } else {
            sessionPool.getOrCreate(
                tabId = activeTab.id,
                isPrivate = activeTab.isPrivate,
                desktopMode = latestDesktopMode,
                trackerShieldEnabled = latestTrackerShield,
            )
        }
    }

    // Silently pre-warm Gecko's content process while on Home so the first search loads fast
    LaunchedEffect(activeTab.id, activeTab.isHome) {
        if (activeTab.isHome) {
            delay(300L)
            sessionPool.prewarm(
                tabId = activeTab.id,
                isPrivate = activeTab.isPrivate,
                desktopMode = latestDesktopMode,
                trackerShieldEnabled = latestTrackerShield,
            )
            sessionPool.setActiveTab(null)
        } else {
            sessionPool.setActiveTab(activeTab.id)
        }
    }

    // Hibernate all background tabs immediately when Android 9 TV reports memory pressure
    LaunchedEffect(memoryTrimEvents, sessionPool) {
        var first = true
        memoryTrimEvents.collect {
            if (first) {
                first = false
            } else {
                val keepTabId = if (latestActiveTab.isHome) null else latestActiveTab.id
                sessionPool.hibernateBackgroundTabs(keepTabId)
            }
        }
    }

    // Apply live desktop mode, tracking shield, and font scaling updates
    LaunchedEffect(desktopMode, trackerShieldEnabled) {
        sessionPool.updateSettingsForAll(desktopMode, trackerShieldEnabled)
    }

    LaunchedEffect(textZoomPercent) {
        geckoRuntime.settings.fontSizeFactor = (textZoomPercent / 100f).coerceIn(0.75f, 1.6f)
    }

    // Close sessions for closed tabs
    LaunchedEffect(tabs.map { it.id }) {
        sessionPool.retainOnly(tabs.map { it.id }.toSet())
    }

    DisposableEffect(sessionPool) {
        onDispose {
            runCatching { geckoViewRef?.releaseSession() }
            sessionPool.closeAll()
        }
    }

    // Execute browser commands emitted from ViewModel (never missed because viewport stays mounted)
    LaunchedEffect(webCommands, sessionPool) {
        webCommands.collect { command ->
            val targetTab = tabs.firstOrNull { it.id == command.tabId } ?: latestActiveTab
            val session = when (command) {
                is WebCommand.LoadUrl -> sessionPool.getOrCreate(
                    tabId = command.tabId,
                    isPrivate = targetTab.isPrivate,
                    desktopMode = latestDesktopMode,
                    trackerShieldEnabled = latestTrackerShield,
                )
                else -> sessionPool.get(command.tabId)
            } ?: return@collect

            if (!session.isOpen) {
                runCatching { session.open(geckoRuntime) }
            }

            when (command) {
                is WebCommand.LoadUrl -> {
                    // Activate foreground priority and attach to visible GeckoView BEFORE loadUri
                    // so Gecko never stalls on background priority or mid-load compositor rebind.
                    sessionPool.setActiveTab(command.tabId)
                    if (command.tabId == latestActiveTab.id) {
                        geckoViewRef?.let { gv ->
                            if (gv.visibility != android.view.View.VISIBLE) {
                                gv.visibility = android.view.View.VISIBLE
                            }
                            if (gv.session !== session) {
                                runCatching {
                                    if (gv.session != null) gv.releaseSession()
                                    gv.setSession(session)
                                }
                            }
                        }
                    }
                    session.loadUri(command.url)
                }
                is WebCommand.GoBack -> session.goBack()
                is WebCommand.GoForward -> session.goForward()
                is WebCommand.Reload -> session.reload()
                is WebCommand.StopLoading -> session.stop()
                is WebCommand.ExitFullscreen -> session.exitFullScreen()
                is WebCommand.ScrollBy -> {
                    session.panZoomController.scrollBy(
                        ScreenLength.fromPixels(command.dx.toDouble()),
                        ScreenLength.fromPixels(command.dy.toDouble()),
                        PanZoomController.SCROLL_BEHAVIOR_SMOOTH,
                    )
                }
                is WebCommand.ClickAt -> {
                    geckoViewRef?.let { gv ->
                        dispatchSyntheticGeckoTap(gv, command.xFraction, command.yFraction)
                    }
                }
                is WebCommand.FocusNextLink -> {
                    geckoViewRef?.let { gv -> dispatchKeyTap(gv, KeyEvent.KEYCODE_TAB, shift = false) }
                }
                is WebCommand.FocusPrevLink -> {
                    geckoViewRef?.let { gv -> dispatchKeyTap(gv, KeyEvent.KEYCODE_TAB, shift = true) }
                }
                is WebCommand.ClickFocusedLink -> {
                    geckoViewRef?.let { gv -> dispatchKeyTap(gv, KeyEvent.KEYCODE_ENTER, shift = false) }
                }
                is WebCommand.ScrollToTop -> {
                    session.panZoomController.scrollBy(
                        ScreenLength.fromPixels(0.0),
                        ScreenLength.fromPixels(-120_000.0),
                        PanZoomController.SCROLL_BEHAVIOR_SMOOTH,
                    )
                }
            }
        }
    }

    val focusBorderColor = if (activeTab.isPrivate) AuroraViolet else EmberOrange

    fun handleDirectionalDpad(keyCode: Int): Boolean {
        val now = SystemClock.uptimeMillis()
        if (now - lastDpadTimeMs < 210L) {
            repeatStreak = (repeatStreak + 1).coerceAtMost(8L)
        } else {
            repeatStreak = 0L
        }
        lastDpadTimeMs = now
        val boost = 1f + (repeatStreak * 0.22f)

        if (latestNavMode == RemoteNavMode.CURSOR) {
            val hitTopEdge = when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> onMoveCursor(0, -1, boost)
                KeyEvent.KEYCODE_DPAD_DOWN -> onMoveCursor(0, 1, boost)
                KeyEvent.KEYCODE_DPAD_LEFT -> onMoveCursor(-1, 0, boost)
                KeyEvent.KEYCODE_DPAD_RIGHT -> onMoveCursor(1, 0, boost)
                else -> false
            }
            if (hitTopEdge && !latestIsFullscreenVideo) {
                onRequestToolbarFocus()
            }
        } else {
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> onScrollWeb((-280 * boost).toInt())
                KeyEvent.KEYCODE_DPAD_DOWN -> onScrollWeb((280 * boost).toInt())
                KeyEvent.KEYCODE_DPAD_RIGHT -> onFocusNextLink()
                KeyEvent.KEYCODE_DPAD_LEFT -> onFocusPrevLink()
                else -> Unit
            }
        }
        return true
    }

    val showVirtualCursor = !activeTab.isHome &&
        remoteNavMode == RemoteNavMode.CURSOR &&
        !isToolbarFocused &&
        !isOverlayActive &&
        !isFullscreenVideo

    val showFirstTimeHint = !activeTab.isHome &&
        !isFullscreenVideo &&
        !isOverlayActive &&
        !hasSeenWebHint

    LaunchedEffect(showFirstTimeHint) {
        if (showFirstTimeHint) {
            delay(6000L)
            onMarkWebHintSeen()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("web_browser_viewport")
            .focusRequester(webFocusRequester)
            .onFocusChanged { onWebFocusChanged(it.hasFocus) }
            .focusable(enabled = !activeTab.isHome && !isOverlayActive)
            .onPreviewKeyEvent { keyEvent ->
                if (latestActiveTab.isHome || latestIsOverlayActive) return@onPreviewKeyEvent false

                val key = keyEvent.key
                val dpadKeyCode = when (key) {
                    Key.DirectionUp -> KeyEvent.KEYCODE_DPAD_UP
                    Key.DirectionDown -> KeyEvent.KEYCODE_DPAD_DOWN
                    Key.DirectionLeft -> KeyEvent.KEYCODE_DPAD_LEFT
                    Key.DirectionRight -> KeyEvent.KEYCODE_DPAD_RIGHT
                    else -> null
                }
                val isSelect = key == Key.DirectionCenter ||
                    key == Key.Enter ||
                    key == Key.NumPadEnter

                if (dpadKeyCode != null && keyEvent.type == KeyEventType.KeyDown) {
                    return@onPreviewKeyEvent handleDirectionalDpad(dpadKeyCode)
                }

                if (isSelect) {
                    if (keyEvent.type == KeyEventType.KeyUp) {
                        if (latestNavMode == RemoteNavMode.CURSOR) {
                            onCursorClick()
                        } else {
                            onClickFocusedLink()
                        }
                    }
                    return@onPreviewKeyEvent true
                }

                false
            },
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .focusProperties {
                    canFocus = !activeTab.isHome && !isOverlayActive
                },
            factory = { ctx ->
                GeckoView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    // Keep D-pad focus owned by Compose TV controller while preserving touch/IME
                    isFocusable = false
                    isFocusableInTouchMode = true
                    coverUntilFirstPaint(android.graphics.Color.parseColor("#0E0F1A"))
                    // Reclaim TV remote D-pad control if a CAPTCHA iframe or element grabs native focus
                    setOnKeyListener { view, keyCode, event ->
                        val isDpadDir = keyCode == KeyEvent.KEYCODE_DPAD_UP ||
                            keyCode == KeyEvent.KEYCODE_DPAD_DOWN ||
                            keyCode == KeyEvent.KEYCODE_DPAD_LEFT ||
                            keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                        val isSelect = keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                            keyCode == KeyEvent.KEYCODE_ENTER ||
                            keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER

                        if (latestIsOverlayActive) {
                            view.clearFocus()
                            return@setOnKeyListener isDpadDir || isSelect
                        }
                        if (latestActiveTab.isHome || latestIsToolbarFocused) {
                            return@setOnKeyListener false
                        }

                        if (isDpadDir) {
                            if (event.action == KeyEvent.ACTION_DOWN) {
                                runCatching { webFocusRequester.requestFocus() }
                                handleDirectionalDpad(keyCode)
                            }
                            return@setOnKeyListener true
                        }
                        if (isSelect && latestNavMode == RemoteNavMode.CURSOR) {
                            if (event.action == KeyEvent.ACTION_UP) {
                                runCatching { webFocusRequester.requestFocus() }
                                onCursorClick()
                            }
                            return@setOnKeyListener true
                        }
                        false
                    }
                    geckoViewRef = this
                }
            },
            update = { gv ->
                geckoViewRef = gv
                val blockNativeFocus = isOverlayActive || activeTab.isHome
                gv.isFocusable = false
                gv.isFocusableInTouchMode = !blockNativeFocus
                gv.descendantFocusability = if (blockNativeFocus) {
                    ViewGroup.FOCUS_BLOCK_DESCENDANTS
                } else {
                    ViewGroup.FOCUS_AFTER_DESCENDANTS
                }
                if (blockNativeFocus && gv.hasFocus()) {
                    gv.clearFocus()
                }
                val desiredVisibility = if (activeSession == null) {
                    android.view.View.INVISIBLE
                } else {
                    android.view.View.VISIBLE
                }
                if (gv.visibility != desiredVisibility) {
                    gv.visibility = desiredVisibility
                }
                if (activeSession == null) {
                    if (gv.session != null) {
                        runCatching { gv.releaseSession() }
                    }
                } else if (gv.session !== activeSession) {
                    runCatching {
                        if (gv.session != null) {
                            gv.releaseSession()
                        }
                        gv.setSession(activeSession)
                    }
                }
            },
        )

        // Glowing Virtual TV Cursor Overlay (resilient across CAPTCHAs and native view focus shifts)
        VirtualCursorOverlay(
            xFraction = cursorXFraction,
            yFraction = cursorYFraction,
            visible = showVirtualCursor,
            isPrivate = activeTab.isPrivate,
            modifier = Modifier.fillMaxSize(),
        )

        // Subtle non-blocking loading indicator while waiting for first paint on slow TV connections
        AnimatedVisibility(
            visible = !activeTab.isHome &&
                activeTab.isLoading &&
                activeTab.progress < 75 &&
                !isFullscreenVideo &&
                !isOverlayActive,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MidnightSlate.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, focusBorderColor.copy(alpha = 0.65f)),
                shadowElevation = 6.dp,
                modifier = Modifier.testTag("web_loading_pill"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = focusBorderColor,
                    )
                    Text(
                        text = if (activeTab.progress > 15) "Loading ${activeTab.progress}%…" else "Loading…",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                }
            }
        }

        // One-time bottom remote tip shown once on the user's first webpage visit, then hidden forever
        AnimatedVisibility(
            visible = showFirstTimeHint,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp, start = 16.dp, end = 16.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MidnightSlate.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, focusBorderColor.copy(alpha = 0.65f)),
                shadowElevation = 6.dp,
                modifier = Modifier.testTag("first_time_web_hint_bar"),
            ) {
                Text(
                    text = stringResource(
                        if (remoteNavMode == RemoteNavMode.CURSOR) {
                            R.string.cursor_hint_bar
                        } else {
                            R.string.dpad_hint_bar
                        }
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
    }
}

private fun dispatchSyntheticGeckoTap(
    geckoView: GeckoView,
    xFraction: Float,
    yFraction: Float,
) {
    val width = geckoView.width
    val height = geckoView.height
    if (width <= 0 || height <= 0) return

    val x = (width * xFraction).coerceIn(1f, (width - 1).toFloat())
    val y = (height * yFraction).coerceIn(1f, (height - 1).toFloat())
    val downTime = SystemClock.uptimeMillis()

    val downEvent = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0)
    val upEvent = MotionEvent.obtain(downTime, downTime + 45L, MotionEvent.ACTION_UP, x, y, 0)
    try {
        geckoView.dispatchTouchEvent(downEvent)
        geckoView.dispatchTouchEvent(upEvent)
    } finally {
        downEvent.recycle()
        upEvent.recycle()
    }
}

private fun dispatchKeyTap(
    geckoView: GeckoView,
    keyCode: Int,
    shift: Boolean,
) {
    val now = SystemClock.uptimeMillis()
    val meta = if (shift) KeyEvent.META_SHIFT_ON else 0
    val down = KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, meta)
    val up = KeyEvent(now, now + 30L, KeyEvent.ACTION_UP, keyCode, 0, meta)
    geckoView.dispatchKeyEvent(down)
    geckoView.dispatchKeyEvent(up)
}
