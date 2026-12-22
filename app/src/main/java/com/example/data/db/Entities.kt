package com.example.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.domain.AppSettings
import com.example.domain.ExtraExpenseData
import com.example.domain.FuelSettingHistoryItem
import com.example.domain.GoalBasis
import com.example.domain.GoalConfig
import com.example.domain.GoalPeriod
import com.example.domain.ThemeMode
import com.example.domain.WorkEntryData
import java.time.DayOfWeek

@Entity(
    tableName = "work_entries",
    indices = [Index(value = ["endAt"]), Index(value = ["startAt"])]
)
data class WorkEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val endAt: Long,
    val durationMin: Int,
    val startAt: Long,
    val incomeKopecks: Long,
    val tipsKopecks: Long,
    val mileageKm: Double,
    val orders: Int?,
    val fuelPriceSnapshot: Double,
    val fuelConsumptionSnapshot: Double,
    val fuelCostKopecks: Long,
    val note: String?,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "extra_expenses",
    foreignKeys = [
        ForeignKey(
            entity = WorkEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["entryId"]), Index(value = ["title"])]
)
data class ExtraExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val entryId: Long,
    val title: String,
    val amountKopecks: Long
)

@Entity(
    tableName = "fuel_history",
    indices = [Index(value = ["changedAt"])]
)
data class FuelHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val changedAt: Long,
    val fuelPrice: Double,
    val fuelConsumption: Double
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val fuelPrice: Double,
    val fuelConsumption: Double,
    val autoFuelCalculationEnabled: Boolean = true,
    val dailyMandatoryPaymentEnabled: Boolean = false,
    val dailyMandatoryPaymentKopecks: Long = 0L,
    val dailyMandatoryPaymentTitle: String = "Аренда",
    val dailyMandatoryPaymentStartEpochDay: Long? = null,
    val themeMode: String,
    val nightStartMinuteOfDay: Int,
    val nightEndMinuteOfDay: Int,
    val firstDayOfWeek: Int,
    val dayGoalEnabled: Boolean,
    val dayGoalAmountKopecks: Long,
    val dayGoalBasis: String,
    val weekGoalEnabled: Boolean,
    val weekGoalAmountKopecks: Long,
    val weekGoalBasis: String,
    val monthGoalEnabled: Boolean,
    val monthGoalAmountKopecks: Long,
    val monthGoalBasis: String
)

data class WorkEntryWithExpenses(
    @Embedded val entry: WorkEntryEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "entryId"
    )
    val expenses: List<ExtraExpenseEntity>
) {
    fun toDomain(): WorkEntryData = WorkEntryData(
        id = entry.id,
        endAt = entry.endAt,
        durationMin = entry.durationMin,
        startAt = entry.startAt,
        incomeKopecks = entry.incomeKopecks,
        tipsKopecks = entry.tipsKopecks,
        mileageKm = entry.mileageKm,
        orders = entry.orders,
        fuelPriceSnapshot = entry.fuelPriceSnapshot,
        fuelConsumptionSnapshot = entry.fuelConsumptionSnapshot,
        fuelCostKopecks = entry.fuelCostKopecks,
        note = entry.note,
        createdAt = entry.createdAt,
        updatedAt = entry.updatedAt,
        extraExpenses = expenses.map { it.toDomain() }
    )
}

fun ExtraExpenseEntity.toDomain(): ExtraExpenseData = ExtraExpenseData(
    id = id,
    entryId = entryId,
    title = title,
    amountKopecks = amountKopecks
)

fun FuelHistoryEntity.toDomain(): FuelSettingHistoryItem = FuelSettingHistoryItem(
    id = id,
    changedAt = changedAt,
    fuelPrice = fuelPrice,
    fuelConsumption = fuelConsumption
)

