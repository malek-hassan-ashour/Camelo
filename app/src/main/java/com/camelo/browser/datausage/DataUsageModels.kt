package com.camelo.browser.datausage

import android.content.Context
import androidx.core.os.ConfigurationCompat
import com.camelo.browser.ui.theme.formatDigits
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.roundToInt

enum class NetworkTransport(val storageKey: String) {
    WIFI("WIFI"),
    MOBILE("MOBILE"),
    UNKNOWN("WIFI"), // Fallback bucket only when OS reports neither Wi-Fi nor cellular
    ;

    companion object {
        fun fromStorageKey(key: String): NetworkTransport =
            if (key == MOBILE.storageKey) MOBILE else WIFI
    }
}

enum class UsagePeriod {
    TODAY,
    LAST_7_DAYS,
    THIS_MONTH,
    CUSTOM_CYCLE,
}

enum class ChartRange(val days: Int) {
    DAYS_7(7),
    DAYS_30(30),
}

enum class DataUsageAlertLevel(val rank: Int) {
    NONE(0),
    WARNING_80(1),
    LIMIT_100(2),
}

data class DailyUsagePoint(
    val date: LocalDate,
    val dateIso: String,
    val wifiBrowsingBytes: Long,
    val wifiDownloadBytes: Long,
    val mobileBrowsingBytes: Long,
    val mobileDownloadBytes: Long,
) {
    val wifiBytes: Long get() = wifiBrowsingBytes + wifiDownloadBytes
    val mobileBytes: Long get() = mobileBrowsingBytes + mobileDownloadBytes
    val browsingBytes: Long get() = wifiBrowsingBytes + mobileBrowsingBytes
    val downloadBytes: Long get() = wifiDownloadBytes + mobileDownloadBytes
    val totalBytes: Long get() = wifiBytes + mobileBytes
}

data class SiteUsageSummary(
    val host: String,
    val bytes: Long,
    val shareFraction: Float, // 0f..1f relative to total period site bytes
)

data class DataUsageSummary(
    val period: UsagePeriod,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val wifiBytes: Long,
    val mobileBytes: Long,
    val browsingBytes: Long,
    val downloadBytes: Long,
    val dailyPoints: List<DailyUsagePoint>,
    val hasAnyData: Boolean,
) {
    val totalBytes: Long get() = wifiBytes + mobileBytes
}

data class LiveMeterState(
    val sessionBytes: Long = 0L,
    val currentSpeedBytesPerSec: Long = 0L,
    val transport: NetworkTransport = NetworkTransport.WIFI,
)

data class DeltaResult(
    val deltaBytes: Long,
    val nextBaselineBytes: Long,
    val wasRebootOrReset: Boolean,
)

/**
 * Computes non-negative TrafficStats deltas safely.
 * - Unsupported counters (-1) are discarded without corrupting the baseline.
 * - First sample establishes the baseline with 0 delta (prevents double-counting pre-session bytes).
 * - Negative delta (device reboot / counter reset) discards the spike and rebases cleanly.
 */
object DeltaCalculator {
    fun compute(
        previousBaselineBytes: Long?,
        currentTotalBytes: Long,
    ): DeltaResult {
        if (currentTotalBytes < 0L) {
            return DeltaResult(
                deltaBytes = 0L,
                nextBaselineBytes = previousBaselineBytes ?: -1L,
                wasRebootOrReset = false,
            )
        }
        if (previousBaselineBytes == null || previousBaselineBytes < 0L) {
            return DeltaResult(
                deltaBytes = 0L,
                nextBaselineBytes = currentTotalBytes,
                wasRebootOrReset = false,
            )
        }
        val rawDelta = currentTotalBytes - previousBaselineBytes
        return if (rawDelta < 0L) {
            DeltaResult(
                deltaBytes = 0L,
                nextBaselineBytes = currentTotalBytes,
                wasRebootOrReset = true,
            )
        } else {
            DeltaResult(
                deltaBytes = rawDelta,
                nextBaselineBytes = currentTotalBytes,
                wasRebootOrReset = false,
            )
        }
    }

    /**
     * Splits total delta into download bytes (clamped to total) and browsing bytes (remainder).
     */
    fun splitBrowsingAndDownloads(
        totalDeltaBytes: Long,
        downloadDeltaBytes: Long,
    ): Pair<Long, Long> {
        val safeTotal = totalDeltaBytes.coerceAtLeast(0L)
        val safeDownload = downloadDeltaBytes.coerceAtLeast(0L).coerceAtMost(safeTotal)
        val browsing = (safeTotal - safeDownload).coerceAtLeast(0L)
        return browsing to safeDownload
    }
}

/**
 * Pure date-range calculator for Today, Last 7 Days, This Month, and Custom Billing Cycle.
 */
object PeriodCalculator {
    fun resolveRange(
        period: UsagePeriod,
        today: LocalDate = LocalDate.now(),
        billingCycleStartDay: Int = 1,
    ): Pair<LocalDate, LocalDate> {
        val clampedStartDay = billingCycleStartDay.coerceIn(1, 28)
        return when (period) {
            UsagePeriod.TODAY -> today to today
            UsagePeriod.LAST_7_DAYS -> today.minusDays(6) to today
            UsagePeriod.THIS_MONTH -> today.withDayOfMonth(1) to today
            UsagePeriod.CUSTOM_CYCLE -> resolveBillingCycleRange(today, clampedStartDay)
        }
    }

