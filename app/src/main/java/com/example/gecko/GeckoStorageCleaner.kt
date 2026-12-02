package com.example.gecko

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.StorageController
import java.io.File

/**
 * Clears Mozilla GeckoView browser caches, cookies, and site storage on demand,
 * plus sweeps temporary app cache directories to reclaim space on older Android TVs.
 */
class GeckoStorageCleaner(
    private val appContext: Context,
    private val runtime: GeckoRuntime,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun measureCacheBytes(): Long = withContext(Dispatchers.IO) {
        var total = 0L
        total += directorySize(appContext.cacheDir)
        appContext.externalCacheDir?.let { total += directorySize(it) }
        val mozillaDir = File(appContext.filesDir, "mozilla")
        if (mozillaDir.exists()) {
            mozillaDir.walkTopDown().maxDepth(4).forEach { file ->
                if (file.isDirectory && file.name.equals("cache2", ignoreCase = true)) {
                    total += directorySize(file)
                }
            }
        }
        total
    }

    fun clearCacheOnly(onComplete: (Boolean) -> Unit) {
        clearWithFlags(
            flags = StorageController.ClearFlags.ALL_CACHES,
            sweepAppCache = true,
            onComplete = onComplete,
        )
    }

    fun clearCookiesAndSiteData(onComplete: (Boolean) -> Unit) {
        clearWithFlags(
            flags = StorageController.ClearFlags.COOKIES or StorageController.ClearFlags.SITE_DATA,
            sweepAppCache = false,
            onComplete = onComplete,
        )
    }

    fun clearCacheAndCookies(onComplete: (Boolean) -> Unit) {
        clearWithFlags(
            flags = StorageController.ClearFlags.ALL_CACHES or
                StorageController.ClearFlags.COOKIES or
                StorageController.ClearFlags.SITE_DATA,
            sweepAppCache = true,
            onComplete = onComplete,
        )
    }

    private fun clearWithFlags(
        flags: Long,
        sweepAppCache: Boolean,
        onComplete: (Boolean) -> Unit,
    ) {
        runtime.storageController.clearData(flags).accept(
            {
                if (sweepAppCache) {
                    scope.launch {
                        sweepTemporaryCaches()
                        withContext(Dispatchers.Main) {
                            onComplete(true)
                        }
                    }
                } else {
                    onComplete(true)
                }
            },
            {
                if (sweepAppCache) {
                    scope.launch {
                        sweepTemporaryCaches()
                        withContext(Dispatchers.Main) {
                            onComplete(false)
                        }
                    }
                } else {
                    onComplete(false)
                }
            },
        )
    }

    private fun sweepTemporaryCaches() {
        clearCacheDirectorySafely(appContext.cacheDir)
        appContext.externalCacheDir?.let { clearCacheDirectorySafely(it) }
    }

    private fun clearCacheDirectorySafely(dir: File?) {
        if (dir == null || !dir.exists() || !dir.isDirectory) return
        dir.listFiles()?.forEach { child ->
            // Avoid disturbing active Gecko runtime lock files while clearing cache contents
            if (child.name.contains("lock", ignoreCase = true)) return@forEach
            runCatching {
                if (child.isDirectory) {
                    child.deleteRecursively()
                } else {
                    child.delete()
                }
            }
        }
    }

    private fun directorySize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        var bytes = 0L
        dir.walkTopDown().forEach { entry ->
            if (entry.isFile) {
                bytes += entry.length()
            }
        }
        return bytes
    }
}
