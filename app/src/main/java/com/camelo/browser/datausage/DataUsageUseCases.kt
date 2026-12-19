package com.camelo.browser.datausage

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class ObserveUsageSummaryUseCase(
    private val repository: DataUsageRepository,
    private val dateProvider: () -> LocalDate = { LocalDate.now() },
) {
    operator fun invoke(
        period: UsagePeriod,
        billingCycleStartDay: Int,
        chartRange: ChartRange,
    ): Flow<DataUsageSummary> {
        val today = dateProvider()
        val (periodStart, periodEnd) = PeriodCalculator.resolveRange(period, today, billingCycleStartDay)
        val chartStart = today.minusDays((chartRange.days - 1).toLong())
        val queryStart = minOf(periodStart, chartStart)

        return repository.observeDailyUsage(queryStart, periodEnd).map { rows ->
            val periodRows = rows.filter { it.date >= periodStart.toString() && it.date <= periodEnd.toString() }
            var wifiTotal = 0L
            var mobileTotal = 0L
            var browsingTotal = 0L
            var downloadTotal = 0L

            periodRows.forEach { row ->
                val rowSum = row.browsingBytes + row.downloadBytes
                if (row.transport == NetworkTransport.MOBILE.storageKey) {
                    mobileTotal += rowSum
                } else {
                    wifiTotal += rowSum
                }
                browsingTotal += row.browsingBytes
                downloadTotal += row.downloadBytes
            }

            val chartRows = rows.filter { it.date >= chartStart.toString() && it.date <= today.toString() }
            val dailyPoints = PeriodCalculator.buildDailySeries(chartStart, today, chartRows)

            DataUsageSummary(
                period = period,
                startDate = periodStart,
                endDate = periodEnd,
                wifiBytes = wifiTotal,
                mobileBytes = mobileTotal,
                browsingBytes = browsingTotal,
                downloadBytes = downloadTotal,
                dailyPoints = dailyPoints,
                hasAnyData = rows.any { it.browsingBytes > 0L || it.downloadBytes > 0L },
            )
        }
    }
}

class ObserveTopSitesUseCase(
    private val repository: DataUsageRepository,
    private val dateProvider: () -> LocalDate = { LocalDate.now() },
) {
    operator fun invoke(
        period: UsagePeriod,
        billingCycleStartDay: Int,
        limit: Int = 10,
    ): Flow<List<SiteUsageSummary>> {
        val (start, end) = PeriodCalculator.resolveRange(period, dateProvider(), billingCycleStartDay)
        return repository.observeTopSites(start, end, limit).map { rows ->
            val total = rows.sumOf { it.totalBytes }.coerceAtLeast(1L)
            rows.map { row ->
                SiteUsageSummary(
                    host = row.host,
                    bytes = row.totalBytes,
                    shareFraction = (row.totalBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f),
                )
            }
        }
    }
}

class ExportUsageCsvUseCase(
    private val repository: DataUsageRepository,
) {
    suspend operator fun invoke(): String {
        val rows = repository.getAllDailyRowsForExport()
        val sb = StringBuilder()
        sb.appendLine("date,transport,browsing_bytes,download_bytes,total_bytes")
        rows.forEach { row ->
            val total = row.browsingBytes + row.downloadBytes
            sb.appendLine("${row.date},${row.transport},${row.browsingBytes},${row.downloadBytes},$total")
        }
        return sb.toString()
    }
}

class EvaluateMobileLimitAlertUseCase(
    private val repository: DataUsageRepository,
) {
    suspend operator fun invoke(): Pair<DataUsageAlertLevel, Long> =
        repository.evaluateCurrentAlertLevel()
}

class ResetUsageDataUseCase(
    private val repository: DataUsageRepository,
) {
    suspend operator fun invoke() = repository.resetAllStatistics()
}
