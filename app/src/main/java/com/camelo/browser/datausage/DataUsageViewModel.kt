package com.camelo.browser.datausage

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.camelo.browser.CameloApplication
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DataUsageScreenState {
    data object Loading : DataUsageScreenState
    data class Empty(
        val settings: DataUsageSettings,
        val period: UsagePeriod,
        val chartRange: ChartRange,
        val liveMeter: LiveMeterState,
    ) : DataUsageScreenState
    data class Ready(
        val settings: DataUsageSettings,
        val period: UsagePeriod,
        val chartRange: ChartRange,
        val summary: DataUsageSummary,
        val topSites: List<SiteUsageSummary>,
        val liveMeter: LiveMeterState,
        val mobileCycleBytes: Long,
        val alertLevel: DataUsageAlertLevel,
    ) : DataUsageScreenState
}

@OptIn(ExperimentalCoroutinesApi::class)
class DataUsageViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as CameloApplication).container
    val repository: DataUsageRepository = container.dataUsageRepository

    private val observeSummaryUseCase = ObserveUsageSummaryUseCase(repository)
    private val observeTopSitesUseCase = ObserveTopSitesUseCase(repository)
    private val exportCsvUseCase = ExportUsageCsvUseCase(repository)
    private val evaluateAlertUseCase = EvaluateMobileLimitAlertUseCase(repository)
    private val resetUseCase = ResetUsageDataUseCase(repository)

    private val _selectedPeriod = MutableStateFlow(UsagePeriod.TODAY)
    val selectedPeriod: StateFlow<UsagePeriod> = _selectedPeriod

    private val _chartRange = MutableStateFlow(ChartRange.DAYS_7)
    val chartRange: StateFlow<ChartRange> = _chartRange

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    val settings: StateFlow<DataUsageSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DataUsageSettings(),
    )

    val liveMeter: StateFlow<LiveMeterState> = repository.liveMeter

    val activeAlertLevel: StateFlow<DataUsageAlertLevel> = repository.activeAlertLevel

    private data class QueryParams(
        val period: UsagePeriod,
        val chartRange: ChartRange,
        val settings: DataUsageSettings,
    )

    private val queryParams = combine(_selectedPeriod, _chartRange, repository.settingsFlow) { period, range, settings ->
        QueryParams(period = period, chartRange = range, settings = settings)
    }

    val screenState: StateFlow<DataUsageScreenState> = queryParams.flatMapLatest { params ->
        val (cycleStart, cycleEnd) = PeriodCalculator.resolveBillingCycleRange(
            today = java.time.LocalDate.now(),
            startDay = params.settings.billingCycleStartDay,
        )
        combine(
            observeSummaryUseCase(params.period, params.settings.billingCycleStartDay, params.chartRange),
            observeTopSitesUseCase(params.period, params.settings.billingCycleStartDay, limit = 10),
            repository.observeMobileBytes(cycleStart, cycleEnd),
            repository.liveMeter,
        ) { summary, topSites, mobileCycleBytes, live ->
            val hasData = summary.hasAnyData || live.sessionBytes > 0L
            if (!hasData) {
                DataUsageScreenState.Empty(
                    settings = params.settings,
                    period = params.period,
                    chartRange = params.chartRange,
                    liveMeter = live,
                )
            } else {
                val limitBytes = params.settings.monthlyMobileLimitBytes
                val alertLevel = when {
                    limitBytes <= 0L -> DataUsageAlertLevel.NONE
                    mobileCycleBytes >= limitBytes -> DataUsageAlertLevel.LIMIT_100
                    mobileCycleBytes.toDouble() / limitBytes.toDouble() >= 0.8 -> DataUsageAlertLevel.WARNING_80
                    else -> DataUsageAlertLevel.NONE
                }
                DataUsageScreenState.Ready(
                    settings = params.settings,
                    period = params.period,
                    chartRange = params.chartRange,
                    summary = summary,
                    topSites = topSites,
                    liveMeter = live,
                    mobileCycleBytes = mobileCycleBytes,
                    alertLevel = alertLevel,
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DataUsageScreenState.Loading,
    )

    fun selectPeriod(period: UsagePeriod) {
        _selectedPeriod.value = period
    }

    fun selectChartRange(range: ChartRange) {
        _chartRange.value = range
    }

    fun flushNow() {
        viewModelScope.launch {
            repository.flushToDatabase()
            evaluateAlertUseCase()
        }
    }

    fun setLiveMeterEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setLiveMeterEnabled(enabled) }
    }

    fun setMonthlyMobileLimitMb(limitMb: Long) {
        viewModelScope.launch { repository.setMonthlyMobileLimitMb(limitMb) }
    }

    fun setBillingCycleStartDay(day: Int) {
        viewModelScope.launch { repository.setBillingCycleStartDay(day) }
    }

    fun setWarnAt80Enabled(enabled: Boolean) {
        viewModelScope.launch { repository.setWarnAt80Enabled(enabled) }
    }

    fun setWarnAt100Enabled(enabled: Boolean) {
        viewModelScope.launch { repository.setWarnAt100Enabled(enabled) }
    }

    fun markExplainerShown() {
        viewModelScope.launch { repository.markExplainerShown() }
    }

    suspend fun buildExportCsv(): String = exportCsvUseCase()

    fun resetAllData() {
        viewModelScope.launch {
            resetUseCase()
            _message.value = "done"
        }
    }

    fun consumeMessage() {
        _message.value = null
    }
}
