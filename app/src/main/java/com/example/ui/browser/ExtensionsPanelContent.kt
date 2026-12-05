package com.example.ui.browser

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.gecko.ExtensionCatalog
import com.example.gecko.FeaturedExtension
import com.example.gecko.GeckoExtensionManager
import com.example.gecko.InstalledExtensionUi
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.tv.TvActionPill
import com.example.ui.tv.TvFocusableSurface
import com.example.ui.tv.TvIconButton

private enum class ExtensionsGroup {
    INSTALLED,
    FEATURED,
    CUSTOM,
}

@Composable
fun ExtensionsPanelContent(
    installedExtensions: List<InstalledExtensionUi>,
    installingKeys: Set<String>,
    extensionError: String?,
    isLowRamMode: Boolean,
    fastAdBlockEnabled: Boolean,
    onInstallFeatured: (FeaturedExtension) -> Unit,
    onInstallExtensionFile: (Uri) -> Unit,
    onInstallExtensionFolder: (Uri) -> Unit,
    onToggleEnabled: (extensionId: String, enabled: Boolean) -> Unit,
    onTogglePrivate: (extensionId: String, allowed: Boolean) -> Unit,
    onOpenOptions: (InstalledExtensionUi) -> Unit,
    onUninstall: (extensionId: String) -> Unit,
    onSwitchToFastAdBlock: () -> Unit,
    onOpenWebStore: () -> Unit,
    onDismissError: () -> Unit,
) {
    val isCustomInstalling = GeckoExtensionManager.CUSTOM_INSTALL_KEY in installingKeys
    var expandedGroup by remember { mutableStateOf<ExtensionsGroup?>(null) }

    fun toggleGroup(group: ExtensionsGroup) {
        expandedGroup = if (expandedGroup == group) null else group
    }

    val isUblockActive = installedExtensions.any {
        it.id.equals(ExtensionCatalog.UBLOCK_ORIGIN_ID, ignoreCase = true) && it.enabled
    }

    val activeInstalledCount = installedExtensions.count { it.enabled }
    val installedSummary = if (installedExtensions.isEmpty()) {
        if (fastAdBlockEnabled) "Fast TV Ad-Blocker ON" else stringResource(R.string.extensions_empty_title)
    } else {
        "${installedExtensions.size} installed • $activeInstalledCount active"
    }

    val installedFeaturedCount = ExtensionCatalog.featured.count { featured ->
        installedExtensions.any { it.id.equals(featured.id, ignoreCase = true) }
    }
    val featuredSummary = "${ExtensionCatalog.featured.size} TV add-ons • $installedFeaturedCount installed"

    val customSummary = if (isCustomInstalling) {
        stringResource(R.string.extensions_installing)
    } else {
        "From .xpi / .zip file or folder"
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onInstallExtensionFile(uri)
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            onInstallExtensionFolder(treeUri)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("extensions_panel_list"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Error Banner (if install failed or offline)
        if (!extensionError.isNullOrBlank()) {
            item(key = "extensions_error_banner") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CrimsonAlert.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = extensionError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        TvIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Dismiss error",
                            onClick = onDismissError,
                            size = 36.dp,
                            focusColor = CrimsonAlert,
                        )
                    }
                }
            }
        }

        // Low-RAM 2GB TV Speed Tip when heavy uBlock Origin is currently enabled
        if (isLowRamMode && isUblockActive) {
            item(key = "extensions_low_ram_speed_tip") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SolarAmber.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("extensions_low_ram_speed_tip"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = SolarAmber,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.extensions_low_ram_tip_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = SolarAmber,
                            )
                        }
                        Text(
                            text = stringResource(R.string.extensions_low_ram_tip_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        TvActionPill(
                            label = stringResource(R.string.extensions_switch_fast_mode),
                            icon = Icons.Rounded.Bolt,
                            selected = true,
                            focusColor = EmberOrange,
                            onClick = onSwitchToFastAdBlock,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("switch_to_fast_adblock_btn"),
                        )
                    }
                }
            }
        }

        // 1. Installed Extensions Group (Top)
        item(key = "extensions_group_installed") {
            SettingsDropdownGroup(
                title = "${stringResource(R.string.extensions_installed_section)} (${installedExtensions.size})",
                summary = installedSummary,
                icon = Icons.Rounded.Extension,
                accentColor = EmeraldSafe,
                expanded = expandedGroup == ExtensionsGroup.INSTALLED,
                onToggle = { toggleGroup(ExtensionsGroup.INSTALLED) },
                testTag = "extensions_group_installed",
            ) {
                if (installedExtensions.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Extension,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(30.dp),
                        )
                        Text(
                            text = stringResource(R.string.extensions_empty_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.extensions_empty_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    }
                } else {
                    installedExtensions.forEach { extension ->
                        InstalledExtensionCard(
                            extension = extension,
                            onToggleEnabled = { onToggleEnabled(extension.id, !extension.enabled) },
                            onTogglePrivate = {
                                onTogglePrivate(extension.id, !extension.allowedInPrivateBrowsing)
                            },
                            onOpenOptions = { onOpenOptions(extension) },
                            onUninstall = { onUninstall(extension.id) },
                        )
                    }
                }
            }
        }

        // 2. Featured One-Click TV Add-ons Group (Middle)
        item(key = "extensions_group_featured") {
            SettingsDropdownGroup(
                title = stringResource(R.string.extensions_featured_section),
                summary = featuredSummary,
                icon = Icons.Rounded.Shield,
                accentColor = EmberOrange,
                expanded = expandedGroup == ExtensionsGroup.FEATURED,
                onToggle = { toggleGroup(ExtensionsGroup.FEATURED) },
                testTag = "extensions_group_featured",
            ) {
                ExtensionCatalog.featured.forEach { featured ->
                    val installed = installedExtensions.any { it.id.equals(featured.id, ignoreCase = true) }
                    val installing = featured.id in installingKeys
                    val showLowRamHint = isLowRamMode && featured.slug == "ublock-origin"
                    FeaturedExtensionCard(
                        featured = featured,
                        isInstalled = installed,
                        isInstalling = installing,
                        showLowRamHint = showLowRamHint,
                        onInstall = { onInstallFeatured(featured) },
                    )
                }
            }
        }

        // 3. Open Firefox Add-ons Web Store (Direct 1-Click)
        item(key = "extensions_open_firefox_store") {
            TvFocusableSurface(
                onClick = onOpenWebStore,
                shape = RoundedCornerShape(16.dp),
                containerColor = ElevatedSlate.copy(alpha = 0.9f),
                focusedContainerColor = EmberOrange.copy(alpha = 0.22f),
                focusBorderColor = EmberOrange,
                focusedScale = 1.02f,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("extensions_open_web_store_button"),
            ) { isFocused ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(EmberOrange.copy(alpha = 0.16f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = if (isFocused) Color.White else EmberOrange,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.extensions_open_web_store),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isFocused) Color.White else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.extensions_open_web_store_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isFocused) Color.White.copy(alpha = 0.82f) else TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = if (isFocused) Color.White else TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // 4. Install Custom Extension via Android File Manager Group (Last)
        item(key = "extensions_group_custom") {
            SettingsDropdownGroup(
                title = stringResource(R.string.extensions_local_section),
                summary = customSummary,
                icon = Icons.Rounded.FolderOpen,
                accentColor = AuroraViolet,
                expanded = expandedGroup == ExtensionsGroup.CUSTOM,
                onToggle = { toggleGroup(ExtensionsGroup.CUSTOM) },
                testTag = "extensions_group_custom",
            ) {
                Text(
                    text = stringResource(R.string.extensions_local_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )

                if (isCustomInstalling) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp,
                            color = EmberOrange,
                        )
                        Text(
                            text = stringResource(R.string.extensions_installing),
                            style = MaterialTheme.typography.labelLarge,
                            color = EmberOrange,
                        )
                    }
                } else {
                    TvActionPill(
                        label = stringResource(R.string.extensions_pick_file),
                        icon = Icons.Rounded.InsertDriveFile,
                        selected = true,
                        focusColor = EmberOrange,
                        onClick = {
                            runCatching { filePickerLauncher.launch(arrayOf("*/*")) }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_extension_pick_file_button"),
                    )
                    TvActionPill(
                        label = stringResource(R.string.extensions_pick_folder),
                        icon = Icons.Rounded.FolderOpen,
                        focusColor = AuroraViolet,
                        onClick = {
                            runCatching { folderPickerLauncher.launch(null) }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_extension_pick_folder_button"),
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedExtensionCard(
    featured: FeaturedExtension,
    isInstalled: Boolean,
    isInstalling: Boolean,
    showLowRamHint: Boolean,
    onInstall: () -> Unit,
) {
    val accent = Color(featured.accentColorArgb)

    TvFocusableSurface(
        onClick = { if (!isInstalled && !isInstalling) onInstall() },
        enabled = !isInstalling,
        selected = isInstalled,
        shape = RoundedCornerShape(16.dp),
        focusBorderColor = if (isInstalled) EmeraldSafe else EmberOrange,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("featured_extension_${featured.slug}"),
    ) { _ ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(accent.copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (featured.slug == "ublock-origin") {
                        Icons.Rounded.Shield
                    } else {
                        Icons.Rounded.Extension
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = featured.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = featured.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showLowRamHint) {
                    Text(
                        text = stringResource(R.string.extensions_heavy_low_ram_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = SolarAmber,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            when {
                isInstalling -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = EmberOrange,
                    )
                }
                isInstalled -> {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = EmeraldSafe.copy(alpha = 0.16f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldSafe,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = stringResource(R.string.extensions_installed_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSafe,
                            )
                        }
                    }
                }
                else -> {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = EmberOrange.copy(alpha = 0.2f),
                    ) {
                        Text(
                            text = "Install",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmberOrange,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InstalledExtensionCard(
    extension: InstalledExtensionUi,
    onToggleEnabled: () -> Unit,
    onTogglePrivate: () -> Unit,
    onOpenOptions: () -> Unit,
    onUninstall: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ElevatedSlate.copy(alpha = 0.88f),
        border = BorderStroke(
            width = 1.dp,
            color = if (extension.enabled) EmeraldSafe.copy(alpha = 0.4f) else BorderSubtle,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("installed_extension_${extension.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Title + Enable Switch
            TvFocusableSurface(
                onClick = onToggleEnabled,
                shape = RoundedCornerShape(12.dp),
                containerColor = Color.Transparent,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) { _ ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val isFastNative = extension.id.equals(
                        ExtensionCatalog.FAST_ADBLOCK_ID,
                        ignoreCase = true,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = extension.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val metaSubtitle = if (isFastNative) {
                            "${stringResource(R.string.extensions_fast_native_badge)} • ${if (extension.enabled) "Active" else "Paused"}"
                        } else {
                            "v${extension.version} • ${if (extension.enabled) "Active" else "Paused"}"
                        }
                        Text(
                            text = metaSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (extension.enabled) EmeraldSafe else TextMuted,
                        )
                    }
                    Switch(
                        checked = extension.enabled,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianMidnight,
                            checkedTrackColor = EmeraldSafe,
                        ),
                    )
                }
            }

            // Action row: Private Tabs toggle, Open Options dashboard, Uninstall
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvActionPill(
                    label = "Private",
                    icon = Icons.Rounded.VisibilityOff,
                    selected = extension.allowedInPrivateBrowsing,
                    focusColor = AuroraViolet,
                    onClick = onTogglePrivate,
                    modifier = Modifier.weight(1f),
                )
                if (!extension.optionsPageUrl.isNullOrBlank()) {
                    TvActionPill(
                        label = stringResource(R.string.extensions_open_options),
                        icon = Icons.Rounded.Tune,
                        onClick = onOpenOptions,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (!extension.isBuiltIn) {
                    TvIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = "Uninstall ${extension.name}",
                        onClick = onUninstall,
                        focusColor = CrimsonAlert,
                    )
                }
            }
        }
    }
}
