package com.example.ui.browser

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.TouchApp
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import com.example.R
import com.example.remote.RemoteAction
import com.example.remote.RemoteActionCategory
import com.example.remote.RemoteKeyBinding
import com.example.remote.RemoteKeyGroup
import com.example.remote.RemoteKeyRegistry
import com.example.remote.RemotePressType
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.tv.TvActionPill
import com.example.ui.tv.TvFocusableSurface
import com.example.ui.tv.TvIconButton
import com.example.viewmodel.RemoteKeyEditTarget

private data class RemapperKeyEntry(
    val keyCode: Int,
    val label: String,
    val group: RemoteKeyGroup,
    val builtInDefault: RemoteAction?,
    val binding: RemoteKeyBinding?,
    val isCustomCaptured: Boolean,
)

@Composable
fun RemoteKeyRemapperPanelContent(
    bindings: Map<Int, RemoteKeyBinding>,
    customCapturedKeyCodes: List<Int>,
    onStartCapture: () -> Unit,
    onEditKeySlot: (keyCode: Int, pressType: RemotePressType) -> Unit,
    onResetAll: () -> Unit,
) {
    var selectedGroup by remember { mutableStateOf(RemoteKeyGroup.ALL) }

    val allEntries = remember(bindings, customCapturedKeyCodes) {
        val presetCodes = RemoteKeyRegistry.presetKeys.map { it.keyCode }.toSet()
        val extraCodes = (customCapturedKeyCodes + bindings.keys)
            .distinct()
            .filterNot { it in presetCodes }

        val customEntries = extraCodes.map { code ->
            RemapperKeyEntry(
                keyCode = code,
                label = RemoteKeyRegistry.labelForKeyCode(code),
                group = RemoteKeyGroup.COLOR_CUSTOM,
                builtInDefault = null,
                binding = bindings[code],
                isCustomCaptured = true,
            )
        }

        val presetEntries = RemoteKeyRegistry.presetKeys.map { preset ->
            RemapperKeyEntry(
                keyCode = preset.keyCode,
                label = preset.label,
                group = preset.group,
                builtInDefault = preset.builtInDefault,
                binding = bindings[preset.keyCode],
                isCustomCaptured = false,
            )
        }

        customEntries + presetEntries
    }

    val filteredEntries = remember(allEntries, selectedGroup) {
        if (selectedGroup == RemoteKeyGroup.ALL) allEntries
        else allEntries.filter { it.group == selectedGroup }
    }

    val customizedCount = bindings.values.count { it.isCustomized }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("remote_keymap_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Summary + Capture & Reset controls
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ElevatedSlate.copy(alpha = 0.78f),
            border = BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (customizedCount == 0) {
                            "Using default TV shortcuts"
                        } else {
                            "$customizedCount custom button${if (customizedCount == 1) "" else "s"} active"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (customizedCount > 0) EmeraldSafe else TextSecondary,
                    )
                    Text(
                        text = "Hold: 0.5s",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TvActionPill(
                        label = stringResource(R.string.remote_capture_button),
                        icon = Icons.Rounded.AddCircleOutline,
                        selected = true,
                        focusColor = EmberOrange,
                        onClick = onStartCapture,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("remote_capture_key_button"),
                    )
                    if (customizedCount > 0 || customCapturedKeyCodes.isNotEmpty()) {
                        TvIconButton(
                            icon = Icons.Rounded.Restore,
                            contentDescription = stringResource(R.string.remote_reset_defaults),
                            onClick = onResetAll,
                            focusColor = CrimsonAlert,
                            modifier = Modifier.testTag("remote_reset_defaults_button"),
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.remote_back_safety_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
        }

        // Category Filter Chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(RemoteKeyGroup.entries, key = { "rk_group_${it.name}" }) { group ->
                TvActionPill(
                    label = group.label,
                    selected = selectedGroup == group,
                    focusColor = EmberOrange,
                    containerColor = ElevatedSlate.copy(alpha = 0.72f),
                    onClick = { selectedGroup = group },
                    modifier = Modifier.testTag("remote_group_${group.name.lowercase()}"),
                )
            }
        }

        // Key Cards List (Short Press & Press-and-Hold per key)
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(filteredEntries, key = { "rk_item_${it.keyCode}" }) { entry ->
                RemoteKeyBindingCard(
                    entry = entry,
                    onEditShortPress = { onEditKeySlot(entry.keyCode, RemotePressType.SHORT_PRESS) },
                    onEditLongPress = { onEditKeySlot(entry.keyCode, RemotePressType.LONG_PRESS) },
                )
            }
        }
    }
}

