package com.camelo.browser.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CameloDao {
    // Bookmarks & Favorites
    @Query("SELECT * FROM bookmarks ORDER BY isFavorite DESC, createdAt DESC")
    fun observeAllBookmarks(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE isFavorite = 1 ORDER BY createdAt ASC")
    fun observeFavorites(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE url = :url LIMIT 1")
    suspend fun getBookmarkByUrl(url: String): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(bookmark: BookmarkEntity): Long

    @Update
    suspend fun updateBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmarkById(id: Long)

    // History
    @Query("SELECT * FROM history ORDER BY visitedAt DESC LIMIT 200")
    fun observeHistory(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history WHERE title LIKE '%' || :query || '%' OR url LIKE '%' || :query || '%' ORDER BY visitedAt DESC LIMIT 6")
    suspend fun searchHistory(query: String): List<HistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: HistoryEntity)

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun deleteHistoryItem(id: Long)

    @Query("DELETE FROM history")
    suspend fun clearAllHistory()

    // Fireproof Sites
    @Query("SELECT * FROM fireproof_sites ORDER BY addedAt DESC")
    fun observeFireproofSites(): Flow<List<FireproofSiteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFireproofSite(site: FireproofSiteEntity)

    @Query("DELETE FROM fireproof_sites WHERE domain = :domain")
    suspend fun deleteFireproofSite(domain: String)

    @Query("SELECT EXISTS(SELECT 1 FROM fireproof_sites WHERE domain = :domain)")
    suspend fun isFireproof(domain: String): Boolean

    // Privacy Whitelist (sites with Privacy Protection disabled)
    @Query("SELECT * FROM privacy_whitelist ORDER BY addedAt DESC")
    fun observeWhitelistedSites(): Flow<List<PrivacyWhitelistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWhitelistedSite(site: PrivacyWhitelistEntity)

    @Query("DELETE FROM privacy_whitelist WHERE domain = :domain")
    suspend fun deleteWhitelistedSite(domain: String)

    // Tracker Logs
    @Query("SELECT COUNT(*) FROM tracker_logs")
    fun observeTotalTrackersBlocked(): Flow<Int>

    @Query("SELECT * FROM tracker_logs ORDER BY blockedAt DESC LIMIT 100")
    fun observeRecentTrackerLogs(): Flow<List<BlockedTrackerLogEntity>>

    @Insert
    suspend fun insertTrackerLog(log: BlockedTrackerLogEntity)

    @Query("DELETE FROM tracker_logs")
    suspend fun clearTrackerLogs()

    // Downloads
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE status IN ('DOWNLOADING', 'PAUSED')")
    suspend fun getActiveDownloads(): List<DownloadEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownload(download: DownloadEntity): Long

    @Update
    suspend fun updateDownload(download: DownloadEntity)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteDownloadById(id: Long)
}
