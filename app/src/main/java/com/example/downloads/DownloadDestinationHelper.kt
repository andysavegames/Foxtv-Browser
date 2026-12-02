package com.example.downloads

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File
import java.net.URLDecoder

enum class DownloadCategory(val folderName: String) {
    VIDEO("Video"),
    AUDIO("Audio"),
    IMAGES("Images"),
    DOCUMENTS("Documents"),
    ARCHIVES("Archives"),
    APPS("Apps"),
    OTHER("Other"),
}

/**
 * Organizes downloads into `<Destination>/FoxTV/<Category>` (Video, Audio, Images,
 * Documents, Archives, Apps, Other) using Storage Access Framework (SAF) with zero
 * broad storage permissions, compatible with Android 9 TV through Android 16.
 */
object DownloadDestinationHelper {

    const val BROWSER_ROOT_FOLDER = "FoxTV"

    private val videoExtensions = setOf(
        "mp4", "mkv", "webm", "avi", "mov", "m4v", "flv", "ts", "m2ts", "3gp", "wmv", "mpg", "mpeg",
    )
    private val audioExtensions = setOf(
        "mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "wma", "mid", "midi", "amr",
    )
    private val imageExtensions = setOf(
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "heic", "heif", "avif", "ico", "tiff",
    )
    private val documentExtensions = setOf(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "rtf", "csv", "epub", "md", "odt", "ods", "odp",
    )
    private val archiveExtensions = setOf(
        "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "iso",
    )
    private val appExtensions = setOf(
        "apk", "xapk", "apks", "apkm", "aab", "xpi",
    )

    fun classifyCategory(fileName: String, mimeType: String): DownloadCategory {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val mime = mimeType.lowercase()
        return when {
            ext in videoExtensions || mime.startsWith("video/") -> DownloadCategory.VIDEO
            ext in audioExtensions || mime.startsWith("audio/") -> DownloadCategory.AUDIO
            ext in imageExtensions || mime.startsWith("image/") -> DownloadCategory.IMAGES
            ext in appExtensions || mime == "application/vnd.android.package-archive" -> DownloadCategory.APPS
            ext in archiveExtensions ||
                mime.contains("zip") ||
                mime.contains("rar") ||
                mime.contains("7z") ||
                mime.contains("tar") ||
                mime.contains("gzip") -> DownloadCategory.ARCHIVES
            ext in documentExtensions ||
                mime == "application/pdf" ||
                mime.startsWith("text/") ||
                mime.contains("document") ||
                mime.contains("spreadsheet") ||
                mime.contains("presentation") ||
                mime.contains("msword") -> DownloadCategory.DOCUMENTS
            else -> DownloadCategory.OTHER
        }
    }

