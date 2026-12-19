package com.camelo.browser.datausage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataUsageDataStore: DataStore<Preferences> by preferencesDataStore(name = "camelo_data_usage_prefs")

data class DataUsageSettings(
    val liveMeterEnabled: Boolean = true,
    val monthlyMobileLimitMb: Long = 0L, // 0 = no limit
    val billingCycleStartDay: Int = 1, // 1..28
    val warnAt80Enabled: Boolean = true,
    val warnAt100Enabled: Boolean = true,
    val explainerShown: Boolean = false,
    val lastAlertCycleKey: String = "",
    val lastAlertLevelRank: Int = 0,
) {
    val monthlyMobileLimitBytes: Long
        get() = if (monthlyMobileLimitMb > 0L) monthlyMobileLimitMb * 1024L * 1024L else 0L
}

class DataUsagePreferencesRepository(context: Context) {
    private val dataStore = context.dataUsageDataStore

    val settingsFlow: Flow<DataUsageSettings> = dataStore.data.map { prefs ->
        DataUsageSettings(
            liveMeterEnabled = prefs[KEY_LIVE_METER_ENABLED] ?: true,
            monthlyMobileLimitMb = (prefs[KEY_MONTHLY_LIMIT_MB] ?: 0L).coerceAtLeast(0L),
            billingCycleStartDay = (prefs[KEY_BILLING_START_DAY] ?: 1).coerceIn(1, 28),
            warnAt80Enabled = prefs[KEY_WARN_80_ENABLED] ?: true,
            warnAt100Enabled = prefs[KEY_WARN_100_ENABLED] ?: true,
            explainerShown = prefs[KEY_EXPLAINER_SHOWN] ?: false,
            lastAlertCycleKey = prefs[KEY_LAST_ALERT_CYCLE_KEY] ?: "",
            lastAlertLevelRank = prefs[KEY_LAST_ALERT_LEVEL_RANK] ?: 0,
        )
    }

    suspend fun setLiveMeterEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_LIVE_METER_ENABLED] = enabled }
    }

    suspend fun setMonthlyMobileLimitMb(limitMb: Long) {
        dataStore.edit {
            it[KEY_MONTHLY_LIMIT_MB] = limitMb.coerceAtLeast(0L)
            // Reset alert tracking when user changes the limit so new thresholds evaluate accurately
            it[KEY_LAST_ALERT_LEVEL_RANK] = 0
        }
    }

    suspend fun setBillingCycleStartDay(day: Int) {
        dataStore.edit {
            it[KEY_BILLING_START_DAY] = day.coerceIn(1, 28)
            it[KEY_LAST_ALERT_LEVEL_RANK] = 0
        }
    }

    suspend fun setWarnAt80Enabled(enabled: Boolean) {
        dataStore.edit { it[KEY_WARN_80_ENABLED] = enabled }
    }

    suspend fun setWarnAt100Enabled(enabled: Boolean) {
        dataStore.edit { it[KEY_WARN_100_ENABLED] = enabled }
    }

    suspend fun markExplainerShown() {
        dataStore.edit { it[KEY_EXPLAINER_SHOWN] = true }
    }

    suspend fun recordAlertSent(cycleKey: String, level: DataUsageAlertLevel) {
        dataStore.edit {
            it[KEY_LAST_ALERT_CYCLE_KEY] = cycleKey
            it[KEY_LAST_ALERT_LEVEL_RANK] = level.rank
        }
    }

    suspend fun resetAlertTracking() {
        dataStore.edit {
            it[KEY_LAST_ALERT_CYCLE_KEY] = ""
            it[KEY_LAST_ALERT_LEVEL_RANK] = 0
        }
    }

    companion object {
        private val KEY_LIVE_METER_ENABLED = booleanPreferencesKey("du_live_meter_enabled")
        private val KEY_MONTHLY_LIMIT_MB = longPreferencesKey("du_monthly_mobile_limit_mb")
        private val KEY_BILLING_START_DAY = intPreferencesKey("du_billing_cycle_start_day")
        private val KEY_WARN_80_ENABLED = booleanPreferencesKey("du_warn_80_enabled")
        private val KEY_WARN_100_ENABLED = booleanPreferencesKey("du_warn_100_enabled")
        private val KEY_EXPLAINER_SHOWN = booleanPreferencesKey("du_explainer_shown")
        private val KEY_LAST_ALERT_CYCLE_KEY = stringPreferencesKey("du_last_alert_cycle_key")
        private val KEY_LAST_ALERT_LEVEL_RANK = intPreferencesKey("du_last_alert_level_rank")
    }
}