@Composable
private fun RemoteKeyBindingCard(
    entry: RemapperKeyEntry,
    onEditShortPress: () -> Unit,
    onEditLongPress: () -> Unit,
) {
    val shortAction = entry.binding?.shortPress ?: RemoteAction.DEFAULT
    val longAction = entry.binding?.longPress ?: RemoteAction.DEFAULT
    val isCustomized = entry.binding?.isCustomized == true

    val shortLabel = when (shortAction) {
        RemoteAction.DEFAULT -> entry.builtInDefault?.let { "Default (${it.label})" } ?: "Default"
        else -> shortAction.label
    }
    val longLabel = when (longAction) {
        RemoteAction.DEFAULT -> "None"
        else -> longAction.label
    }

    val leadingIcon = when (entry.group) {
        RemoteKeyGroup.NUMBERS -> Icons.Rounded.Dialpad
        RemoteKeyGroup.MEDIA_CHANNEL -> Icons.Rounded.PlayCircleOutline
        RemoteKeyGroup.COLOR_CUSTOM -> Icons.Rounded.Gamepad
        else -> Icons.Rounded.SettingsRemote
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ElevatedSlate.copy(alpha = 0.85f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isCustomized) EmeraldSafe.copy(alpha = 0.45f) else BorderSubtle,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("remote_key_card_${entry.keyCode}"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(
                            color = if (isCustomized) EmeraldSafe.copy(alpha = 0.16f) else ObsidianMidnight.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = if (isCustomized) EmeraldSafe else TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (entry.isCustomCaptured) {
                        Text(
                            text = "Captured Key #${entry.keyCode}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AuroraViolet,
                        )
                    }
                }

                if (isCustomized) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = EmeraldSafe.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = "Custom",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSafe,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KeyActionSlotButton(
                    slotTitle = stringResource(R.string.remote_press_slot),
                    actionLabel = shortLabel,
                    isCustom = shortAction != RemoteAction.DEFAULT,
                    accentColor = EmberOrange,
                    onClick = onEditShortPress,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("remote_key_${entry.keyCode}_short"),
                )
                KeyActionSlotButton(
                    slotTitle = stringResource(R.string.remote_hold_slot),
                    actionLabel = longLabel,
                    isCustom = longAction != RemoteAction.DEFAULT,
                    accentColor = SolarAmber,
                    onClick = onEditLongPress,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("remote_key_${entry.keyCode}_long"),
                )
            }
        }
    }
}

