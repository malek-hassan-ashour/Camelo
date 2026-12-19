package com.camelo.browser.gallery

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object GalleryMediaType {
    const val MOVIE = "MOVIE"
    const val EPISODE = "EPISODE"
    const val AUDIO = "AUDIO"
    const val UNCLASSIFIED = "UNCLASSIFIED"
}

object GalleryFileStatus {
    const val AVAILABLE = "AVAILABLE"
    const val MISSING = "MISSING"
    const val UNAVAILABLE = "UNAVAILABLE"
    const val NEEDS_REVIEW = "NEEDS_REVIEW"
}

object GalleryStorageMode {
    const val PRIVATE_COPY = "PRIVATE_COPY"
    const val URI_REFERENCE = "URI_REFERENCE"
    const val DOWNLOAD_REFERENCE = "DOWNLOAD_REFERENCE"
}

@Entity(
    tableName = "gallery_series",
    indices = [Index(value = ["normalizedKey"], unique = true)],
)
data class GallerySeriesEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val normalizedKey: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "gallery_seasons",
    foreignKeys = [
        ForeignKey(
            entity = GallerySeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["seriesId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["seriesId"]),
        Index(value = ["seriesId", "seasonNumber"], unique = true),
    ],
)
data class GallerySeasonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val seriesId: Long,
    val seasonNumber: Int,
    val title: String = "",
)

@Entity(
    tableName = "gallery_media_items",
    foreignKeys = [
        ForeignKey(
            entity = GallerySeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["seriesId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = GallerySeasonEntity::class,
            parentColumns = ["id"],
            childColumns = ["seasonId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["seriesId"]),
        Index(value = ["seasonId"]),
        Index(value = ["sourceUri"]),
        Index(value = ["downloadId"]),
    ],
)
data class GalleryMediaItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val displayTitle: String,
    val originalFileName: String,
    val extension: String,
    val mimeType: String,
    val mediaType: String = GalleryMediaType.UNCLASSIFIED,
    val fileStatus: String = GalleryFileStatus.AVAILABLE,
    val storageMode: String = GalleryStorageMode.URI_REFERENCE,
    val sourceUri: String,
    val privateFilePath: String? = null,
    val fileSizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val lastPositionMs: Long = 0L,
    val seriesId: Long? = null,
    val seasonId: Long? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val suggestedSeriesName: String? = null,
    val suggestedSeasonNumber: Int? = null,
    val suggestedEpisodeNumber: Int? = null,
    val downloadId: Long? = null,
    val addedAt: Long = System.currentTimeMillis(),
    val lastPlayedAt: Long? = null,
)

@Entity(
    tableName = "gallery_collections",
    indices = [Index(value = ["name"], unique = false)],
)
data class GalleryCollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "gallery_collection_items",
    primaryKeys = ["collectionId", "mediaId"],
    foreignKeys = [
        ForeignKey(
            entity = GalleryCollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collectionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = GalleryMediaItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["mediaId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["collectionId"]),
        Index(value = ["mediaId"]),
    ],
)
data class GalleryCollectionItemCrossRef(
    val collectionId: Long,
    val mediaId: Long,
    val addedAt: Long = System.currentTimeMillis(),
)

data class GallerySeriesSummary(
    val series: GallerySeriesEntity,
    val seasonCount: Int,
    val episodeCount: Int,
    val latestAddedAt: Long,
)

data class GalleryCollectionSummary(
    val collection: GalleryCollectionEntity,
    val itemCount: Int,
)