    fun resolveBillingCycleRange(
        today: LocalDate,
        startDay: Int,
    ): Pair<LocalDate, LocalDate> {
        val safeDay = startDay.coerceIn(1, 31)
        val thisMonthLen = YearMonth.from(today).lengthOfMonth()
        val startInThisMonth = today.withDayOfMonth(safeDay.coerceAtMost(thisMonthLen))
        return if (!today.isBefore(startInThisMonth)) {
            startInThisMonth to today
        } else {
            val prevMonth = today.minusMonths(1)
            val prevMonthLen = YearMonth.from(prevMonth).lengthOfMonth()
            val startInPrevMonth = prevMonth.withDayOfMonth(safeDay.coerceAtMost(prevMonthLen))
            startInPrevMonth to today
        }
    }

    fun cycleKey(today: LocalDate, billingCycleStartDay: Int): String {
        val (start, _) = resolveBillingCycleRange(today, billingCycleStartDay)
        return start.toString()
    }

    fun buildDailySeries(
        startDate: LocalDate,
        endDate: LocalDate,
        rows: List<DailyUsageEntity>,
    ): List<DailyUsagePoint> {
        val grouped = rows.groupBy { it.date }
        val points = mutableListOf<DailyUsagePoint>()
        var cursor = startDate
        while (!cursor.isAfter(endDate)) {
            val iso = cursor.toString()
            val dayRows = grouped[iso].orEmpty()
            var wifiBrowsing = 0L
            var wifiDownload = 0L
            var mobileBrowsing = 0L
            var mobileDownload = 0L
            dayRows.forEach { row ->
                if (row.transport == NetworkTransport.MOBILE.storageKey) {
                    mobileBrowsing += row.browsingBytes
                    mobileDownload += row.downloadBytes
                } else {
                    wifiBrowsing += row.browsingBytes
                    wifiDownload += row.downloadBytes
                }
            }
            points += DailyUsagePoint(
                date = cursor,
                dateIso = iso,
                wifiBrowsingBytes = wifiBrowsing,
                wifiDownloadBytes = wifiDownload,
                mobileBrowsingBytes = mobileBrowsing,
                mobileDownloadBytes = mobileDownload,
            )
            cursor = cursor.plusDays(1)
        }
        return points
    }
}

/**
 * Formats byte counts using 1024-base units with 1 decimal place in the active app language:
 * Arabic (بايت، كيلوبايت، ميجابايت، جيجابايت) or English (B, KB, MB, GB).
 * Honors the user's digit preference.
 */
object DataUsageFormatter {
    private const val KB = 1024.0
    private const val MB = KB * 1024.0
    private const val GB = MB * 1024.0

    fun isArabicLocale(context: Context): Boolean {
        val lang = ConfigurationCompat.getLocales(context.resources.configuration)[0]?.language ?: return false
        return lang.equals("ar", ignoreCase = true)
    }

    fun formatBytes(
        bytes: Long,
        easternArabicDigits: Boolean,
        isArabic: Boolean = true,
    ): String {
        val safe = bytes.coerceAtLeast(0L).toDouble()
        val (valueStr, unit) = when {
            safe < KB -> String.format(Locale.US, "%.0f", safe) to if (isArabic) "بايت" else "B"
            safe < MB -> String.format(Locale.US, "%.1f", safe / KB) to if (isArabic) "كيلوبايت" else "KB"
            safe < GB -> String.format(Locale.US, "%.1f", safe / MB) to if (isArabic) "ميجابايت" else "MB"
            else -> String.format(Locale.US, "%.1f", safe / GB) to if (isArabic) "جيجابايت" else "GB"
        }
        return "${formatDigits(valueStr, easternArabicDigits)} $unit"
    }

    fun formatBytesArabic(
        bytes: Long,
        easternArabicDigits: Boolean,
    ): String = formatBytes(bytes, easternArabicDigits, isArabic = true)

    fun formatSpeedKbPerSec(
        bytesPerSec: Long,
        easternArabicDigits: Boolean,
        isArabic: Boolean = true,
    ): String {
        val kbPerSec = (bytesPerSec.coerceAtLeast(0L).toDouble() / KB)
        val formatted = if (kbPerSec >= 100.0) {
            String.format(Locale.US, "%.0f", kbPerSec)
        } else {
            String.format(Locale.US, "%.1f", kbPerSec)
        }
        val unit = if (isArabic) "كيلوبايت/ث" else "KB/s"
        return "${formatDigits(formatted, easternArabicDigits)} $unit"
    }

    fun formatPercent(
        fraction: Float,
        easternArabicDigits: Boolean,
    ): String {
        val pct = (fraction.coerceIn(0f, 10f) * 100f).roundToInt()
        return "${formatDigits(pct.toString(), easternArabicDigits)}%"
    }

    fun formatShortDate(
        date: LocalDate,
        easternArabicDigits: Boolean,
    ): String {
        val raw = "${date.dayOfMonth}/${date.monthValue}"
        return formatDigits(raw, easternArabicDigits)
    }

    fun formatLimitLabel(
        limitMb: Long,
        easternArabicDigits: Boolean,
        isArabic: Boolean = true,
    ): String {
        if (limitMb <= 0L) return ""
        return if (limitMb >= 1024L) {
            val gb = limitMb.toDouble() / 1024.0
            val unit = if (isArabic) "جيجابايت" else "GB"
            "${formatDigits(String.format(Locale.US, "%.1f", gb), easternArabicDigits)} $unit"
        } else {
            val unit = if (isArabic) "ميجابايت" else "MB"
            "${formatDigits(limitMb.toString(), easternArabicDigits)} $unit"
        }
    }
}
