package com.example.data

import androidx.room.withTransaction
import com.example.data.backup.BackupSerializer
import com.example.data.db.ExtraExpenseEntity
import com.example.data.db.FuelHistoryEntity
import com.example.data.db.TaxiDatabase
import com.example.data.db.toDomain
import com.example.data.db.toEntity
import com.example.data.prefs.SettingsDataStore
import com.example.domain.AppSettings
import com.example.domain.FuelSettingHistoryItem
import com.example.domain.GoalConfig
import com.example.domain.ThemeMode
import com.example.domain.WorkEntryData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek

class TaxiRepository(
    private val database: TaxiDatabase,
    private val settingsDataStore: SettingsDataStore
) {
    private val dao = database.taxiDao()

    val entriesFlow: Flow<List<WorkEntryData>> = dao.observeAllEntriesWithExpenses()
        .map { list -> list.map { it.toDomain() } }

    val settingsFlow: Flow<AppSettings> = settingsDataStore.settingsFlow

    val recentExpenseTitlesFlow: Flow<List<String>> = dao.observeRecentExpenseTitles()

    val fuelHistoryFlow: Flow<List<FuelSettingHistoryItem>> = dao.observeFuelHistory()
        .map { list -> list.map { it.toDomain() } }

    suspend fun getEntryById(id: Long): WorkEntryData? {
        return dao.getEntryWithExpensesById(id)?.toDomain()
    }

    suspend fun saveEntry(entry: WorkEntryData): Result<Long> = runCatching {
        val expenseEntities = entry.extraExpenses
            .filter { it.amountKopecks > 0L || it.title.isNotBlank() }
            .map {
                ExtraExpenseEntity(
                    id = 0L,
                    entryId = entry.id,
                    title = it.title.trim().ifEmpty { "Прочее" },
                    amountKopecks = it.amountKopecks
                )
            }
        dao.upsertEntryWithExpenses(entry.toEntity(), expenseEntities)
    }

    suspend fun deleteEntry(entryId: Long): Result<Unit> = runCatching {
        dao.deleteEntryById(entryId)
    }

    suspend fun updateFuelSettings(price: Double, consumption: Double): Result<Unit> = runCatching {
        val current = settingsDataStore.getSettingsOnce()
        val changed = current.fuelPrice != price || current.fuelConsumption != consumption
        settingsDataStore.updateFuelSettings(price, consumption)
        if (changed) {
            dao.insertFuelHistory(
                FuelHistoryEntity(
                    changedAt = System.currentTimeMillis(),
                    fuelPrice = price,
                    fuelConsumption = consumption
                )
            )
        }
    }

    suspend fun completeOnboardingFuel(price: Double, consumption: Double): Result<Unit> = runCatching {
        settingsDataStore.completeOnboardingFuel(price, consumption)
        dao.insertFuelHistory(
            FuelHistoryEntity(
                changedAt = System.currentTimeMillis(),
                fuelPrice = price,
                fuelConsumption = consumption
            )
        )
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        settingsDataStore.updateThemeMode(mode)
    }

    suspend fun updateNightSchedule(startMinuteOfDay: Int, endMinuteOfDay: Int) {
        settingsDataStore.updateNightSchedule(startMinuteOfDay, endMinuteOfDay)
    }

    suspend fun updateFirstDayOfWeek(dayOfWeek: DayOfWeek) {
        settingsDataStore.updateFirstDayOfWeek(dayOfWeek)
    }

    suspend fun updateGoal(goal: GoalConfig) {
        settingsDataStore.updateGoal(goal)
    }

    suspend fun exportBackupJson(appVersion: String): Result<String> = runCatching {
        val settings = settingsDataStore.getSettingsOnce()
        val entries = dao.getAllEntriesWithExpensesOnce().map { it.toDomain() }
        val fuelHistory = dao.getAllFuelHistoryOnce().map { it.toDomain() }
        BackupSerializer.encode(
            settings = settings,
            entries = entries,
            fuelHistory = fuelHistory,
            appVersion = appVersion
        )
    }

    suspend fun importBackupJson(json: String): Result<Int> {
        val parsed = BackupSerializer.decodeAndValidate(json).getOrElse { error ->
            return Result.failure(error)
        }

        return runCatching {
            database.withTransaction {
                dao.clearAllExpenses()
                dao.clearAllEntries()
                dao.clearAllFuelHistory()

                for (entry in parsed.entries) {
                    val insertedId = dao.insertEntry(entry.toEntity().copy(id = 0L))
                    if (entry.extraExpenses.isNotEmpty()) {
                        dao.insertExpenses(
                            entry.extraExpenses.map { exp ->
                                ExtraExpenseEntity(
                                    id = 0L,
                                    entryId = insertedId,
                                    title = exp.title,
                                    amountKopecks = exp.amountKopecks
                                )
                            }
                        )
                    }
                }

                if (parsed.fuelHistory.isNotEmpty()) {
                    dao.insertFuelHistoryAll(
                        parsed.fuelHistory.map { h ->
                            FuelHistoryEntity(
                                id = 0L,
                                changedAt = h.changedAt,
                                fuelPrice = h.fuelPrice,
                                fuelConsumption = h.fuelConsumption
                            )
                        }
                    )
                }
            }
            settingsDataStore.replaceAllSettings(parsed.settings)
            parsed.entries.size
        }
    }
}
