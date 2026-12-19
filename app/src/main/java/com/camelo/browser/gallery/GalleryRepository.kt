package com.camelo.browser.gallery

import android.net.Uri
import com.camelo.browser.data.local.DownloadEntity
import com.camelo.browser.data.local.DownloadStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

/**
 * Local-only repository orchestrating Room metadata, smart classification,
 * download completion ingestion, numeric episode ordering, and private storage.
 */
class GalleryRepository(
    private val dao: GalleryDao,
    val storageManager: GalleryStorageManager,
) {
    val allMedia: Flow<List<GalleryMediaItemEntity>> = dao.observeAllMedia()
    val movies: Flow<List<GalleryMediaItemEntity>> = dao.observeMovies()
    val audio: Flow<List<GalleryMediaItemEntity>> = dao.observeAudio()
    val unclassified: Flow<List<GalleryMediaItemEntity>> = dao.observeUnclassified()
    val allSeries: Flow<List<GallerySeriesEntity>> = dao.observeAllSeries()
    val collections: Flow<List<GalleryCollectionEntity>> = dao.observeCollections()

    val seriesSummaries: Flow<List<GallerySeriesSummary>> = combine(
        dao.observeAllSeries(),
        dao.observeAllMedia(),
    ) { seriesList, mediaList ->
        seriesList.mapNotNull { series ->
            val episodes = mediaList.filter { it.seriesId == series.id }
            if (episodes.isEmpty()) {
                null
            } else {
                val distinctSeasons = episodes.mapNotNull { it.seasonNumber }.distinct().size.coerceAtLeast(1)
                GallerySeriesSummary(
                    series = series,
                    seasonCount = distinctSeasons,
                    episodeCount = episodes.size,
                    latestAddedAt = episodes.maxOfOrNull { it.addedAt } ?: series.createdAt,
                )
            }
        }
    }

    val collectionSummaries: Flow<List<GalleryCollectionSummary>> = combine(
        dao.observeCollections(),
        dao.observeCollectionRefs(),
    ) { collections, refs ->
        val countsByCollection = refs.groupingBy { it.collectionId }.eachCount()
        collections.map { col ->
            GalleryCollectionSummary(
                collection = col,
                itemCount = countsByCollection[col.id] ?: 0,
            )
        }
    }

    fun observeMediaById(id: Long): Flow<GalleryMediaItemEntity?> = dao.observeMediaById(id)

    fun observeSeriesById(id: Long): Flow<GallerySeriesEntity?> = dao.observeSeriesById(id)

    fun observeEpisodesForSeries(seriesId: Long): Flow<List<GalleryMediaItemEntity>> =
        dao.observeEpisodesForSeries(seriesId)

    fun observeSeasonsForSeries(seriesId: Long): Flow<List<GallerySeasonEntity>> =
        dao.observeSeasonsForSeries(seriesId)

    fun observeMediaInCollection(collectionId: Long): Flow<List<GalleryMediaItemEntity>> =
        dao.observeMediaInCollection(collectionId)

    /**
     * Isolated integration hook called ONLY after DownloadController confirms COMPLETED.
     * Ignores partial, paused, failed, APK, PDF, and image downloads.
     * Returns inserted mediaId, or null if skipped/duplicate/unsupported.
     */
    suspend fun registerCompletedDownload(
        download: DownloadEntity,
        copyToPrivateStorage: Boolean = false,
    ): Long? = withContext(Dispatchers.IO) {
        if (download.status != DownloadStatus.COMPLETED) return@withContext null
        val uriString = download.localUri?.takeIf { it.isNotBlank() } ?: return@withContext null
        if (!MediaFilenameParser.isSupportedMedia(download.fileName, download.mimeType)) return@withContext null
        if (MediaFilenameParser.isPartialOrTempFile(download.fileName)) return@withContext null

        // Deduplicate by download ID, URI, or exact (name + size)
        if (download.id > 0L && dao.findByDownloadId(download.id) != null) return@withContext null
        if (dao.findBySourceUri(uriString) != null) return@withContext null
        val knownSize = download.totalBytes.takeIf { it > 0L } ?: download.bytesDownloaded
        if (knownSize > 0L && dao.findByNameAndSize(download.fileName, knownSize) != null) {
            return@withContext null
        }

        val parsedUri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext null
        var privatePath: String? = null
        var storageMode = GalleryStorageMode.DOWNLOAD_REFERENCE
        var effectiveSize = knownSize

        if (copyToPrivateStorage) {
            val copyResult = storageManager.copyToPrivateStorage(parsedUri, download.fileName, knownSize)
            if (copyResult.isSuccess) {
                val file = copyResult.getOrNull()!!
                privatePath = file.absolutePath
                storageMode = GalleryStorageMode.PRIVATE_COPY
                effectiveSize = file.length()
            }
        }

        val mime = download.mimeType.ifBlank { storageManager.guessMimeFromName(download.fileName) }
        val parsed = MediaFilenameParser.parse(download.fileName, mime)
        insertParsedMedia(
            originalFileName = download.fileName,
            mimeType = mime,
            sourceUri = uriString,
            privateFilePath = privatePath,
            storageMode = storageMode,
            fileSizeBytes = effectiveSize,
            parsed = parsed,
            downloadId = download.id.takeIf { it > 0L },
        )
    }

    /**
     * Imports a user-selected SAF URI. Copies into private storage when requested.
     * Prevents duplicates and rejects unsupported/partial files.
     */
    suspend fun importUri(
        uri: Uri,
        copyToPrivateStorage: Boolean = true,
    ): Long? = withContext(Dispatchers.IO) {
        val candidate = storageManager.inspectUri(uri)
        if (!candidate.isSupported) return@withContext null

        val uriStr = uri.toString()
        if (dao.findBySourceUri(uriStr) != null) return@withContext null
        if (candidate.sizeBytes > 0L && dao.findByNameAndSize(candidate.fileName, candidate.sizeBytes) != null) {
            return@withContext null
        }

        var privatePath: String? = null
        var storageMode = GalleryStorageMode.URI_REFERENCE
        var effectiveSize = candidate.sizeBytes

        if (copyToPrivateStorage) {
            val copied = storageManager.copyToPrivateStorage(uri, candidate.fileName, candidate.sizeBytes)
            if (copied.isFailure) return@withContext null
            val dest = copied.getOrNull() ?: return@withContext null
            privatePath = dest.absolutePath
            storageMode = GalleryStorageMode.PRIVATE_COPY
            effectiveSize = dest.length()
        } else {
            storageManager.takePersistableReadPermission(uri)
        }

        insertParsedMedia(
            originalFileName = candidate.fileName,
            mimeType = candidate.mimeType,
            sourceUri = uriStr,
            privateFilePath = privatePath,
            storageMode = storageMode,
            fileSizeBytes = effectiveSize,
            parsed = candidate.parsed,
            downloadId = null,
        )
    }

    private suspend fun insertParsedMedia(
        originalFileName: String,
        mimeType: String,
        sourceUri: String,
        privateFilePath: String?,
        storageMode: String,
        fileSizeBytes: Long,
        parsed: ParsedMediaInfo,
        downloadId: Long?,
    ): Long {
        var seriesId: Long? = null
        var seasonId: Long? = null
        if (parsed.mediaType == GalleryMediaType.EPISODE && !parsed.seriesName.isNullOrBlank()) {
            val series = getOrCreateSeries(parsed.seriesName)
            seriesId = series.id
            val seasonNum = parsed.seasonNumber ?: 1
            seasonId = getOrCreateSeason(series.id, seasonNum).id
        }

        val entity = GalleryMediaItemEntity(
            displayTitle = parsed.displayTitle,
            originalFileName = originalFileName,
            extension = parsed.extension,
            mimeType = mimeType,
            mediaType = parsed.mediaType,
            fileStatus = parsed.fileStatus,
            storageMode = storageMode,
            sourceUri = sourceUri,
            privateFilePath = privateFilePath,
            fileSizeBytes = fileSizeBytes,
            seriesId = seriesId,
            seasonId = seasonId,
            seasonNumber = if (parsed.mediaType == GalleryMediaType.EPISODE) parsed.seasonNumber ?: 1 else null,
            episodeNumber = if (parsed.mediaType == GalleryMediaType.EPISODE) parsed.episodeNumber else null,
            suggestedSeriesName = parsed.suggestedSeriesName,
            suggestedSeasonNumber = parsed.suggestedSeasonNumber,
            suggestedEpisodeNumber = parsed.suggestedEpisodeNumber,
            downloadId = downloadId,
        )
        return dao.insertMedia(entity)
    }

    private suspend fun getOrCreateSeries(rawTitle: String): GallerySeriesEntity {
        val clean = rawTitle.trim()
        val key = MediaFilenameParser.normalizeSeriesKey(clean)
        dao.getSeriesByKey(key)?.let { return it }
        val newId = dao.insertSeries(GallerySeriesEntity(title = clean, normalizedKey = key))
        return GallerySeriesEntity(id = newId, title = clean, normalizedKey = key)
    }

    private suspend fun getOrCreateSeason(seriesId: Long, seasonNumber: Int): GallerySeasonEntity {
        dao.getSeason(seriesId, seasonNumber)?.let { return it }
        val newId = dao.insertSeason(
            GallerySeasonEntity(
                seriesId = seriesId,
                seasonNumber = seasonNumber,
                title = "Season $seasonNumber",
            ),
        )
        return GallerySeasonEntity(id = newId, seriesId = seriesId, seasonNumber = seasonNumber, title = "Season $seasonNumber")
    }

    suspend fun reclassifyAsEpisode(
        mediaId: Long,
        seriesName: String,
        seasonNumber: Int,
        episodeNumber: Int,
    ) = withContext(Dispatchers.IO) {
        val existing = dao.getMediaById(mediaId) ?: return@withContext
        val oldSeriesId = existing.seriesId
        val series = getOrCreateSeries(seriesName.ifBlank { existing.displayTitle })
        val validSeason = seasonNumber.coerceAtLeast(1)
        val validEpisode = episodeNumber.coerceAtLeast(0)
        val season = getOrCreateSeason(series.id, validSeason)
        val epLabel = MediaFilenameParser.formatEpisodeCode(validSeason, validEpisode)
        dao.updateMedia(
            existing.copy(
                displayTitle = "${series.title} • $epLabel",
                mediaType = GalleryMediaType.EPISODE,
                fileStatus = if (storageManager.isItemReadable(existing)) GalleryFileStatus.AVAILABLE else existing.fileStatus,
                seriesId = series.id,
                seasonId = season.id,
                seasonNumber = validSeason,
                episodeNumber = validEpisode,
                suggestedSeriesName = null,
                suggestedSeasonNumber = null,
                suggestedEpisodeNumber = null,
            ),
        )
        if (oldSeriesId != null && oldSeriesId != series.id) {
            dao.pruneEmptySeasons(oldSeriesId)
            if (dao.countMediaInSeries(oldSeriesId) == 0) {
                dao.deleteSeriesById(oldSeriesId)
            }
        }
    }

    suspend fun reclassifyAsMovie(mediaId: Long, newTitle: String) = withContext(Dispatchers.IO) {
        val existing = dao.getMediaById(mediaId) ?: return@withContext
        val oldSeriesId = existing.seriesId
        dao.updateMedia(
            existing.copy(
                displayTitle = newTitle.trim().ifBlank { existing.displayTitle },
                mediaType = GalleryMediaType.MOVIE,
                fileStatus = if (storageManager.isItemReadable(existing)) GalleryFileStatus.AVAILABLE else existing.fileStatus,
                seriesId = null,
                seasonId = null,
                seasonNumber = null,
                episodeNumber = null,
                suggestedSeriesName = null,
                suggestedSeasonNumber = null,
                suggestedEpisodeNumber = null,
            ),
        )
        if (oldSeriesId != null) {
            dao.pruneEmptySeasons(oldSeriesId)
            if (dao.countMediaInSeries(oldSeriesId) == 0) {
                dao.deleteSeriesById(oldSeriesId)
            }
        }
    }

    suspend fun reclassifyAsAudio(mediaId: Long, newTitle: String) = withContext(Dispatchers.IO) {
        val existing = dao.getMediaById(mediaId) ?: return@withContext
        val oldSeriesId = existing.seriesId
        dao.updateMedia(
            existing.copy(
                displayTitle = newTitle.trim().ifBlank { existing.displayTitle },
                mediaType = GalleryMediaType.AUDIO,
                fileStatus = if (storageManager.isItemReadable(existing)) GalleryFileStatus.AVAILABLE else existing.fileStatus,
                seriesId = null,
                seasonId = null,
                seasonNumber = null,
                episodeNumber = null,
            ),
        )
        if (oldSeriesId != null) {
            dao.pruneEmptySeasons(oldSeriesId)
            if (dao.countMediaInSeries(oldSeriesId) == 0) {
                dao.deleteSeriesById(oldSeriesId)
            }
        }
    }

    suspend fun renameSeries(seriesId: Long, newTitle: String) = withContext(Dispatchers.IO) {
        val existing = dao.getSeriesById(seriesId) ?: return@withContext
        val clean = newTitle.trim()
        if (clean.isBlank()) return@withContext
        val newKey = MediaFilenameParser.normalizeSeriesKey(clean)
        val duplicate = dao.getSeriesByKey(newKey)
        if (duplicate != null && duplicate.id != seriesId) {
            // Do not merge two separate series silently
            return@withContext
        }
        dao.updateSeries(existing.copy(title = clean, normalizedKey = newKey))
    }

    suspend fun savePlaybackProgress(mediaId: Long, positionMs: Long, durationMs: Long) {
        dao.updatePlaybackProgress(
            mediaId = mediaId,
            positionMs = positionMs.coerceAtLeast(0L),
            durationMs = durationMs.coerceAtLeast(0L),
            playedAt = System.currentTimeMillis(),
        )
    }

    suspend fun getMediaById(mediaId: Long): GalleryMediaItemEntity? = dao.getMediaById(mediaId)

    suspend fun getAllMediaSnapshot(): List<GalleryMediaItemEntity> = dao.getAllMediaSnapshot()

    suspend fun getEpisodesForSeries(seriesId: Long): List<GalleryMediaItemEntity> =
        dao.getEpisodesForSeries(seriesId)

    suspend fun getEpisodesForSeason(seriesId: Long, seasonNumber: Int): List<GalleryMediaItemEntity> =
        dao.getEpisodesForSeason(seriesId, seasonNumber)

    suspend fun verifyAllFileStatuses() = withContext(Dispatchers.IO) {
        val all = dao.getAllMediaSnapshot()
        for (item in all) {
            val readable = storageManager.isItemReadable(item)
            val newStatus = when {
                !readable -> GalleryFileStatus.MISSING
                item.mediaType == GalleryMediaType.UNCLASSIFIED -> GalleryFileStatus.NEEDS_REVIEW
                else -> GalleryFileStatus.AVAILABLE
            }
            if (newStatus != item.fileStatus) {
                dao.updateFileStatus(item.id, newStatus)
            }
        }
    }

    suspend fun deleteMediaItem(mediaId: Long, deletePrivateFile: Boolean = true) = withContext(Dispatchers.IO) {
        val existing = dao.getMediaById(mediaId) ?: return@withContext
        if (deletePrivateFile) {
            storageManager.deletePrivateFile(existing)
        }
        val oldSeriesId = existing.seriesId
        dao.deleteMediaById(mediaId)
        if (oldSeriesId != null) {
            dao.pruneEmptySeasons(oldSeriesId)
            if (dao.countMediaInSeries(oldSeriesId) == 0) {
                dao.deleteSeriesById(oldSeriesId)
            }
        }
    }

    // Collections
    suspend fun createCollection(name: String): Long? = withContext(Dispatchers.IO) {
        val clean = name.trim()
        if (clean.isBlank()) return@withContext null
        dao.insertCollection(GalleryCollectionEntity(name = clean))
    }

    suspend fun renameCollection(collection: GalleryCollectionEntity, newName: String) = withContext(Dispatchers.IO) {
        val clean = newName.trim()
        if (clean.isBlank()) return@withContext
        dao.updateCollection(collection.copy(name = clean))
    }

    /**
     * Deletes a collection WITHOUT deleting its media files unless deleteFiles is explicitly true.
     */
    suspend fun deleteCollection(collectionId: Long, deleteFiles: Boolean = false) = withContext(Dispatchers.IO) {
        if (deleteFiles) {
            val memberIds = dao.getMediaIdsInCollection(collectionId)
            memberIds.forEach { mediaId ->
                deleteMediaItem(mediaId, deletePrivateFile = true)
            }
        }
        dao.deleteCollectionById(collectionId)
    }

    suspend fun addMediaToCollection(collectionId: Long, mediaId: Long) {
        dao.addMediaToCollection(GalleryCollectionItemCrossRef(collectionId = collectionId, mediaId = mediaId))
    }

    suspend fun removeMediaFromCollection(collectionId: Long, mediaId: Long) {
        dao.removeMediaFromCollection(collectionId, mediaId)
    }

    suspend fun clearAllPrivateGalleryData(): Int = withContext(Dispatchers.IO) {
        val deletedFiles = storageManager.deleteAllPrivateFiles()
        dao.deleteAllCollectionRefs()
        dao.deleteAllCollections()
        dao.deleteAllMedia()
        dao.deleteAllSeries()
        deletedFiles
    }
}
