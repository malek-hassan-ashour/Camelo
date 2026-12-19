package com.camelo.browser.gallery

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GalleryDao {

    // Media Items
    @Query("SELECT * FROM gallery_media_items ORDER BY addedAt DESC")
    fun observeAllMedia(): Flow<List<GalleryMediaItemEntity>>

    @Query("SELECT * FROM gallery_media_items WHERE mediaType = 'MOVIE' ORDER BY displayTitle COLLATE NOCASE ASC")
    fun observeMovies(): Flow<List<GalleryMediaItemEntity>>

    @Query("SELECT * FROM gallery_media_items WHERE mediaType = 'AUDIO' ORDER BY displayTitle COLLATE NOCASE ASC")
    fun observeAudio(): Flow<List<GalleryMediaItemEntity>>

    @Query(
        "SELECT * FROM gallery_media_items " +
            "WHERE mediaType = 'UNCLASSIFIED' OR fileStatus = 'NEEDS_REVIEW' " +
            "ORDER BY addedAt DESC",
    )
    fun observeUnclassified(): Flow<List<GalleryMediaItemEntity>>

    @Query(
        "SELECT * FROM gallery_media_items " +
            "WHERE seriesId = :seriesId " +
            "ORDER BY COALESCE(seasonNumber, 999999) ASC, COALESCE(episodeNumber, 999999) ASC, displayTitle COLLATE NOCASE ASC",
    )
    fun observeEpisodesForSeries(seriesId: Long): Flow<List<GalleryMediaItemEntity>>

    @Query(
        "SELECT * FROM gallery_media_items " +
            "WHERE seriesId = :seriesId " +
            "ORDER BY COALESCE(seasonNumber, 999999) ASC, COALESCE(episodeNumber, 999999) ASC, displayTitle COLLATE NOCASE ASC",
    )
    suspend fun getEpisodesForSeries(seriesId: Long): List<GalleryMediaItemEntity>

    @Query(
        "SELECT * FROM gallery_media_items " +
            "WHERE seriesId = :seriesId AND seasonNumber = :seasonNumber " +
            "ORDER BY COALESCE(episodeNumber, 999999) ASC, displayTitle COLLATE NOCASE ASC",
    )
    suspend fun getEpisodesForSeason(seriesId: Long, seasonNumber: Int): List<GalleryMediaItemEntity>

    @Query("SELECT * FROM gallery_media_items WHERE id = :id LIMIT 1")
    fun observeMediaById(id: Long): Flow<GalleryMediaItemEntity?>

    @Query("SELECT * FROM gallery_media_items WHERE id = :id LIMIT 1")
    suspend fun getMediaById(id: Long): GalleryMediaItemEntity?

    @Query("SELECT * FROM gallery_media_items")
    suspend fun getAllMediaSnapshot(): List<GalleryMediaItemEntity>

    @Query("SELECT * FROM gallery_media_items WHERE sourceUri = :sourceUri LIMIT 1")
    suspend fun findBySourceUri(sourceUri: String): GalleryMediaItemEntity?

    @Query("SELECT * FROM gallery_media_items WHERE downloadId = :downloadId LIMIT 1")
    suspend fun findByDownloadId(downloadId: Long): GalleryMediaItemEntity?

    @Query("SELECT * FROM gallery_media_items WHERE originalFileName = :fileName AND fileSizeBytes = :fileSizeBytes AND fileSizeBytes > 0 LIMIT 1")
    suspend fun findByNameAndSize(fileName: String, fileSizeBytes: Long): GalleryMediaItemEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMedia(item: GalleryMediaItemEntity): Long

    @Update
    suspend fun updateMedia(item: GalleryMediaItemEntity)

    @Query("UPDATE gallery_media_items SET lastPositionMs = :positionMs, durationMs = CASE WHEN :durationMs > 0 THEN :durationMs ELSE durationMs END, lastPlayedAt = :playedAt WHERE id = :mediaId")
    suspend fun updatePlaybackProgress(mediaId: Long, positionMs: Long, durationMs: Long, playedAt: Long)

    @Query("UPDATE gallery_media_items SET fileStatus = :status WHERE id = :mediaId")
    suspend fun updateFileStatus(mediaId: Long, status: String)

    @Query("DELETE FROM gallery_media_items WHERE id = :mediaId")
    suspend fun deleteMediaById(mediaId: Long)

    @Query("DELETE FROM gallery_media_items")
    suspend fun deleteAllMedia()

    // Series
    @Query("SELECT * FROM gallery_series ORDER BY title COLLATE NOCASE ASC")
    fun observeAllSeries(): Flow<List<GallerySeriesEntity>>

    @Query("SELECT * FROM gallery_series WHERE id = :id LIMIT 1")
    fun observeSeriesById(id: Long): Flow<GallerySeriesEntity?>

    @Query("SELECT * FROM gallery_series WHERE id = :id LIMIT 1")
    suspend fun getSeriesById(id: Long): GallerySeriesEntity?

    @Query("SELECT * FROM gallery_series WHERE normalizedKey = :key LIMIT 1")
    suspend fun getSeriesByKey(key: String): GallerySeriesEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSeries(series: GallerySeriesEntity): Long

    @Update
    suspend fun updateSeries(series: GallerySeriesEntity)

    @Query("DELETE FROM gallery_series WHERE id = :seriesId")
    suspend fun deleteSeriesById(seriesId: Long)

    @Query("DELETE FROM gallery_series")
    suspend fun deleteAllSeries()

    @Query("SELECT COUNT(*) FROM gallery_media_items WHERE seriesId = :seriesId")
    suspend fun countMediaInSeries(seriesId: Long): Int

    // Seasons
    @Query("SELECT * FROM gallery_seasons WHERE seriesId = :seriesId ORDER BY seasonNumber ASC")
    fun observeSeasonsForSeries(seriesId: Long): Flow<List<GallerySeasonEntity>>

    @Query("SELECT * FROM gallery_seasons WHERE seriesId = :seriesId AND seasonNumber = :seasonNumber LIMIT 1")
    suspend fun getSeason(seriesId: Long, seasonNumber: Int): GallerySeasonEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSeason(season: GallerySeasonEntity): Long

    @Query("DELETE FROM gallery_seasons WHERE seriesId = :seriesId AND id NOT IN (SELECT DISTINCT seasonId FROM gallery_media_items WHERE seasonId IS NOT NULL)")
    suspend fun pruneEmptySeasons(seriesId: Long)

    // Collections
    @Query("SELECT * FROM gallery_collections ORDER BY name COLLATE NOCASE ASC")
    fun observeCollections(): Flow<List<GalleryCollectionEntity>>

    @Query("SELECT * FROM gallery_collection_items")
    fun observeCollectionRefs(): Flow<List<GalleryCollectionItemCrossRef>>

    @Query(
        "SELECT m.* FROM gallery_media_items m " +
            "INNER JOIN gallery_collection_items ref ON ref.mediaId = m.id " +
            "WHERE ref.collectionId = :collectionId " +
            "ORDER BY m.addedAt DESC",
    )
    fun observeMediaInCollection(collectionId: Long): Flow<List<GalleryMediaItemEntity>>

    @Query("SELECT mediaId FROM gallery_collection_items WHERE collectionId = :collectionId")
    suspend fun getMediaIdsInCollection(collectionId: Long): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollection(collection: GalleryCollectionEntity): Long

    @Update
    suspend fun updateCollection(collection: GalleryCollectionEntity)

    @Query("DELETE FROM gallery_collections WHERE id = :collectionId")
    suspend fun deleteCollectionById(collectionId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addMediaToCollection(ref: GalleryCollectionItemCrossRef)

    @Query("DELETE FROM gallery_collection_items WHERE collectionId = :collectionId AND mediaId = :mediaId")
    suspend fun removeMediaFromCollection(collectionId: Long, mediaId: Long)

    @Query("DELETE FROM gallery_collection_items")
    suspend fun deleteAllCollectionRefs()

    @Query("DELETE FROM gallery_collections")
    suspend fun deleteAllCollections()
}
