package com.camelo.browser.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "fireproof_sites")
data class FireproofSiteEntity(
    @PrimaryKey val domain: String,
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "tracker_logs")
data class BlockedTrackerLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pageHost: String,
    val trackerDomain: String,
    val companyName: String,
    val category: String,
    val blockedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "privacy_whitelist")
data class PrivacyWhitelistEntity(
    @PrimaryKey val domain: String,
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val systemDownloadId: Long = -1L,
    val fileName: String,
    val url: String,
    val mimeType: String,
    val localUri: String? = null,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val status: String = DownloadStatus.DOWNLOADING,
    val createdAt: Long = System.currentTimeMillis(),
)

object DownloadStatus {
    const val DOWNLOADING = "DOWNLOADING"
    const val PAUSED = "PAUSED"
    const val COMPLETED = "COMPLETED"
    const val FAILED = "FAILED"
}
