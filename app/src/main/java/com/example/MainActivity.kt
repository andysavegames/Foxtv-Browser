package com.example

import android.content.ComponentCallbacks2
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.KeyEvent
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
        return super.dispatchKeyEvent(event)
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
