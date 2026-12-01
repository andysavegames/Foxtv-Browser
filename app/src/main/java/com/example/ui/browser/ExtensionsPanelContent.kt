package com.example.ui.browser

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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Link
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.gecko.ExtensionCatalog
import com.example.gecko.FeaturedExtension
import com.example.gecko.InstalledExtensionUi
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.tv.TvActionPill
import com.example.ui.tv.TvFocusableSurface
import com.example.ui.tv.TvIconButton

@Composable
fun ExtensionsPanelContent(
    installedExtensions: List<InstalledExtensionUi>,
    installingKeys: Set<String>,
    extensionError: String?,
    onInstallFeatured: (FeaturedExtension) -> Unit,
    onInstallCustom: (String) -> Unit,
    onToggleEnabled: (extensionId: String, enabled: Boolean) -> Unit,
    onTogglePrivate: (extensionId: String, allowed: Boolean) -> Unit,
    onOpenOptions: (InstalledExtensionUi) -> Unit,
    onUninstall: (extensionId: String) -> Unit,
    onDismissError: () -> Unit,
) {
    var customInput by remember { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current
    val isCustomInstalling = "custom_install" in installingKeys

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("extensions_panel_list"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Error Banner (if install failed or offline)
        if (!extensionError.isNullOrBlank()) {
            item {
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

        // Featured One-Click TV Add-ons (uBlock Origin & SponsorBlock)
        item {
            Text(
                text = stringResource(R.string.extensions_featured_section),
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
            )
        }

        items(ExtensionCatalog.featured, key = { "featured_${it.id}" }) { featured ->
            val installed = installedExtensions.any { it.id.equals(featured.id, ignoreCase = true) }
            val installing = featured.id in installingKeys
            FeaturedExtensionCard(
                featured = featured,
                isInstalled = installed,
                isInstalling = installing,
                onInstall = { onInstallFeatured(featured) },
            )
        }

        // Custom AMO / .xpi URL Installer
        item {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.extensions_custom_section),
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ElevatedSlate,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianMidnight.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = EmberOrange,
                            modifier = Modifier.size(18.dp),
                        )
                        BasicTextField(
                            value = customInput,
                            onValueChange = { customInput = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(EmberOrange),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go,
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    keyboardController?.hide()
                                    if (customInput.isNotBlank() && !isCustomInstalling) {
                                        onInstallCustom(customInput)
                                    }
                                },
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_extension_url_input"),
                            decorationBox = { inner ->
                                Box {
                                    if (customInput.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.extensions_custom_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    inner()
                                }
                            },
                        )
                    }

                    TvActionPill(
                        label = if (isCustomInstalling) {
                            stringResource(R.string.extensions_installing)
                        } else {
                            stringResource(R.string.extensions_install_button)
                        },
                        icon = Icons.Rounded.Download,
                        onClick = {
                            keyboardController?.hide()
                            if (customInput.isNotBlank() && !isCustomInstalling) {
                                onInstallCustom(customInput)
                            }
                        },
                        selected = customInput.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_extension_install_button"),
                    )
                }
            }
        }

        // Installed Extensions Section
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${stringResource(R.string.extensions_installed_section)} (${installedExtensions.size})",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
            )
        }

        if (installedExtensions.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp, horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Extension,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(36.dp),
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
            }
        } else {
            items(installedExtensions, key = { "installed_${it.id}" }) { extension ->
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

@Composable
private fun FeaturedExtensionCard(
    featured: FeaturedExtension,
    isInstalled: Boolean,
    isInstalling: Boolean,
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

            Column(modifier = Modifier.weight(1f)) {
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = extension.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "v${extension.version} • ${if (extension.enabled) "Active" else "Paused"}",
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