    fun takePersistableFolderPermission(context: Context, treeUri: Uri): Boolean {
        return runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
            true
        }.getOrDefault(false)
    }

    /**
     * Ensures the `<ChosenFolder>/FoxTV` (and category subfolders if enabled) are created
     * immediately when the user picks a destination folder, verifying write access.
     */
    fun initializeDestinationFolders(
        context: Context,
        treeUri: Uri,
        organizeByCategory: Boolean,
    ): Boolean {
        return runCatching {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val browserDirId = resolveBrowserRootDirId(context, treeUri, rootDocId) ?: return false
            if (organizeByCategory) {
                DownloadCategory.entries.forEach { category ->
                    findOrCreateDirectory(context, treeUri, browserDirId, category.folderName)
                }
            }
            true
        }.getOrDefault(false)
    }

    /**
     * Copies a completed download into `<treeUri>/FoxTV/<Category>/<fileName>` (or `<treeUri>/FoxTV/<fileName>`
     * when category organization is disabled) and returns the created SAF document URI string.
     */
    fun exportToSafTree(
        context: Context,
        treeUri: Uri,
        sourceFile: File,
        fileName: String,
        mimeType: String,
        organizeByCategory: Boolean,
    ): String? {
        return runCatching {
            val resolver = context.contentResolver
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val browserDirId = resolveBrowserRootDirId(context, treeUri, rootDocId) ?: return null

            val targetDirId = if (organizeByCategory) {
                val category = classifyCategory(fileName, mimeType)
                findOrCreateDirectory(context, treeUri, browserDirId, category.folderName) ?: browserDirId
            } else {
                browserDirId
            }

            val existingNames = listChildNames(context, treeUri, targetDirId)
            val uniqueName = makeUniqueName(fileName, existingNames)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, targetDirId)
            val resolvedMime = mimeType.ifBlank { "application/octet-stream" }

            val createdDocUri = DocumentsContract.createDocument(
                resolver,
                parentDocUri,
                resolvedMime,
                uniqueName,
            ) ?: return null

            val copied = resolver.openOutputStream(createdDocUri)?.use { output ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(output)
                }
                true
            } ?: false

            if (copied) createdDocUri.toString() else {
                runCatching { DocumentsContract.deleteDocument(resolver, createdDocUri) }
                null
            }
        }.getOrNull()
    }

    fun deleteSafOrMediaUri(context: Context, uriString: String) {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        runCatching {
            if (DocumentsContract.isDocumentUri(context, uri)) {
                DocumentsContract.deleteDocument(context.contentResolver, uri)
            } else {
                context.contentResolver.delete(uri, null, null)
            }
        }
    }

    /**
     * Produces a concise, readable folder label from a SAF tree URI, e.g.:
     * `primary:Download/TV` -> `Internal Storage / Download / TV`
     * `1234-5678:Movies` -> `External Storage / Movies`
     */
    fun formatTreeUriLabel(treeUri: Uri): String {
        val rawDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }
            .getOrNull()
            ?: runCatching { URLDecoder.decode(treeUri.lastPathSegment.orEmpty(), "UTF-8") }.getOrNull()
            ?: return "Custom Folder"

        val parts = rawDocId.split(":", limit = 2)
        val volume = parts.getOrNull(0).orEmpty()
        val relativePath = parts.getOrNull(1).orEmpty().trim('/')

        val volumeLabel = when {
            volume.equals("primary", ignoreCase = true) -> "Internal Storage"
            volume.equals("home", ignoreCase = true) -> "Documents"
            volume.isBlank() -> "Storage"
            else -> "External ($volume)"
        }

        if (relativePath.isBlank()) return volumeLabel
        val cleanSegments = relativePath.split('/').filter { it.isNotBlank() }.joinToString(" / ")
        return "$volumeLabel / $cleanSegments"
    }

    /**
     * Builds the full preview path displayed in Settings so users immediately see
     * where `<BrowserName>/<Category>` folders live.
     */
    fun formatDestinationPreview(
        customFolderLabel: String,
        organizeByCategory: Boolean,
    ): String {
        val base = customFolderLabel.ifBlank { "Downloads" }
        val alreadyEndsWithBrowser = base.trimEnd('/', ' ')
            .substringAfterLast('/')
            .trim()
            .equals(BROWSER_ROOT_FOLDER, ignoreCase = true)
        val withBrowser = if (alreadyEndsWithBrowser) base else "$base / $BROWSER_ROOT_FOLDER"
        return if (organizeByCategory) "$withBrowser / <Category>" else withBrowser
    }

    private fun resolveBrowserRootDirId(
        context: Context,
        treeUri: Uri,
        rootDocId: String,
    ): String? {
        val rootName = queryDisplayName(context, treeUri, rootDocId)
        if (rootName.equals(BROWSER_ROOT_FOLDER, ignoreCase = true)) {
            return rootDocId
        }
        return findOrCreateDirectory(context, treeUri, rootDocId, BROWSER_ROOT_FOLDER)
    }

    private fun queryDisplayName(
        context: Context,
        treeUri: Uri,
        docId: String,
    ): String? {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        return runCatching {
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    private fun findOrCreateDirectory(
        context: Context,
        treeUri: Uri,
        parentDocId: String,
        folderName: String,
    ): String? {
        val resolver = context.contentResolver
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        runCatching {
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val childId = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    val mime = cursor.getString(2) ?: ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR &&
                        name.equals(folderName, ignoreCase = true)
                    ) {
                        return childId
                    }
                }
            }
        }

        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
        val createdUri = runCatching {
            DocumentsContract.createDocument(
                resolver,
                parentUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                folderName,
            )
        }.getOrNull() ?: return null

        return runCatching { DocumentsContract.getDocumentId(createdUri) }.getOrNull()
    }

    private fun listChildNames(
        context: Context,
        treeUri: Uri,
        parentDocId: String,
    ): Set<String> {
        val names = mutableSetOf<String>()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        runCatching {
            context.contentResolver.query(
                childrenUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    cursor.getString(0)?.lowercase()?.let { names.add(it) }
                }
            }
        }
        return names
    }

    private fun makeUniqueName(fileName: String, existingLowerNames: Set<String>): String {
        if (fileName.lowercase() !in existingLowerNames) return fileName
        val dot = fileName.lastIndexOf('.')
        val base = if (dot > 0) fileName.substring(0, dot) else fileName
        val ext = if (dot > 0) fileName.substring(dot) else ""
        var index = 1
        var candidate = "$base ($index)$ext"
        while (candidate.lowercase() in existingLowerNames) {
            index++
            candidate = "$base ($index)$ext"
        }
        return candidate
    }
}
