package com.example.gecko

import android.app.ActivityManager
import android.content.Context
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings

data class TvMemoryProfile(
    val isLowRamMode: Boolean,
    val totalRamMb: Int,
    val maxLiveTabs: Int,
)

/**
 * Process-wide singleton owner of Mozilla GeckoRuntime.
 * Automatically detects low-RAM Android TV hardware (<= 3.25 GB RAM or isLowRamDevice)
 * and tunes GeckoView to keep Firefox + uBlock Origin smooth without OOM kills.
 */
object GeckoRuntimeHolder {

    @Volatile
    private var runtime: GeckoRuntime? = null

    @Volatile
    private var cachedProfile: TvMemoryProfile? = null

    fun getMemoryProfile(context: Context): TvMemoryProfile {
        return cachedProfile ?: synchronized(this) {
            cachedProfile ?: detectMemoryProfile(context.applicationContext).also {
                cachedProfile = it
            }
        }
    }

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

    private fun detectMemoryProfile(appContext: Context): TvMemoryProfile {
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        val totalMb = if (am != null) {
            am.getMemoryInfo(memInfo)
            (memInfo.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(512)
        } else {
            2048
        }
        val lowRam = (am?.isLowRamDevice == true) || totalMb <= 3328
        return TvMemoryProfile(
            isLowRamMode = lowRam,
            totalRamMb = totalMb,
            maxLiveTabs = if (lowRam) 2 else 4,
        )
    }

    private fun createRuntime(appContext: Context): GeckoRuntime {
        val profile = getMemoryProfile(appContext)

        val contentBlocking = ContentBlocking.Settings.Builder()
            .antiTracking(ContentBlocking.AntiTracking.DEFAULT)
            .safeBrowsing(ContentBlocking.SafeBrowsing.DEFAULT)
            .cookieBehavior(ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS)
            .build()

        val settings = GeckoRuntimeSettings.Builder()
            .preferredColorScheme(GeckoRuntimeSettings.COLOR_SCHEME_DARK)
            .contentBlocking(contentBlocking)
            .extensionsWebAPIEnabled(true)
            // On low-RAM Android 9 TVs (1.5-3 GB), run uBlock Origin in-process to save ~80-120 MB RAM
            .extensionsProcessEnabled(!profile.isLowRamMode)
            .aboutConfigEnabled(false)
            .debugLogging(false)
            .consoleOutput(false)
            .remoteDebuggingEnabled(false)
            .build()

        return GeckoRuntime.create(appContext, settings)
    }
}
