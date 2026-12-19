package com.camelo.browser

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.camelo.browser.data.local.CameloDatabase
import com.camelo.browser.datausage.DataUsageAlertLevel
import com.camelo.browser.datausage.DataUsageFormatter
import com.camelo.browser.datausage.DataUsagePreferencesRepository
import com.camelo.browser.datausage.DataUsageRepository
import com.camelo.browser.datausage.DataUsageSampler
import com.camelo.browser.datausage.DeltaCalculator
import com.camelo.browser.datausage.ExportUsageCsvUseCase
import com.camelo.browser.datausage.NetworkTransport
import com.camelo.browser.datausage.PeriodCalculator
import com.camelo.browser.datausage.TrafficSampleEvent
import com.camelo.browser.datausage.UsagePeriod
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DataUsageMeterRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: CameloDatabase
    private lateinit var prefs: DataUsagePreferencesRepository
    private lateinit var repository: DataUsageRepository

    private val fixedToday = LocalDate.of(2026, 5, 15)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, CameloDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = DataUsagePreferencesRepository(context)
        repository = DataUsageRepository(
            dao = database.dataUsageDao(),
            preferences = prefs,
            notifier = null,
            dateProvider = { fixedToday },
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `delta calculation establishes baseline, computes positive deltas, and handles reboot reset`() {
        // First sample sets baseline with 0 delta (never double-count pre-session bytes)
        val first = DeltaCalculator.compute(previousBaselineBytes = null, currentTotalBytes = 10_000L)
        assertEquals(0L, first.deltaBytes)
        assertEquals(10_000L, first.nextBaselineBytes)
        assertFalse(first.wasRebootOrReset)

        // Normal positive delta
        val second = DeltaCalculator.compute(previousBaselineBytes = first.nextBaselineBytes, currentTotalBytes = 14_500L)
        assertEquals(4_500L, second.deltaBytes)
        assertEquals(14_500L, second.nextBaselineBytes)
        assertFalse(second.wasRebootOrReset)

        // Device reboot / counter reset -> negative delta discarded & rebased
        val reboot = DeltaCalculator.compute(previousBaselineBytes = second.nextBaselineBytes, currentTotalBytes = 800L)
        assertEquals(0L, reboot.deltaBytes)
        assertEquals(800L, reboot.nextBaselineBytes)
        assertTrue(reboot.wasRebootOrReset)

        // Next sample after reboot measures from new baseline
        val afterReboot = DeltaCalculator.compute(previousBaselineBytes = reboot.nextBaselineBytes, currentTotalBytes = 1_300L)
        assertEquals(500L, afterReboot.deltaBytes)
        assertEquals(1_300L, afterReboot.nextBaselineBytes)
        assertFalse(afterReboot.wasRebootOrReset)

        // Unsupported (-1) leaves baseline intact
        val unsupported = DeltaCalculator.compute(previousBaselineBytes = 1_300L, currentTotalBytes = -1L)
        assertEquals(0L, unsupported.deltaBytes)
        assertEquals(1_300L, unsupported.nextBaselineBytes)

        // Browsing vs downloads split never yields negative browsing bytes
        val (browsing, downloads) = DeltaCalculator.splitBrowsingAndDownloads(totalDeltaBytes = 1_000L, downloadDeltaBytes = 350L)
        assertEquals(650L, browsing)
        assertEquals(350L, downloads)
        val (browsingClamped, downloadsClamped) = DeltaCalculator.splitBrowsingAndDownloads(totalDeltaBytes = 500L, downloadDeltaBytes = 800L)
        assertEquals(0L, browsingClamped)
        assertEquals(500L, downloadsClamped)
    }

    @Test
    fun `period calculator handles today, 7d, month, and custom billing cycles`() {
        val (tStart, tEnd) = PeriodCalculator.resolveRange(UsagePeriod.TODAY, fixedToday)
        assertEquals(fixedToday, tStart)
        assertEquals(fixedToday, tEnd)

        val (wStart, wEnd) = PeriodCalculator.resolveRange(UsagePeriod.LAST_7_DAYS, fixedToday)
        assertEquals(LocalDate.of(2026, 5, 9), wStart)
        assertEquals(fixedToday, wEnd)

        val (mStart, mEnd) = PeriodCalculator.resolveRange(UsagePeriod.THIS_MONTH, fixedToday)
        assertEquals(LocalDate.of(2026, 5, 1), mStart)
        assertEquals(fixedToday, mEnd)

        // Cycle start day 10 when today is May 15 -> starts May 10
        val (c1Start, c1End) = PeriodCalculator.resolveRange(UsagePeriod.CUSTOM_CYCLE, fixedToday, billingCycleStartDay = 10)
        assertEquals(LocalDate.of(2026, 5, 10), c1Start)
        assertEquals(fixedToday, c1End)

        // Cycle start day 20 when today is May 15 -> starts April 20
        val (c2Start, c2End) = PeriodCalculator.resolveRange(UsagePeriod.CUSTOM_CYCLE, fixedToday, billingCycleStartDay = 20)
        assertEquals(LocalDate.of(2026, 4, 20), c2Start)
        assertEquals(fixedToday, c2End)

        // March 2 with startDay 31 clamps cleanly to Feb 28 (non-leap year 2026)
        val (febStart, _) = PeriodCalculator.resolveBillingCycleRange(LocalDate.of(2026, 3, 2), startDay = 31)
        assertEquals(LocalDate.of(2026, 2, 28), febStart)
    }

    @Test
    fun `arabic formatter uses 1024 base, 1 decimal place, and respects digit preference`() {
        assertEquals("512 بايت", DataUsageFormatter.formatBytesArabic(512L, easternArabicDigits = false))
        assertEquals("٥١٢ بايت", DataUsageFormatter.formatBytesArabic(512L, easternArabicDigits = true))
        assertEquals("2.5 كيلوبايت", DataUsageFormatter.formatBytesArabic(2_560L, easternArabicDigits = false))
        assertEquals("٢.٥ كيلوبايت", DataUsageFormatter.formatBytesArabic(2_560L, easternArabicDigits = true))
        assertEquals("1.5 ميجابايت", DataUsageFormatter.formatBytesArabic(1_572_864L, easternArabicDigits = false))
        assertEquals("1.0 جيجابايت", DataUsageFormatter.formatBytesArabic(1_073_741_824L, easternArabicDigits = false))
        assertEquals("10.0 كيلوبايت/ث", DataUsageFormatter.formatSpeedKbPerSec(10_240L, easternArabicDigits = false))
        assertEquals("500 ميجابايت", DataUsageFormatter.formatLimitLabel(500L, easternArabicDigits = false, isArabic = true))
        assertEquals("2.0 جيجابايت", DataUsageFormatter.formatLimitLabel(2_048L, easternArabicDigits = false, isArabic = true))

        assertEquals("512 B", DataUsageFormatter.formatBytes(512L, easternArabicDigits = false, isArabic = false))
        assertEquals("2.5 KB", DataUsageFormatter.formatBytes(2_560L, easternArabicDigits = false, isArabic = false))
        assertEquals("1.5 MB", DataUsageFormatter.formatBytes(1_572_864L, easternArabicDigits = false, isArabic = false))
        assertEquals("1.0 GB", DataUsageFormatter.formatBytes(1_073_741_824L, easternArabicDigits = false, isArabic = false))
        assertEquals("10.0 KB/s", DataUsageFormatter.formatSpeedKbPerSec(10_240L, easternArabicDigits = false, isArabic = false))
        assertEquals("500 MB", DataUsageFormatter.formatLimitLabel(500L, easternArabicDigits = false, isArabic = false))
        assertEquals("2.0 GB", DataUsageFormatter.formatLimitLabel(2_048L, easternArabicDigits = false, isArabic = false))
    }

    @Test
    fun `incognito counts in totals without saving site names, downloads split separately, and 90-day pruning works`() = runBlocking {
        // Normal browsing sample with downloads reported
        repository.recordDownloadBytes(400L)
        repository.ingestSample(
            TrafficSampleEvent(
                dateIso = fixedToday.toString(),
                transport = NetworkTransport.WIFI,
                totalDeltaBytes = 1_000L,
                elapsedMillis = 2_000L,
                wasRebootOrReset = false,
                activeSiteHost = "example.com",
            ),
        )

        // Incognito browsing sample (host is null)
        repository.ingestSample(
            TrafficSampleEvent(
                dateIso = fixedToday.toString(),
                transport = NetworkTransport.MOBILE,
                totalDeltaBytes = 2_000L,
                elapsedMillis = 2_000L,
                wasRebootOrReset = false,
                activeSiteHost = null,
            ),
        )

        // Seed an old site row (> 90 days) to verify pruning on flush
        database.dataUsageDao().upsertSiteRow(
            com.camelo.browser.datausage.SiteUsageEntity(
                date = fixedToday.minusDays(100).toString(),
                host = "old-site.example",
                bytes = 9_999L,
            ),
        )

        repository.flushToDatabase()

        val dailyRows = database.dataUsageDao().getDailyUsageOnce("1970-01-01", fixedToday.toString())
        assertEquals(2, dailyRows.size)

        val wifiRow = dailyRows.first { it.transport == "WIFI" }
        assertEquals(600L, wifiRow.browsingBytes)
        assertEquals(400L, wifiRow.downloadBytes)

        val mobileRow = dailyRows.first { it.transport == "MOBILE" }
        assertEquals(2_000L, mobileRow.browsingBytes)
        assertEquals(0L, mobileRow.downloadBytes)

        val topSites = database.dataUsageDao().observeTopSites("1970-01-01", fixedToday.toString()).first()
        assertEquals(1, topSites.size)
        assertEquals("example.com", topSites.first().host)
        assertEquals(600L, topSites.first().totalBytes)

        // CSV export contains both rows
        val csv = ExportUsageCsvUseCase(repository).invoke()
        assertTrue(csv.startsWith("date,transport,browsing_bytes,download_bytes,total_bytes"))
        assertTrue(csv.contains("${fixedToday},WIFI,600,400,1000"))
        assertTrue(csv.contains("${fixedToday},MOBILE,2000,0,2000"))

        // Limit alert evaluation at 80% / 100%
        repository.setMonthlyMobileLimitMb(1L) // 1 MB
        val (noneLevel, _) = repository.evaluateCurrentAlertLevel()
        assertEquals(DataUsageAlertLevel.NONE, noneLevel)

        // Reset clears everything cleanly
        repository.resetAllStatistics()
        assertTrue(database.dataUsageDao().getDailyUsageOnce("1970-01-01", fixedToday.toString()).isEmpty())
        assertTrue(database.dataUsageDao().observeTopSites("1970-01-01", fixedToday.toString()).first().isEmpty())
    }

    @Test
    fun `sampler enforces reboot safety and suppresses site host in incognito`() {
        var rx = 1_000L
        var tx = 500L
        var incognito = false
        var now = 1_000L

        val sampler = DataUsageSampler(
            context = context,
            activeHostProvider = { "www.Example.com" },
            isIncognitoActiveProvider = { incognito },
            uidProvider = { 1000 },
            rxBytesReader = { rx },
            txBytesReader = { tx },
            clockMillisProvider = { now },
            dateProvider = { fixedToday },
            transportProvider = { NetworkTransport.WIFI },
        )

        val s1 = sampler.captureOneShot()!!
        assertEquals(0L, s1.totalDeltaBytes) // baseline
        assertEquals("example.com", s1.activeSiteHost)

        now = 3_000L
        rx = 2_000L
        tx = 700L
        val s2 = sampler.captureOneShot()!!
        assertEquals(1_200L, s2.totalDeltaBytes)
        assertEquals(2_000L, s2.elapsedMillis)
        assertEquals("example.com", s2.activeSiteHost)

        // Incognito suppresses host
        incognito = true
        now = 5_000L
        rx = 2_500L
        val s3 = sampler.captureOneShot()!!
        assertEquals(500L, s3.totalDeltaBytes)
        assertEquals(null, s3.activeSiteHost)

        // Reboot drops counter
        now = 7_000L
        rx = 100L
        tx = 50L
        val s4 = sampler.captureOneShot()!!
        assertTrue(s4.wasRebootOrReset)
        assertEquals(0L, s4.totalDeltaBytes)
    }

    @Test
    fun `room MIGRATION_4_5 preserves existing tables and adds daily_usage and site_usage`() {
        val dbFile = context.getDatabasePath("migration_test_4_5.db")
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        val sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS `bookmarks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `url` TEXT NOT NULL, `isFavorite` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS `history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `url` TEXT NOT NULL, `visitedAt` INTEGER NOT NULL)")
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS `fireproof_sites` (`domain` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`domain`))")
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS `tracker_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `pageHost` TEXT NOT NULL, `trackerDomain` TEXT NOT NULL, `companyName` TEXT NOT NULL, `category` TEXT NOT NULL, `blockedAt` INTEGER NOT NULL)")
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS `privacy_whitelist` (`domain` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`domain`))")
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS `downloads` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `systemDownloadId` INTEGER NOT NULL, `url` TEXT NOT NULL, `fileName` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `totalBytes` INTEGER NOT NULL, `bytesDownloaded` INTEGER NOT NULL, `status` TEXT NOT NULL, `localUri` TEXT, `createdAt` INTEGER NOT NULL)")
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS `gallery_series` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `normalizedKey` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
        sqlite.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_gallery_series_normalizedKey` ON `gallery_series` (`normalizedKey`)")
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS `gallery_seasons` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `seriesId` INTEGER NOT NULL, `seasonNumber` INTEGER NOT NULL, `title` TEXT NOT NULL, FOREIGN KEY(`seriesId`) REFERENCES `gallery_series`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_gallery_seasons_seriesId` ON `gallery_seasons` (`seriesId`)")
        sqlite.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_gallery_seasons_seriesId_seasonNumber` ON `gallery_seasons` (`seriesId`, `seasonNumber`)")
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS `gallery_media_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `displayTitle` TEXT NOT NULL, `originalFileName` TEXT NOT NULL, `extension` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `mediaType` TEXT NOT NULL, `fileStatus` TEXT NOT NULL, `storageMode` TEXT NOT NULL, `sourceUri` TEXT NOT NULL, `privateFilePath` TEXT, `fileSizeBytes` INTEGER NOT NULL, `durationMs` INTEGER NOT NULL, `lastPositionMs` INTEGER NOT NULL, `seriesId` INTEGER, `seasonId` INTEGER, `seasonNumber` INTEGER, `episodeNumber` INTEGER, `suggestedSeriesName` TEXT, `suggestedSeasonNumber` INTEGER, `suggestedEpisodeNumber` INTEGER, `downloadId` INTEGER, `addedAt` INTEGER NOT NULL, `lastPlayedAt` INTEGER, FOREIGN KEY(`seriesId`) REFERENCES `gallery_series`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(`seasonId`) REFERENCES `gallery_seasons`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL)")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_gallery_media_items_seriesId` ON `gallery_media_items` (`seriesId`)")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_gallery_media_items_seasonId` ON `gallery_media_items` (`seasonId`)")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_gallery_media_items_sourceUri` ON `gallery_media_items` (`sourceUri`)")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_gallery_media_items_downloadId` ON `gallery_media_items` (`downloadId`)")
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS `gallery_collections` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_gallery_collections_name` ON `gallery_collections` (`name`)")
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS `gallery_collection_items` (`collectionId` INTEGER NOT NULL, `mediaId` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`collectionId`, `mediaId`), FOREIGN KEY(`collectionId`) REFERENCES `gallery_collections`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`mediaId`) REFERENCES `gallery_media_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_gallery_collection_items_collectionId` ON `gallery_collection_items` (`collectionId`)")
        sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_gallery_collection_items_mediaId` ON `gallery_collection_items` (`mediaId`)")
        sqlite.execSQL("INSERT INTO `bookmarks` (`title`, `url`, `isFavorite`, `createdAt`) VALUES ('KeepMe', 'https://keep.me', 1, 1000)")
        sqlite.version = 4
        sqlite.close()

        val migrated = Room.databaseBuilder(context, CameloDatabase::class.java, dbFile.name)
            .addMigrations(CameloDatabase.MIGRATION_4_5)
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val bookmarks = migrated.cameloDao().observeAllBookmarks().first()
                assertEquals(1, bookmarks.size)
                assertEquals("https://keep.me", bookmarks.first().url)
                assertTrue(migrated.dataUsageDao().getDailyUsageOnce("1970-01-01", "2099-12-31").isEmpty())
            }
        } finally {
            migrated.close()
            dbFile.delete()
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DataUsageUiSmokeRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `data usage opens from menu, shows one-time explainer, and renders screen`() {
        composeTestRule.waitForIdle()

        // Live meter pill is displayed on Home by default
        composeTestRule.onNodeWithTag("live_data_meter_pill").assertIsDisplayed()

        // Open menu -> Data Usage
        composeTestRule.onNodeWithTag("bottom_nav_menu").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("menu_data_usage").performClick()
        composeTestRule.waitForIdle()

        // One-time explainer appears and can be dismissed
        composeTestRule.onNodeWithTag("du_explainer_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("du_explainer_dismiss").performClick()
        composeTestRule.waitForIdle()

        // Settings sheet opens cleanly from top bar
        composeTestRule.onNodeWithTag("du_settings_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("du_settings_sheet").assertIsDisplayed()
    }
}
