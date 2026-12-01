package com.example.gecko

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController

/**
 * Manages real Firefox WebExtensions via GeckoView's WebExtensionController:
 * auto-installing uBlock Origin on first launch, one-click featured add-ons,
 * custom AMO/.xpi URL installs, TV permission prompts, and extension lifecycle controls.
 */
class GeckoExtensionManager(
    private val runtime: GeckoRuntime,
) {
    private val controller: WebExtensionController
        get() = runtime.webExtensionController

    private val rawExtensions = mutableMapOf<String, WebExtension>()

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
                val uiItems = resolved.map { it.toUiModel() }.sortedBy { it.name.lowercase() }
                _extensions.value = uiItems
                onLoaded?.invoke(uiItems)
            },
            { error ->
                _errorMessage.value = error?.message ?: "Unable to read installed extensions"
            },
        )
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
            isBuiltIn = isBuiltIn,
        )
    }
}
