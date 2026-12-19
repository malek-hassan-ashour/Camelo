package com.camelo.browser

import android.content.Context
import android.net.Uri
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.camelo.browser.data.local.CameloDatabase
import com.camelo.browser.data.local.DownloadEntity
import com.camelo.browser.data.local.DownloadStatus
import com.camelo.browser.gallery.GalleryFileStatus
import com.camelo.browser.gallery.GalleryMediaType
import com.camelo.browser.gallery.GalleryRepository
import com.camelo.browser.gallery.GalleryStorageManager
import com.camelo.browser.gallery.MediaFilenameParser
import com.camelo.browser.gallery.ParseConfidence
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CameloGalleryRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: CameloDatabase
    private lateinit var storageManager: GalleryStorageManager
    private lateinit var repository: GalleryRepository
    private lateinit var tempFiles: MutableList<File>

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, CameloDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        storageManager = GalleryStorageManager(context)
        repository = GalleryRepository(database.galleryDao(), storageManager)
        tempFiles = mutableListOf()
    }

    @After
    fun tearDown() {
        database.close()
        storageManager.deleteAllPrivateFiles()
        tempFiles.forEach { runCatching { it.delete() } }
    }

    private fun createTempMediaFile(name: String, content: ByteArray = ByteArray(1024) { 42 }): File {
        val dir = File(context.cacheDir, "gallery_test_src").apply { mkdirs() }
        val file = File(dir, name)
        file.writeBytes(content)
        tempFiles.add(file)
        return file
    }

    @Test
    fun `version identity matches v1_2_0`() {
        assertEquals("1.2.0", BuildConfig.VERSION_NAME)
        assertEquals(4, BuildConfig.VERSION_CODE)
    }

    @Test
    fun `parser recognizes English and Arabic episode formats accurately`() {
        val s01e01 = MediaFilenameParser.parse("Dark.S01E01.1080p.WEB-DL.mkv", "video/x-matroska")
        assertEquals(GalleryMediaType.EPISODE, s01e01.mediaType)
        assertEquals("Dark", s01e01.seriesName)
        assertEquals(1, s01e01.seasonNumber)
        assertEquals(1, s01e01.episodeNumber)
        assertEquals(ParseConfidence.HIGH, s01e01.confidence)

        val xFormat = MediaFilenameParser.parse("Dark.1x02.720p.webm", "video/webm")
        assertEquals(GalleryMediaType.EPISODE, xFormat.mediaType)
        assertEquals("Dark", xFormat.seriesName)
        assertEquals(1, xFormat.seasonNumber)
        assertEquals(2, xFormat.episodeNumber)

        val verboseEn = MediaFilenameParser.parse("Dark Season 1 Episode 04.mp4", "video/mp4")
        assertEquals(GalleryMediaType.EPISODE, verboseEn.mediaType)
        assertEquals("Dark", verboseEn.seriesName)
        assertEquals(1, verboseEn.seasonNumber)
        assertEquals(4, verboseEn.episodeNumber)

        val arFull = MediaFilenameParser.parse("مسلسل_الاختيار_الموسم_2_الحلقة_3.mp4", "video/mp4")
        assertEquals(GalleryMediaType.EPISODE, arFull.mediaType)
        assertEquals("مسلسل الاختيار", arFull.seriesName)
        assertEquals(2, arFull.seasonNumber)
        assertEquals(3, arFull.episodeNumber)

        val arEpOnly = MediaFilenameParser.parse("اسم_المسلسل_الحلقة_05.mp4", "video/mp4")
        assertEquals(GalleryMediaType.EPISODE, arEpOnly.mediaType)
        assertEquals("اسم المسلسل", arEpOnly.seriesName)
        assertEquals(1, arEpOnly.seasonNumber)
        assertEquals(5, arEpOnly.episodeNumber)

        val arIndic = MediaFilenameParser.parse("ملحمة الموسم ٢ الحلقة ٣.mp4", "video/mp4")
        assertEquals(GalleryMediaType.EPISODE, arIndic.mediaType)
        assertEquals("ملحمة", arIndic.seriesName)
        assertEquals(2, arIndic.seasonNumber)
        assertEquals(3, arIndic.episodeNumber)
    }

    @Test
    fun `parser sends ambiguous and generic names to NEEDS_REVIEW and rejects partial or non-media`() {
        val ambiguous = MediaFilenameParser.parse("Show_04.mp4", "video/mp4")
        assertEquals(GalleryMediaType.UNCLASSIFIED, ambiguous.mediaType)
        assertEquals(GalleryFileStatus.NEEDS_REVIEW, ambiguous.fileStatus)
        assertEquals("Show", ambiguous.suggestedSeriesName)
        assertEquals(4, ambiguous.suggestedEpisodeNumber)

        val generic = MediaFilenameParser.parse("VID_20261219_123456.mp4", "video/mp4")
        assertEquals(GalleryMediaType.UNCLASSIFIED, generic.mediaType)
        assertEquals(GalleryFileStatus.NEEDS_REVIEW, generic.fileStatus)

        val audio = MediaFilenameParser.parse("Lecture_Podcast.mp3", "audio/mpeg")
        assertEquals(GalleryMediaType.AUDIO, audio.mediaType)
        assertEquals(GalleryFileStatus.AVAILABLE, audio.fileStatus)

        assertFalse(MediaFilenameParser.isSupportedMedia("movie.mp4.crdownload", "video/mp4"))
        assertFalse(MediaFilenameParser.isSupportedMedia("episode.part", "video/mp4"))
        assertFalse(MediaFilenameParser.isSupportedMedia("app.apk", "application/vnd.android.package-archive"))
        assertFalse(MediaFilenameParser.isSupportedMedia("doc.pdf", "application/pdf"))
        assertFalse(MediaFilenameParser.isSupportedMedia("photo.png", "image/png"))
        assertTrue(MediaFilenameParser.isSupportedMedia("clip.mkv", "video/x-matroska"))
        assertTrue(MediaFilenameParser.isSupportedMedia("track.flac", "audio/flac"))
    }

    @Test
    fun `episodes sort numerically 1_2_3 regardless of ingestion order and separate seasons and series`() = runBlocking {
        val f1 = createTempMediaFile("Dark.S01E01.mkv", ByteArray(256) { 1 })
        val f3 = createTempMediaFile("Dark.S01E03.mp4", ByteArray(256) { 3 })
        val f2 = createTempMediaFile("Dark.1x02.webm", ByteArray(256) { 2 })
        val s2e1 = createTempMediaFile("Dark.S02E01.mp4", ByteArray(256) { 4 })
        val otherSeries = createTempMediaFile("Dark.Matter.S01E01.mp4", ByteArray(256) { 5 })

        // Ingest intentionally out of order: 1, then 3, then 2
        assertNotNull(repository.importUri(Uri.fromFile(f1), copyToPrivateStorage = false))
        assertNotNull(repository.importUri(Uri.fromFile(f3), copyToPrivateStorage = false))
        assertNotNull(repository.importUri(Uri.fromFile(f2), copyToPrivateStorage = false))
        assertNotNull(repository.importUri(Uri.fromFile(s2e1), copyToPrivateStorage = false))
        assertNotNull(repository.importUri(Uri.fromFile(otherSeries), copyToPrivateStorage = false))

        val summaries = repository.seriesSummaries.first()
        assertEquals(2, summaries.size) // "Dark" and "Dark Matter" never merge!

        val darkSeries = summaries.first { it.series.title == "Dark" }
        assertEquals(2, darkSeries.seasonCount)
        assertEquals(4, darkSeries.episodeCount)

        val darkEpisodes = repository.getEpisodesForSeries(darkSeries.series.id)
        assertEquals(
            listOf(1 to 1, 1 to 2, 1 to 3, 2 to 1),
            darkEpisodes.map { (it.seasonNumber ?: 0) to (it.episodeNumber ?: 0) },
        )
    }

    @Test
    fun `fresh gallery is empty, deduplicates downloads, and ignores non-completed or non-media downloads`() = runBlocking {
        assertTrue(repository.allMedia.first().isEmpty())

        val validFile = createTempMediaFile("Movie.2025.mp4", ByteArray(512) { 7 })
        val completedVideo = DownloadEntity(
            id = 10,
            systemDownloadId = 100,
            url = "https://example.com/movie.mp4",
            fileName = validFile.name,
            mimeType = "video/mp4",
            totalBytes = validFile.length(),
            bytesDownloaded = validFile.length(),
            status = DownloadStatus.COMPLETED,
            localUri = Uri.fromFile(validFile).toString(),
        )

        val firstId = repository.registerCompletedDownload(completedVideo, copyToPrivateStorage = false)
        assertNotNull(firstId)
        val duplicateId = repository.registerCompletedDownload(completedVideo, copyToPrivateStorage = false)
        assertNull(duplicateId)

        // Non-completed and non-media downloads must be skipped
        val skippedDownloads = listOf(
            completedVideo.copy(id = 11, status = DownloadStatus.DOWNLOADING),
            completedVideo.copy(id = 12, status = DownloadStatus.PAUSED),
            completedVideo.copy(id = 13, status = DownloadStatus.FAILED),
            completedVideo.copy(id = 14, fileName = "guide.pdf", mimeType = "application/pdf"),
            completedVideo.copy(id = 15, fileName = "installer.apk", mimeType = "application/vnd.android.package-archive"),
            completedVideo.copy(id = 16, fileName = "cover.png", mimeType = "image/png"),
            completedVideo.copy(id = 17, fileName = "clip.mp4.crdownload", mimeType = "video/mp4"),
        )
        skippedDownloads.forEach {
            assertNull("Expected download ${it.fileName} (${it.status}) to be skipped", repository.registerCompletedDownload(it))
        }

        assertEquals(1, repository.allMedia.first().size)
    }

    @Test
    fun `reclassification, series rename safety, playback progress, and collection delete rules`() = runBlocking {
        val raw = createTempMediaFile("VID_001.mp4", ByteArray(300) { 9 })
        val mediaId = repository.importUri(Uri.fromFile(raw), copyToPrivateStorage = true)!!

        // Save and verify playback progress
        repository.savePlaybackProgress(mediaId, positionMs = 45_000L, durationMs = 120_000L)
        val afterProgress = repository.getMediaById(mediaId)!!
        assertEquals(45_000L, afterProgress.lastPositionMs)
        assertEquals(120_000L, afterProgress.durationMs)

        // Reclassify as episode and ensure series is created
        repository.reclassifyAsEpisode(mediaId, "MyShow", seasonNumber = 1, episodeNumber = 7)
        val asEpisode = repository.getMediaById(mediaId)!!
        assertEquals(GalleryMediaType.EPISODE, asEpisode.mediaType)
        assertEquals(1, asEpisode.seasonNumber)
        assertEquals(7, asEpisode.episodeNumber)
        val myShowId = asEpisode.seriesId!!

        // Add second separate series and verify renaming to existing key does NOT merge
        val raw2 = createTempMediaFile("OtherShow.S01E01.mp4", ByteArray(300) { 10 })
        val id2 = repository.importUri(Uri.fromFile(raw2), copyToPrivateStorage = true)!!
        val otherSeriesId = repository.getMediaById(id2)!!.seriesId!!
        repository.renameSeries(otherSeriesId, "MyShow")
        assertEquals(2, repository.allSeries.first().size)

        // Collections: delete WITHOUT deleteFiles keeps media items
        val colId = repository.createCollection("Favorites")!!
        repository.addMediaToCollection(colId, mediaId)
        repository.deleteCollection(colId, deleteFiles = false)
        assertNotNull(repository.getMediaById(mediaId))

        // Collections: delete WITH deleteFiles removes member media items and private copy
        val col2Id = repository.createCollection("ToRemove")!!
        repository.addMediaToCollection(col2Id, mediaId)
        val privateFilePath = repository.getMediaById(mediaId)!!.privateFilePath!!
        assertTrue(File(privateFilePath).exists())
        repository.deleteCollection(col2Id, deleteFiles = true)
        assertNull(repository.getMediaById(mediaId))
        assertFalse(File(privateFilePath).exists())
        // Empty series was pruned
        assertNull(database.galleryDao().getSeriesById(myShowId))

        // Clear all private data wipes remaining DB entries and private files while preserving .nomedia
        assertTrue(repository.clearAllPrivateGalleryData() >= 1)
        assertTrue(repository.allMedia.first().isEmpty())
        assertTrue(File(storageManager.privateRootDir, ".nomedia").exists())
    }

    @Test
    fun `storage manager creates nomedia, verifies byte copies, and leaves source intact on failure`() = runBlocking {
        val nomedia = File(storageManager.privateRootDir, ".nomedia")
        assertTrue(nomedia.exists())

        val sourceData = ByteArray(2048) { (it % 127).toByte() }
        val sourceFile = createTempMediaFile("verified_copy.mp4", sourceData)

        val ok = storageManager.copyToPrivateStorage(Uri.fromFile(sourceFile), sourceFile.name, sourceData.size.toLong())
        assertTrue(ok.isSuccess)
        val copied = ok.getOrThrow()
        assertTrue(copied.exists())
        assertEquals(sourceData.size.toLong(), copied.length())
        assertTrue(sourceFile.exists())

        // Wrong expected size fails verification, cleans destination, and keeps source intact
        val mismatch = storageManager.copyToPrivateStorage(Uri.fromFile(sourceFile), sourceFile.name, 99999L)
        assertTrue(mismatch.isFailure)
        assertTrue(sourceFile.exists())
    }

    @Test
    fun `room MIGRATION_3_4 preserves existing browser tables and creates Gallery tables`() {
        val dbFile = context.getDatabasePath("migration_test_3_4.db")
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        // Create a real v3 SQLite schema matching CameloDatabase v3
        val sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        sqlite.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `bookmarks` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `url` TEXT NOT NULL,
                `isFavorite` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        sqlite.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `history` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `url` TEXT NOT NULL,
                `visitedAt` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        sqlite.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `fireproof_sites` (
                `domain` TEXT NOT NULL,
                `addedAt` INTEGER NOT NULL,
                PRIMARY KEY(`domain`)
            )
            """.trimIndent(),
        )
        sqlite.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `tracker_logs` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `pageHost` TEXT NOT NULL,
                `trackerDomain` TEXT NOT NULL,
                `companyName` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `blockedAt` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        sqlite.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `privacy_whitelist` (
                `domain` TEXT NOT NULL,
                `addedAt` INTEGER NOT NULL,
                PRIMARY KEY(`domain`)
            )
            """.trimIndent(),
        )
        sqlite.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `downloads` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `systemDownloadId` INTEGER NOT NULL,
                `url` TEXT NOT NULL,
                `fileName` TEXT NOT NULL,
                `mimeType` TEXT NOT NULL,
                `totalBytes` INTEGER NOT NULL,
                `bytesDownloaded` INTEGER NOT NULL,
                `status` TEXT NOT NULL,
                `localUri` TEXT,
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        sqlite.execSQL("INSERT INTO `bookmarks` (`title`, `url`, `isFavorite`, `createdAt`) VALUES ('Example', 'https://example.com', 1, 1000)")
        sqlite.version = 3
        sqlite.close()

        // Run Room with MIGRATION_3_4 + MIGRATION_4_5 and verify existing row survived + Gallery tables usable
        val migratedDb = Room.databaseBuilder(context, CameloDatabase::class.java, dbFile.name)
            .addMigrations(CameloDatabase.MIGRATION_3_4, CameloDatabase.MIGRATION_4_5)
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val bookmarks = migratedDb.cameloDao().observeAllBookmarks().first()
                assertEquals(1, bookmarks.size)
                assertEquals("https://example.com", bookmarks.first().url)
                assertTrue(migratedDb.galleryDao().observeAllMedia().first().isEmpty())
            }
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CameloGalleryUiSmokeRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `gallery opens from menu, renders empty state and all 6 tabs, and opens data management`() {
        composeTestRule.waitForIdle()

        // Open browser menu and tap Gallery
        composeTestRule.onNodeWithTag("bottom_nav_menu").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("menu_gallery").performClick()
        composeTestRule.waitForIdle()

        // Verify empty state and all 6 section tabs
        composeTestRule.onNodeWithTag("gallery_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_tab_all").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_tab_movies").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_tab_series").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_tab_audio").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_tab_collections").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_tab_unclassified").performScrollTo().assertIsDisplayed()

        // Open Pre-Uninstall Gallery Data Management screen
        composeTestRule.onNodeWithTag("gallery_data_mgmt_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gallery_uninstall_warning_card").assertIsDisplayed()
        composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("gallery_auto_add_switch"))
        composeTestRule.onNodeWithTag("gallery_auto_add_switch").assertIsDisplayed()
        composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("gallery_auto_play_switch"))
        composeTestRule.onNodeWithTag("gallery_auto_play_switch").assertIsDisplayed()
        composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("gallery_export_all_button"))
        composeTestRule.onNodeWithTag("gallery_export_all_button").assertIsDisplayed()
        composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("gallery_clear_all_button"))
        composeTestRule.onNodeWithTag("gallery_clear_all_button").assertIsDisplayed()
    }
}
