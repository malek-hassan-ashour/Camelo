package com.camelo.browser.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.camelo.browser.datausage.DailyUsageEntity
import com.camelo.browser.datausage.DataUsageDao
import com.camelo.browser.datausage.SiteUsageEntity
import com.camelo.browser.gallery.GalleryCollectionEntity
import com.camelo.browser.gallery.GalleryCollectionItemCrossRef
import com.camelo.browser.gallery.GalleryDao
import com.camelo.browser.gallery.GalleryMediaItemEntity
import com.camelo.browser.gallery.GallerySeasonEntity
import com.camelo.browser.gallery.GallerySeriesEntity

@Database(
    entities = [
        BookmarkEntity::class,
        HistoryEntity::class,
        FireproofSiteEntity::class,
        BlockedTrackerLogEntity::class,
        PrivacyWhitelistEntity::class,
        DownloadEntity::class,
        GallerySeriesEntity::class,
        GallerySeasonEntity::class,
        GalleryMediaItemEntity::class,
        GalleryCollectionEntity::class,
        GalleryCollectionItemCrossRef::class,
        DailyUsageEntity::class,
        SiteUsageEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class CameloDatabase : RoomDatabase() {
    abstract fun cameloDao(): CameloDao
    abstract fun galleryDao(): GalleryDao
    abstract fun dataUsageDao(): DataUsageDao

    companion object {
        @Volatile
        private var INSTANCE: CameloDatabase? = null

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gallery_series` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `normalizedKey` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_gallery_series_normalizedKey` ON `gallery_series` (`normalizedKey`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gallery_seasons` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `seriesId` INTEGER NOT NULL,
                        `seasonNumber` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        FOREIGN KEY(`seriesId`) REFERENCES `gallery_series`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_gallery_seasons_seriesId` ON `gallery_seasons` (`seriesId`)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_gallery_seasons_seriesId_seasonNumber` ON `gallery_seasons` (`seriesId`, `seasonNumber`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gallery_media_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `displayTitle` TEXT NOT NULL,
                        `originalFileName` TEXT NOT NULL,
                        `extension` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `fileStatus` TEXT NOT NULL,
                        `storageMode` TEXT NOT NULL,
                        `sourceUri` TEXT NOT NULL,
                        `privateFilePath` TEXT,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `lastPositionMs` INTEGER NOT NULL,
                        `seriesId` INTEGER,
                        `seasonId` INTEGER,
                        `seasonNumber` INTEGER,
                        `episodeNumber` INTEGER,
                        `suggestedSeriesName` TEXT,
                        `suggestedSeasonNumber` INTEGER,
                        `suggestedEpisodeNumber` INTEGER,
                        `downloadId` INTEGER,
                        `addedAt` INTEGER NOT NULL,
                        `lastPlayedAt` INTEGER,
                        FOREIGN KEY(`seriesId`) REFERENCES `gallery_series`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
                        FOREIGN KEY(`seasonId`) REFERENCES `gallery_seasons`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gallery_media_items_seriesId` ON `gallery_media_items` (`seriesId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gallery_media_items_seasonId` ON `gallery_media_items` (`seasonId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gallery_media_items_sourceUri` ON `gallery_media_items` (`sourceUri`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gallery_media_items_downloadId` ON `gallery_media_items` (`downloadId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gallery_collections` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gallery_collections_name` ON `gallery_collections` (`name`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gallery_collection_items` (
                        `collectionId` INTEGER NOT NULL,
                        `mediaId` INTEGER NOT NULL,
                        `addedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`collectionId`, `mediaId`),
                        FOREIGN KEY(`collectionId`) REFERENCES `gallery_collections`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`mediaId`) REFERENCES `gallery_media_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gallery_collection_items_collectionId` ON `gallery_collection_items` (`collectionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gallery_collection_items_mediaId` ON `gallery_collection_items` (`mediaId`)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_usage` (
                        `date` TEXT NOT NULL,
                        `transport` TEXT NOT NULL,
                        `browsingBytes` INTEGER NOT NULL,
                        `downloadBytes` INTEGER NOT NULL,
                        PRIMARY KEY(`date`, `transport`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_usage_date` ON `daily_usage` (`date`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `site_usage` (
                        `date` TEXT NOT NULL,
                        `host` TEXT NOT NULL,
                        `bytes` INTEGER NOT NULL,
                        PRIMARY KEY(`date`, `host`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_site_usage_date` ON `site_usage` (`date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_site_usage_host` ON `site_usage` (`host`)")
            }
        }

        fun getInstance(context: Context): CameloDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CameloDatabase::class.java,
                    "camelo_browser.db",
                )
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
