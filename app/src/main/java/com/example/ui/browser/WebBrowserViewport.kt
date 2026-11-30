package com.example.ui.browser

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.TrackerBlocker
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.TextSecondary
import com.example.ui.tv.VirtualCursorOverlay
import com.example.viewmodel.BrowserTab
import com.example.viewmodel.RemoteNavMode
import com.example.viewmodel.WebCommand
import kotlinx.coroutines.flow.SharedFlow
import java.io.ByteArrayInputStream

private const val TV_DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64; rv:132.0) Gecko/20100101 Firefox/132.0"

private const val JS_SPATIAL_NAV_STEP = """
(function(dir) {
  var selector = 'a[href], button, input, select, textarea, [role="button"], [tabindex]:not([tabindex="-1"])';
  var nodes = Array.prototype.slice.call(document.querySelectorAll(selector)).filter(function(el) {
    var rect = el.getBoundingClientRect();
    var style = window.getComputedStyle(el);
    return rect.width > 4 && rect.height > 4 && style.visibility !== 'hidden' && style.display !== 'none';
  });
  if (!nodes.length) return;
  if (typeof window.__foxTvFocusIdx !== 'number') {
    window.__foxTvFocusIdx = dir > 0 ? 0 : nodes.length - 1;
  } else {
    window.__foxTvFocusIdx = (window.__foxTvFocusIdx + dir + nodes.length) % nodes.length;
  }
  if (window.__foxTvFocusEl) {
    window.__foxTvFocusEl.style.outline = '';
    window.__foxTvFocusEl.style.boxShadow = '';
  }
  var target = nodes[window.__foxTvFocusIdx];
  window.__foxTvFocusEl = target;
  target.style.outline = '3px solid #FF6A2B';
  target.style.boxShadow = '0 0 14px rgba(255,106,43,0.75)';
  target.scrollIntoView({ behavior: 'smooth', block: 'center', inline: 'nearest' });
  try { target.focus({ preventScroll: true }); } catch (e) {}
})(%d);
"""

