package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.TaxiRepository
import com.example.data.db.TaxiDatabase
import com.example.data.prefs.SettingsDataStore
import com.example.domain.AnalyticsGranularity
import com.example.domain.AppSettings
import com.example.domain.BestStartHour
import com.example.domain.FuelSettingHistoryItem
import com.example.domain.GoalConfig
import com.example.domain.GoalPeriod
import com.example.domain.GoalProgress
import com.example.domain.HeatmapCell
import com.example.domain.MonthForecast
import com.example.domain.PeriodBarBucket
import com.example.domain.PeriodMetrics
import com.example.domain.TaxiCalculations
import com.example.domain.ThemeMode
import com.example.domain.WeekdayStat
import com.example.domain.WorkEntryData
import com.example.ui.components.MiniDayBarItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

data class HomeUiState(
    val todayMetrics: PeriodMetrics = PeriodMetrics(),
    val weekMetrics: PeriodMetrics = PeriodMetrics(),
    val monthMetrics: PeriodMetrics = PeriodMetrics(),
    val last7DaysBars: List<MiniDayBarItem> = emptyList(),
    val sevenDayAvgHourlyKopecks: Long? = null,
    val isTodayAboveAvgHourly: Boolean? = null,
    val primaryGoalProgress: GoalProgress? = null,
    val allGoalProgresses: List<GoalProgress> = emptyList(),
    val goalRecommendations: Map<GoalPeriod, String> = emptyMap(),
    val monthForecast: MonthForecast = MonthForecast(false, 0, 0.0, 0L, 0L)
)

data class HistoryDayGroup(
    val date: LocalDate,
    val totalRevenueKopecks: Long,
    val totalNetKopecks: Long,
    val entries: List<WorkEntryData>
)

enum class HistoryFilterPreset(val titleRu: String) {
    ALL("За всё время"),
    TODAY("Сегодня"),
    WEEK("Текущая неделя"),
    MONTH("Текущий месяц"),
    CUSTOM("Выбрать период")
}

data class HistoryFilterState(
    val preset: HistoryFilterPreset = HistoryFilterPreset.ALL,
    val customStart: LocalDate? = null,
    val customEnd: LocalDate? = null
)

data class AnalyticsUiState(
    val granularity: AnalyticsGranularity = AnalyticsGranularity.DAY,
    val customRange: Pair<LocalDate, LocalDate>? = null,
    val activePeriodTitle: String = "Сегодня",
    val activeMetrics: PeriodMetrics = PeriodMetrics(),
    val buckets: List<PeriodBarBucket> = emptyList(),
    val selectedBucketIndex: Int = 0,
    val selectedBucket: PeriodBarBucket? = null,
    val revenueDeltaPercent: Double? = null,
    val hourlyDeltaPercent: Double? = null,
    val previousPeriodLabel: String = "",
    val heatmapCells: List<HeatmapCell> = emptyList(),
    val weekdayStats: List<WeekdayStat> = emptyList(),
    val bestStartHours: List<BestStartHour> = emptyList(),
    val monthForecast: MonthForecast = MonthForecast(false, 0, 0.0, 0L, 0L),
    val firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY
)

