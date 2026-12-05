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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import com.example.R
import com.example.data.BookmarkEntity
import com.example.data.BrowserRepository
import com.example.data.BrowserSettings
import com.example.ui.theme.BorderSubtle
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
import com.example.ui.tv.TvIconButton
import com.example.viewmodel.HomeCardSize
import com.example.viewmodel.HomeGridColumns
import com.example.viewmodel.HomeWallpaper

private enum class CustomizeHomeGroup {
    WALLPAPER,
    SECTIONS,
    LAYOUT,
    SHORTCUTS,
}

@Composable
fun CustomizeHomePanelContent(
    settings: BrowserSettings,
    bookmarks: List<BookmarkEntity>,
    onSelectWallpaper: (HomeWallpaper) -> Unit,
    onToggleClock: (Boolean) -> Unit,
    onToggleQuickActions: (Boolean) -> Unit,
    onToggleRecents: (Boolean) -> Unit,
    onSelectCardSize: (HomeCardSize) -> Unit,
    onSelectGridColumns: (HomeGridColumns) -> Unit,
    onAddShortcutClick: () -> Unit,
    onEditShortcutClick: (BookmarkEntity) -> Unit,
    onDeleteShortcut: (Long) -> Unit,
) {
    var expandedGroup by remember { mutableStateOf<CustomizeHomeGroup?>(null) }

    fun toggleGroup(group: CustomizeHomeGroup) {
        expandedGroup = if (expandedGroup == group) null else group
    }

    val visibleSectionNames = buildList {
        if (settings.showHomeClock) add("Clock")
        if (settings.showHomeQuickActions) add("Quick Actions")
        if (settings.showHomeRecents) add("Recents")
    }
    val sectionsSummary = if (visibleSectionNames.isEmpty()) {
        "All hidden"
    } else {
        visibleSectionNames.joinToString(" • ")
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("customize_home_list"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 1. Background Theme & Wallpaper
        item(key = "customize_group_wallpaper") {
            SettingsDropdownGroup(
                title = stringResource(R.string.home_group_wallpaper),
                summary = "${settings.homeWallpaper.label} • ${settings.homeWallpaper.subtitle}",
                icon = Icons.Rounded.Palette,
                expanded = expandedGroup == CustomizeHomeGroup.WALLPAPER,
                onToggle = { toggleGroup(CustomizeHomeGroup.WALLPAPER) },
                testTag = "customize_group_wallpaper",
            ) {
                val rows = HomeWallpaper.entries.chunked(2)
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowItems.forEach { wallpaper ->
                            WallpaperSwatchCard(
                                wallpaper = wallpaper,
                                selected = settings.homeWallpaper == wallpaper,
                                onClick = { onSelectWallpaper(wallpaper) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 2. Visible Home Sections
        item(key = "customize_group_sections") {
            SettingsDropdownGroup(
                title = stringResource(R.string.home_group_sections),
                summary = sectionsSummary,
                icon = Icons.Rounded.Tune,
                expanded = expandedGroup == CustomizeHomeGroup.SECTIONS,
                onToggle = { toggleGroup(CustomizeHomeGroup.SECTIONS) },
                testTag = "customize_group_sections",
            ) {
                HomeToggleItem(
                    title = "Show Live Clock",
                    subtitle = "Minimal time & date in header",
                    checked = settings.showHomeClock,
                    onToggle = { onToggleClock(!settings.showHomeClock) },
                    testTag = "toggle_home_clock",
                )
                HomeToggleItem(
                    title = "Show Quick Actions",
                    subtitle = "Desktop Mode, Extensions, Downloads & Private",
                    checked = settings.showHomeQuickActions,
                    onToggle = { onToggleQuickActions(!settings.showHomeQuickActions) },
                    testTag = "toggle_home_quick_actions",
                )
                HomeToggleItem(
                    title = "Show Recent Sites",
                    subtitle = "Compact history strip below shortcuts",
                    checked = settings.showHomeRecents,
                    onToggle = { onToggleRecents(!settings.showHomeRecents) },
                    testTag = "toggle_home_recents",
                )
            }
        }

        // 3. Grid Layout & Tile Size
        item(key = "customize_group_layout") {
            SettingsDropdownGroup(
                title = stringResource(R.string.home_group_layout),
                summary = "${settings.homeCardSize.label} tiles • ${settings.homeGridColumns.label}",
                icon = Icons.Rounded.GridView,
                expanded = expandedGroup == CustomizeHomeGroup.LAYOUT,
                onToggle = { toggleGroup(CustomizeHomeGroup.LAYOUT) },
                testTag = "customize_group_layout",
            ) {
                Text(
                    text = "Shortcut Card Size",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HomeCardSize.entries.forEach { size ->
                        TvActionPill(
                            label = size.label,
                            selected = settings.homeCardSize == size,
                            onClick = { onSelectCardSize(size) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.45f))

                Text(
                    text = "Grid Columns",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    HomeGridColumns.entries.forEach { cols ->
                        TvActionPill(
                            label = cols.label,
                            selected = settings.homeGridColumns == cols,
                            onClick = { onSelectGridColumns(cols) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // 4. Speed Dial Shortcuts Manager
        item(key = "customize_group_shortcuts") {
            SettingsDropdownGroup(
                title = stringResource(R.string.home_group_shortcuts),
                summary = "${bookmarks.size} pinned shortcuts",
                icon = Icons.Rounded.Bookmark,
                accentColor = EmeraldSafe,
                expanded = expandedGroup == CustomizeHomeGroup.SHORTCUTS,
                onToggle = { toggleGroup(CustomizeHomeGroup.SHORTCUTS) },
                testTag = "customize_group_shortcuts",
            ) {
                TvActionPill(
                    label = stringResource(R.string.home_add_shortcut),
                    icon = Icons.Rounded.Add,
                    selected = true,
                    onClick = onAddShortcutClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customize_add_shortcut_btn"),
                )

                bookmarks.forEach { bookmark ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ElevatedSlate.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .background(Color(bookmark.accentColorArgb), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = bookmark.monogram,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bookmark.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = bookmark.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            TvIconButton(
                                icon = Icons.Rounded.Edit,
                                contentDescription = "Edit ${bookmark.title}",
                                onClick = { onEditShortcutClick(bookmark) },
                                size = 38.dp,
                            )
                            TvIconButton(
                                icon = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove ${bookmark.title}",
                                onClick = { onDeleteShortcut(bookmark.id) },
                                size = 38.dp,
                                focusColor = CrimsonAlert,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WallpaperSwatchCard(
    wallpaper: HomeWallpaper,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewBrush = when (wallpaper) {
        HomeWallpaper.OBSIDIAN_PURE -> Brush.linearGradient(
            listOf(Color(0xFF0E0F1A), Color(0xFF171A2B))
        )
        HomeWallpaper.EMBER_DUSK -> Brush.linearGradient(
            listOf(Color(0xFF2B1612), Color(0xFF121322))
        )
        HomeWallpaper.DEEP_INDIGO -> Brush.linearGradient(
            listOf(Color(0xFF1A173B), Color(0xFF0D1426))
        )
        HomeWallpaper.SLATE_WAVES -> Brush.linearGradient(
            listOf(Color(0xFF1B2438), Color(0xFF2B1E1B), Color(0xFF0E111D))
        )
        HomeWallpaper.CINEMA_HORIZON -> Brush.linearGradient(
            listOf(Color(0xFF3A1E24), Color(0xFF18192C), Color(0xFF0D0F1A))
        )
    }

    TvFocusableSurface(
        onClick = onClick,
        selected = selected,
        shape = RoundedCornerShape(14.dp),
        focusBorderColor = if (selected) EmeraldSafe else EmberOrange,
        contentPadding = PaddingValues(10.dp),
        modifier = modifier.testTag("wallpaper_option_${wallpaper.name.lowercase()}"),
    ) { _ ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(previewBrush, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = EmeraldSafe,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = wallpaper.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = wallpaper.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HomeToggleItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
    testTag: String,
) {
    TvFocusableSurface(
        onClick = onToggle,
        shape = RoundedCornerShape(14.dp),
        containerColor = ElevatedSlate.copy(alpha = 0.8f),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) { _ ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianMidnight,
                    checkedTrackColor = EmberOrange,
                ),
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ShortcutEditorDialog(
    existing: BookmarkEntity?,
    onSave: (title: String, url: String, accentColorArgb: Long) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var url by remember(existing) { mutableStateOf(existing?.url.orEmpty()) }
    var selectedColor by remember(existing) {
        mutableLongStateOf(existing?.accentColorArgb ?: BrowserRepository.SHORTCUT_ACCENT_PALETTE.first())
    }
    val titleFocus = remember { FocusRequester() }
    var hasFocusInside by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        LaunchedEffect(existing) {
            withFrameNanos { }
            runCatching { titleFocus.requestFocus() }
            delay(120L)
            if (!hasFocusInside) {
                runCatching { titleFocus.requestFocus() }
            }
        }

        Surface(
            modifier = modifier
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(min = 310.dp, max = 480.dp)
                .fillMaxWidth(0.9f)
                .testTag("shortcut_editor_dialog")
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
                    false
                },
            shape = RoundedCornerShape(24.dp),
            color = MidnightSlate,
            border = BorderStroke(1.5.dp, EmberOrange.copy(alpha = 0.65f)),
            shadowElevation = 24.dp,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = EmberOrange,
                    )
                    Text(
                        text = stringResource(
                            if (existing == null) R.string.home_add_shortcut else R.string.home_edit_shortcut
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Name", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ElevatedSlate, RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        BasicTextField(
                            value = title,
                            onValueChange = { title = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                            cursorBrush = SolidColor(EmberOrange),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(titleFocus)
                                .testTag("shortcut_title_input"),
                            decorationBox = { inner ->
                                if (title.isEmpty()) {
                                    Text("e.g. Plex, Twitch, News", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                                }
                                inner()
                            },
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Website URL", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ElevatedSlate, RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        BasicTextField(
                            value = url,
                            onValueChange = { url = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                            cursorBrush = SolidColor(EmberOrange),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Done,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("shortcut_url_input"),
                            decorationBox = { inner ->
                                if (url.isEmpty()) {
                                    Text("https://example.com", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                                }
                                inner()
                            },
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Badge Accent", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BrowserRepository.SHORTCUT_ACCENT_PALETTE.forEach { colorArgb ->
                            val isSelected = selectedColor == colorArgb
                            TvFocusableSurface(
                                onClick = { selectedColor = colorArgb },
                                selected = isSelected,
                                shape = CircleShape,
                                containerColor = Color(colorArgb),
                                focusedContainerColor = Color(colorArgb),
                                focusBorderColor = Color.White,
                                modifier = Modifier.size(38.dp),
                            ) { _ ->
                                Box(contentAlignment = Alignment.Center) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected color",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TvActionPill(
                        label = stringResource(R.string.extension_prompt_cancel),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    TvActionPill(
                        label = "Save",
                        selected = url.isNotBlank(),
                        onClick = {
                            if (url.isNotBlank()) {
                                onSave(title, url, selectedColor)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("shortcut_save_btn"),
                    )
                }
            }
        }
    }
}
