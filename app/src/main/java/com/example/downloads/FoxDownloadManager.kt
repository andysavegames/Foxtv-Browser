package com.example.downloads

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.example.data.DownloadDao
import com.example.data.DownloadEntity
import com.example.viewmodel.DownloadStatus
import com.example.viewmodel.DownloadUiItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

data class LiveTransferMetrics(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long,
    val partCount: Int,
)

/**
 * Multi-threaded HTTP download engine inspired by AB Download Manager:
 * - Probes servers for HTTP Range support and splits files across 2–8 parallel coroutines.
 * - Persists per-chunk offsets in a lightweight sidecar file for true pause/resume.
 * - Exports finished files to public Downloads/FoxTV via MediaStore (zero storage permissions).
 * - Bridges download URLs directly to the installed AB Download Manager Android app when requested.
 */
class FoxDownloadManager(
    private val context: Context,
    private val downloadDao: DownloadDao,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val _liveMetrics = MutableStateFlow<Map<String, LiveTransferMetrics>>(emptyMap())
    val liveMetrics: StateFlow<Map<String, LiveTransferMetrics>> = _liveMetrics.asStateFlow()

    fun isAbDownloadManagerInstalled(): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    ABDM_PACKAGE,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(ABDM_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)
    }

    fun sendToAbDownloadManager(
        url: String,
        suggestedFileName: String? = null,
        mimeType: String? = null,
    ): Boolean {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return false
        val launched = runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).apply {
                setPackage(ABDM_PACKAGE)
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)

        if (launched) {
            scope.launch {
                val now = System.currentTimeMillis()
                val fileName = sanitizeFileName(suggestedFileName ?: guessFileNameFromUrl(cleanUrl))
                downloadDao.upsert(
                    DownloadEntity(
                        id = UUID.randomUUID().toString(),
                        url = cleanUrl,
                        fileName = fileName,
                        mimeType = mimeType?.ifBlank { guessMimeType(fileName) } ?: guessMimeType(fileName),
                        totalBytes = -1L,
                        downloadedBytes = 0L,
                        status = DownloadStatus.SENT_TO_ABDM.name,
                        partCount = 1,
                        supportsRange = false,
                        localPath = "",
                        publicUri = null,
                        errorMessage = null,
                        createdAt = now,
                        updatedAt = now,
                    )
                )
            }
        }
        return launched
    }

    fun configureDestinationFolder(
        treeUri: Uri,
        organizeByCategory: Boolean,
        onComplete: (success: Boolean, displayLabel: String) -> Unit,
    ) {
        scope.launch {
            val granted = DownloadDestinationHelper.takePersistableFolderPermission(context, treeUri)
            val initialized = DownloadDestinationHelper.initializeDestinationFolders(
                context = context,
                treeUri = treeUri,
                organizeByCategory = organizeByCategory,
            )
            val label = DownloadDestinationHelper.formatTreeUriLabel(treeUri)
            onComplete(granted || initialized, label)
        }
    }

    fun enqueueDownload(
        url: String,
        suggestedFileName: String? = null,
        mimeType: String? = null,
        contentLength: Long = -1L,
        threadCount: Int = 4,
        customFolderTreeUri: String = "",
        organizeByCategory: Boolean = true,
    ): String {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val rawName = suggestedFileName?.takeIf { it.isNotBlank() } ?: guessFileNameFromUrl(url)
        val cleanName = sanitizeFileName(rawName)
        val resolvedMime = mimeType?.takeIf { it.isNotBlank() } ?: guessMimeType(cleanName)
        val category = DownloadDestinationHelper.classifyCategory(cleanName, resolvedMime)
        val targetDir = getDownloadsDir(category = category, organizeByCategory = organizeByCategory)
        val safeName = ensureUniqueFileName(targetDir, cleanName)
        val targetFile = File(targetDir, safeName)
        val threads = threadCount.coerceIn(1, 8)

        scope.launch {
            val entity = DownloadEntity(
                id = id,
                url = url.trim(),
                fileName = safeName,
                mimeType = resolvedMime,
                totalBytes = contentLength,
                downloadedBytes = 0L,
                status = DownloadStatus.QUEUED.name,
                partCount = threads,
                supportsRange = false,
                localPath = targetFile.absolutePath,
                publicUri = null,
                errorMessage = null,
                createdAt = now,
                updatedAt = now,
            )
            downloadDao.upsert(entity)
            launchTransferJob(
                entity = entity,
                requestedThreads = threads,
                customFolderTreeUri = customFolderTreeUri,
                organizeByCategory = organizeByCategory,
            )
        }
        return id
    }

    fun pauseDownload(id: String) {
        activeJobs.remove(id)?.cancel()
        scope.launch {
            val live = _liveMetrics.value[id]
            _liveMetrics.update { it - id }
            val existing = downloadDao.getById(id) ?: return@launch
            downloadDao.updateProgress(
                id = id,
                downloadedBytes = live?.downloadedBytes ?: existing.downloadedBytes,
                totalBytes = live?.totalBytes ?: existing.totalBytes,
                status = DownloadStatus.PAUSED.name,
                partCount = live?.partCount ?: existing.partCount,
                supportsRange = existing.supportsRange,
            )
        }
    }

    fun resumeDownload(
        id: String,
        preferredThreads: Int = 4,
        customFolderTreeUri: String = "",
        organizeByCategory: Boolean = true,
    ) {
        if (activeJobs.containsKey(id)) return
        scope.launch {
            val entity = downloadDao.getById(id) ?: return@launch
            if (entity.status == DownloadStatus.COMPLETED.name) return@launch
            downloadDao.updateStatus(id, DownloadStatus.QUEUED.name, errorMessage = null)
            launchTransferJob(
                entity = entity,
                requestedThreads = entity.partCount.coerceAtLeast(1).coerceAtMost(preferredThreads.coerceIn(1, 8)),
                customFolderTreeUri = customFolderTreeUri,
                organizeByCategory = organizeByCategory,
            )
        }
    }

    fun deleteDownload(item: DownloadUiItem, deleteLocalFile: Boolean = true) {
        activeJobs.remove(item.id)?.cancel()
        _liveMetrics.update { it - item.id }
        scope.launch {
            if (deleteLocalFile) {
                if (item.localPath.isNotBlank()) {
                    runCatching { File(item.localPath).delete() }
                    runCatching { File("${item.localPath}.part").delete() }
                    runCatching { File("${item.localPath}.parts").delete() }
                }
                item.publicUri?.let { uriStr ->
                    DownloadDestinationHelper.deleteSafOrMediaUri(context, uriStr)
                }
            } else {
                // Keep completed file intact; only clean up unfinished partial temp files if any
                if (item.localPath.isNotBlank() && item.status != DownloadStatus.COMPLETED) {
                    runCatching { File("${item.localPath}.part").delete() }
                    runCatching { File("${item.localPath}.parts").delete() }
                }
            }
            downloadDao.deleteById(item.id)
        }
    }

    fun openDownloadedFile(item: DownloadUiItem): Boolean {
        val localFile = item.localPath.takeIf { it.isNotBlank() }?.let { File(it) }
        val uri: Uri? = when {
            localFile != null && localFile.exists() -> {
                runCatching {
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        localFile,
                    )
                }.getOrNull()
            }
            !item.publicUri.isNullOrBlank() -> Uri.parse(item.publicUri)
            else -> null
        }
        if (uri == null) return false

        val mime = item.mimeType.ifBlank { guessMimeType(item.fileName) }
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(viewIntent, item.fileName).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun shutdown() {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
    }

    private fun launchTransferJob(
        entity: DownloadEntity,
        requestedThreads: Int,
        customFolderTreeUri: String,
        organizeByCategory: Boolean,
    ) {
        activeJobs[entity.id]?.cancel()
        val job = scope.launch {
            try {
                executeDownload(
                    entity = entity,
                    requestedThreads = requestedThreads,
                    customFolderTreeUri = customFolderTreeUri,
                    organizeByCategory = organizeByCategory,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _liveMetrics.update { it - entity.id }
                downloadDao.updateStatus(
                    id = entity.id,
                    status = DownloadStatus.FAILED.name,
                    errorMessage = t.message ?: "Download failed",
                )
            } finally {
                activeJobs.remove(entity.id)
            }
        }
        activeJobs[entity.id] = job
    }

    private suspend fun executeDownload(
        entity: DownloadEntity,
        requestedThreads: Int,
        customFolderTreeUri: String,
        organizeByCategory: Boolean,
    ) {
        val targetFile = File(entity.localPath).apply { parentFile?.mkdirs() }
        val partFile = File("${entity.localPath}.part")
        val metaFile = File("${entity.localPath}.parts")

        val probe = probeRemoteFile(entity.url)
        val totalBytes = when {
            probe.contentLength > 0L -> probe.contentLength
            entity.totalBytes > 0L -> entity.totalBytes
            else -> -1L
        }
        val supportsRange = probe.acceptsRanges && totalBytes > 0L
        val useMultiPart = supportsRange && totalBytes >= MIN_MULTIPART_BYTES && requestedThreads > 1
        val actualParts = if (useMultiPart) requestedThreads.coerceIn(2, 8) else 1

        downloadDao.updateProgress(
            id = entity.id,
            downloadedBytes = entity.downloadedBytes,
            totalBytes = totalBytes,
            status = DownloadStatus.DOWNLOADING.name,
            partCount = actualParts,
            supportsRange = supportsRange,
        )

        if (useMultiPart) {
            downloadMultiPart(
                id = entity.id,
                url = probe.resolvedUrl,
                partFile = partFile,
                metaFile = metaFile,
                totalBytes = totalBytes,
                partCount = actualParts,
            )
        } else {
            downloadSingleStream(
                id = entity.id,
                url = probe.resolvedUrl,
                partFile = partFile,
                expectedTotal = totalBytes,
                supportsRange = supportsRange,
            )
        }

        // Promote completed .part file to final target and export to public Downloads
        if (targetFile.exists()) targetFile.delete()
        if (!partFile.renameTo(targetFile)) {
            partFile.copyTo(targetFile, overwrite = true)
            partFile.delete()
        }
        metaFile.delete()

        val finalSize = targetFile.length().coerceAtLeast(totalBytes.coerceAtLeast(0L))
        val exportedUri = exportToDestination(
            sourceFile = targetFile,
            fileName = entity.fileName,
            mimeType = entity.mimeType,
            customFolderTreeUri = customFolderTreeUri,
            organizeByCategory = organizeByCategory,
        )
        // Avoid double storage usage on older Android TVs once verified export succeeded
        if (!exportedUri.isNullOrBlank()) {
            runCatching { targetFile.delete() }
        }

        _liveMetrics.update { it - entity.id }
        downloadDao.updateProgress(
            id = entity.id,
            downloadedBytes = finalSize,
            totalBytes = finalSize,
            status = DownloadStatus.COMPLETED.name,
            partCount = actualParts,
            supportsRange = supportsRange,
        )
        downloadDao.updateStatus(
            id = entity.id,
            status = DownloadStatus.COMPLETED.name,
            errorMessage = null,
            publicUri = exportedUri,
        )
    }

    private data class ChunkRange(
        val index: Int,
        val start: Long,
        val end: Long,
        @Volatile var current: Long,
    )

    private suspend fun downloadMultiPart(
        id: String,
        url: String,
        partFile: File,
        metaFile: File,
        totalBytes: Long,
        partCount: Int,
    ) = coroutineScope {
        val chunks = loadOrCreateChunks(metaFile, partFile, totalBytes, partCount)

        // Pre-allocate destination size once
        RandomAccessFile(partFile, "rw").use { raf ->
            if (raf.length() != totalBytes) {
                raf.setLength(totalBytes)
            }
        }

        val initialDownloaded = chunks.sumOf { (it.current - it.start).coerceAtLeast(0L) }
        val totalDownloaded = AtomicLong(initialDownloaded)
        val lastSampleTime = AtomicLong(System.currentTimeMillis())
        val lastSampleBytes = AtomicLong(initialDownloaded)
        val lastDbSyncTime = AtomicLong(0L)
        val metaLock = Any()

        fun reportProgress(forceDb: Boolean = false) {
            val now = System.currentTimeMillis()
            val done = totalDownloaded.get().coerceAtMost(totalBytes)
            val prevTime = lastSampleTime.get()
            val elapsedMs = (now - prevTime).coerceAtLeast(1L)
            val speed = if (elapsedMs >= 300L) {
                val delta = (done - lastSampleBytes.get()).coerceAtLeast(0L)
                lastSampleTime.set(now)
                lastSampleBytes.set(done)
                (delta * 1000L) / elapsedMs
            } else {
                _liveMetrics.value[id]?.speedBytesPerSec ?: 0L
            }

            _liveMetrics.update { map ->
                map + (id to LiveTransferMetrics(done, totalBytes, speed, chunks.size))
            }

            if (forceDb || now - lastDbSyncTime.get() >= 600L) {
                lastDbSyncTime.set(now)
                synchronized(metaLock) {
                    saveChunks(metaFile, chunks)
                }
                scope.launch {
                    downloadDao.updateProgress(
                        id = id,
                        downloadedBytes = done,
                        totalBytes = totalBytes,
                        status = DownloadStatus.DOWNLOADING.name,
                        partCount = chunks.size,
                        supportsRange = true,
                    )
                }
            }
        }

        reportProgress(forceDb = true)

        val jobs = chunks.map { chunk ->
            async(Dispatchers.IO) {
                if (chunk.current > chunk.end) return@async
                val conn = openHttpConnection(url)
                try {
                    conn.setRequestProperty("Range", "bytes=${chunk.current}-${chunk.end}")
                    conn.connect()
                    val code = conn.responseCode
                    if (code != HttpURLConnection.HTTP_PARTIAL && code != HttpURLConnection.HTTP_OK) {
                        throw IllegalStateException("HTTP $code for part ${chunk.index + 1}")
                    }
                    RandomAccessFile(partFile, "rw").use { raf ->
                        raf.seek(chunk.current)
                        conn.inputStream.use { input ->
                            val buffer = ByteArray(16 * 1024)
                            while (isActive && chunk.current <= chunk.end) {
                                val remaining = (chunk.end - chunk.current + 1).coerceAtMost(buffer.size.toLong()).toInt()
                                val read = input.read(buffer, 0, remaining)
                                if (read == -1) break
                                raf.write(buffer, 0, read)
                                chunk.current += read
                                totalDownloaded.addAndGet(read.toLong())
                                reportProgress(forceDb = false)
                            }
                        }
                    }
                } finally {
                    conn.disconnect()
                }
            }
        }

        try {
            jobs.awaitAll()
            synchronized(metaLock) {
                saveChunks(metaFile, chunks)
            }
        } catch (e: CancellationException) {
            synchronized(metaLock) {
                saveChunks(metaFile, chunks)
            }
            throw e
        }
    }

    private suspend fun downloadSingleStream(
        id: String,
        url: String,
        partFile: File,
        expectedTotal: Long,
        supportsRange: Boolean,
    ) = coroutineScope {
        val existingBytes = if (supportsRange && partFile.exists()) partFile.length() else 0L
        val conn = openHttpConnection(url)
        try {
            if (existingBytes > 0L) {
                conn.setRequestProperty("Range", "bytes=$existingBytes-")
            }
            conn.connect()
            val code = conn.responseCode
            val resuming = code == HttpURLConnection.HTTP_PARTIAL && existingBytes > 0L
            if (code !in 200..299) {
                throw IllegalStateException("Server returned HTTP $code")
            }

            val contentLenHeader = conn.contentLengthLong
            val totalBytes = when {
                resuming && contentLenHeader > 0L -> existingBytes + contentLenHeader
                contentLenHeader > 0L -> contentLenHeader
                expectedTotal > 0L -> expectedTotal
                else -> -1L
            }

            var downloaded = if (resuming) existingBytes else 0L
            var lastSampleTime = System.currentTimeMillis()
            var lastSampleBytes = downloaded
            var lastDbSync = 0L

            RandomAccessFile(partFile, "rw").use { raf ->
                if (resuming) {
                    raf.seek(existingBytes)
                } else {
                    raf.setLength(0L)
                    raf.seek(0L)
                }
                conn.inputStream.use { input ->
                    val buffer = ByteArray(16 * 1024)
                    while (isActive) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        raf.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        val elapsed = (now - lastSampleTime).coerceAtLeast(1L)
                        val speed = if (elapsed >= 300L) {
                            val delta = (downloaded - lastSampleBytes).coerceAtLeast(0L)
                            lastSampleTime = now
                            lastSampleBytes = downloaded
                            (delta * 1000L) / elapsed
                        } else {
                            _liveMetrics.value[id]?.speedBytesPerSec ?: 0L
                        }
                        _liveMetrics.update {
                            it + (id to LiveTransferMetrics(downloaded, totalBytes, speed, 1))
                        }
                        if (now - lastDbSync >= 600L) {
                            lastDbSync = now
                            downloadDao.updateProgress(
                                id = id,
                                downloadedBytes = downloaded,
                                totalBytes = totalBytes,
                                status = DownloadStatus.DOWNLOADING.name,
                                partCount = 1,
                                supportsRange = supportsRange,
                            )
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private data class RemoteProbeResult(
        val resolvedUrl: String,
        val contentLength: Long,
        val acceptsRanges: Boolean,
    )

    private fun probeRemoteFile(rawUrl: String): RemoteProbeResult {
        var resolvedUrl = rawUrl
        // Try HEAD first
        val headResult = runCatching {
            val conn = openHttpConnection(rawUrl)
            conn.requestMethod = "HEAD"
            try {
                conn.connect()
                resolvedUrl = conn.url?.toString() ?: rawUrl
                val length = conn.contentLengthLong
                val acceptRanges = conn.getHeaderField("Accept-Ranges")
                    ?.contains("bytes", ignoreCase = true) == true
                RemoteProbeResult(resolvedUrl, length, acceptRanges)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()

        if (headResult != null && headResult.contentLength > 0L) {
            return headResult
        }

        // Fallback: tiny GET Range 0-0 probe to detect range capability & total length
        return runCatching {
            val conn = openHttpConnection(resolvedUrl)
            conn.setRequestProperty("Range", "bytes=0-0")
            try {
                conn.connect()
                val finalUrl = conn.url?.toString() ?: resolvedUrl
                val contentRange = conn.getHeaderField("Content-Range")
                val rangeTotal = contentRange?.substringAfterLast('/')?.toLongOrNull() ?: -1L
                val accepts = conn.responseCode == HttpURLConnection.HTTP_PARTIAL ||
                    conn.getHeaderField("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
                val len = if (rangeTotal > 0L) rangeTotal else conn.contentLengthLong
                RemoteProbeResult(finalUrl, len, accepts)
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(RemoteProbeResult(resolvedUrl, -1L, false))
    }

    private fun openHttpConnection(url: String): HttpURLConnection {
        return (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 25_000
            setRequestProperty("User-Agent", "Mozilla/5.0 (Android TV; FoxTV) Gecko/136.0 Firefox/136.0")
            setRequestProperty("Accept-Encoding", "identity")
        }
    }

    private fun loadOrCreateChunks(
        metaFile: File,
        partFile: File,
        totalBytes: Long,
        partCount: Int,
    ): List<ChunkRange> {
        if (metaFile.exists() && partFile.exists() && partFile.length() == totalBytes) {
            val parsed = runCatching {
                metaFile.readLines()
                    .filter { it.isNotBlank() }
                    .mapIndexed { idx, line ->
                        val parts = line.split(":")
                        ChunkRange(
                            index = idx,
                            start = parts[0].toLong(),
                            end = parts[1].toLong(),
                            current = parts[2].toLong(),
                        )
                    }
            }.getOrNull()
            if (!parsed.isNullOrEmpty() && parsed.last().end == totalBytes - 1) {
                return parsed
            }
        }

        val chunkSize = totalBytes / partCount
        return List(partCount) { index ->
            val start = index * chunkSize
            val end = if (index == partCount - 1) totalBytes - 1 else (start + chunkSize - 1)
            ChunkRange(index = index, start = start, end = end, current = start)
        }
    }

    private fun saveChunks(metaFile: File, chunks: List<ChunkRange>) {
        runCatching {
            metaFile.writeText(chunks.joinToString("\n") { "${it.start}:${it.end}:${it.current}" })
        }
    }

    private fun exportToDestination(
        sourceFile: File,
        fileName: String,
        mimeType: String,
        customFolderTreeUri: String,
        organizeByCategory: Boolean,
    ): String? {
        if (customFolderTreeUri.isNotBlank()) {
            val safUri = runCatching { Uri.parse(customFolderTreeUri) }.getOrNull()?.let { treeUri ->
                DownloadDestinationHelper.exportToSafTree(
                    context = context,
                    treeUri = treeUri,
                    sourceFile = sourceFile,
                    fileName = fileName,
                    mimeType = mimeType,
                    organizeByCategory = organizeByCategory,
                )
            }
            if (!safUri.isNullOrBlank()) return safUri
        }
        return exportToPublicDownloads(
            sourceFile = sourceFile,
            fileName = fileName,
            mimeType = mimeType,
            organizeByCategory = organizeByCategory,
        )
    }

    private fun exportToPublicDownloads(
        sourceFile: File,
        fileName: String,
        mimeType: String,
        organizeByCategory: Boolean,
    ): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val category = DownloadDestinationHelper.classifyCategory(fileName, mimeType)
        val relativePath = if (organizeByCategory) {
            "${Environment.DIRECTORY_DOWNLOADS}/${DownloadDestinationHelper.BROWSER_ROOT_FOLDER}/${category.folderName}"
        } else {
            "${Environment.DIRECTORY_DOWNLOADS}/${DownloadDestinationHelper.BROWSER_ROOT_FOLDER}"
        }
        return runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType.ifBlank { "application/octet-stream" })
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { output ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(output)
                }
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri.toString()
        }.getOrNull()
    }

    private fun getDownloadsDir(
        category: DownloadCategory,
        organizeByCategory: Boolean,
    ): File {
        val extDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val baseDir = extDir ?: File(context.filesDir, "downloads")
        val browserDir = File(baseDir, DownloadDestinationHelper.BROWSER_ROOT_FOLDER)
        val targetDir = if (organizeByCategory) File(browserDir, category.folderName) else browserDir
        if (!targetDir.exists()) targetDir.mkdirs()
        return targetDir
    }

    private fun ensureUniqueFileName(dir: File, fileName: String): String {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return fileName
        val dot = fileName.lastIndexOf('.')
        val base = if (dot > 0) fileName.substring(0, dot) else fileName
        val ext = if (dot > 0) fileName.substring(dot) else ""
        var index = 1
        while (candidate.exists()) {
            candidate = File(dir, "$base ($index)$ext")
            index++
        }
        return candidate.name
    }

    companion object {
        const val ABDM_PACKAGE = "com.abdownloadmanager"
        private const val MIN_MULTIPART_BYTES = 512 * 1024L

        fun sanitizeFileName(raw: String): String {
            val cleaned = raw.trim()
                .replace(Regex("[\\\\/:*?\"<>|\\r\\n]"), "_")
                .trim('.')
            return cleaned.ifBlank { "download_${System.currentTimeMillis()}.bin" }.take(120)
        }

        fun guessFileNameFromUrl(url: String, contentDisposition: String? = null): String {
            if (!contentDisposition.isNullOrBlank()) {
                val utf8Match = Regex("filename\\*=UTF-8''([^;]+)", RegexOption.IGNORE_CASE)
                    .find(contentDisposition)?.groupValues?.getOrNull(1)
                if (!utf8Match.isNullOrBlank()) {
                    return sanitizeFileName(runCatching { URLDecoder.decode(utf8Match, "UTF-8") }.getOrDefault(utf8Match))
                }
                val plainMatch = Regex("filename=\"?([^\";]+)\"?", RegexOption.IGNORE_CASE)
                    .find(contentDisposition)?.groupValues?.getOrNull(1)
                if (!plainMatch.isNullOrBlank()) {
                    return sanitizeFileName(plainMatch)
                }
            }
            val segment = runCatching { Uri.parse(url).lastPathSegment }.getOrNull()
            return if (!segment.isNullOrBlank() && segment.contains('.')) {
                sanitizeFileName(segment)
            } else {
                "download_${System.currentTimeMillis()}.bin"
            }
        }

        fun guessMimeType(fileName: String): String {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                ?: "application/octet-stream"
        }

        fun formatBytes(bytes: Long): String {
            if (bytes < 0L) return "Unknown size"
            if (bytes < 1024L) return "$bytes B"
            val kb = bytes / 1024.0
            if (kb < 1024.0) return String.format("%.1f KB", kb)
            val mb = kb / 1024.0
            if (mb < 1024.0) return String.format("%.1f MB", mb)
            return String.format("%.2f GB", mb / 1024.0)
        }

        fun formatSpeed(bytesPerSec: Long): String {
            if (bytesPerSec <= 0L) return ""
            return "${formatBytes(bytesPerSec)}/s"
        }
    }
}
