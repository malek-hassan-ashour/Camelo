package com.camelo.browser.data.local

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CameloRepository(private val dao: CameloDao) {
    val bookmarks: Flow<List<BookmarkEntity>> = dao.observeAllBookmarks()
    val favorites: Flow<List<BookmarkEntity>> = dao.observeFavorites()
    val history: Flow<List<HistoryEntity>> = dao.observeHistory()
    val downloads: Flow<List<DownloadEntity>> = dao.observeDownloads()
    val fireproofSites: Flow<List<FireproofSiteEntity>> = dao.observeFireproofSites()
    val fireproofDomains: Flow<Set<String>> = dao.observeFireproofSites().map { list ->
        list.map { it.domain.lowercase() }.toSet()
    }
    val whitelistedDomains: Flow<Set<String>> = dao.observeWhitelistedSites().map { list ->
        list.map { it.domain.lowercase() }.toSet()
    }
    val totalTrackersBlocked: Flow<Int> = dao.observeTotalTrackersBlocked()
    val recentTrackerLogs: Flow<List<BlockedTrackerLogEntity>> = dao.observeRecentTrackerLogs()

    suspend fun getBookmarkByUrl(url: String): BookmarkEntity? = dao.getBookmarkByUrl(url)

    suspend fun saveBookmark(title: String, url: String, isFavorite: Boolean) {
        val existing = dao.getBookmarkByUrl(url)
        if (existing != null) {
            dao.updateBookmark(existing.copy(title = title.ifBlank { existing.title }, isFavorite = isFavorite))
        } else {
            dao.upsertBookmark(
                BookmarkEntity(
                    title = title.ifBlank { url },
                    url = url,
                    isFavorite = isFavorite,
                ),
            )
        }
    }

    suspend fun toggleFavorite(bookmark: BookmarkEntity) {
        dao.updateBookmark(bookmark.copy(isFavorite = !bookmark.isFavorite))
    }

    suspend fun updateBookmark(bookmark: BookmarkEntity, newTitle: String, newUrl: String) {
        dao.updateBookmark(
            bookmark.copy(
                title = newTitle.ifBlank { bookmark.title },
                url = newUrl.ifBlank { bookmark.url },
            ),
        )
    }

    suspend fun deleteBookmark(id: Long) = dao.deleteBookmarkById(id)

    suspend fun recordHistory(title: String, url: String) {
        if (url.isBlank() || url.startsWith("about:") || url.startsWith("camelo://") || url.startsWith("duck://")) return
        dao.insertHistory(
            HistoryEntity(
                title = title.ifBlank { url },
                url = url,
            ),
        )
    }

    suspend fun searchHistory(query: String): List<HistoryEntity> {
        if (query.isBlank()) return emptyList()
        return dao.searchHistory(query)
    }

    suspend fun deleteHistoryItem(id: Long) = dao.deleteHistoryItem(id)

    suspend fun clearAllHistory() = dao.clearAllHistory()

    suspend fun toggleFireproof(domain: String): Boolean {
        val normalized = domain.lowercase().removePrefix("www.")
        val currentlyFireproof = dao.isFireproof(normalized)
        if (currentlyFireproof) {
            dao.deleteFireproofSite(normalized)
            return false
        } else {
            dao.insertFireproofSite(FireproofSiteEntity(domain = normalized))
            return true
        }
    }

    suspend fun removeFireproof(domain: String) = dao.deleteFireproofSite(domain.lowercase().removePrefix("www."))

    suspend fun setSitePrivacyEnabled(domain: String, enabled: Boolean) {
        val normalized = domain.lowercase().removePrefix("www.")
        if (enabled) {
            dao.deleteWhitelistedSite(normalized)
        } else {
            dao.insertWhitelistedSite(PrivacyWhitelistEntity(domain = normalized))
        }
    }

    suspend fun logBlockedTracker(
        pageHost: String,
        trackerDomain: String,
        companyName: String,
        category: String,
    ) {
        dao.insertTrackerLog(
            BlockedTrackerLogEntity(
                pageHost = pageHost,
                trackerDomain = trackerDomain,
                companyName = companyName,
                category = category,
            ),
        )
    }

    suspend fun clearTrackerLogs() = dao.clearTrackerLogs()

    suspend fun insertDownload(download: DownloadEntity): Long = dao.insertDownload(download)

    suspend fun updateDownload(download: DownloadEntity) = dao.updateDownload(download)

    suspend fun getActiveDownloads(): List<DownloadEntity> = dao.getActiveDownloads()

    suspend fun deleteDownload(id: Long) = dao.deleteDownloadById(id)

    suspend fun seedInitialFavoritesIfEmpty(currentBookmarks: List<BookmarkEntity>) {
        if (currentBookmarks.isNotEmpty()) return
        val defaults = listOf(
            BookmarkEntity(title = "Google", url = "https://www.google.com", isFavorite = true),
            BookmarkEntity(title = "Wikipedia", url = "https://en.m.wikipedia.org", isFavorite = true),
            BookmarkEntity(title = "GitHub", url = "https://github.com", isFavorite = true),
            BookmarkEntity(title = "YouTube", url = "https://m.youtube.com", isFavorite = true),
        )
        defaults.forEach { dao.upsertBookmark(it) }
    }
}