private data class AnalyticsSelectionInput(
    val granularity: AnalyticsGranularity,
    val anchorDate: LocalDate,
    val selectedBucketId: String?,
    val customRange: Pair<LocalDate, LocalDate>?
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = TaxiDatabase.getInstance(application)
    private val settingsStore = SettingsDataStore(application)
    val repository = TaxiRepository(database, settingsStore)

    private val _nowClock = MutableStateFlow(LocalTime.now())
    val nowClock: StateFlow<LocalTime> = _nowClock

    private val _todayDate = MutableStateFlow(LocalDate.now())
    val todayDate: StateFlow<LocalDate> = _todayDate

    private val _granularity = MutableStateFlow(AnalyticsGranularity.DAY)
    private val _anchorDate = MutableStateFlow(LocalDate.now())
    private val _selectedBucketId = MutableStateFlow<String?>(null)
    private val _analyticsCustomRange = MutableStateFlow<Pair<LocalDate, LocalDate>?>(null)

    private val _historyFilter = MutableStateFlow(HistoryFilterState())
    val historyFilter: StateFlow<HistoryFilterState> = _historyFilter

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage

    val loadedSettings: StateFlow<AppSettings?> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val settings: StateFlow<AppSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val allEntries: StateFlow<List<WorkEntryData>> = repository.entriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentExpenseTitles: StateFlow<List<String>> = repository.recentExpenseTitlesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val fuelHistory: StateFlow<List<FuelSettingHistoryItem>> = repository.fuelHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dailyRevenueMap: StateFlow<Map<LocalDate, Long>> = repository.entriesFlow
        .combine(_todayDate) { entries, _ ->
            val zone = ZoneId.systemDefault()
            entries.groupBy { TaxiCalculations.entryLocalDate(it.endAt, zone) }
                .mapValues { (_, list) -> list.sumOf { it.revenueKopecks } }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val homeUiState: StateFlow<HomeUiState> = combine(
        repository.entriesFlow,
        repository.settingsFlow,
        _todayDate,
        _nowClock
    ) { entries, appSettings, today, nowTime ->
        computeHomeState(entries, appSettings, today, nowTime)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    val historyGroups: StateFlow<List<HistoryDayGroup>> = combine(
        repository.entriesFlow,
        repository.settingsFlow,
        _historyFilter,
        _todayDate
    ) { entries, appSettings, filter, today ->
        val zone = ZoneId.systemDefault()
        val filtered = when (filter.preset) {
            HistoryFilterPreset.ALL -> entries
            HistoryFilterPreset.TODAY -> entries.filter {
                TaxiCalculations.entryLocalDate(it.endAt, zone) == today
            }
            HistoryFilterPreset.WEEK -> {
                val weekStart = TaxiCalculations.startOfWeek(today, appSettings.firstDayOfWeek)
                val weekEnd = weekStart.plusDays(6)
                entries.filter {
                    val d = TaxiCalculations.entryLocalDate(it.endAt, zone)
                    !d.isBefore(weekStart) && !d.isAfter(weekEnd)
                }
            }
            HistoryFilterPreset.MONTH -> {
                val ym = YearMonth.from(today)
                entries.filter {
                    val d = TaxiCalculations.entryLocalDate(it.endAt, zone)
                    d.year == ym.year && d.month == ym.month
                }
            }
            HistoryFilterPreset.CUSTOM -> {
                val s = filter.customStart
                val e = filter.customEnd
                if (s != null && e != null) {
                    entries.filter {
                        val d = TaxiCalculations.entryLocalDate(it.endAt, zone)
                        !d.isBefore(s) && !d.isAfter(e)
                    }
                } else {
                    entries
                }
            }
        }

        filtered.groupBy { TaxiCalculations.entryLocalDate(it.endAt, zone) }
            .entries
            .sortedByDescending { it.key }
            .map { (date, dayEntries) ->
                val sorted = dayEntries.sortedByDescending { it.endAt }
                HistoryDayGroup(
                    date = date,
                    totalRevenueKopecks = sorted.sumOf { it.revenueKopecks },
                    totalNetKopecks = sorted.sumOf { it.netIncomeKopecks },
                    entries = sorted
                )
            }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val analyticsSelectionFlow = combine(
        _granularity,
        _anchorDate,
        _selectedBucketId,
        _analyticsCustomRange
    ) { granularity, anchorDate, selectedId, customRange ->
        AnalyticsSelectionInput(granularity, anchorDate, selectedId, customRange)
    }

    val analyticsUiState: StateFlow<AnalyticsUiState> = combine(
        repository.entriesFlow,
        repository.settingsFlow,
        analyticsSelectionFlow,
        _todayDate
    ) { entries, appSettings, selection, today ->
        computeAnalyticsState(
            entries = entries,
            appSettings = appSettings,
            selection = selection,
            today = today
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnalyticsUiState())

    fun refreshClock() {
        _nowClock.value = LocalTime.now()
        _todayDate.value = LocalDate.now()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showStatusMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun setGranularity(granularity: AnalyticsGranularity) {
        _analyticsCustomRange.value = null
        _granularity.value = granularity
        _selectedBucketId.value = null
    }

    fun selectBucket(bucket: PeriodBarBucket) {
        _analyticsCustomRange.value = null
        _selectedBucketId.value = bucket.id
    }

    fun selectAnalyticsDateRange(start: LocalDate, end: LocalDate) {
        if (start == end) {
            _analyticsCustomRange.value = null
            _granularity.value = AnalyticsGranularity.DAY
            _anchorDate.value = start
            _selectedBucketId.value = "D:$start"
        } else {
            val s = if (start.isBefore(end)) start else end
            val e = if (start.isBefore(end)) end else start
            _analyticsCustomRange.value = s to e
            _anchorDate.value = e
        }
    }

    fun clearAnalyticsCustomRange() {
        _analyticsCustomRange.value = null
    }

    fun setHistoryFilter(filter: HistoryFilterState) {
        _historyFilter.value = filter
    }

    suspend fun loadEntry(id: Long): WorkEntryData? = repository.getEntryById(id)

    fun saveEntry(entry: WorkEntryData, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveEntry(entry)
                .onSuccess {
                    refreshClock()
                    onSuccess()
                }
                .onFailure { err ->
                    _statusMessage.value = "Ошибка сохранения: ${err.localizedMessage ?: "попробуйте снова"}"
                }
        }
    }

    fun deleteEntry(entryId: Long, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteEntry(entryId)
                .onSuccess {
                    onSuccess()
                }
                .onFailure { err ->
                    _statusMessage.value = "Ошибка удаления: ${err.localizedMessage ?: "попробуйте снова"}"
                }
        }
    }

    fun updateFuelSettings(price: Double, consumption: Double) {
        viewModelScope.launch {
            repository.updateFuelSettings(price, consumption)
                .onSuccess {
                    _statusMessage.value = "Настройки топлива сохранены"
                }
                .onFailure {
                    _statusMessage.value = "Не удалось сохранить настройки топлива"
                }
        }
    }

    fun completeOnboardingFuel(price: Double, consumption: Double) {
        viewModelScope.launch {
            repository.completeOnboardingFuel(price, consumption)
                .onFailure {
                    _statusMessage.value = "Не удалось сохранить параметры топлива"
                }
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.updateThemeMode(mode)
            refreshClock()
        }
    }

    fun updateNightSchedule(startMin: Int, endMin: Int) {
        viewModelScope.launch {
            repository.updateNightSchedule(startMin, endMin)
            refreshClock()
        }
    }

    fun updateFirstDayOfWeek(day: DayOfWeek) {
        viewModelScope.launch {
            repository.updateFirstDayOfWeek(day)
        }
    }

    fun updateGoal(goal: GoalConfig) {
        viewModelScope.launch {
            repository.updateGoal(goal)
        }
    }

    suspend fun buildExportBackupJson(appVersion: String): Result<String> {
        return repository.exportBackupJson(appVersion)
    }

    suspend fun importBackupJson(json: String): Result<Int> {
        val result = repository.importBackupJson(json)
        if (result.isSuccess) {
            refreshClock()
        }
        return result
    }

    private fun computeHomeState(
        entries: List<WorkEntryData>,
        appSettings: AppSettings,
        today: LocalDate,
        nowTime: LocalTime
    ): HomeUiState {
        val zone = ZoneId.systemDefault()
        val byDate = entries.groupBy { TaxiCalculations.entryLocalDate(it.endAt, zone) }
        val todayEntries = byDate[today].orEmpty()
        val todayMetrics = TaxiCalculations.calculatePeriodMetrics(todayEntries)

        val last7DaysBars = (6 downTo 0).map { offset ->
            val d = today.minusDays(offset.toLong())
            val rev = byDate[d].orEmpty().sumOf { it.revenueKopecks }
            MiniDayBarItem(date = d, revenueKopecks = rev, isToday = d == today)
        }

        // 7-day average hourly rate (last 7 days including today)
        val sevenDaysStart = today.minusDays(6)
        val sevenDayEntries = entries.filter {
            val d = TaxiCalculations.entryLocalDate(it.endAt, zone)
            !d.isBefore(sevenDaysStart) && !d.isAfter(today)
        }
        val sevenDayMetrics = TaxiCalculations.calculatePeriodMetrics(sevenDayEntries)
        val sevenDayAvgHourly = sevenDayMetrics.grossPerHourKopecks
        val todayHourly = todayMetrics.grossPerHourKopecks
        val isAbove = if (todayHourly != null && sevenDayAvgHourly != null) {
            todayHourly >= sevenDayAvgHourly
        } else {
            null
        }

        // Compute goal progress for all three periods
        val weekStart = TaxiCalculations.startOfWeek(today, appSettings.firstDayOfWeek)
        val weekEnd = weekStart.plusDays(6)
        val weekEntries = entries.filter {
            val d = TaxiCalculations.entryLocalDate(it.endAt, zone)
            !d.isBefore(weekStart) && !d.isAfter(weekEnd)
        }
        val weekMetrics = TaxiCalculations.calculatePeriodMetrics(weekEntries)

        val ym = YearMonth.from(today)
        val monthEntries = entries.filter {
            val d = TaxiCalculations.entryLocalDate(it.endAt, zone)
            d.year == ym.year && d.month == ym.month
        }
        val monthMetrics = TaxiCalculations.calculatePeriodMetrics(monthEntries)

        val allEntriesMetrics = TaxiCalculations.calculatePeriodMetrics(entries)

        val allGoals = listOf(appSettings.dayGoal, appSettings.weekGoal, appSettings.monthGoal).map { goal ->
            val metrics = when (goal.period) {
                GoalPeriod.DAY -> todayMetrics
                GoalPeriod.WEEK -> weekMetrics
                GoalPeriod.MONTH -> monthMetrics
            }
            val fallbackRate = when (goal.basis) {
                com.example.domain.GoalBasis.GROSS -> sevenDayMetrics.grossPerHourKopecks ?: allEntriesMetrics.grossPerHourKopecks
                com.example.domain.GoalBasis.NET -> sevenDayMetrics.netPerHourKopecks ?: allEntriesMetrics.netPerHourKopecks
            }
            TaxiCalculations.calculateGoalProgress(goal, metrics, fallbackRate)
        }

        val heatmapCells = TaxiCalculations.buildHourlyHeatmap(entries, zone)
        val weekdayStats = TaxiCalculations.buildWeekdayStats(entries, zone, appSettings.firstDayOfWeek)
        val recommendations = buildMap {
            allGoals.forEach { progress ->
                TaxiCalculations.buildGoalRecommendation(
                    progress = progress,
                    heatmapCells = heatmapCells,
                    weekdayStats = weekdayStats,
                    today = today,
                    nowTime = nowTime,
                    firstDayOfWeek = appSettings.firstDayOfWeek
                )?.let { tip ->
                    put(progress.goal.period, tip)
                }
            }
        }

        val primaryGoal = allGoals.firstOrNull { it.goal.enabled && it.goal.amountKopecks > 0L }
        val forecast = TaxiCalculations.calculateMonthForecast(entries, today, zone)

        return HomeUiState(
            todayMetrics = todayMetrics,
            weekMetrics = weekMetrics,
            monthMetrics = monthMetrics,
            last7DaysBars = last7DaysBars,
            sevenDayAvgHourlyKopecks = sevenDayAvgHourly,
            isTodayAboveAvgHourly = isAbove,
            primaryGoalProgress = primaryGoal,
            allGoalProgresses = allGoals,
            goalRecommendations = recommendations,
            monthForecast = forecast
        )
    }

    private fun computeAnalyticsState(
        entries: List<WorkEntryData>,
        appSettings: AppSettings,
        selection: AnalyticsSelectionInput,
        today: LocalDate
    ): AnalyticsUiState {
        val zone = ZoneId.systemDefault()
        val granularity = selection.granularity
        val customRange = selection.customRange

        val buckets = if (customRange != null) {
            val (rStart, rEnd) = customRange
            val byDate = entries.groupBy { TaxiCalculations.entryLocalDate(it.endAt, zone) }
            val daysCount = (java.time.temporal.ChronoUnit.DAYS.between(rStart, rEnd).toInt() + 1).coerceIn(1, 366)
            (0 until daysCount).map { offset ->
                val date = rStart.plusDays(offset.toLong())
                val dayEntries = byDate[date].orEmpty()
                PeriodBarBucket(
                    id = "D:$date",
                    label = com.example.domain.Formatters.formatDayShortMonth(date),
                    fullTitle = com.example.domain.Formatters.formatDateHeader(date, today),
                    startDate = date,
                    endDate = date,
                    metrics = TaxiCalculations.calculatePeriodMetrics(dayEntries),
                    entries = dayEntries,
                    isCurrent = date == today
                )
            }
        } else {
            TaxiCalculations.buildComparisonBuckets(
                entries = entries,
                granularity = granularity,
                anchorDate = selection.anchorDate,
                today = today,
                firstDayOfWeek = appSettings.firstDayOfWeek,
                zoneId = zone
            )
        }

        val selectedIndex = if (customRange != null) {
            -1
        } else if (selection.selectedBucketId != null) {
            buckets.indexOfFirst { it.id == selection.selectedBucketId }.takeIf { it >= 0 }
                ?: (buckets.lastIndex.coerceAtLeast(0))
        } else {
            buckets.indexOfFirst { it.isCurrent }.takeIf { it >= 0 } ?: (buckets.lastIndex.coerceAtLeast(0))
        }

        val selectedBucket = buckets.getOrNull(selectedIndex)

        val activeTitle: String
        val activeMetrics: PeriodMetrics
        val revenueDelta: Double?
        val hourlyDelta: Double?
        val prevLabel: String

        if (customRange != null) {
            val (rStart, rEnd) = customRange
            val rangeEntries = entries.filter {
                val d = TaxiCalculations.entryLocalDate(it.endAt, zone)
                !d.isBefore(rStart) && !d.isAfter(rEnd)
            }
            activeMetrics = TaxiCalculations.calculatePeriodMetrics(rangeEntries)
            activeTitle = "${com.example.domain.Formatters.formatDayShortMonth(rStart)} – ${com.example.domain.Formatters.formatDayShortMonth(rEnd)}"

            val spanDays = java.time.temporal.ChronoUnit.DAYS.between(rStart, rEnd) + 1
            val prevEnd = rStart.minusDays(1)
            val prevStart = prevEnd.minusDays(spanDays - 1)
            val prevEntries = entries.filter {
                val d = TaxiCalculations.entryLocalDate(it.endAt, zone)
                !d.isBefore(prevStart) && !d.isAfter(prevEnd)
            }
            val prevMetrics = TaxiCalculations.calculatePeriodMetrics(prevEntries)

            revenueDelta = TaxiCalculations.calculateDeltaPercent(activeMetrics.revenueKopecks, prevMetrics.revenueKopecks)
            hourlyDelta = if (activeMetrics.grossPerHourKopecks != null && prevMetrics.grossPerHourKopecks != null) {
                TaxiCalculations.calculateDeltaPercent(activeMetrics.grossPerHourKopecks, prevMetrics.grossPerHourKopecks)
            } else {
                null
            }
            prevLabel = "к прошлому периоду"
        } else {
            val prevBucket = if (selectedIndex > 0) buckets.getOrNull(selectedIndex - 1) else null
            activeTitle = selectedBucket?.fullTitle ?: "Сегодня"
            activeMetrics = selectedBucket?.metrics ?: PeriodMetrics()
            revenueDelta = if (selectedBucket != null && prevBucket != null) {
                TaxiCalculations.calculateDeltaPercent(
                    selectedBucket.metrics.revenueKopecks,
                    prevBucket.metrics.revenueKopecks
                )
            } else {
                null
            }
            hourlyDelta = if (selectedBucket?.metrics?.grossPerHourKopecks != null &&
                prevBucket?.metrics?.grossPerHourKopecks != null
            ) {
                TaxiCalculations.calculateDeltaPercent(
                    selectedBucket.metrics.grossPerHourKopecks,
                    prevBucket.metrics.grossPerHourKopecks
                )
            } else {
                null
            }
            prevLabel = when (granularity) {
                AnalyticsGranularity.DAY -> "к прошлому дню"
                AnalyticsGranularity.WEEK -> "к прошлой неделе"
                AnalyticsGranularity.MONTH -> "к прошлому месяцу"
            }
        }

        val heatmapCells = TaxiCalculations.buildHourlyHeatmap(entries, zone)
        val weekdayStats = TaxiCalculations.buildWeekdayStats(entries, zone, appSettings.firstDayOfWeek)
        val bestStartHours = TaxiCalculations.buildBestStartHours(heatmapCells, topN = 3)
        val monthForecast = TaxiCalculations.calculateMonthForecast(entries, today, zone)

        return AnalyticsUiState(
            granularity = granularity,
            customRange = customRange,
            activePeriodTitle = activeTitle,
            activeMetrics = activeMetrics,
            buckets = buckets,
            selectedBucketIndex = selectedIndex,
            selectedBucket = selectedBucket,
            revenueDeltaPercent = revenueDelta,
            hourlyDeltaPercent = hourlyDelta,
            previousPeriodLabel = prevLabel,
            heatmapCells = heatmapCells,
            weekdayStats = weekdayStats,
            bestStartHours = bestStartHours,
            monthForecast = monthForecast,
            firstDayOfWeek = appSettings.firstDayOfWeek
        )
    }
}
