package com.example.data

import android.net.Uri
import com.example.viewmodel.CursorSpeed
import com.example.viewmodel.RemoteNavMode
import com.example.viewmodel.SearchEngine
import kotlinx.coroutines.flow.Flow

class BrowserRepository(
    private val bookmarkDao: BookmarkDao,
    private val historyDao: HistoryDao,
    private val preferences: BrowserPreferences,
) {
    val bookmarks: Flow<List<BookmarkEntity>> = bookmarkDao.observeAll()
    val recentHistory: Flow<List<HistoryEntity>> = historyDao.observeRecent()
    val settings: Flow<BrowserSettings> = preferences.settingsFlow

    suspend fun seedDefaultBookmarksIfEmpty() {
        if (bookmarkDao.count() == 0) {
            val now = System.currentTimeMillis()
            bookmarkDao.insertAll(
                listOf(
                    BookmarkEntity(
                        title = "YouTube",
                        url = "https://www.youtube.com",
                        monogram = "YT",
                        accentColorArgb = 0xFFFF3B5C,
                        category = "Video",
                        createdAt = now,
                    ),
                    BookmarkEntity(
                        title = "Wikipedia",
                        url = "https://www.wikipedia.org",
                        monogram = "W",
                        accentColorArgb = 0xFF5C9BFF,
                        category = "Reference",
                        createdAt = now + 1,
                    ),
                    BookmarkEntity(
                        title = "Mozilla",
                        url = "https://www.mozilla.org",
                        monogram = "MZ",
                        accentColorArgb = 0xFFFF6A2B,
                        category = "Web",
                        createdAt = now + 2,
                    ),
                    BookmarkEntity(
                        title = "GitHub",
                        url = "https://github.com/mozilla-firefox/firefox",
                        monogram = "GH",
                        accentColorArgb = 0xFF8A6BFF,
                        category = "Code",
                        createdAt = now + 3,
                    ),
                    BookmarkEntity(
                        title = "DuckDuckGo",
                        url = "https://duckduckgo.com",
                        monogram = "DD",
                        accentColorArgb = 0xFFFF9F1C,
                        category = "Search",
                        createdAt = now + 4,
                    ),
                    BookmarkEntity(
                        title = "BBC News",
                        url = "https://www.bbc.com/news",
                        monogram = "BC",
                        accentColorArgb = 0xFFE63946,
                        category = "News",
                        createdAt = now + 5,
                    ),
                    BookmarkEntity(
                        title = "Reddit",
                        url = "https://www.reddit.com",
                        monogram = "RD",
                        accentColorArgb = 0xFFFF5722,
                        category = "Community",
                        createdAt = now + 6,
                    ),
                    BookmarkEntity(
                        title = "Internet Archive",
                        url = "https://archive.org",
                        monogram = "IA",
                        accentColorArgb = 0xFF2CEAA3,
                        category = "Media",
                        createdAt = now + 7,
                    ),
                )
            )
        }
    }

    suspend fun toggleBookmark(title: String, url: String, currentlyBookmarked: Boolean) {
        if (currentlyBookmarked) {
            bookmarkDao.deleteByUrl(url)
        } else {
            val cleanTitle = title.ifBlank { extractHost(url) }
            val monogram = buildMonogram(cleanTitle)
            val palette = listOf(
                0xFFFF6A2B,
                0xFF8A6BFF,
                0xFF2CEAA3,
                0xFFFFB224,
                0xFF5C9BFF,
                0xFFFF5470,
            )
            val accent = palette[(url.hashCode() and Int.MAX_VALUE) % palette.size]
            bookmarkDao.insert(
                BookmarkEntity(
                    title = cleanTitle,
                    url = url,
                    monogram = monogram,
                    accentColorArgb = accent,
                    category = "Pinned",
                )
            )
        }
    }

    suspend fun deleteBookmark(id: Long) = bookmarkDao.deleteById(id)

    suspend fun recordVisit(title: String, url: String) {
        if (url.isBlank() || url.startsWith("about:")) return
        historyDao.deleteByUrl(url)
        historyDao.insert(
            HistoryEntity(
                title = title.ifBlank { extractHost(url) },
                url = url,
                visitedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun deleteHistoryItem(id: Long) = historyDao.deleteById(id)

    suspend fun clearHistory() = historyDao.clearAll()

    suspend fun setSearchEngine(engine: SearchEngine) = preferences.setSearchEngine(engine)
    suspend fun setDesktopMode(enabled: Boolean) = preferences.setDesktopMode(enabled)
    suspend fun setTrackerShield(enabled: Boolean) = preferences.setTrackerShield(enabled)
    suspend fun setRemoteNavMode(mode: RemoteNavMode) = preferences.setRemoteNavMode(mode)
    suspend fun setCursorSpeed(speed: CursorSpeed) = preferences.setCursorSpeed(speed)
    suspend fun setTextZoom(percent: Int) = preferences.setTextZoom(percent)
    suspend fun setUblockAutoInstallCompleted(completed: Boolean) =
        preferences.setUblockAutoInstallCompleted(completed)

    private fun extractHost(url: String): String {
        return runCatching { Uri.parse(url).host?.removePrefix("www.") }
            .getOrNull()
            ?.ifBlank { url }
            ?: url
    }

    private fun buildMonogram(title: String): String {
        val parts = title.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
            parts.isNotEmpty() -> parts[0].take(2).uppercase()
            else -> "TV"
        }
    }
}
