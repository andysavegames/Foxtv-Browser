package com.example.ui.browser

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.StayCurrentLandscape
import androidx.compose.material.icons.rounded.StayCurrentPortrait
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BookmarkEntity
import com.example.data.BrowserSettings
import com.example.data.HistoryEntity
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.AuroraVioletDeep
import com.example.ui.theme.BorderSubtle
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
import com.example.viewmodel.BrowserPanel
import com.example.viewmodel.HomeCardSize
import com.example.viewmodel.HomeGridColumns
import com.example.viewmodel.HomeWallpaper
import com.example.viewmodel.ScreenOrientationMode
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed interface LauncherGridSlot {
    data class Shortcut(val bookmark: BookmarkEntity) : LauncherGridSlot
    data object AddButton : LauncherGridSlot
}

@Composable
fun HomeSpeedDialScreen(
    isPrivate: Boolean,
    bookmarks: List<BookmarkEntity>,
    recentHistory: List<HistoryEntity>,
    settings: BrowserSettings,
    activeExtensionsCount: Int,
    activeDownloadsCount: Int,
    onOpenUrl: (String) -> Unit,
    onFocusSearchBar: () -> Unit,
    onVoiceSearch: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onCycleOrientation: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onAddShortcut: () -> Unit,
    onOpenPanel: (BrowserPanel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = if (isPrivate) AuroraViolet else EmberOrange
    val heroSearchRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { heroSearchRequester.requestFocus() }
    }

    // Live TV clock refreshed every 30s when visible
    var currentTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(settings.showHomeClock) {
        while (settings.showHomeClock) {
            currentTimeMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }
    val formattedTime = remember(currentTimeMs) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(currentTimeMs))
    }
    val formattedDate = remember(currentTimeMs) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(currentTimeMs))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianMidnight)
            .testTag("home_speed_dial_screen"),
    ) {
        // Customizable Minimal Background Layer
        HomeWallpaperBackdrop(
            wallpaper = settings.homeWallpaper,
            isPrivate = isPrivate,
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
        ) {
            val isWideScreen = maxWidth >= 720.dp
            val horizontalPad = if (isWideScreen) 52.dp else 20.dp
            val gridColumns = when {
                maxWidth >= 960.dp -> settings.homeGridColumns.tvColumns
                maxWidth >= 600.dp -> settings.homeGridColumns.tvColumns.coerceAtMost(4)
                else -> settings.homeGridColumns.compactColumns
            }

            val gridSlots: List<LauncherGridSlot> = remember(bookmarks) {
                bookmarks.map { LauncherGridSlot.Shortcut(it) } + LauncherGridSlot.AddButton
            }
            val gridRows = remember(gridSlots, gridColumns) {
                gridSlots.chunked(gridColumns)
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1080.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(
                    start = horizontalPad,
                    end = horizontalPad,
                    top = if (isWideScreen) 32.dp else 20.dp,
                    bottom = 36.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(if (isWideScreen) 26.dp else 20.dp),
            ) {
                // 1. Minimal TV Launcher Header (Brand + Optional Clock + Customize)
                item(key = "home_minimal_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_foxtv_icon),
                                contentDescription = stringResource(R.string.app_name),
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp)),
                                contentScale = ContentScale.Crop,
                            )
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    if (isPrivate) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = AuroraVioletDeep,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.private_browsing_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AuroraViolet,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                                if (settings.showHomeClock) {
                                    Text(
                                        text = "$formattedTime  •  $formattedDate",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                    )
                                }
                            }
                        }

                        TvActionPill(
                            label = stringResource(R.string.home_customize_button),
                            icon = Icons.Rounded.Tune,
                            onClick = { onOpenPanel(BrowserPanel.CUSTOMIZE_HOME) },
                            focusColor = accentColor,
                            containerColor = MidnightSlate.copy(alpha = 0.72f),
                            modifier = Modifier.testTag("home_customize_button"),
                        )
                    }
                }

                // 2. Centered Minimal Search Bar + TV Remote Voice Search Button
                item(key = "home_minimal_search") {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 748.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            TvFocusableSurface(
                                onClick = onFocusSearchBar,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                                    .focusRequester(heroSearchRequester)
                                    .testTag("home_hero_search_bar"),
                                shape = RoundedCornerShape(50),
                                containerColor = MidnightSlate.copy(alpha = 0.84f),
                                focusedContainerColor = ElevatedSlate,
                                focusBorderColor = accentColor,
                                focusedScale = 1.02f,
                                contentPadding = PaddingValues(horizontal = 22.dp),
                            ) { isFocused ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = if (isFocused) accentColor else TextSecondary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.search_or_enter_url),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (isFocused) Color.White else TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            TvIconButton(
                                icon = Icons.Rounded.Mic,
                                contentDescription = stringResource(R.string.nav_voice_search),
                                onClick = onVoiceSearch,
                                active = true,
                                focusColor = accentColor,
                                size = 56.dp,
                                modifier = Modifier.testTag("home_voice_search_button"),
                            )
                        }
                    }
                }

                // 3. Optional Minimal Quick Actions Strip (Desktop Mode, Downloads, Extensions, Private)
                if (settings.showHomeQuickActions) {
                    item(key = "home_quick_actions") {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                item(key = "qa_desktop_mode") {
                                    TvActionPill(
                                        label = if (settings.desktopMode) "Desktop ON" else "Mobile Site",
                                        icon = if (settings.desktopMode) {
                                            Icons.Rounded.DesktopWindows
                                        } else {
                                            Icons.Rounded.Smartphone
                                        },
                                        selected = settings.desktopMode,
                                        onClick = onToggleDesktopMode,
                                        focusColor = accentColor,
                                        containerColor = MidnightSlate.copy(alpha = 0.74f),
                                        modifier = Modifier.testTag("home_desktop_mode_pill"),
                                    )
                                }
                                item(key = "qa_orientation") {
                                    val orientIcon = when (settings.screenOrientationMode) {
                                        ScreenOrientationMode.AUTO -> Icons.Rounded.ScreenRotation
                                        ScreenOrientationMode.LANDSCAPE -> Icons.Rounded.StayCurrentLandscape
                                        ScreenOrientationMode.PORTRAIT -> Icons.Rounded.StayCurrentPortrait
                                    }
                                    TvActionPill(
                                        label = settings.screenOrientationMode.label,
                                        icon = orientIcon,
                                        selected = settings.screenOrientationMode != ScreenOrientationMode.AUTO,
                                        onClick = onCycleOrientation,
                                        focusColor = accentColor,
                                        containerColor = MidnightSlate.copy(alpha = 0.74f),
                                        modifier = Modifier.testTag("home_orientation_pill"),
                                    )
                                }
                                item(key = "qa_downloads") {
                                    TvActionPill(
                                        label = if (activeDownloadsCount > 0) {
                                            "Downloads ($activeDownloadsCount)"
                                        } else {
                                            stringResource(R.string.nav_downloads)
                                        },
                                        icon = Icons.Rounded.Download,
                                        selected = activeDownloadsCount > 0,
                                        onClick = { onOpenPanel(BrowserPanel.DOWNLOADS) },
                                        focusColor = if (activeDownloadsCount > 0) EmeraldSafe else accentColor,
                                        containerColor = MidnightSlate.copy(alpha = 0.74f),
                                        modifier = Modifier.testTag("home_downloads_pill"),
                                    )
                                }
                                item(key = "qa_extensions") {
                                    TvActionPill(
                                        label = if (activeExtensionsCount > 0) {
                                            "Extensions ($activeExtensionsCount)"
                                        } else {
                                            stringResource(R.string.nav_extensions)
                                        },
                                        icon = Icons.Rounded.Extension,
                                        selected = activeExtensionsCount > 0,
                                        onClick = { onOpenPanel(BrowserPanel.EXTENSIONS) },
                                        focusColor = EmeraldSafe,
                                        containerColor = MidnightSlate.copy(alpha = 0.74f),
                                        modifier = Modifier.testTag("home_extensions_chip"),
                                    )
                                }
                                item(key = "qa_private") {
                                    TvActionPill(
                                        label = stringResource(R.string.new_private_tab),
                                        icon = Icons.Rounded.VisibilityOff,
                                        onClick = onNewPrivateTab,
                                        focusColor = AuroraViolet,
                                        containerColor = MidnightSlate.copy(alpha = 0.74f),
                                        modifier = Modifier.testTag("home_private_tab_btn"),
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Clean Pinned Shortcuts Launcher Grid
                item(key = "home_shortcuts_label") {
                    Text(
                        text = stringResource(R.string.home_shortcuts_section),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextSecondary,
                    )
                }

                items(gridRows.size, key = { idx -> "grid_row_$idx" }) { rowIndex ->
                    val rowItems = gridRows[rowIndex]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        rowItems.forEach { slot ->
                            when (slot) {
                                is LauncherGridSlot.Shortcut -> {
                                    MinimalShortcutTile(
                                        bookmark = slot.bookmark,
                                        cardSize = settings.homeCardSize,
                                        focusColor = accentColor,
                                        onClick = { onOpenUrl(slot.bookmark.url) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("speed_dial_${slot.bookmark.id}"),
                                    )
                                }
                                LauncherGridSlot.AddButton -> {
                                    AddShortcutTile(
                                        cardSize = settings.homeCardSize,
                                        focusColor = accentColor,
                                        onClick = onAddShortcut,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("home_add_shortcut_tile"),
                                    )
                                }
                            }
                        }
                        repeat(gridColumns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                // 5. Optional Recent Sites Strip
                if (settings.showHomeRecents && recentHistory.isNotEmpty()) {
                    item(key = "home_recent_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.home_recent_section),
                                style = MaterialTheme.typography.titleMedium,
                                color = TextSecondary,
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(recentHistory.take(8), key = { "recent_${it.id}" }) { entry ->
                                    MinimalRecentChip(
                                        entry = entry,
                                        focusColor = accentColor,
                                        onClick = { onOpenUrl(entry.url) },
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

@Composable
private fun HomeWallpaperBackdrop(
    wallpaper: HomeWallpaper,
    isPrivate: Boolean,
) {
    when (wallpaper) {
        HomeWallpaper.OBSIDIAN_PURE -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                if (isPrivate) Color(0xFF151229) else Color(0xFF131524),
                                ObsidianMidnight,
                            )
                        )
                    ),
            )
        }
        HomeWallpaper.EMBER_DUSK -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                if (isPrivate) AuroraViolet.copy(alpha = 0.22f) else EmberOrange.copy(alpha = 0.18f),
                                ObsidianMidnight,
                            ),
                            radius = 1200f,
                        )
                    ),
            )
        }
        HomeWallpaper.DEEP_INDIGO -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF171A38),
                                Color(0xFF0E1324),
                                ObsidianMidnight,
                            )
                        )
                    ),
            )
        }
        HomeWallpaper.SLATE_WAVES -> {
            Image(
                painter = painterResource(id = R.drawable.img_wallpaper_slate_waves),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                alpha = if (isPrivate) 0.28f else 0.56f,
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianMidnight.copy(alpha = 0.42f),
                                ObsidianMidnight.copy(alpha = 0.72f),
                                ObsidianMidnight.copy(alpha = 0.92f),
                            )
                        )
                    ),
            )
        }
        HomeWallpaper.CINEMA_HORIZON -> {
            Image(
                painter = painterResource(id = R.drawable.img_home_backdrop),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                alpha = if (isPrivate) 0.24f else 0.44f,
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianMidnight.copy(alpha = 0.48f),
                                ObsidianMidnight.copy(alpha = 0.80f),
                                ObsidianMidnight.copy(alpha = 0.95f),
                            )
                        )
                    ),
            )
        }
    }
}