@Composable
private fun KeyActionSlotButton(
    slotTitle: String,
    actionLabel: String,
    isCustom: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvFocusableSurface(
        onClick = onClick,
        selected = isCustom,
        shape = RoundedCornerShape(12.dp),
        containerColor = ObsidianMidnight.copy(alpha = 0.65f),
        focusedContainerColor = accentColor.copy(alpha = 0.22f),
        focusBorderColor = accentColor,
        focusedScale = 1.03f,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        modifier = modifier,
    ) { isFocused ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = slotTitle.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = if (isFocused || isCustom) accentColor else TextMuted,
            )
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = if (isFocused) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun RemoteActionPickerDialog(
    target: RemoteKeyEditTarget,
    currentAction: RemoteAction,
    onSelectAction: (RemoteAction) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyLabel = remember(target.keyCode) { RemoteKeyRegistry.labelForKeyCode(target.keyCode) }
    val closeFocus = remember { FocusRequester() }
    val firstActionFocus = remember { FocusRequester() }
    var hasFocusInside by remember { mutableStateOf(false) }

    val categorizedActions = remember {
        RemoteActionCategory.entries.mapNotNull { category ->
            val list = RemoteAction.entries.filter { it.category == category }
            if (list.isEmpty()) null else category to list
        }
    }
    val firstAction = categorizedActions.firstOrNull()?.second?.firstOrNull()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        LaunchedEffect(target) {
            withFrameNanos { }
            val focused = runCatching { firstActionFocus.requestFocus(); true }.getOrDefault(false)
            if (!focused) {
                runCatching { closeFocus.requestFocus() }
            }
            delay(120L)
            if (!hasFocusInside) {
                val retried = runCatching { firstActionFocus.requestFocus(); true }.getOrDefault(false)
                if (!retried) {
                    runCatching { closeFocus.requestFocus() }
                }
            }
        }

        Surface(
            modifier = modifier
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(min = 310.dp, max = 520.dp)
                .heightIn(max = 580.dp)
                .fillMaxWidth(0.92f)
                .testTag("remote_action_picker_dialog")
                .onFocusChanged { hasFocusInside = it.hasFocus }
                .focusProperties { exit = { FocusRequester.Cancel } }
                .focusGroup()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.key == Key.Back || keyEvent.key == Key.Escape) {
                        if (keyEvent.type == KeyEventType.KeyUp) {
                            onDismiss()
                        }
                        return@onPreviewKeyEvent true
                    }
                    if (!hasFocusInside && keyEvent.type == KeyEventType.KeyDown) {
                        val isDpad = keyEvent.key == Key.DirectionUp ||
                            keyEvent.key == Key.DirectionDown ||
                            keyEvent.key == Key.DirectionLeft ||
                            keyEvent.key == Key.DirectionRight
                        if (isDpad) {
                            val ok = runCatching { firstActionFocus.requestFocus(); true }.getOrDefault(false)
                            if (!ok) runCatching { closeFocus.requestFocus() }
                            return@onPreviewKeyEvent true
                        }
                    }
                    false
                },
            shape = RoundedCornerShape(24.dp),
            color = MidnightSlate,
            border = BorderStroke(1.5.dp, EmberOrange.copy(alpha = 0.65f)),
            shadowElevation = 24.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${target.pressType.label} — $keyLabel",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Choose browser action for this shortcut",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    TvIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_panel),
                        onClick = onDismiss,
                        modifier = Modifier
                            .focusRequester(closeFocus)
                            .focusProperties {
                                up = closeFocus
                                down = firstActionFocus
                                left = FocusRequester.Cancel
                                right = FocusRequester.Cancel
                            }
                            .testTag("remote_action_picker_close"),
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    categorizedActions.forEach { (category, actionsInCategory) ->
                        item(key = "cat_hdr_${category.name}") {
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = EmberOrange,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                            )
                        }
                        items(actionsInCategory, key = { "act_${it.name}" }) { action ->
                            val selected = action == currentAction
                            val isFirst = action == firstAction
                            TvFocusableSurface(
                                onClick = { onSelectAction(action) },
                                selected = selected,
                                shape = RoundedCornerShape(14.dp),
                                containerColor = ElevatedSlate.copy(alpha = 0.8f),
                                focusedContainerColor = EmberOrange.copy(alpha = 0.24f),
                                focusBorderColor = if (selected) EmeraldSafe else EmberOrange,
                                focusedScale = 1.02f,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (isFirst) Modifier.focusRequester(firstActionFocus) else Modifier)
                                    .focusProperties {
                                        if (isFirst) {
                                            up = closeFocus
                                        }
                                        left = FocusRequester.Cancel
                                        right = FocusRequester.Cancel
                                    }
                                    .testTag("remote_action_option_${action.name.lowercase()}"),
                            ) { isFocused ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = action.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isFocused) Color.White else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = EmeraldSafe,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun RemoteKeyCaptureDialog(
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cancelFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { cancelFocus.requestFocus() }
        delay(120L)
        runCatching { cancelFocus.requestFocus() }
    }

    val infinite = rememberInfiniteTransition(label = "remote_capture_pulse")
    val pulseScale by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "capture_orb_scale",
    )

    // Keep in Activity window so MainActivity.dispatchKeyEvent intercepts arbitrary remote hardware keys
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianMidnight.copy(alpha = 0.84f))
            .testTag("remote_key_capture_dialog"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(min = 300.dp, max = 480.dp)
                .fillMaxWidth()
                .focusProperties { exit = { FocusRequester.Cancel } }
                .focusGroup(),
            shape = RoundedCornerShape(28.dp),
            color = MidnightSlate,
            border = BorderStroke(1.5.dp, EmberOrange.copy(alpha = 0.72f)),
            shadowElevation = 24.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .scale(pulseScale)
                        .background(EmberOrange.copy(alpha = 0.18f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = EmberOrange,
                        modifier = Modifier.size(56.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.TouchApp,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.remote_capture_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = stringResource(R.string.remote_capture_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(6.dp))

                TvActionPill(
                    label = stringResource(R.string.extension_prompt_cancel),
                    icon = Icons.Rounded.Close,
                    focusColor = EmberOrange,
                    containerColor = ElevatedSlate,
                    onClick = onCancel,
                    modifier = Modifier
                        .focusRequester(cancelFocus)
                        .testTag("remote_capture_cancel_btn"),
                )
            }
        }
    }
}