private const val JS_SPATIAL_NAV_CLICK = """
(function() {
  var target = window.__foxTvFocusEl || document.activeElement;
  if (target && target !== document.body) {
    try { target.focus(); } catch (e) {}
    target.click();
  }
})();
"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebBrowserViewport(
    tabs: List<BrowserTab>,
    activeTab: BrowserTab,
    desktopMode: Boolean,
    trackerShieldEnabled: Boolean,
    textZoomPercent: Int,
    remoteNavMode: RemoteNavMode,
    cursorXFraction: Float,
    cursorYFraction: Float,
    isWebFocused: Boolean,
    webFocusRequester: FocusRequester,
    webCommands: SharedFlow<WebCommand>,
    onWebFocusChanged: (Boolean) -> Unit,
    onMoveCursor: (dxSign: Int, dySign: Int, repeatBoost: Float) -> Boolean,
    onCursorClick: () -> Unit,
    onScrollWeb: (dy: Int) -> Unit,
    onFocusNextLink: () -> Unit,
    onFocusPrevLink: () -> Unit,
    onClickFocusedLink: () -> Unit,
    onRequestToolbarFocus: () -> Unit,
    onPageStarted: (tabId: String, url: String) -> Unit,
    onPageFinished: (tabId: String, url: String, title: String, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    onProgressChanged: (tabId: String, progress: Int) -> Unit,
    onTitleReceived: (tabId: String, title: String) -> Unit,
    onTrackerBlocked: (tabId: String) -> Unit,
    onShowFullscreenVideo: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onHideFullscreenVideo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val webViews = remember { mutableStateMapOf<String, WebView>() }

    val latestDesktopMode by rememberUpdatedState(desktopMode)
    val latestTrackerShield by rememberUpdatedState(trackerShieldEnabled)
    val latestTextZoom by rememberUpdatedState(textZoomPercent)
    val latestActiveTab by rememberUpdatedState(activeTab)
    val latestNavMode by rememberUpdatedState(remoteNavMode)

    // Track rapid key hold to smoothly accelerate the TV virtual cursor
    var lastDpadTimeMs by remember { mutableLongStateOf(0L) }
    var repeatStreak by remember { mutableLongStateOf(0L) }

    // Create WebView for active tab if needed
    val activeWebView = remember(activeTab.id) {
        webViews.getOrPut(activeTab.id) {
            createConfiguredWebView(
                context = context,
                tabId = activeTab.id,
                isPrivate = activeTab.isPrivate,
                desktopMode = latestDesktopMode,
                textZoomPercent = latestTextZoom,
                isTrackerShieldEnabled = { latestTrackerShield },
                onPageStarted = onPageStarted,
                onPageFinished = onPageFinished,
                onProgressChanged = onProgressChanged,
                onTitleReceived = onTitleReceived,
                onTrackerBlocked = onTrackerBlocked,
                onShowFullscreenVideo = onShowFullscreenVideo,
                onHideFullscreenVideo = onHideFullscreenVideo,
            ).also { wv ->
                if (activeTab.url.isNotBlank()) {
                    wv.loadUrl(activeTab.url)
                }
            }
        }
    }

    // Apply live settings updates (desktop UA & text zoom)
    LaunchedEffect(activeWebView, desktopMode, textZoomPercent) {
        activeWebView.settings.apply {
            userAgentString = if (desktopMode) {
                TV_DESKTOP_USER_AGENT
            } else {
                WebSettings.getDefaultUserAgent(context)
            }
            textZoom = textZoomPercent
        }
    }

    // Destroy WebViews for closed tabs
    LaunchedEffect(tabs.map { it.id }) {
        val aliveIds = tabs.map { it.id }.toSet()
        val staleIds = webViews.keys.filterNot { it in aliveIds }
        staleIds.forEach { staleId ->
            webViews.remove(staleId)?.apply {
                stopLoading()
                destroy()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViews.values.forEach { wv ->
                wv.stopLoading()
                wv.destroy()
            }
            webViews.clear()
        }
    }

    // Execute commands emitted from ViewModel (LoadUrl, Back, Forward, Cursor Click, Scroll, JS Link Nav)
    LaunchedEffect(webCommands) {
        webCommands.collect { command ->
            val targetView = webViews[command.tabId] ?: return@collect
            when (command) {
                is WebCommand.LoadUrl -> targetView.loadUrl(command.url)
                is WebCommand.GoBack -> if (targetView.canGoBack()) targetView.goBack()
                is WebCommand.GoForward -> if (targetView.canGoForward()) targetView.goForward()
                is WebCommand.Reload -> targetView.reload()
                is WebCommand.StopLoading -> targetView.stopLoading()
                is WebCommand.ScrollBy -> {
                    val maxScrollY = (targetView.contentHeight * targetView.scale - targetView.height)
                        .toInt()
                        .coerceAtLeast(0)
                    val targetY = (targetView.scrollY + command.dy).coerceIn(0, maxScrollY)
                    targetView.scrollTo(targetView.scrollX + command.dx, targetY)
                }
                is WebCommand.ClickAt -> {
                    dispatchSyntheticTap(targetView, command.xFraction, command.yFraction)
                }
                is WebCommand.FocusNextLink -> {
                    targetView.evaluateJavascript(String.format(JS_SPATIAL_NAV_STEP, 1), null)
                }
                is WebCommand.FocusPrevLink -> {
                    targetView.evaluateJavascript(String.format(JS_SPATIAL_NAV_STEP, -1), null)
                }
                is WebCommand.ClickFocusedLink -> {
                    targetView.evaluateJavascript(JS_SPATIAL_NAV_CLICK, null)
                }
            }
        }
    }

    val focusBorderColor = if (activeTab.isPrivate) AuroraViolet else EmberOrange

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("web_browser_viewport")
            .focusRequester(webFocusRequester)
            .onFocusChanged { onWebFocusChanged(it.isFocused) }
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (latestActiveTab.isHome) return@onPreviewKeyEvent false

                val key = keyEvent.key
                val isDpadDir = key == Key.DirectionUp ||
                    key == Key.DirectionDown ||
                    key == Key.DirectionLeft ||
                    key == Key.DirectionRight
                val isSelect = key == Key.DirectionCenter ||
                    key == Key.Enter ||
                    key == Key.NumPadEnter

                if (isDpadDir && keyEvent.type == KeyEventType.KeyDown) {
                    val now = SystemClock.uptimeMillis()
                    if (now - lastDpadTimeMs < 210L) {
                        repeatStreak = (repeatStreak + 1).coerceAtMost(8L)
                    } else {
                        repeatStreak = 0L
                    }
                    lastDpadTimeMs = now
                    val boost = 1f + (repeatStreak * 0.22f)

                    if (latestNavMode == RemoteNavMode.CURSOR) {
                        val hitTopEdge = when (key) {
                            Key.DirectionUp -> onMoveCursor(0, -1, boost)
                            Key.DirectionDown -> onMoveCursor(0, 1, boost)
                            Key.DirectionLeft -> onMoveCursor(-1, 0, boost)
                            Key.DirectionRight -> onMoveCursor(1, 0, boost)
                            else -> false
                        }
                        if (hitTopEdge) {
                            onRequestToolbarFocus()
                        }
                    } else {
                        when (key) {
                            Key.DirectionUp -> {
                                if (activeWebView.scrollY <= 4) {
                                    onRequestToolbarFocus()
                                } else {
                                    onScrollWeb((-260 * boost).toInt())
                                }
                            }
                            Key.DirectionDown -> onScrollWeb((260 * boost).toInt())
                            Key.DirectionRight -> onFocusNextLink()
                            Key.DirectionLeft -> onFocusPrevLink()
                            else -> Unit
                        }
                    }
                    return@onPreviewKeyEvent true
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
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { container ->
                val currentChild = if (container.childCount > 0) container.getChildAt(0) else null
                if (currentChild !== activeWebView) {
                    container.removeAllViews()
                    (activeWebView.parent as? ViewGroup)?.removeView(activeWebView)
                    container.addView(
                        activeWebView,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        ),
                    )
                }
            },
        )

        // Glowing Virtual TV Cursor Overlay (shown in Virtual Cursor mode)
        VirtualCursorOverlay(
            xFraction = cursorXFraction,
            yFraction = cursorYFraction,
            visible = remoteNavMode == RemoteNavMode.CURSOR && isWebFocused,
            isPrivate = activeTab.isPrivate,
            modifier = Modifier.fillMaxSize(),
        )

        // Subtle focus HUD strip along bottom edge when TV Remote controls the webpage
        if (isWebFocused) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp, start = 16.dp, end = 16.dp),
                shape = RoundedCornerShape(50),
                color = MidnightSlate.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, focusBorderColor.copy(alpha = 0.65f)),
                shadowElevation = 6.dp,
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

@SuppressLint("SetJavaScriptEnabled")
private fun createConfiguredWebView(
    context: Context,
    tabId: String,
    isPrivate: Boolean,
    desktopMode: Boolean,
    textZoomPercent: Int,
    isTrackerShieldEnabled: () -> Boolean,
    onPageStarted: (tabId: String, url: String) -> Unit,
    onPageFinished: (tabId: String, url: String, title: String, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    onProgressChanged: (tabId: String, progress: Int) -> Unit,
    onTitleReceived: (tabId: String, title: String) -> Unit,
    onTrackerBlocked: (tabId: String) -> Unit,
    onShowFullscreenVideo: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onHideFullscreenVideo: () -> Unit,
): WebView {
    return WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        // Keep D-pad focus owned by Compose TV Remote Controller while preserving touch & IME tap support
        isFocusable = false
        isFocusableInTouchMode = true
        setBackgroundColor(android.graphics.Color.parseColor("#0E0F1A"))

        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = !isPrivate
            databaseEnabled = !isPrivate
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = if (isPrivate) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
            textZoom = textZoomPercent
            userAgentString = if (desktopMode) {
                TV_DESKTOP_USER_AGENT
            } else {
                WebSettings.getDefaultUserAgent(context)
            }
        }

        CookieManager.getInstance().setAcceptCookie(!isPrivate)
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, !isPrivate)

        webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?,
            ): WebResourceResponse? {
                if (isTrackerShieldEnabled() && TrackerBlocker.shouldBlock(request?.url)) {
                    view?.post { onTrackerBlocked(tabId) }
                    return WebResourceResponse(
                        "text/plain",
                        "utf-8",
                        ByteArrayInputStream(ByteArray(0)),
                    )
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?,
            ): Boolean {
                val url = request?.url?.toString() ?: return false
                return !(url.startsWith("http://") || url.startsWith("https://"))
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (!url.isNullOrBlank()) {
                    onPageStarted(tabId, url)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (view != null && !url.isNullOrBlank()) {
                    onPageFinished(
                        tabId,
                        url,
                        view.title.orEmpty(),
                        view.canGoBack(),
                        view.canGoForward(),
                    )
                }
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                onProgressChanged(tabId, newProgress)
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    onTitleReceived(tabId, title)
                }
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view != null && callback != null) {
                    onShowFullscreenVideo(view, callback)
                }
            }

            override fun onHideCustomView() {
                onHideFullscreenVideo()
            }
        }
    }
}

private fun dispatchSyntheticTap(webView: WebView, xFraction: Float, yFraction: Float) {
    val width = webView.width
    val height = webView.height
    if (width <= 0 || height <= 0) return

    val x = (width * xFraction).coerceIn(1f, (width - 1).toFloat())
    val y = (height * yFraction).coerceIn(1f, (height - 1).toFloat())
    val downTime = SystemClock.uptimeMillis()

    val downEvent = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0)
    val upEvent = MotionEvent.obtain(downTime, downTime + 45L, MotionEvent.ACTION_UP, x, y, 0)
    try {
        webView.dispatchTouchEvent(downEvent)
        webView.dispatchTouchEvent(upEvent)
    } finally {
        downEvent.recycle()
        upEvent.recycle()
    }
}
