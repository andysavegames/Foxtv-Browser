package com.example.gecko

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

/**
 * Manages real Firefox WebExtensions via GeckoView's WebExtensionController:
 * auto-installing uBlock Origin on first launch, one-click featured add-ons,
 * local file/folder extension installs via Android File Manager, TV permission prompts,
 * and extension lifecycle controls.
 */
class GeckoExtensionManager(
    private val appContext: Context,
    private val runtime: GeckoRuntime,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val controller: WebExtensionController
        get() = runtime.webExtensionController

    private val rawExtensions = mutableMapOf<String, WebExtension>()
    private val localCustomExtensionIds = mutableSetOf<String>()

    private val _extensions = MutableStateFlow<List<InstalledExtensionUi>>(emptyList())
    val extensions: StateFlow<List<InstalledExtensionUi>> = _extensions.asStateFlow()

    private val _installingKeys = MutableStateFlow<Set<String>>(emptySet())
    val installingKeys: StateFlow<Set<String>> = _installingKeys.asStateFlow()

    private val _pendingPrompt = MutableStateFlow<ExtensionInstallPrompt?>(null)
    val pendingPrompt: StateFlow<ExtensionInstallPrompt?> = _pendingPrompt.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    @Volatile
    private var autoApproveFirstLaunchUblock: Boolean = false

    @Volatile
    private var autoInstallStarted: Boolean = false

    init {
        attachPromptDelegate()
        refreshInstalledExtensions()
    }

    private fun attachPromptDelegate() {
        controller.promptDelegate = object : WebExtensionController.PromptDelegate {
            override fun onInstallPromptRequest(
                extension: WebExtension,
                permissions: Array<out String>,
                origins: Array<out String>,
            ): GeckoResult<WebExtension.PermissionPromptResponse> {
                val safeName = extension.metaData.name?.takeIf { it.isNotBlank() } ?: extension.id
                val isUblock = extension.id.equals(ExtensionCatalog.UBLOCK_ORIGIN_ID, ignoreCase = true) ||
                    safeName.contains("uBlock", ignoreCase = true)

                if (autoApproveFirstLaunchUblock && isUblock) {
                    autoApproveFirstLaunchUblock = false
                    return GeckoResult.fromValue(
                        WebExtension.PermissionPromptResponse(
                            /* isPermissionsGranted = */ true,
                            /* isPrivateModeGranted = */ true,
                        )
                    )
                }

                val pendingResult = GeckoResult<WebExtension.PermissionPromptResponse>()
                _pendingPrompt.value = ExtensionInstallPrompt(
                    extensionId = extension.id,
                    name = safeName,
                    version = extension.metaData.version.orEmpty(),
                    permissions = permissions.toList(),
                    origins = origins.toList(),
                    onRespond = { allow, allowPrivate ->
                        _pendingPrompt.value = null
                        pendingResult.complete(
                            WebExtension.PermissionPromptResponse(
                                /* isPermissionsGranted = */ allow,
                                /* isPrivateModeGranted = */ allow && allowPrivate,
                            )
                        )
                    },
                )
                return pendingResult
            }
        }
    }

    fun refreshInstalledExtensions(onLoaded: ((List<InstalledExtensionUi>) -> Unit)? = null) {
        controller.list().accept(
            { list ->
                val resolved = list.orEmpty().distinctBy { it.id }
                rawExtensions.clear()
                resolved.forEach { ext -> rawExtensions[ext.id] = ext }
                val uiItems = resolved
                    .map { it.toUiModel() }
                    .sortedWith(
                        compareByDescending<InstalledExtensionUi> {
                            it.id.equals(ExtensionCatalog.FAST_ADBLOCK_ID, ignoreCase = true)
                        }.thenBy { it.name.lowercase() }
                    )
                _extensions.value = uiItems
                onLoaded?.invoke(uiItems)
            },
            { error ->
                _errorMessage.value = error?.message ?: "Unable to read installed extensions"
            },
        )
    }

    /**
     * Installs (if needed) and enables/disables FoxTV's bundled zero-JS Manifest V3
     * declarativeNetRequest ad blocker, and synchronizes Gecko's native Strict Anti-Tracking level.
     */
    fun syncFastAdBlocker(
        enabled: Boolean,
        onCompleted: ((Boolean) -> Unit)? = null,
    ) {
        GeckoRuntimeHolder.updateAntiTrackingStrength(runtime, strict = enabled)
        if (enabled) {
            controller.ensureBuiltIn(
                ExtensionCatalog.FAST_ADBLOCK_ASSET_URI,
                ExtensionCatalog.FAST_ADBLOCK_ID,
            ).accept(
                { ext ->
                    if (ext == null) {
                        refreshInstalledExtensions()
                        onCompleted?.invoke(false)
                        return@accept
                    }
                    rawExtensions[ext.id] = ext
                    val enableResult = if (ext.metaData.enabled) {
                        GeckoResult.fromValue(ext)
                    } else {
                        controller.enable(ext, WebExtensionController.EnableSource.USER)
                    }
                    enableResult.accept(
                        { enabledExt ->
                            val target = enabledExt ?: ext
                            if (!target.metaData.allowedInPrivateBrowsing) {
                                controller.setAllowedInPrivateBrowsing(target, true).accept(
                                    {
                                        refreshInstalledExtensions()
                                        onCompleted?.invoke(true)
                                    },
                                    {
                                        refreshInstalledExtensions()
                                        onCompleted?.invoke(true)
                                    },
                                )
                            } else {
                                refreshInstalledExtensions()
                                onCompleted?.invoke(true)
                            }
                        },
                        {
                            refreshInstalledExtensions()
                            onCompleted?.invoke(false)
                        },
                    )
                },
                {
                    refreshInstalledExtensions()
                    onCompleted?.invoke(false)
                },
            )
        } else {
            val existing = rawExtensions.entries.firstOrNull {
                it.key.equals(ExtensionCatalog.FAST_ADBLOCK_ID, ignoreCase = true)
            }?.value
            if (existing != null) {
                controller.disable(existing, WebExtensionController.EnableSource.USER).accept(
                    {
                        refreshInstalledExtensions()
                        onCompleted?.invoke(true)
                    },
                    {
                        refreshInstalledExtensions()
                        onCompleted?.invoke(false)
                    },
                )
            } else {
                onCompleted?.invoke(true)
            }
        }
    }

    /**
     * Automatically installs uBlock Origin on first launch (unless already installed or
     * previously installed and later uninstalled by the user).
     */
    fun autoInstallUblockIfNeeded(
        alreadyCompleted: Boolean,
        onCompleted: () -> Unit,
        onStatus: (String) -> Unit,
    ) {
        if (autoInstallStarted) return
        autoInstallStarted = true

        refreshInstalledExtensions { installed ->
            val existingUblock = installed.firstOrNull {
                it.id.equals(ExtensionCatalog.UBLOCK_ORIGIN_ID, ignoreCase = true)
            }
            if (existingUblock != null) {
                onCompleted()
                return@refreshInstalledExtensions
            }
            if (alreadyCompleted) {
                return@refreshInstalledExtensions
            }

            autoApproveFirstLaunchUblock = true
            _installingKeys.update { it + ExtensionCatalog.UBLOCK_ORIGIN_ID }
            onStatus("Installing uBlock Origin…")

            controller.install(ExtensionCatalog.UBLOCK_ORIGIN_XPI_URL).accept(
                { ext ->
                    autoApproveFirstLaunchUblock = false
                    _installingKeys.update { it - ExtensionCatalog.UBLOCK_ORIGIN_ID }
                    if (ext != null) {
                        if (ext.metaData.allowedInPrivateBrowsing) {
                            refreshInstalledExtensions()
                        } else {
                            controller.setAllowedInPrivateBrowsing(ext, true).accept(
                                { refreshInstalledExtensions() },
                                { refreshInstalledExtensions() },
                            )
                        }
                        onCompleted()
                        onStatus("uBlock Origin active")
                    }
                },
                { err ->
                    autoApproveFirstLaunchUblock = false
                    autoInstallStarted = false
                    _installingKeys.update { it - ExtensionCatalog.UBLOCK_ORIGIN_ID }
                    _errorMessage.value =
                        "uBlock Origin auto-install deferred: ${err?.message ?: "check internet connection"}"
                },
            )
        }
    }

    fun installExtension(
        rawInput: String,
        trackingKey: String,
        onSuccess: (String) -> Unit,
        onFailure: (String) -> Unit,
    ) {
        val resolvedUrl = ExtensionCatalog.normalizeInstallUrl(rawInput)
        if (resolvedUrl == null) {
            val msg = "Enter a valid AMO add-on slug, Mozilla Add-ons URL, or .xpi link"
            _errorMessage.value = msg
            onFailure(msg)
            return
        }

        _errorMessage.value = null
        _installingKeys.update { it + trackingKey }

        controller.install(resolvedUrl).accept(
            { ext ->
                _installingKeys.update { it - trackingKey }
                if (ext != null) {
                    refreshInstalledExtensions()
                    val name = ext.metaData.name?.takeIf { it.isNotBlank() } ?: "Extension"
                    onSuccess("$name installed")
                } else {
                    val msg = "Extension installation returned empty result"
                    _errorMessage.value = msg
                    onFailure(msg)
                }
            },
            { error ->
                _installingKeys.update { it - trackingKey }
                val message = error?.message ?: "Installation cancelled or failed"
                _errorMessage.value = message
                onFailure(message)
            },
        )
    }

    /**
     * Installs a custom Firefox extension (.xpi or .zip archive) chosen via Android's File Manager.
     * Tries standard signed .xpi installation first, and falls back to unpacking unsigned archives
     * into app-private storage for unpacked WebExtension loading.
     */
    fun installFromLocalFile(
        uri: Uri,
        onSuccess: (String) -> Unit,
        onFailure: (String) -> Unit,
    ) {
        val trackingKey = CUSTOM_INSTALL_KEY
        _errorMessage.value = null
        _installingKeys.update { it + trackingKey }

        scope.launch {
            val baseDir = File(appContext.filesDir, "custom_extensions").apply { mkdirs() }
            val timestamp = System.currentTimeMillis()
            val copiedFile = File(baseDir, "ext_$timestamp.xpi")

            val copyResult = runCatching {
                val stream = appContext.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Cannot read selected file")
                stream.use { input ->
                    FileOutputStream(copiedFile).use { output ->
                        val copiedBytes = input.copyTo(output)
                        if (copiedBytes <= 0L) {
                            throw IllegalStateException("Selected extension file is empty")
                        }
                    }
                }
                copiedFile
            }

            if (copyResult.isFailure) {
                copiedFile.delete()
                val msg = copyResult.exceptionOrNull()?.message ?: "Could not read extension file"
                withContext(Dispatchers.Main) {
                    _installingKeys.update { it - trackingKey }
                    _errorMessage.value = msg
                    onFailure(msg)
                }
                return@launch
            }

            withContext(Dispatchers.Main) {
                controller.install(Uri.fromFile(copiedFile).toString()).accept(
                    { ext ->
                        _installingKeys.update { it - trackingKey }
                        if (ext != null) {
                            refreshInstalledExtensions()
                            val name = ext.metaData.name?.takeIf { it.isNotBlank() } ?: "Extension"
                            onSuccess("$name installed")
                        } else {
                            val msg = "Extension installation returned empty result"
                            _errorMessage.value = msg
                            onFailure(msg)
                        }
                    },
                    { primaryError ->
                        // Fallback for unsigned developer .zip/.xpi packages: unpack and load folder
                        scope.launch {
                            val unpackedDir = File(baseDir, "unpacked_$timestamp")
                            val manifestRoot = runCatching {
                                unzipSafely(copiedFile, unpackedDir)
                                findManifestDirectory(unpackedDir)
                            }.getOrNull()

                            withContext(Dispatchers.Main) {
                                if (manifestRoot != null) {
                                    installUnpackedDirectory(
                                        directory = manifestRoot,
                                        trackingKey = trackingKey,
                                        onSuccess = onSuccess,
                                        onFailure = { fallbackErr ->
                                            val msg = primaryError?.message ?: fallbackErr
                                            _errorMessage.value = msg
                                            onFailure(msg)
                                        },
                                    )
                                } else {
                                    unpackedDir.deleteRecursively()
                                    _installingKeys.update { it - trackingKey }
                                    val msg = primaryError?.message
                                        ?: "Invalid extension package (select a valid .xpi or .zip with manifest.json)"
                                    _errorMessage.value = msg
                                    onFailure(msg)
                                }
                            }
                        }
                    },
                )
            }
        }
    }

    /**
     * Installs an unpacked extension folder (or folder containing an .xpi) chosen via
     * Android's File Manager folder picker (SAF OpenDocumentTree).
     */
    fun installFromLocalFolder(
        treeUri: Uri,
        onSuccess: (String) -> Unit,
        onFailure: (String) -> Unit,
    ) {
        val trackingKey = CUSTOM_INSTALL_KEY
        _errorMessage.value = null
        _installingKeys.update { it + trackingKey }

        scope.launch {
            val baseDir = File(appContext.filesDir, "custom_extensions").apply { mkdirs() }
            val destDir = File(baseDir, "folder_${System.currentTimeMillis()}").apply { mkdirs() }

            val copyResult = runCatching {
                val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
                var filesCopied = 0
                copyDocumentTreeRecursive(
                    treeUri = treeUri,
                    parentDocId = rootDocId,
                    destDir = destDir,
                    onFileCopied = { filesCopied++ },
                )
                filesCopied
            }

            if (copyResult.isFailure || (copyResult.getOrNull() ?: 0) == 0) {
                destDir.deleteRecursively()
                val msg = copyResult.exceptionOrNull()?.message
                    ?: "Selected folder is empty or could not be read"
                withContext(Dispatchers.Main) {
                    _installingKeys.update { it - trackingKey }
                    _errorMessage.value = msg
                    onFailure(msg)
                }
                return@launch
            }

            val manifestDir = findManifestDirectory(destDir)
            val xpiFile = if (manifestDir == null) {
                destDir.walkTopDown().maxDepth(2).firstOrNull {
                    it.isFile && it.name.endsWith(".xpi", ignoreCase = true)
                }
            } else {
                null
            }

            withContext(Dispatchers.Main) {
                when {
                    manifestDir != null -> {
                        installUnpackedDirectory(
                            directory = manifestDir,
                            trackingKey = trackingKey,
                            onSuccess = onSuccess,
                            onFailure = onFailure,
                        )
                    }
                    xpiFile != null -> {
                        controller.install(Uri.fromFile(xpiFile).toString()).accept(
                            { ext ->
                                _installingKeys.update { it - trackingKey }
                                if (ext != null) {
                                    refreshInstalledExtensions()
                                    val name = ext.metaData.name?.takeIf { it.isNotBlank() } ?: "Extension"
                                    onSuccess("$name installed")
                                } else {
                                    val msg = "Extension installation returned empty result"
                                    _errorMessage.value = msg
                                    onFailure(msg)
                                }
                            },
                            { err ->
                                _installingKeys.update { it - trackingKey }
                                val msg = err?.message ?: "Failed to install .xpi from folder"
                                _errorMessage.value = msg
                                onFailure(msg)
                            },
                        )
                    }
                    else -> {
                        destDir.deleteRecursively()
                        _installingKeys.update { it - trackingKey }
                        val msg = "Folder must contain manifest.json or an .xpi extension file"
                        _errorMessage.value = msg
                        onFailure(msg)
                    }
                }
            }
        }
    }

    private fun installUnpackedDirectory(
        directory: File,
        trackingKey: String,
        onSuccess: (String) -> Unit,
        onFailure: (String) -> Unit,
    ) {
        val folderUri = Uri.fromFile(directory).toString().trimEnd('/') + "/"
        controller.installBuiltIn(folderUri).accept(
            { ext ->
                _installingKeys.update { it - trackingKey }
                if (ext != null) {
                    localCustomExtensionIds.add(ext.id)
                    refreshInstalledExtensions()
                    val name = ext.metaData.name?.takeIf { it.isNotBlank() } ?: "Custom Extension"
                    onSuccess("$name installed")
                } else {
                    val msg = "Unpacked extension could not be loaded"
                    _errorMessage.value = msg
                    onFailure(msg)
                }
            },
            { err ->
                _installingKeys.update { it - trackingKey }
                val msg = err?.message ?: "Could not load unpacked extension (check manifest.json)"
                _errorMessage.value = msg
                onFailure(msg)
            },
        )
    }

    private fun unzipSafely(zipFile: File, destDir: File) {
        destDir.mkdirs()
        val canonicalRoot = destDir.canonicalPath + File.separator
        ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            var count = 0
            while (entry != null && count < MAX_LOCAL_FILES) {
                val outFile = File(destDir, entry.name)
                if (!outFile.canonicalPath.startsWith(canonicalRoot)) {
                    throw SecurityException("Invalid archive path: ${entry.name}")
                }
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { fos ->
                        zis.copyTo(fos)
                    }
                    count++
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    private fun copyDocumentTreeRecursive(
        treeUri: Uri,
        parentDocId: String,
        destDir: File,
        depth: Int = 0,
        onFileCopied: () -> Unit,
    ) {
        if (depth > 8) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        appContext.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)

            while (cursor.moveToNext()) {
                val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                val rawName = if (nameIdx >= 0) cursor.getString(nameIdx) else continue
                val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else ""
                val safeName = rawName.replace("/", "_").replace("\\", "_")
                if (safeName == "." || safeName == "..") continue

                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    val subDir = File(destDir, safeName).apply { mkdirs() }
                    copyDocumentTreeRecursive(treeUri, docId, subDir, depth + 1, onFileCopied)
                } else {
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    val outFile = File(destDir, safeName)
                    appContext.contentResolver.openInputStream(docUri)?.use { input ->
                        FileOutputStream(outFile).use { output ->
                            input.copyTo(output)
                        }
                        onFileCopied()
                    }
                }
            }
        }
    }

    private fun findManifestDirectory(rootDir: File): File? {
        if (File(rootDir, "manifest.json").isFile) return rootDir
        val subDirs = rootDir.listFiles()?.filter { it.isDirectory }.orEmpty()
        for (sub in subDirs) {
            if (File(sub, "manifest.json").isFile) return sub
        }
        return null
    }

    fun setExtensionEnabled(
        extensionId: String,
        enabled: Boolean,
        onResult: (String) -> Unit,
    ) {
        val ext = rawExtensions[extensionId] ?: return
        val result = if (enabled) {
            controller.enable(ext, WebExtensionController.EnableSource.USER)
        } else {
            controller.disable(ext, WebExtensionController.EnableSource.USER)
        }
        result.accept(
            {
                refreshInstalledExtensions()
                val label = ext.metaData.name?.takeIf { it.isNotBlank() } ?: extensionId
                onResult(if (enabled) "$label enabled" else "$label paused")
            },
            { error ->
                _errorMessage.value = error?.message ?: "Could not update extension state"
            },
        )
    }

    fun setAllowedInPrivate(
        extensionId: String,
        allowed: Boolean,
        onResult: (String) -> Unit,
    ) {
        val ext = rawExtensions[extensionId] ?: return
        controller.setAllowedInPrivateBrowsing(ext, allowed).accept(
            {
                refreshInstalledExtensions()
                val label = ext.metaData.name?.takeIf { it.isNotBlank() } ?: extensionId
                onResult(
                    if (allowed) "$label enabled in Private Tabs"
                    else "$label disabled in Private Tabs"
                )
            },
            { error ->
                _errorMessage.value = error?.message ?: "Could not update private mode access"
            },
        )
    }

    fun uninstallExtension(
        extensionId: String,
        onResult: (String) -> Unit,
    ) {
        val ext = rawExtensions[extensionId] ?: return
        val label = ext.metaData.name?.takeIf { it.isNotBlank() } ?: extensionId
        controller.uninstall(ext).accept(
            {
                refreshInstalledExtensions()
                onResult("$label uninstalled")
            },
            { error ->
                _errorMessage.value = error?.message ?: "Could not uninstall $label"
            },
        )
    }

    fun clearError() {
        _errorMessage.value = null
    }

    private fun WebExtension.toUiModel(): InstalledExtensionUi {
        val meta = metaData
        return InstalledExtensionUi(
            id = id,
            name = meta.name?.takeIf { it.isNotBlank() } ?: id,
            version = meta.version.orEmpty(),
            description = meta.description.orEmpty(),
            enabled = meta.enabled,
            allowedInPrivateBrowsing = meta.allowedInPrivateBrowsing,
            optionsPageUrl = meta.optionsPageUrl,
            isBuiltIn = (isBuiltIn && id !in localCustomExtensionIds) ||
                id.equals(ExtensionCatalog.FAST_ADBLOCK_ID, ignoreCase = true),
        )
    }

    companion object {
        const val CUSTOM_INSTALL_KEY = "custom_install"
        private const val MAX_LOCAL_FILES = 1200
    }
}
