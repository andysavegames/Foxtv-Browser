package com.example

import android.content.ComponentCallbacks2
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.data.BrowserDatabase
import com.example.data.BrowserPreferences
import com.example.data.BrowserRepository
import com.example.downloads.FoxDownloadManager
import com.example.gecko.GeckoExtensionManager
import com.example.gecko.GeckoRuntimeHolder
import com.example.gecko.GeckoStorageCleaner
import com.example.gecko.TvMemoryProfile
import com.example.remote.RemoteKeyEventInterceptor
import com.example.ui.browser.BrowserScreen
import com.example.ui.theme.FoxTvTheme
import com.example.viewmodel.BrowserPanel
import com.example.viewmodel.BrowserViewModel
import com.example.viewmodel.RemoteNavMode
import com.example.viewmodel.ScreenOrientationMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoRuntime

class MainActivity : ComponentActivity() {

    private val memoryProfile: TvMemoryProfile by lazy {
        GeckoRuntimeHolder.getMemoryProfile(applicationContext)
    }

    private val geckoRuntime: GeckoRuntime by lazy {
        GeckoRuntimeHolder.getOrCreate(applicationContext)
    }

    private val _memoryTrimEvents = MutableStateFlow(0)
    private var isVoiceListening = false
    private lateinit var remoteKeyInterceptor: RemoteKeyEventInterceptor

    private val browserViewModel: BrowserViewModel by viewModels {
        val db = BrowserDatabase.getInstance(applicationContext)
        val repository = BrowserRepository(
            bookmarkDao = db.bookmarkDao(),
            historyDao = db.historyDao(),
            downloadDao = db.downloadDao(),
            preferences = BrowserPreferences(applicationContext),
        )
        val extensionManager = GeckoExtensionManager(applicationContext, geckoRuntime)
        val downloadManager = FoxDownloadManager(applicationContext, db.downloadDao())
        val storageCleaner = GeckoStorageCleaner(applicationContext, geckoRuntime)
        BrowserViewModel.factory(
            repository = repository,
            extensionManager = extensionManager,
            downloadManager = downloadManager,
            storageCleaner = storageCleaner,
            isLowRamMode = memoryProfile.isLowRamMode,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        handleIncomingIntent(intent)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                browserViewModel.uiState
                    .map { it.settings.screenOrientationMode }
                    .distinctUntilChanged()
                    .collect { mode ->
                        applyScreenOrientation(mode)
                    }
            }
        }

        remoteKeyInterceptor = RemoteKeyEventInterceptor(
            scope = lifecycleScope,
            getState = { browserViewModel.uiState.value },
            isVoiceListening = { isVoiceListening },
            isEditableFocusActive = { currentFocus is EditText },
            onKeyCaptured = browserViewModel::onRemoteKeyCaptured,
            onCancelKeyCapture = browserViewModel::cancelCapturingRemoteKey,
            onExecuteAction = browserViewModel::executeRemoteAction,
        )

        setContent {
            FoxTvTheme {
                BrowserScreen(
                    geckoRuntime = geckoRuntime,
                    memoryProfile = memoryProfile,
                    memoryTrimEvents = _memoryTrimEvents.asStateFlow(),
                    viewModel = browserViewModel,
                    onExitApp = { finish() },
                    onVoiceListeningChanged = { isVoiceListening = it },
                )
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (::remoteKeyInterceptor.isInitialized && remoteKeyInterceptor.onDispatchKeyEvent(event)) {
            return true
        }
        // Guarantee a single remote Back/Escape press always closes an open hamburger drawer panel,
        // even if a native view or focus trap holds window focus.
        if (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_ESCAPE) {
            val state = browserViewModel.uiState.value
            val hasBlockingModal = state.isCapturingRemoteKey ||
                state.editingRemoteKeySlot != null ||
                state.showAddShortcutDialog ||
                state.pendingDownload != null ||
                state.pendingDeleteDownload != null ||
                state.pendingExtensionPrompt != null ||
                isVoiceListening ||
                currentFocus is EditText
            if (state.activePanel != BrowserPanel.NONE && !hasBlockingModal) {
                if (event.action == KeyEvent.ACTION_UP) {
                    if (state.activePanel == BrowserPanel.REMOTE_KEYMAP ||
                        state.activePanel == BrowserPanel.REMOTE_GUIDE
                    ) {
                        browserViewModel.switchPanel(BrowserPanel.SETTINGS)
                    } else {
                        browserViewModel.closePanel()
                    }
                }
                return true
            }
            if (state.downloadPopup != null && !hasBlockingModal && !state.isEditingAddress && !state.isFullscreenVideo) {
                if (event.action == KeyEvent.ACTION_UP) {
                    browserViewModel.dismissDownloadPopup()
                }
                return true
            }
        }
        if (handleGlobalVirtualCursor(event)) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun handleGlobalVirtualCursor(event: KeyEvent): Boolean {
        val state = browserViewModel.uiState.value
        if (state.settings.remoteNavMode != RemoteNavMode.CURSOR) return false

        val isBlockedForTypingOrModal = state.isEditingAddress ||
            state.isCapturingRemoteKey ||
            state.editingRemoteKeySlot != null ||
            state.showAddShortcutDialog ||
            state.pendingDownload != null ||
            state.pendingDeleteDownload != null ||
            state.pendingExtensionPrompt != null ||
            state.isFullscreenVideo ||
            isVoiceListening ||
            currentFocus is EditText
        if (isBlockedForTypingOrModal) return false

        val keyCode = event.keyCode
        val isDirection = keyCode == KeyEvent.KEYCODE_DPAD_UP ||
            keyCode == KeyEvent.KEYCODE_DPAD_DOWN ||
            keyCode == KeyEvent.KEYCODE_DPAD_LEFT ||
            keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
        val isSelect = keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
            keyCode == KeyEvent.KEYCODE_ENTER ||
            keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER

        if (!isDirection && !isSelect) return false

        if (isDirection) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                val boost = 1f + (event.repeatCount.coerceAtMost(8) * 0.24f)
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> browserViewModel.moveCursor(-1, 0, boost)
                    KeyEvent.KEYCODE_DPAD_RIGHT -> browserViewModel.moveCursor(1, 0, boost)
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        val beforeY = state.cursorYFraction
                        browserViewModel.moveCursor(0, -1, boost)
                        if ((state.activePanel != BrowserPanel.NONE || state.activeTab.isHome) && beforeY <= 0.14f) {
                            dispatchWindowVerticalDrag(state.cursorXFraction, 0.35f, 0.55f)
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        val beforeY = state.cursorYFraction
                        browserViewModel.moveCursor(0, 1, boost)
                        if ((state.activePanel != BrowserPanel.NONE || state.activeTab.isHome) && beforeY >= 0.88f) {
                            dispatchWindowVerticalDrag(state.cursorXFraction, 0.65f, 0.45f)
                        }
                    }
                }
            }
            return true
        }

