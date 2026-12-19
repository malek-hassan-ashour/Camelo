package com.camelo.browser.datausage

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Process
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.LocalDate

/**
 * Snapshot emitted on every foreground tick, pause, or resume.
 */
data class TrafficSampleEvent(
    val dateIso: String,
    val transport: NetworkTransport,
    val totalDeltaBytes: Long,
    val elapsedMillis: Long,
    val wasRebootOrReset: Boolean,
    val activeSiteHost: String?, // Null when on NTP or when active tab is Incognito
)

/**
 * Foreground-only TrafficStats delta sampler.
 * - Samples every 2 seconds via Flow while collected by the foreground lifecycle.
 * - Exposes [captureOneShot] for pause/resume gap capture.
 * - No background service, no wake lock, no polling when screen is off.
 */
class DataUsageSampler(
    private val context: Context,
    private val activeHostProvider: () -> String?,
    private val isIncognitoActiveProvider: () -> Boolean,
    private val uidProvider: () -> Int = { Process.myUid() },
    private val rxBytesReader: (Int) -> Long = { uid -> TrafficStats.getUidRxBytes(uid) },
    private val txBytesReader: (Int) -> Long = { uid -> TrafficStats.getUidTxBytes(uid) },
    private val clockMillisProvider: () -> Long = { System.currentTimeMillis() },
    private val dateProvider: () -> LocalDate = { LocalDate.now() },
    private val transportProvider: (() -> NetworkTransport)? = null,
) {
    private val connectivityManager: ConnectivityManager? by lazy {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }

    @Volatile
    private var baselineTotalBytes: Long? = null

    @Volatile
    private var lastSampleTimeMs: Long = 0L

    fun resetBaseline() {
        baselineTotalBytes = null
        lastSampleTimeMs = 0L
    }

    /**
     * Emits a sample immediately (baseline/resume capture), then every [intervalMs] (default 2s).
     */
    fun observeForegroundSamples(intervalMs: Long = SAMPLE_INTERVAL_MS): Flow<TrafficSampleEvent> = flow {
        while (true) {
            val sample = captureOneShot()
            if (sample != null) {
                emit(sample)
            }
            delay(intervalMs)
        }
    }

    /**
     * Captures a single sample safely using [DeltaCalculator].
     * Never double-counts; discards negative deltas (reboot/counter reset) and rebases.
     */
    @Synchronized
    fun captureOneShot(): TrafficSampleEvent? {
        val nowMs = clockMillisProvider()
        val uid = uidProvider()
        val rx = rxBytesReader(uid)
        val tx = txBytesReader(uid)
        val currentTotal = if (rx < 0L || tx < 0L) -1L else (rx + tx)

        val deltaResult = DeltaCalculator.compute(
            previousBaselineBytes = baselineTotalBytes,
            currentTotalBytes = currentTotal,
        )
        baselineTotalBytes = deltaResult.nextBaselineBytes

        val elapsedMs = if (lastSampleTimeMs > 0L) (nowMs - lastSampleTimeMs).coerceAtLeast(0L) else 0L
        lastSampleTimeMs = nowMs

        val transport = resolveActiveTransport()
        val host = if (isIncognitoActiveProvider()) {
            null
        } else {
            normalizeHost(activeHostProvider())
        }

        return TrafficSampleEvent(
            dateIso = dateProvider().toString(),
            transport = transport,
            totalDeltaBytes = deltaResult.deltaBytes,
            elapsedMillis = elapsedMs,
            wasRebootOrReset = deltaResult.wasRebootOrReset,
            activeSiteHost = host,
        )
    }

    fun resolveActiveTransport(): NetworkTransport {
        transportProvider?.let { return it() }
        val cm = connectivityManager ?: return NetworkTransport.UNKNOWN
        val network = cm.activeNetwork ?: return NetworkTransport.UNKNOWN
        val caps = cm.getNetworkCapabilities(network) ?: return NetworkTransport.UNKNOWN
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkTransport.MOBILE
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkTransport.WIFI
            else -> NetworkTransport.UNKNOWN
        }
    }

    companion object {
        const val SAMPLE_INTERVAL_MS = 2_000L

        fun normalizeHost(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val cleaned = raw.trim().lowercase()
                .removePrefix("https://")
                .removePrefix("http://")
                .substringBefore('/')
                .substringBefore('?')
                .substringBefore('#')
                .substringBefore(':')
                .removePrefix("www.")
            return cleaned.takeIf { it.isNotBlank() && '.' in it }
        }
    }
}
