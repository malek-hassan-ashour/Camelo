package com.camelo.browser.datausage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class SiteUsageAggregateRow(
    val host: String,
    val totalBytes: Long,
)

@Dao
interface DataUsageDao {

    @Query("SELECT * FROM daily_usage WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC")
    fun observeDailyUsage(startDate: String, endDate: String): Flow<List<DailyUsageEntity>>

    @Query("SELECT * FROM daily_usage WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC")
    suspend fun getDailyUsageOnce(startDate: String, endDate: String): List<DailyUsageEntity>

    @Query(
        """
        SELECT host, SUM(bytes) AS totalBytes
        FROM site_usage
        WHERE date BETWEEN :startDate AND :endDate
        GROUP BY host
        ORDER BY totalBytes DESC
        LIMIT :limit
        """,
    )
    fun observeTopSites(startDate: String, endDate: String, limit: Int = 10): Flow<List<SiteUsageAggregateRow>>

    @Query("SELECT COALESCE(SUM(browsingBytes + downloadBytes), 0) FROM daily_usage WHERE transport = 'MOBILE' AND date BETWEEN :startDate AND :endDate")
    fun observeMobileBytes(startDate: String, endDate: String): Flow<Long>

    @Query("SELECT COUNT(*) FROM daily_usage")
    fun observeDailyRowCount(): Flow<Int>

    @Query("SELECT * FROM daily_usage WHERE date = :date AND transport = :transport LIMIT 1")
    suspend fun getDailyRow(date: String, transport: String): DailyUsageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyRow(entity: DailyUsageEntity)

    @Query("SELECT * FROM site_usage WHERE date = :date AND host = :host LIMIT 1")
    suspend fun getSiteRow(date: String, host: String): SiteUsageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSiteRow(entity: SiteUsageEntity)

    @Transaction
    suspend fun addDailyDelta(
        date: String,
        transport: String,
        browsingDelta: Long,
        downloadDelta: Long,
    ) {
        if (browsingDelta <= 0L && downloadDelta <= 0L) return
        val existing = getDailyRow(date, transport)
        if (existing == null) {
            upsertDailyRow(
                DailyUsageEntity(
                    date = date,
                    transport = transport,
                    browsingBytes = browsingDelta.coerceAtLeast(0L),
                    downloadBytes = downloadDelta.coerceAtLeast(0L),
                ),
            )
        } else {
            upsertDailyRow(
                existing.copy(
                    browsingBytes = (existing.browsingBytes + browsingDelta.coerceAtLeast(0L)),
                    downloadBytes = (existing.downloadBytes + downloadDelta.coerceAtLeast(0L)),
                ),
            )
        }
    }

    @Transaction
    suspend fun addSiteDelta(
        date: String,
        host: String,
        deltaBytes: Long,
    ) {
        if (host.isBlank() || deltaBytes <= 0L) return
        val existing = getSiteRow(date, host)
        if (existing == null) {
            upsertSiteRow(SiteUsageEntity(date = date, host = host, bytes = deltaBytes))
        } else {
            upsertSiteRow(existing.copy(bytes = existing.bytes + deltaBytes))
        }
    }

    @Transaction
    suspend fun flushBatch(
        dailyDeltas: Map<Pair<String, String>, Pair<Long, Long>>,
        siteDeltas: Map<Pair<String, String>, Long>,
        pruneBeforeDate: String,
    ) {
        dailyDeltas.forEach { (key, values) ->
            addDailyDelta(
                date = key.first,
                transport = key.second,
                browsingDelta = values.first,
                downloadDelta = values.second,
            )
        }
        siteDeltas.forEach { (key, bytes) ->
            addSiteDelta(
                date = key.first,
                host = key.second,
                deltaBytes = bytes,
            )
        }
        pruneOldSiteUsage(pruneBeforeDate)
    }

    @Query("DELETE FROM site_usage WHERE date < :cutoffDate")
    suspend fun pruneOldSiteUsage(cutoffDate: String): Int

    @Query("DELETE FROM daily_usage")
    suspend fun clearDailyUsage()

    @Query("DELETE FROM site_usage")
    suspend fun clearSiteUsage()

    @Transaction
    suspend fun clearAll() {
        clearDailyUsage()
        clearSiteUsage()
    }
}
