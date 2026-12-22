package com.example.domain

import java.time.DayOfWeek
import java.time.LocalDate

data class ExtraExpenseData(
    val id: Long = 0L,
    val entryId: Long = 0L,
    val title: String,
    val amountKopecks: Long
)

data class WorkEntryData(
    val id: Long = 0L,
    val endAt: Long,
    val durationMin: Int,
    val startAt: Long,
    val incomeKopecks: Long,
    val tipsKopecks: Long = 0L,
    val mileageKm: Double,
    val orders: Int? = null,
    val fuelPriceSnapshot: Double,
    val fuelConsumptionSnapshot: Double,
    val fuelCostKopecks: Long,
    val note: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val extraExpenses: List<ExtraExpenseData> = emptyList()
) {
    val revenueKopecks: Long get() = incomeKopecks + tipsKopecks
    val extraExpensesTotalKopecks: Long get() = extraExpenses.sumOf { it.amountKopecks }
    val totalExpensesKopecks: Long get() = fuelCostKopecks + extraExpensesTotalKopecks
    val netIncomeKopecks: Long get() = revenueKopecks - totalExpensesKopecks
}

enum class GoalPeriod(val titleRu: String) {
    DAY("На день"),
    WEEK("На неделю"),
    MONTH("На месяц")
}

enum class GoalBasis(val titleRu: String) {
    GROSS("Выручка"),
    NET("Чистый доход")
}

data class GoalConfig(
    val period: GoalPeriod,
    val enabled: Boolean = false,
    val amountKopecks: Long = 0L,
    val basis: GoalBasis = GoalBasis.NET
)

enum class ThemeMode(val titleRu: String) {
    AUTO_TIME("Авто по времени"),
    SYSTEM("Как в телефоне"),
    LIGHT("Светлая"),
    DARK("Тёмная")
}

data class FuelSettingHistoryItem(
    val id: Long = 0L,
    val changedAt: Long,
    val fuelPrice: Double,
    val fuelConsumption: Double
)

data class AppSettings(
    val fuelPrice: Double = 60.0,
    val fuelConsumption: Double = 9.5,
    val autoFuelCalculationEnabled: Boolean = true,
    val dailyMandatoryPaymentEnabled: Boolean = false,
    val dailyMandatoryPaymentKopecks: Long = 0L,
    val dailyMandatoryPaymentTitle: String = "Аренда",
    val dailyMandatoryPaymentStartEpochDay: Long? = null,
    val isOnboardingCompleted: Boolean = false,
    val linkedDbUri: String? = null,
    val linkedDbDisplayName: String? = null,
    val lastDbSyncAt: Long? = null,
    val themeMode: ThemeMode = ThemeMode.AUTO_TIME,
    val nightStartMinuteOfDay: Int = 16 * 60, // 16:00
    val nightEndMinuteOfDay: Int = 7 * 60,    // 07:00
    val firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    val dayGoal: GoalConfig = GoalConfig(GoalPeriod.DAY, enabled = false, amountKopecks = 5000_00L, basis = GoalBasis.NET),
    val weekGoal: GoalConfig = GoalConfig(GoalPeriod.WEEK, enabled = false, amountKopecks = 30000_00L, basis = GoalBasis.NET),
    val monthGoal: GoalConfig = GoalConfig(GoalPeriod.MONTH, enabled = false, amountKopecks = 120000_00L, basis = GoalBasis.NET)
) {
    fun goalFor(period: GoalPeriod): GoalConfig = when (period) {
        GoalPeriod.DAY -> dayGoal
        GoalPeriod.WEEK -> weekGoal
        GoalPeriod.MONTH -> monthGoal
    }

    fun activeGoals(): List<GoalConfig> = listOf(dayGoal, weekGoal, monthGoal).filter { it.enabled && it.amountKopecks > 0L }

    val effectiveMandatoryPaymentTitle: String
        get() = dailyMandatoryPaymentTitle.trim().ifEmpty { "Обязательный платёж" }
}

enum class AnalyticsGranularity(val titleRu: String) {
    DAY("По дням"),
    WEEK("По неделям"),
    MONTH("По месяцам")
}

data class PeriodMetrics(
    val entryCount: Int = 0,
    val incomeKopecks: Long = 0L,
    val tipsKopecks: Long = 0L,
    val revenueKopecks: Long = 0L,
    val fuelCostKopecks: Long = 0L,
    val mandatoryPaymentKopecks: Long = 0L,
    val mandatoryPaymentDays: Int = 0,
    val mandatoryPaymentTitle: String = "Аренда",
    val extraExpensesKopecks: Long = 0L,
    val totalExpensesKopecks: Long = 0L,
    val netIncomeKopecks: Long = 0L,
    val durationMin: Int = 0,
    val mileageKm: Double = 0.0,
    val grossPerHourKopecks: Long? = null,
    val netPerHourKopecks: Long? = null,
    val grossPerKmKopecks: Long? = null,
    val tipsSharePercent: Double? = null,
    val ordersTotal: Int? = null,
    val avgCheckKopecks: Long? = null,
    val extraExpensesByTitle: List<Pair<String, Long>> = emptyList()
)

data class PeriodBarBucket(
    val id: String,
    val label: String,
    val fullTitle: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val metrics: PeriodMetrics,
    val entries: List<WorkEntryData>,
    val isCurrent: Boolean = false
)

data class HeatmapCell(
    val dayOfWeek: DayOfWeek,
    val hourOfDay: Int,
    val distributedRevenueKopecks: Long,
    val distributedMinutes: Double,
    val revenuePerHourKopecks: Long?,
    val isUnreliable: Boolean
)

data class WeekdayStat(
    val dayOfWeek: DayOfWeek,
    val avgDailyRevenueKopecks: Long,
    val workingDaysCount: Int,
    val isBest: Boolean = false
)

data class BestStartHour(
    val startHour: Int,
    val endHour: Int,
    val revenuePerHourKopecks: Long,
    val totalMinutes: Double
)

data class MonthForecast(
    val hasEnoughData: Boolean,
    val workingDaysSoFar: Int,
    val expectedWorkingDays: Double,
    val avgNetPerWorkingDayKopecks: Long,
    val projectedMonthNetKopecks: Long
)

data class GoalProgress(
    val goal: GoalConfig,
    val currentKopecks: Long,
    val remainingKopecks: Long,
    val progressFraction: Float,
    val percentInt: Int,
    val estimatedHoursLeft: Double?
)

/**
 * Пропорциональная часть смены, приходящаяся на конкретную календарную дату.
 * Для обычной смены внутри одного дня — это одна запись без дробления.
 * Для смены через полночь (например, 14:00 вчера – 02:00 сегодня) — 2 части (10 ч вчера и 2 ч сегодня).
 */
data class DailyWorkSlice(
    val date: LocalDate,
    val originalEntryId: Long,
    val isSplitAcrossDays: Boolean,
    val originalDurationMin: Int,
    val entry: WorkEntryData
)

data class OnboardingSetupConfig(
    val autoFuelCalculationEnabled: Boolean,
    val fuelPrice: Double? = null,
    val fuelConsumption: Double? = null,
    val dailyMandatoryPaymentEnabled: Boolean = false,
    val dailyMandatoryPaymentKopecks: Long = 0L,
    val dailyMandatoryPaymentTitle: String = "Аренда",
    val dailyMandatoryPaymentStartEpochDay: Long? = null
)


