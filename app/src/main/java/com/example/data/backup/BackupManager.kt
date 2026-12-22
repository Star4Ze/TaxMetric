package com.example.data.backup

import com.example.domain.AppSettings
import com.example.domain.ExtraExpenseData
import com.example.domain.FuelSettingHistoryItem
import com.example.domain.GoalBasis
import com.example.domain.GoalConfig
import com.example.domain.GoalPeriod
import com.example.domain.TaxiCalculations
import com.example.domain.ThemeMode
import com.example.domain.WorkEntryData
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.time.DayOfWeek

@JsonClass(generateAdapter = true)
data class BackupDocument(
    val schemaVersion: Int,
    val exportedAt: Long,
    val appVersion: String,
    val settings: BackupSettings,
    val entries: List<BackupEntry>,
    val fuelHistory: List<BackupFuelHistory> = emptyList()
)

@JsonClass(generateAdapter = true)
data class BackupSettings(
    val fuelPrice: Double,
    val fuelConsumption: Double,
    val themeMode: String,
    val nightStartMinuteOfDay: Int,
    val nightEndMinuteOfDay: Int,
    val firstDayOfWeek: Int,
    val goals: List<BackupGoal>,
    val autoFuelCalculationEnabled: Boolean = true,
    val dailyMandatoryPaymentEnabled: Boolean = false,
    val dailyMandatoryPaymentKopecks: Long = 0L,
    val dailyMandatoryPaymentTitle: String = "Аренда",
    val dailyMandatoryPaymentStartEpochDay: Long? = null
)

@JsonClass(generateAdapter = true)
data class BackupGoal(
    val period: String,
    val enabled: Boolean,
    val amountKopecks: Long,
    val basis: String
)

@JsonClass(generateAdapter = true)
data class BackupEntry(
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
    val updatedAt: Long,
    val extraExpenses: List<BackupExtraExpense>
)

@JsonClass(generateAdapter = true)
data class BackupExtraExpense(
    val title: String,
    val amountKopecks: Long
)

@JsonClass(generateAdapter = true)
data class BackupFuelHistory(
    val changedAt: Long,
    val fuelPrice: Double,
    val fuelConsumption: Double
)

data class ParsedBackup(
    val settings: AppSettings,
    val entries: List<WorkEntryData>,
    val fuelHistory: List<FuelSettingHistoryItem>
)

object BackupSerializer {
    const val CURRENT_SCHEMA_VERSION = 1

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(BackupDocument::class.java).indent("  ")

    fun encode(
        settings: AppSettings,
        entries: List<WorkEntryData>,
        fuelHistory: List<FuelSettingHistoryItem>,
        appVersion: String,
        exportedAt: Long = System.currentTimeMillis()
    ): String {
        val doc = BackupDocument(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            exportedAt = exportedAt,
            appVersion = appVersion,
            settings = BackupSettings(
                fuelPrice = settings.fuelPrice,
                fuelConsumption = settings.fuelConsumption,
                themeMode = settings.themeMode.name,
                nightStartMinuteOfDay = settings.nightStartMinuteOfDay,
                nightEndMinuteOfDay = settings.nightEndMinuteOfDay,
                firstDayOfWeek = settings.firstDayOfWeek.value,
                goals = listOf(settings.dayGoal, settings.weekGoal, settings.monthGoal).map {
                    BackupGoal(
                        period = it.period.name,
                        enabled = it.enabled,
                        amountKopecks = it.amountKopecks,
                        basis = it.basis.name
                    )
                },
                autoFuelCalculationEnabled = settings.autoFuelCalculationEnabled,
                dailyMandatoryPaymentEnabled = settings.dailyMandatoryPaymentEnabled,
                dailyMandatoryPaymentKopecks = settings.dailyMandatoryPaymentKopecks,
                dailyMandatoryPaymentTitle = settings.dailyMandatoryPaymentTitle,
                dailyMandatoryPaymentStartEpochDay = settings.dailyMandatoryPaymentStartEpochDay
            ),
            entries = entries.map { e ->
                BackupEntry(
                    endAt = e.endAt,
                    durationMin = e.durationMin,
                    startAt = e.startAt,
                    incomeKopecks = e.incomeKopecks,
                    tipsKopecks = e.tipsKopecks,
                    mileageKm = e.mileageKm,
                    orders = e.orders,
                    fuelPriceSnapshot = e.fuelPriceSnapshot,
                    fuelConsumptionSnapshot = e.fuelConsumptionSnapshot,
                    fuelCostKopecks = e.fuelCostKopecks,
                    note = e.note,
                    createdAt = e.createdAt,
                    updatedAt = e.updatedAt,
                    extraExpenses = e.extraExpenses.map { exp ->
                        BackupExtraExpense(title = exp.title, amountKopecks = exp.amountKopecks)
                    }
                )
            },
            fuelHistory = fuelHistory.map { h ->
                BackupFuelHistory(
                    changedAt = h.changedAt,
                    fuelPrice = h.fuelPrice,
                    fuelConsumption = h.fuelConsumption
                )
            }
        )
        return adapter.toJson(doc)
    }