@Composable
private fun MinimalShortcutTile(
    bookmark: BookmarkEntity,
    cardSize: HomeCardSize,
    focusColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tileAccent = Color(bookmark.accentColorArgb)
    val host = remember(bookmark.url) {
        runCatching { Uri.parse(bookmark.url).host?.removePrefix("www.") }
            .getOrNull()
            .orEmpty()
    }

    TvFocusableSurface(
        onClick = onClick,
        modifier = modifier.height(cardSize.heightDp.dp),
        shape = RoundedCornerShape(18.dp),
        containerColor = MidnightSlate.copy(alpha = 0.78f),
        focusedContainerColor = ElevatedSlate.copy(alpha = 0.96f),
        focusBorderColor = focusColor,
        focusedScale = 1.05f,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) { isFocused ->
        if (cardSize == HomeCardSize.LARGE) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(cardSize.iconSizeDp.dp)
                        .background(
                            brush = Brush.linearGradient(
                                listOf(tileAccent, tileAccent.copy(alpha = 0.65f))
                            ),
                            shape = RoundedCornerShape(14.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = bookmark.monogram,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = bookmark.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isFocused) Color.White else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = host,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(cardSize.iconSizeDp.dp)
                        .background(
                            brush = Brush.linearGradient(
                                listOf(tileAccent, tileAccent.copy(alpha = 0.65f))
                            ),
                            shape = RoundedCornerShape(12.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = bookmark.monogram,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = bookmark.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isFocused) Color.White else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = host,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun AddShortcutTile(
    cardSize: HomeCardSize,
    focusColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvFocusableSurface(
        onClick = onClick,
        modifier = modifier.height(cardSize.heightDp.dp),
        shape = RoundedCornerShape(18.dp),
        containerColor = MidnightSlate.copy(alpha = 0.42f),
        focusedContainerColor = ElevatedSlate.copy(alpha = 0.9f),
        focusBorderColor = focusColor,
        focusedScale = 1.05f,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) { isFocused ->
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.home_add_shortcut),
                tint = if (isFocused) focusColor else TextSecondary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Add Site",
                style = MaterialTheme.typography.titleSmall,
                color = if (isFocused) Color.White else TextSecondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MinimalRecentChip(
    entry: HistoryEntity,
    focusColor: Color,
    onClick: () -> Unit,
) {
    val host = remember(entry.url) {
        runCatching { Uri.parse(entry.url).host?.removePrefix("www.") }
            .getOrNull()
            .orEmpty()
    }
    TvFocusableSurface(
        onClick = onClick,
        modifier = Modifier
            .widthIn(min = 150.dp, max = 210.dp)
            .height(52.dp),
        shape = RoundedCornerShape(14.dp),
        containerColor = MidnightSlate.copy(alpha = 0.72f),
        focusedContainerColor = ElevatedSlate,
        focusBorderColor = focusColor,
        focusedScale = 1.04f,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) { isFocused ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(ElevatedSlate, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = if (isFocused) focusColor else TextSecondary,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = entry.title.ifBlank { host },
                style = MaterialTheme.typography.labelLarge,
                color = if (isFocused) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
