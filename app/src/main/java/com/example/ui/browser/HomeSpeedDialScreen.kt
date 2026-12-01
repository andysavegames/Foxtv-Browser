package com.example.ui.browser

import android.net.Uri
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
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BookmarkEntity
import com.example.data.HistoryEntity
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.AuroraVioletDeep
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.tv.TvActionPill
import com.example.ui.tv.TvFocusableSurface
import com.example.viewmodel.BrowserPanel
import com.example.viewmodel.SearchEngine

@Composable
fun HomeSpeedDialScreen(
    isPrivate: Boolean,
    bookmarks: List<BookmarkEntity>,
    recentHistory: List<HistoryEntity>,
    selectedEngine: SearchEngine,
    activeExtensionsCount: Int,
    onOpenUrl: (String) -> Unit,
    onFocusSearchBar: () -> Unit,
    onSelectSearchEngine: (SearchEngine) -> Unit,
    onNewPrivateTab: () -> Unit,
    onOpenPanel: (BrowserPanel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = if (isPrivate) AuroraViolet else EmberOrange
    val heroSearchRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { heroSearchRequester.requestFocus() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianMidnight)
            .testTag("home_speed_dial_screen"),
    ) {
        // Ambient generated hero backdrop with dark cinema scrim
        Image(
            painter = painterResource(id = R.drawable.img_home_backdrop),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            alpha = if (isPrivate) 0.25f else 0.42f,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ObsidianMidnight.copy(alpha = 0.55f),
                            ObsidianMidnight.copy(alpha = 0.85f),
                            ObsidianMidnight.copy(alpha = 0.96f),
                        )
                    )
                ),
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
        ) {
            val isWideScreen = maxWidth >= 720.dp
            val horizontalPad = if (isWideScreen) 44.dp else 18.dp
            val gridColumns = when {
                maxWidth >= 960.dp -> 4
                maxWidth >= 600.dp -> 3
                else -> 2
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1160.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(
                    start = horizontalPad,
                    end = horizontalPad,
                    top = if (isWideScreen) 28.dp else 18.dp,
                    bottom = 40.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                // Brand Header + Quick TV Status Badges
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_foxtv_icon),
                                contentDescription = stringResource(R.string.app_name),
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Crop,
                            )
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (isPrivate) AuroraVioletDeep else EmeraldSafe.copy(alpha = 0.16f),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (isPrivate) Icons.Rounded.VisibilityOff else Icons.Rounded.Tv,
                                                contentDescription = null,
                                                tint = if (isPrivate) AuroraViolet else EmeraldSafe,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = stringResource(
                                                    if (isPrivate) R.string.private_browsing_badge else R.string.gecko_engine_badge
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isPrivate) AuroraViolet else EmeraldSafe,
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = stringResource(R.string.app_tagline),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                            }
                        }

                        if (isWideScreen) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TvActionPill(
                                    label = "Remote Guide",
                                    icon = Icons.Rounded.Gamepad,
                                    onClick = { onOpenPanel(BrowserPanel.REMOTE_GUIDE) },
                                    focusColor = accentColor,
                                    modifier = Modifier.testTag("home_remote_guide_btn"),
                                )
                                TvActionPill(
                                    label = stringResource(R.string.new_private_tab),
                                    icon = Icons.Rounded.VisibilityOff,
                                    onClick = onNewPrivateTab,
                                    focusColor = AuroraViolet,
                                    modifier = Modifier.testTag("home_private_tab_btn"),
                                )
                            }
                        }
                    }
                }

                // Hero Search / URL Entry Pill
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvFocusableSurface(
                            onClick = onFocusSearchBar,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(62.dp)
                                .focusRequester(heroSearchRequester)
                                .testTag("home_hero_search_bar"),
                            shape = RoundedCornerShape(20.dp),
                            containerColor = MidnightSlate.copy(alpha = 0.92f),
                            focusedContainerColor = ElevatedSlate,
                            focusBorderColor = accentColor,
                            focusedScale = 1.02f,
                            contentPadding = PaddingValues(horizontal = 20.dp),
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
                                    modifier = Modifier.size(24.dp),
                                )
                                Text(
                                    text = "Search with ${selectedEngine.label} or enter URL…",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isFocused) Color.White else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = accentColor.copy(alpha = 0.18f),
                                ) {
                                    Text(
                                        text = "OK",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accentColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }

                        // Quick Search Engine & Utility Row
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            items(SearchEngine.entries) { engine ->
                                TvActionPill(
                                    label = engine.label,
                                    onClick = { onSelectSearchEngine(engine) },
                                    selected = engine == selectedEngine,
                                    focusColor = accentColor,
                                    containerColor = MidnightSlate.copy(alpha = 0.85f),
                                    modifier = Modifier.testTag("engine_chip_${engine.name.lowercase()}"),
                                )
                            }
                            item {
                                TvActionPill(
                                    label = if (activeExtensionsCount > 0) {
                                        "Extensions ($activeExtensionsCount)"
                                    } else {
                                        "Extensions"
                                    },
                                    icon = Icons.Rounded.Extension,
                                    selected = activeExtensionsCount > 0,
                                    onClick = { onOpenPanel(BrowserPanel.EXTENSIONS) },
                                    focusColor = EmeraldSafe,
                                    containerColor = MidnightSlate.copy(alpha = 0.85f),
                                    modifier = Modifier.testTag("home_extensions_chip"),
                                )
                            }
                            item {
                                TvActionPill(
                                    label = stringResource(R.string.panel_bookmarks),
                                    icon = Icons.Rounded.Bookmark,
                                    onClick = { onOpenPanel(BrowserPanel.BOOKMARKS) },
                                    focusColor = accentColor,
                                    containerColor = MidnightSlate.copy(alpha = 0.85f),
                                    modifier = Modifier.testTag("home_bookmarks_chip"),
                                )
                            }
                            item {
                                TvActionPill(
                                    label = stringResource(R.string.panel_history),
                                    icon = Icons.Rounded.History,
                                    onClick = { onOpenPanel(BrowserPanel.HISTORY) },
                                    focusColor = accentColor,
                                    containerColor = MidnightSlate.copy(alpha = 0.85f),
                                    modifier = Modifier.testTag("home_history_chip"),
                                )
                            }
                            item {
                                TvActionPill(
                                    label = stringResource(R.string.panel_settings),
                                    icon = Icons.Rounded.Settings,
                                    onClick = { onOpenPanel(BrowserPanel.SETTINGS) },
                                    focusColor = accentColor,
                                    containerColor = MidnightSlate.copy(alpha = 0.85f),
                                    modifier = Modifier.testTag("home_settings_chip"),
                                )
                            }
                        }
                    }
                }

                // Speed Dial & Bookmarks Grid Section
                item {
                    Text(
                        text = stringResource(R.string.speed_dial_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

                val rows = bookmarks.chunked(gridColumns)
                items(rows) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        rowItems.forEach { bookmark ->
                            SpeedDialCard(
                                bookmark = bookmark,
                                focusColor = accentColor,
                                onClick = { onOpenUrl(bookmark.url) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("speed_dial_${bookmark.id}"),
                            )
                        }
                        repeat(gridColumns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                // Recently Visited TV Horizontal Rail
                if (recentHistory.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.recent_history_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(recentHistory.take(10), key = { it.id }) { entry ->
                                    RecentHistoryTile(
                                        entry = entry,
                                        focusColor = accentColor,
                                        onClick = { onOpenUrl(entry.url) },
                                    )
                                }
                            }
                        }
                    }
                }

                // TV Remote Navigation Hint Footer
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MidnightSlate.copy(alpha = 0.72f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Gamepad,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.home_hint_bar),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedDialCard(
    bookmark: BookmarkEntity,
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
        modifier = modifier.height(112.dp),
        shape = RoundedCornerShape(18.dp),
        containerColor = MidnightSlate.copy(alpha = 0.9f),
        focusedContainerColor = ElevatedSlate,
        focusBorderColor = focusColor,
        focusedScale = 1.06f,
        contentPadding = PaddingValues(16.dp),
    ) { isFocused ->
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                tileAccent,
                                tileAccent.copy(alpha = 0.62f),
                            )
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
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = bookmark.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isFocused) Color.White else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = host.ifBlank { bookmark.category },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = tileAccent.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = bookmark.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = tileAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentHistoryTile(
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
            .width(220.dp)
            .height(74.dp),
        shape = RoundedCornerShape(16.dp),
        containerColor = MidnightSlate.copy(alpha = 0.88f),
        focusedContainerColor = ElevatedSlate,
        focusBorderColor = focusColor,
        focusedScale = 1.05f,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) { isFocused ->
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(ElevatedSlate, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = if (isFocused) focusColor else TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isFocused) Color.White else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = host.ifBlank { entry.url },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
