package com.camelo.browser.datausage

import com.camelo.browser.data.preferences.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicLong

/**
 * Coordinates in-memory aggregation, periodic 30-second & pause Room flushing,
 * separate download byte tracking, 90-day site_usage pruning, CSV export, and reset.
 */
class DataUsageRepository(
    private val dao: DataUsageDao,
    private val preferences: DataUsagePreferencesRepository,
    private val notifier: DataUsageNotifier? = null,
    private val dateProvider: () -> LocalDate = { LocalDate.now() },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val bufferMutex = Mutex()
    private val pendingDailyDeltas = mutableMapOf<Pair<String, String>, Pair<Long, Long>>()
    private val pendingSiteDeltas = mutableMapOf<Pair<String, String>, Long>()
    private val pendingDownloadBytes = AtomicLong(0L)

    private val _liveMeter = MutableStateFlow(LiveMeterState())
    val liveMeter: StateFlow<LiveMeterState> = _liveMeter.asStateFlow()

    private val _activeAlertLevel = MutableStateFlow(DataUsageAlertLevel.NONE)
    val activeAlertLevel: StateFlow<DataUsageAlertLevel> = _activeAlertLevel.asStateFlow()

    private val _sessionBytesTotal = AtomicLong(0L)

    private var samplerJob: Job? = null
    private var flushJob: Job? = null

    val settingsFlow: Flow<DataUsageSettings> = preferences.settingsFlow

    fun observeHasAnyData(): Flow<Boolean> =
        dao.observeDailyRowCount().map { it > 0 || _sessionBytesTotal.get() > 0L }

    fun observeDailyUsage(startDate: LocalDate, endDate: LocalDate): Flow<List<DailyUsageEntity>> =
        dao.observeDailyUsage(startDate.toString(), endDate.toString())

    fun observeTopSites(startDate: LocalDate, endDate: LocalDate, limit: Int = 10): Flow<List<SiteUsageAggregateRow>> =
        dao.observeTopSites(startDate.toString(), endDate.toString(), limit)

    fun observeMobileBytes(startDate: LocalDate, endDate: LocalDate): Flow<Long> =
        dao.observeMobileBytes(startDate.toString(), endDate.toString())

    /**
     * Records download bytes reported by [com.camelo.browser.data.downloads.DownloadController]
     * so they are separated from browsing (browsing = max(0, total - downloads)).
     */
    fun recordDownloadBytes(deltaBytes: Long) {
        if (deltaBytes > 0L) {
            pendingDownloadBytes.addAndGet(deltaBytes)
        }
    }

    /**
     * Starts foreground-only 2-second sampling and 30-second memory-to-Room flushing.
     */
    fun startForegroundTracking(
        sampler: DataUsageSampler,
        useEasternArabicDigitsProvider: () -> Boolean,
        appLanguageProvider: () -> AppLanguage = { AppLanguage.SYSTEM },
    ) {
        if (samplerJob?.isActive == true) return
        samplerJob = scope.launch {
            sampler.observeForegroundSamples(DataUsageSampler.SAMPLE_INTERVAL_MS).collect { sample ->
                ingestSample(sample, useEasternArabicDigitsProvider(), appLanguageProvider())
            }
        }
        if (flushJob?.isActive != true) {
            flushJob = scope.launch {
                while (isActive) {
                    delay(FLUSH_INTERVAL_MS)
                    flushToDatabase()
                }
            }
        }
    }

    /**
     * Captures one final sample on pause (backgrounding), stops foreground polling, and flushes immediately.
     */
    fun pauseForegroundTracking(
        sampler: DataUsageSampler,
        useEasternArabicDigits: Boolean,
        appLanguage: AppLanguage = AppLanguage.SYSTEM,
    ) {
        samplerJob?.cancel()
        samplerJob = null
        flushJob?.cancel()
        flushJob = null

        scope.launch {
            val pauseSample = sampler.captureOneShot()
            if (pauseSample != null) {
                ingestSample(pauseSample, useEasternArabicDigits, appLanguage)
            }
            flushToDatabase()
            _liveMeter.value = _liveMeter.value.copy(currentSpeedBytesPerSec = 0L)
        }
    }

    suspend fun ingestSample(
        sample: TrafficSampleEvent,
        useEasternArabicDigits: Boolean = false,
        appLanguage: AppLanguage = AppLanguage.SYSTEM,
    ) {
        if (sample.wasRebootOrReset) {
            _liveMeter.value = _liveMeter.value.copy(currentSpeedBytesPerSec = 0L)
            return
        }

        val reportedDownloadDelta = pendingDownloadBytes.getAndSet(0L)
        val totalDelta = sample.totalDeltaBytes

        // Handle downloads tracked separately via DownloadManager even if TrafficStats UID delta lagged
        val effectiveTotal = maxOf(totalDelta, reportedDownloadDelta)
        val (browsingDelta, downloadDelta) = DeltaCalculator.splitBrowsingAndDownloads(
            totalDeltaBytes = effectiveTotal,
            downloadDeltaBytes = reportedDownloadDelta,
        )

        val speedBytesPerSec = if (sample.elapsedMillis > 0L && effectiveTotal > 0L) {
            (effectiveTotal * 1000L) / sample.elapsedMillis
        } else {
            0L
        }

        val sessionTotal = if (effectiveTotal > 0L) {
            _sessionBytesTotal.addAndGet(effectiveTotal)
        } else {
            _sessionBytesTotal.get()
        }

        _liveMeter.value = LiveMeterState(
            sessionBytes = sessionTotal,
            currentSpeedBytesPerSec = speedBytesPerSec,
            transport = sample.transport,
        )

        if (browsingDelta <= 0L && downloadDelta <= 0L) return

        val transportKey = sample.transport.storageKey
        val dailyKey = sample.dateIso to transportKey
        bufferMutex.withLock {
            val existingDaily = pendingDailyDeltas[dailyKey] ?: (0L to 0L)
            pendingDailyDeltas[dailyKey] = (existingDaily.first + browsingDelta) to (existingDaily.second + downloadDelta)

            // STRICT INCOGNITO RULE: Never attribute site usage when activeSiteHost is null (Incognito or NTP)
            val siteHost = sample.activeSiteHost
            if (!siteHost.isNullOrBlank() && browsingDelta > 0L) {
                val siteKey = sample.dateIso to siteHost
                pendingSiteDeltas[siteKey] = (pendingSiteDeltas[siteKey] ?: 0L) + browsingDelta
            }
        }

        if (sample.transport == NetworkTransport.MOBILE) {
            checkAndEmitMobileLimitAlert(useEasternArabicDigits, appLanguage)
        }
    }

    suspend fun flushToDatabase() {
        val (dailySnapshot, siteSnapshot) = bufferMutex.withLock {
            if (pendingDailyDeltas.isEmpty() && pendingSiteDeltas.isEmpty()) {
                return
            }
            val d = pendingDailyDeltas.toMap()
            val s = pendingSiteDeltas.toMap()
            pendingDailyDeltas.clear()
            pendingSiteDeltas.clear()
            d to s
        }
        val pruneCutoff = dateProvider().minusDays(SITE_RETENTION_DAYS).toString()
        dao.flushBatch(
            dailyDeltas = dailySnapshot,
            siteDeltas = siteSnapshot,
            pruneBeforeDate = pruneCutoff,
        )
    }

    suspend fun evaluateCurrentAlertLevel(): Pair<DataUsageAlertLevel, Long> {
        val settings = preferences.settingsFlow.first()
        val limitBytes = settings.monthlyMobileLimitBytes
        val (start, end) = PeriodCalculator.resolveBillingCycleRange(
            today = dateProvider(),
            startDay = settings.billingCycleStartDay,
        )
        val persistedMobile = dao.observeMobileBytes(start.toString(), end.toString()).first()
        val bufferedMobile = bufferMutex.withLock {
            pendingDailyDeltas.entries
                .filter { (k, _) ->
                    k.second == NetworkTransport.MOBILE.storageKey &&
                        k.first >= start.toString() &&
                        k.first <= end.toString()
                }
                .sumOf { (_, v) -> v.first + v.second }
        }
        val totalMobile = persistedMobile + bufferedMobile
        if (limitBytes <= 0L) {
            _activeAlertLevel.value = DataUsageAlertLevel.NONE
            return DataUsageAlertLevel.NONE to totalMobile
        }
        val ratio = totalMobile.toDouble() / limitBytes.toDouble()
        val level = when {
            ratio >= 1.0 -> DataUsageAlertLevel.LIMIT_100
            ratio >= 0.8 -> DataUsageAlertLevel.WARNING_80
            else -> DataUsageAlertLevel.NONE
        }
        _activeAlertLevel.value = level
        return level to totalMobile
    }

    private suspend fun checkAndEmitMobileLimitAlert(
        useEasternArabicDigits: Boolean,
        appLanguage: AppLanguage,
    ) {
        val settings = preferences.settingsFlow.first()
        if (settings.monthlyMobileLimitMb <= 0L) return
        val (level, usedMobileBytes) = evaluateCurrentAlertLevel()
        if (level == DataUsageAlertLevel.NONE) return
        if (level == DataUsageAlertLevel.WARNING_80 && !settings.warnAt80Enabled) return
        if (level == DataUsageAlertLevel.LIMIT_100 && !settings.warnAt100Enabled) return

        val currentCycleKey = PeriodCalculator.cycleKey(dateProvider(), settings.billingCycleStartDay)
        val alreadySentSameOrHigher =
            settings.lastAlertCycleKey == currentCycleKey && settings.lastAlertLevelRank >= level.rank
        if (alreadySentSameOrHigher) return

        preferences.recordAlertSent(currentCycleKey, level)
        notifier?.notifyLimitAlert(
            level = level,
            usedBytes = usedMobileBytes,
            limitMb = settings.monthlyMobileLimitMb,
            easternArabicDigits = useEasternArabicDigits,
            appLanguage = appLanguage,
        )
    }

    suspend fun getAllDailyRowsForExport(): List<DailyUsageEntity> {
        flushToDatabase()
        return dao.getDailyUsageOnce(
            startDate = "1970-01-01",
            endDate = dateProvider().toString(),
        )
    }

    suspend fun resetAllStatistics() {
        bufferMutex.withLock {
            pendingDailyDeltas.clear()
            pendingSiteDeltas.clear()
        }
        pendingDownloadBytes.set(0L)
        _sessionBytesTotal.set(0L)
        _liveMeter.value = LiveMeterState()
        _activeAlertLevel.value = DataUsageAlertLevel.NONE
        dao.clearAll()
        preferences.resetAlertTracking()
    }

    suspend fun setLiveMeterEnabled(enabled: Boolean) = preferences.setLiveMeterEnabled(enabled)
    suspend fun setMonthlyMobileLimitMb(limitMb: Long) {
        preferences.setMonthlyMobileLimitMb(limitMb)
        evaluateCurrentAlertLevel()
    }
    suspend fun setBillingCycleStartDay(day: Int) {
        preferences.setBillingCycleStartDay(day)
        evaluateCurrentAlertLevel()
    }
    suspend fun setWarnAt80Enabled(enabled: Boolean) = preferences.setWarnAt80Enabled(enabled)
    suspend fun setWarnAt100Enabled(enabled: Boolean) = preferences.setWarnAt100Enabled(enabled)
    suspend fun markExplainerShown() = preferences.markExplainerShown()

    companion object {
        const val FLUSH_INTERVAL_MS = 30_000L
        const val SITE_RETENTION_DAYS = 90L
    }
}