fun WorkEntryData.toEntity(): WorkEntryEntity = WorkEntryEntity(
    id = id,
    endAt = endAt,
    durationMin = durationMin,
    startAt = startAt,
    incomeKopecks = incomeKopecks,
    tipsKopecks = tipsKopecks,
    mileageKm = mileageKm,
    orders = orders,
    fuelPriceSnapshot = fuelPriceSnapshot,
    fuelConsumptionSnapshot = fuelConsumptionSnapshot,
    fuelCostKopecks = fuelCostKopecks,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun AppSettings.toEntity(): AppSettingsEntity = AppSettingsEntity(
    id = 1,
    fuelPrice = fuelPrice,
    fuelConsumption = fuelConsumption,
    autoFuelCalculationEnabled = autoFuelCalculationEnabled,
    dailyMandatoryPaymentEnabled = dailyMandatoryPaymentEnabled,
    dailyMandatoryPaymentKopecks = dailyMandatoryPaymentKopecks,
    dailyMandatoryPaymentTitle = dailyMandatoryPaymentTitle,
    dailyMandatoryPaymentStartEpochDay = dailyMandatoryPaymentStartEpochDay,
    themeMode = themeMode.name,
    nightStartMinuteOfDay = nightStartMinuteOfDay,
    nightEndMinuteOfDay = nightEndMinuteOfDay,
    firstDayOfWeek = firstDayOfWeek.value,
    dayGoalEnabled = dayGoal.enabled,
    dayGoalAmountKopecks = dayGoal.amountKopecks,
    dayGoalBasis = dayGoal.basis.name,
    weekGoalEnabled = weekGoal.enabled,
    weekGoalAmountKopecks = weekGoal.amountKopecks,
    weekGoalBasis = weekGoal.basis.name,
    monthGoalEnabled = monthGoal.enabled,
    monthGoalAmountKopecks = monthGoal.amountKopecks,
    monthGoalBasis = monthGoal.basis.name
)

fun AppSettingsEntity.toDomain(): AppSettings {
    val defaults = AppSettings()
    return AppSettings(
        fuelPrice = fuelPrice,
        fuelConsumption = fuelConsumption,
        autoFuelCalculationEnabled = autoFuelCalculationEnabled,
        dailyMandatoryPaymentEnabled = dailyMandatoryPaymentEnabled,
        dailyMandatoryPaymentKopecks = dailyMandatoryPaymentKopecks.coerceAtLeast(0L),
        dailyMandatoryPaymentTitle = dailyMandatoryPaymentTitle.ifBlank { defaults.dailyMandatoryPaymentTitle },
        dailyMandatoryPaymentStartEpochDay = dailyMandatoryPaymentStartEpochDay,
        isOnboardingCompleted = true,
        themeMode = runCatching { ThemeMode.valueOf(themeMode) }.getOrNull() ?: defaults.themeMode,
        nightStartMinuteOfDay = nightStartMinuteOfDay.coerceIn(0, 1439),
        nightEndMinuteOfDay = nightEndMinuteOfDay.coerceIn(0, 1439),
        firstDayOfWeek = runCatching { DayOfWeek.of(firstDayOfWeek) }.getOrNull() ?: defaults.firstDayOfWeek,
        dayGoal = GoalConfig(
            period = GoalPeriod.DAY,
            enabled = dayGoalEnabled,
            amountKopecks = dayGoalAmountKopecks.coerceAtLeast(0L),
            basis = runCatching { GoalBasis.valueOf(dayGoalBasis) }.getOrNull() ?: defaults.dayGoal.basis
        ),
        weekGoal = GoalConfig(
            period = GoalPeriod.WEEK,
            enabled = weekGoalEnabled,
            amountKopecks = weekGoalAmountKopecks.coerceAtLeast(0L),
            basis = runCatching { GoalBasis.valueOf(weekGoalBasis) }.getOrNull() ?: defaults.weekGoal.basis
        ),
        monthGoal = GoalConfig(
            period = GoalPeriod.MONTH,
            enabled = monthGoalEnabled,
            amountKopecks = monthGoalAmountKopecks.coerceAtLeast(0L),
            basis = runCatching { GoalBasis.valueOf(monthGoalBasis) }.getOrNull() ?: defaults.monthGoal.basis
        )
    )
}