    /**
     * Парсит и строго проверяет целостность файла резервной копии.
     * Возвращает Result.failure с понятным сообщением при любой ошибке структуры.
     */
    fun decodeAndValidate(json: String): Result<ParsedBackup> {
        if (json.isBlank()) {
            return Result.failure(IllegalArgumentException("Файл резервной копии пустой."))
        }
        val doc = try {
            adapter.fromJson(json)
        } catch (e: Exception) {
            return Result.failure(
                IllegalArgumentException("Неверный формат JSON: файл повреждён или не является копией приложения.")
            )
        } ?: return Result.failure(IllegalArgumentException("Не удалось прочитать структуру резервной копии."))

        if (doc.schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
            return Result.failure(
                IllegalArgumentException(
                    "Неподдерживаемая версия схемы файла (${doc.schemaVersion}). Обновите приложение."
                )
            )
        }

        val bs = doc.settings
        if (bs.fuelPrice < 0.0 || bs.fuelPrice.isNaN() || bs.fuelConsumption < 0.0 || bs.fuelConsumption.isNaN()) {
            return Result.failure(IllegalArgumentException("Некорректные значения настроек топлива в файле."))
        }
        val themeMode = runCatching { ThemeMode.valueOf(bs.themeMode) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Неизвестный режим темы: ${bs.themeMode}."))

        val firstDay = runCatching { DayOfWeek.of(bs.firstDayOfWeek) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Некорректный первый день недели: ${bs.firstDayOfWeek}."))

        if (bs.nightStartMinuteOfDay !in 0..1439 || bs.nightEndMinuteOfDay !in 0..1439) {
            return Result.failure(IllegalArgumentException("Некорректное расписание ночной темы."))
        }

        val defaults = AppSettings()
        val goalMap = mutableMapOf<GoalPeriod, GoalConfig>()
        for (bg in bs.goals) {
            val period = runCatching { GoalPeriod.valueOf(bg.period) }.getOrNull()
                ?: return Result.failure(IllegalArgumentException("Неизвестный период цели: ${bg.period}."))
            val basis = runCatching { GoalBasis.valueOf(bg.basis) }.getOrNull()
                ?: return Result.failure(IllegalArgumentException("Неизвестная база цели: ${bg.basis}."))
            if (bg.amountKopecks < 0L) {
                return Result.failure(IllegalArgumentException("Отрицательная сумма цели в файле."))
            }
            goalMap[period] = GoalConfig(
                period = period,
                enabled = bg.enabled,
                amountKopecks = bg.amountKopecks,
                basis = basis
            )
        }

        val settings = AppSettings(
            fuelPrice = bs.fuelPrice,
            fuelConsumption = bs.fuelConsumption,
            autoFuelCalculationEnabled = bs.autoFuelCalculationEnabled,
            dailyMandatoryPaymentEnabled = bs.dailyMandatoryPaymentEnabled,
            dailyMandatoryPaymentKopecks = bs.dailyMandatoryPaymentKopecks.coerceAtLeast(0L),
            dailyMandatoryPaymentTitle = bs.dailyMandatoryPaymentTitle.ifBlank { defaults.dailyMandatoryPaymentTitle },
            dailyMandatoryPaymentStartEpochDay = bs.dailyMandatoryPaymentStartEpochDay,
            themeMode = themeMode,
            nightStartMinuteOfDay = bs.nightStartMinuteOfDay,
            nightEndMinuteOfDay = bs.nightEndMinuteOfDay,
            firstDayOfWeek = firstDay,
            dayGoal = goalMap[GoalPeriod.DAY] ?: defaults.dayGoal,
            weekGoal = goalMap[GoalPeriod.WEEK] ?: defaults.weekGoal,
            monthGoal = goalMap[GoalPeriod.MONTH] ?: defaults.monthGoal
        )

        val entries = ArrayList<WorkEntryData>(doc.entries.size)
        for ((index, be) in doc.entries.withIndex()) {
            if (be.durationMin !in TaxiCalculations.MIN_DURATION_MIN..TaxiCalculations.MAX_DURATION_MIN) {
                return Result.failure(
                    IllegalArgumentException("Некорректная длительность в записи #${index + 1}.")
                )
            }
            if (be.incomeKopecks < 0L || be.tipsKopecks < 0L || be.fuelCostKopecks < 0L) {
                return Result.failure(
                    IllegalArgumentException("Отрицательные суммы в записи #${index + 1}.")
                )
            }
            if (be.mileageKm < 0.0 || be.mileageKm.isNaN() ||
                be.fuelPriceSnapshot < 0.0 || be.fuelConsumptionSnapshot < 0.0
            ) {
                return Result.failure(
                    IllegalArgumentException("Некорректные пробег или параметры топлива в записи #${index + 1}.")
                )
            }
            if (be.orders != null && be.orders < 0) {
                return Result.failure(
                    IllegalArgumentException("Отрицательное число заказов в записи #${index + 1}.")
                )
            }
            val validatedExpenses = be.extraExpenses.map { exp ->
                if (exp.amountKopecks < 0L) {
                    return Result.failure(
                        IllegalArgumentException("Отрицательный доп. расход в записи #${index + 1}.")
                    )
                }
                ExtraExpenseData(
                    title = exp.title.trim().ifEmpty { "Прочее" },
                    amountKopecks = exp.amountKopecks
                )
            }
            entries.add(
                WorkEntryData(
                    id = 0L,
                    endAt = be.endAt,
                    durationMin = be.durationMin,
                    startAt = TaxiCalculations.calculateStartAt(be.endAt, be.durationMin),
                    incomeKopecks = be.incomeKopecks,
                    tipsKopecks = be.tipsKopecks,
                    mileageKm = be.mileageKm,
                    orders = be.orders,
                    fuelPriceSnapshot = be.fuelPriceSnapshot,
                    fuelConsumptionSnapshot = be.fuelConsumptionSnapshot,
                    fuelCostKopecks = be.fuelCostKopecks,
                    note = be.note,
                    createdAt = be.createdAt,
                    updatedAt = be.updatedAt,
                    extraExpenses = validatedExpenses
                )
            )
        }

        val history = doc.fuelHistory.map { h ->
            if (h.fuelPrice < 0.0 || h.fuelConsumption < 0.0) {
                return Result.failure(IllegalArgumentException("Некорректная история цен топлива в файле."))
            }
            FuelSettingHistoryItem(
                changedAt = h.changedAt,
                fuelPrice = h.fuelPrice,
                fuelConsumption = h.fuelConsumption
            )
        }

        return Result.success(ParsedBackup(settings = settings, entries = entries, fuelHistory = history))
    }
}