        // Select / OK / Enter -> Synthetic Touch at exact cursor coordinates across the whole window
        if (event.action == KeyEvent.ACTION_UP) {
            browserViewModel.notifyCursorClicked()
            dispatchWindowSyntheticTap(state.cursorXFraction, state.cursorYFraction)
        }
        return true
    }

    private fun dispatchWindowSyntheticTap(xFraction: Float, yFraction: Float) {
        val contentRoot = window.decorView.findViewById<View>(android.R.id.content) ?: return
        val w = contentRoot.width
        val h = contentRoot.height
        if (w <= 0 || h <= 0) return

        val x = (w * xFraction).coerceIn(1f, (w - 1).toFloat())
        val y = (h * yFraction).coerceIn(1f, (h - 1).toFloat())
        val downTime = SystemClock.uptimeMillis()

        val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0)
        val up = MotionEvent.obtain(downTime, downTime + 45L, MotionEvent.ACTION_UP, x, y, 0)
        try {
            contentRoot.dispatchTouchEvent(down)
            contentRoot.dispatchTouchEvent(up)
        } finally {
            down.recycle()
            up.recycle()
        }
    }

    private fun dispatchWindowVerticalDrag(xFraction: Float, fromYFraction: Float, toYFraction: Float) {
        val contentRoot = window.decorView.findViewById<View>(android.R.id.content) ?: return
        val w = contentRoot.width
        val h = contentRoot.height
        if (w <= 0 || h <= 0) return

        val x = (w * xFraction).coerceIn(10f, (w - 10).toFloat())
        val startY = (h * fromYFraction).coerceIn(10f, (h - 10).toFloat())
        val endY = (h * toYFraction).coerceIn(10f, (h - 10).toFloat())
        val t = SystemClock.uptimeMillis()

        val down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, startY, 0)
        val mid = MotionEvent.obtain(t, t + 16L, MotionEvent.ACTION_MOVE, x, (startY + endY) / 2f, 0)
        val move = MotionEvent.obtain(t, t + 32L, MotionEvent.ACTION_MOVE, x, endY, 0)
        val up = MotionEvent.obtain(t, t + 48L, MotionEvent.ACTION_UP, x, endY, 0)
        try {
            contentRoot.dispatchTouchEvent(down)
            contentRoot.dispatchTouchEvent(mid)
            contentRoot.dispatchTouchEvent(move)
            contentRoot.dispatchTouchEvent(up)
        } finally {
            down.recycle()
            mid.recycle()
            move.recycle()
            up.recycle()
        }
    }

    override fun onPause() {
        super.onPause()
        if (::remoteKeyInterceptor.isInitialized) {
            remoteKeyInterceptor.clearPending()
        }
    }

    override fun onDestroy() {
        if (::remoteKeyInterceptor.isInitialized) {
            remoteKeyInterceptor.clearPending()
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
        ) {
            _memoryTrimEvents.value += 1
        }
    }

    private fun applyScreenOrientation(mode: ScreenOrientationMode) {
        val target = when (mode) {
            ScreenOrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            ScreenOrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            ScreenOrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
        if (requestedOrientation != target) {
            requestedOrientation = target
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val url = intent.dataString
            if (!url.isNullOrBlank()) {
                browserViewModel.openUrlInActiveTab(url)
            }
        }
    }
}
