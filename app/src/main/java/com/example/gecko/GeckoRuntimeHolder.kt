package com.example.gecko

import android.app.ActivityManager
import android.content.Context
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import java.io.File

data class TvMemoryProfile(
    val isLowRamMode: Boolean,
    val totalRamMb: Int,
    val maxLiveTabs: Int,
)

/**
 * Process-wide singleton owner of Mozilla GeckoRuntime.
 * Automatically detects low-RAM Android TV hardware (<= 3.25 GB RAM or isLowRamDevice)
 * and tunes GeckoView networking, process count, and caches so Google/DuckDuckGo searches
 * and webpages load fast without IPv6/QUIC stalls or ZRAM thrashing.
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

    private fun writeTvGeckoConfig(appContext: Context, profile: TvMemoryProfile): File? {
        return runCatching {
            val configFile = File(appContext.filesDir, "foxtv_gecko_config.yaml")
            val processCount = if (profile.isLowRamMode) 1 else 2
            val memoryCacheKb = if (profile.isLowRamMode) 24576 else 65536
            val diskCacheKb = if (profile.isLowRamMode) 65536 else 131072

            // Tuned specifically for 2GB Android TVs on home Wi-Fi:
            // - Disables IPv6 DNS & HTTP/3 QUIC handshakes that commonly stall Google/DDG on TV routers.
            // - Keeps a single warm content process on low-RAM TVs so searches never wait for a new
            //   120MB child process spawn or trigger Android ZRAM thrashing.
            // - Disables speculative background prefetching of unclicked links to preserve RAM & bandwidth.
            val yaml = buildString {
                appendLine("prefs:")
                appendLine("  network.dns.disableIPv6: true")
                appendLine("  network.http.http3.enable: false")
                appendLine("  network.trr.mode: 5")
                appendLine("  network.prefetch-next: false")
                appendLine("  network.predictor.enabled: false")
                appendLine("  dom.ipc.processCount: $processCount")
                appendLine("  dom.ipc.processCount.webIsolated: $processCount")
                appendLine("  fission.webContentIsolationStrategy: 0")
                appendLine("  browser.cache.memory.enable: true")
                appendLine("  browser.cache.memory.capacity: $memoryCacheKb")
                appendLine("  browser.cache.disk.enable: true")
                appendLine("  browser.cache.disk.capacity: $diskCacheKb")
                appendLine("  image.mem.decode_bytes_at_a_time: 65536")
                appendLine("  media.memory_cache_max_size: 16384")
                if (profile.isLowRamMode) {
                    // On 2GB TVs, avoid spawning a separate ~100MB extension child process that
                    // triggers LMKD kills and forces uBlock to reload 200k filters mid-search.
                    appendLine("  extensions.webextensions.remote: false")
                    appendLine("  extensions.webextensions.background-delayed-startup: true")
                }
            }
            configFile.writeText(yaml)
            configFile
        }.getOrNull()
    }

    fun updateAntiTrackingStrength(runtime: GeckoRuntime, strict: Boolean) {
        runCatching {
            runtime.settings.contentBlocking.setAntiTracking(
                if (strict) ContentBlocking.AntiTracking.STRICT
                else ContentBlocking.AntiTracking.DEFAULT
            )
        }
    }

    private fun createRuntime(appContext: Context): GeckoRuntime {
        val profile = getMemoryProfile(appContext)
        val configFile = writeTvGeckoConfig(appContext, profile)

        val contentBlocking = ContentBlocking.Settings.Builder()
            .antiTracking(
                if (profile.isLowRamMode) ContentBlocking.AntiTracking.STRICT
                else ContentBlocking.AntiTracking.DEFAULT
            )
            // On 2GB TVs, skip downloading/indexing the ~20MB SafeBrowsing SQLite prefix table
            // that hammers slow TV eMMC flash during initial searches; keep native AntiTracking on.
            .safeBrowsing(
                if (profile.isLowRamMode) ContentBlocking.SafeBrowsing.NONE
                else ContentBlocking.SafeBrowsing.DEFAULT
            )
            .cookieBehavior(ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS)
            .build()

        val settingsBuilder = GeckoRuntimeSettings.Builder()
            .preferredColorScheme(GeckoRuntimeSettings.COLOR_SCHEME_DARK)
            .contentBlocking(contentBlocking)
            .extensionsWebAPIEnabled(true)
            // On 4GB+ devices isolate extensions in a dedicated process; on 2GB TVs run in-process
            // to avoid ~100MB process overhead, IPC stalls, and Android LMKD reload loops.
            .extensionsProcessEnabled(!profile.isLowRamMode)
            .aboutConfigEnabled(false)
            .debugLogging(false)
            .consoleOutput(false)
            .remoteDebuggingEnabled(false)

        if (configFile != null && configFile.exists()) {
            settingsBuilder.configFilePath(configFile.absolutePath)
        }

        return GeckoRuntime.create(appContext, settingsBuilder.build())
    }
}
