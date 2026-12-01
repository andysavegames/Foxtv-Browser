package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.data.BrowserDatabase
import com.example.data.BrowserPreferences
import com.example.data.BrowserRepository
import com.example.downloads.FoxDownloadManager
import com.example.gecko.GeckoExtensionManager
import com.example.gecko.GeckoRuntimeHolder
import com.example.ui.browser.BrowserScreen
import com.example.ui.theme.FoxTvTheme
import com.example.viewmodel.BrowserViewModel
import org.mozilla.geckoview.GeckoRuntime

class MainActivity : ComponentActivity() {

    private val geckoRuntime: GeckoRuntime by lazy {
        GeckoRuntimeHolder.getOrCreate(applicationContext)
    }

    private val browserViewModel: BrowserViewModel by viewModels {
        val db = BrowserDatabase.getInstance(applicationContext)
        val repository = BrowserRepository(
            bookmarkDao = db.bookmarkDao(),
            historyDao = db.historyDao(),
            downloadDao = db.downloadDao(),
            preferences = BrowserPreferences(applicationContext),
        )
        val extensionManager = GeckoExtensionManager(geckoRuntime)
        val downloadManager = FoxDownloadManager(applicationContext, db.downloadDao())
        BrowserViewModel.factory(repository, extensionManager, downloadManager)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        handleIncomingIntent(intent)

        setContent {
            FoxTvTheme {
                BrowserScreen(
                    geckoRuntime = geckoRuntime,
                    viewModel = browserViewModel,
                    onExitApp = { finish() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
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
