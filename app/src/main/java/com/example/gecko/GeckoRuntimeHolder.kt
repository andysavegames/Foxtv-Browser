package com.example.gecko

import android.content.Context
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings

/**
 * Process-wide singleton owner of Mozilla GeckoRuntime.
 * GeckoView allows only one GeckoRuntime instance per Android process.
 */
object GeckoRuntimeHolder {

    @Volatile
    private var runtime: GeckoRuntime? = null

    fun getOrCreate(context: Context): GeckoRuntime {
        return runtime ?: synchronized(this) {
            runtime ?: createRuntime(context.applicationContext).also { created ->
                created.delegate = GeckoRuntime.Delegate {
                    synchronized(this) {
                        if (runtime === created) {
                            runtime = null
                        }
                    }
                }
                runtime = created
            }
        }
    }

    private fun createRuntime(appContext: Context): GeckoRuntime {
        val contentBlocking = ContentBlocking.Settings.Builder()
            .antiTracking(ContentBlocking.AntiTracking.DEFAULT)
            .safeBrowsing(ContentBlocking.SafeBrowsing.DEFAULT)
            .cookieBehavior(ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS)
            .build()

        val settings = GeckoRuntimeSettings.Builder()
            .preferredColorScheme(GeckoRuntimeSettings.COLOR_SCHEME_DARK)
            .contentBlocking(contentBlocking)
            .extensionsWebAPIEnabled(true)
            .extensionsProcessEnabled(true)
            .consoleOutput(false)
            .build()

        return GeckoRuntime.create(appContext, settings)
    }
}
