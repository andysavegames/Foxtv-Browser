package com.example.ui.browser

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.gecko.ExtensionInstallPrompt
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.tv.TvActionPill
import com.example.ui.tv.TvFocusableSurface
import kotlinx.coroutines.delay

/**
 * High-contrast, 100% D-pad navigable approval dialog presented whenever GeckoView
 * requests user confirmation to install a Firefox extension (.xpi).
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ExtensionPermissionDialog(
    prompt: ExtensionInstallPrompt,
    modifier: Modifier = Modifier,
) {
    var allowInPrivate by remember(prompt.extensionId) { mutableStateOf(true) }
    val privateToggleRequester = remember { FocusRequester() }
    val cancelButtonRequester = remember { FocusRequester() }
    val allowButtonRequester = remember { FocusRequester() }
    var hasFocusInside by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = { prompt.onRespond(false, false) },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        LaunchedEffect(prompt) {
            withFrameNanos { }
            runCatching { allowButtonRequester.requestFocus() }
            delay(120L)
            if (!hasFocusInside) {
                runCatching { allowButtonRequester.requestFocus() }
            }
        }

        Surface(
            modifier = modifier
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(min = 320.dp, max = 520.dp)
                .fillMaxWidth(0.92f)
                .testTag("extension_permission_dialog")
                .onFocusChanged { hasFocusInside = it.hasFocus }
                .focusProperties {
                    exit = { FocusRequester.Cancel }
                }
                .focusGroup()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.key == Key.Back || keyEvent.key == Key.Escape) {
                        if (keyEvent.type == KeyEventType.KeyUp) {
                            prompt.onRespond(false, false)
                        }
                        return@onPreviewKeyEvent true
                    }
                    if (!hasFocusInside && keyEvent.type == KeyEventType.KeyDown) {
                        val isDpad = keyEvent.key == Key.DirectionUp ||
                            keyEvent.key == Key.DirectionDown ||
                            keyEvent.key == Key.DirectionLeft ||
                            keyEvent.key == Key.DirectionRight
                        if (isDpad) {
                            runCatching { allowButtonRequester.requestFocus() }
                            return@onPreviewKeyEvent true
                        }
                    }
                    false
                },
            shape = RoundedCornerShape(24.dp),
            color = MidnightSlate,
            border = BorderStroke(1.5.dp, EmberOrange.copy(alpha = 0.7f)),
            shadowElevation = 24.dp,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(EmberOrange.copy(alpha = 0.2f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Extension,
                            contentDescription = null,
                            tint = EmberOrange,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.extension_prompt_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${prompt.name}  •  v${prompt.version}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmberOrange,
                        )
                    }
                }

                val combinedPermissions = remember(prompt.permissions, prompt.origins) {
                    buildList {
                        prompt.permissions.forEach { add("Permission: $it") }
                        if (prompt.origins.isNotEmpty()) {
                            val summary = if (prompt.origins.any { it.contains("<all_urls>") || it == "*://*/*" }) {
                                "Access your data for all websites"
                            } else {
                                "Site access: ${prompt.origins.take(4).joinToString(", ")}"
                            }
                            add(summary)
                        }
                    }
                }

                if (combinedPermissions.isNotEmpty()) {
                    Text(
                        text = "Requested capabilities:",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 160.dp)
                            .background(ElevatedSlate.copy(alpha = 0.75f), RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(combinedPermissions) { item ->
                            Text(
                                text = "•  $item",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                } else {
                    Text(
                        text = "This add-on does not request elevated browser permissions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }

                // Private browsing checkbox row (TV focusable)
                TvFocusableSurface(
                    onClick = { allowInPrivate = !allowInPrivate },
                    shape = RoundedCornerShape(14.dp),
                    containerColor = ElevatedSlate.copy(alpha = 0.75f),
                    focusBorderColor = AuroraViolet,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(privateToggleRequester)
                        .focusProperties {
                            up = privateToggleRequester
                            down = allowButtonRequester
                            left = FocusRequester.Cancel
                            right = FocusRequester.Cancel
                        }
                        .testTag("extension_prompt_private_toggle"),
                ) { _ ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = AuroraViolet,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.extensions_allow_private),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Checkbox(
                            checked = allowInPrivate,
                            onCheckedChange = null,
                            colors = CheckboxDefaults.colors(
                                checkedColor = AuroraViolet,
                                checkmarkColor = ObsidianMidnight,
                            ),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TvActionPill(
                        label = stringResource(R.string.extension_prompt_cancel),
                        icon = Icons.Rounded.Close,
                        focusColor = CrimsonAlert,
                        onClick = { prompt.onRespond(false, false) },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(cancelButtonRequester)
                            .focusProperties {
                                up = privateToggleRequester
                                down = cancelButtonRequester
                                left = cancelButtonRequester
                                right = allowButtonRequester
                            }
                            .testTag("extension_prompt_cancel_button"),
                    )
                    TvActionPill(
                        label = stringResource(R.string.extension_prompt_allow),
                        icon = Icons.Rounded.Check,
                        selected = true,
                        focusColor = EmeraldSafe,
                        onClick = { prompt.onRespond(true, allowInPrivate) },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(allowButtonRequester)
                            .focusProperties {
                                up = privateToggleRequester
                                down = allowButtonRequester
                                left = cancelButtonRequester
                                right = allowButtonRequester
                            }
                            .testTag("extension_prompt_allow_button"),
                    )
                }
            }
        }
    }
}
