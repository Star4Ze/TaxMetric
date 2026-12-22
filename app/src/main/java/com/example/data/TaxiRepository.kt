package com.example.data

import android.net.Uri
import androidx.room.withTransaction
import com.example.data.backup.BackupSerializer
import com.example.data.backup.ParsedBackup
import com.example.data.db.ExternalDatabaseFileManager
import com.example.data.db.ExtraExpenseEntity
import com.example.data.db.FuelHistoryEntity
import com.example.data.db.TaxiDatabase
import com.example.data.db.toDomain
import com.example.data.db.toEntity
import com.example.data.prefs.SettingsDataStore
import com.example.domain.AppSettings
import com.example.domain.FuelSettingHistoryItem
import com.example.domain.GoalConfig
import com.example.domain.OnboardingSetupConfig
import com.example.domain.ThemeMode
import com.example.domain.WorkEntryData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek

class TaxiRepository(
    private val database: TaxiDatabase,
    private val settingsDataStore: SettingsDataStore,
    private val externalDbManager: ExternalDatabaseFileManager
) {
    private val dao = database.taxiDao()

    private val _dbSyncError = MutableStateFlow<String?>(null)
    val dbSyncError: StateFlow<String?> = _dbSyncError.asStateFlow()

    val entriesFlow: Flow<List<WorkEntryData>> = dao.observeAllEntriesWithExpenses()
        .map { list -> list.map { it.toDomain() } }

    val settingsFlow: Flow<AppSettings> = settingsDataStore.settingsFlow

    val recentExpenseTitlesFlow: Flow<List<String>> = dao.observeRecentExpenseTitles()

    val fuelHistoryFlow: Flow<List<FuelSettingHistoryItem>> = dao.observeFuelHistory()
        .map { list -> list.map { it.toDomain() } }

    suspend fun getEntryById(id: Long): WorkEntryData? {
        return dao.getEntryWithExpensesById(id)?.toDomain()
    }

    private suspend fun mirrorSettingsToRoomAndSync() {
        val current = settingsDataStore.getSettingsOnce()
        dao.upsertAppSettings(current.toEntity())
        syncToLinkedDatabaseIfConfigured(current.linkedDbUri)
    }

    private suspend fun syncToLinkedDatabaseIfConfigured(uriOverride: String? = null): Result<Unit> {
        val uriStr = uriOverride ?: settingsDataStore.getSettingsOnce().linkedDbUri
        if (uriStr.isNullOrBlank()) return Result.success(Unit)
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return Result.success(Unit)
        val writeResult = externalDbManager.writeLocalDatabaseToUri(uri)
        return writeResult.fold(
            onSuccess = { syncedAt ->
                _dbSyncError.value = null
                settingsDataStore.updateLastDbSyncAt(syncedAt)
                Result.success(Unit)
            },
            onFailure = { err ->
                _dbSyncError.value = err.localizedMessage ?: "Не удалось синхронизировать файл базы данных"
                Result.failure(err)
            }
        )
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
        val id = dao.upsertEntryWithExpenses(entry.toEntity(), expenseEntities)
        mirrorSettingsToRoomAndSync()
        id
    }

    suspend fun deleteEntry(entryId: Long): Result<Unit> = runCatching {
        dao.deleteEntryById(entryId)
        mirrorSettingsToRoomAndSync()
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
        mirrorSettingsToRoomAndSync()
    }

    suspend fun updateAutoFuelCalculationEnabled(enabled: Boolean): Result<Unit> = runCatching {
        settingsDataStore.updateAutoFuelCalculationEnabled(enabled)
        mirrorSettingsToRoomAndSync()
    }

    suspend fun updateDailyMandatoryPayment(
        enabled: Boolean,
        amountKopecks: Long,
        title: String,
        startEpochDay: Long?
    ): Result<Unit> = runCatching {
        settingsDataStore.updateDailyMandatoryPayment(enabled, amountKopecks, title, startEpochDay)
        mirrorSettingsToRoomAndSync()
    }

    /**
     * Первый запуск: сохранить выбранные режимы расчёта (топливо и ежедневный платёж),
     * создать и привязать новый файл базы данных (.db).
     */
    suspend fun createAndLinkDatabaseWithOnboarding(
        uri: Uri,
        config: OnboardingSetupConfig
    ): Result<String> = runCatching {
        externalDbManager.takePersistablePermission(uri)
        val displayName = externalDbManager.getDisplayName(uri)

        val current = settingsDataStore.getSettingsOnce()
        val fuelChanged = config.autoFuelCalculationEnabled &&
            config.fuelPrice != null &&
            config.fuelConsumption != null && (
                !current.isOnboardingCompleted ||
                    current.fuelPrice != config.fuelPrice ||
                    current.fuelConsumption != config.fuelConsumption
            )

        settingsDataStore.completeOnboardingSetup(config)
        if (fuelChanged && config.fuelPrice != null && config.fuelConsumption != null) {
            dao.insertFuelHistory(
                FuelHistoryEntity(
                    changedAt = System.currentTimeMillis(),
                    fuelPrice = config.fuelPrice,
                    fuelConsumption = config.fuelConsumption
                )
            )
        }

        val updatedSettings = settingsDataStore.getSettingsOnce()
        dao.upsertAppSettings(updatedSettings.toEntity())

        val syncedAt = externalDbManager.writeLocalDatabaseToUri(uri).getOrThrow()
        _dbSyncError.value = null
        settingsDataStore.updateLinkedDatabaseFile(
            uriString = uri.toString(),
            displayName = displayName,
            syncedAt = syncedAt
        )
        displayName
    }

    /**
     * Перенос данных из старой резервной копии JSON в новый привязанный файл базы данных (.db).
     */
    suspend fun createAndLinkDatabaseFromParsedBackup(
        uri: Uri,
        parsed: ParsedBackup
    ): Result<Pair<String, Int>> = runCatching {
        externalDbManager.takePersistablePermission(uri)
        val displayName = externalDbManager.getDisplayName(uri)

        applyParsedBackupLocally(parsed)

        val syncedAt = externalDbManager.writeLocalDatabaseToUri(uri).getOrThrow()
        _dbSyncError.value = null
        settingsDataStore.updateLinkedDatabaseFile(
            uriString = uri.toString(),
            displayName = displayName,
            syncedAt = syncedAt
        )
        displayName to parsed.entries.size
    }

    /**
     * Открыть и привязать существующий файл базы данных (.db) — например, после переустановки приложения.
     */
    suspend fun openAndLinkExistingDatabase(uri: Uri): Result<Pair<String, Int>> = runCatching {
        externalDbManager.takePersistablePermission(uri)
        val displayName = externalDbManager.getDisplayName(uri)

        val parsed = externalDbManager.readExternalDatabaseFromUri(uri).getOrThrow()
        applyParsedBackupLocally(parsed)

        // Ensure the linked file also has the up-to-date schema (e.g. app_settings table)
        val syncedAt = externalDbManager.writeLocalDatabaseToUri(uri)
            .getOrElse { System.currentTimeMillis() }
        _dbSyncError.value = null
        settingsDataStore.updateLinkedDatabaseFile(
            uriString = uri.toString(),
            displayName = displayName,
            syncedAt = syncedAt
        )
        displayName to parsed.entries.size
    }

    /**
     * Из настроек: создать новый файл .db на основе текущих данных и переключить автосохранение на него.
     */
    suspend fun createAndLinkNewDatabaseFromCurrentData(uri: Uri): Result<String> = runCatching {
        externalDbManager.takePersistablePermission(uri)
        val displayName = externalDbManager.getDisplayName(uri)

        val current = settingsDataStore.getSettingsOnce()
        dao.upsertAppSettings(current.toEntity())

        val syncedAt = externalDbManager.writeLocalDatabaseToUri(uri).getOrThrow()
        _dbSyncError.value = null
        settingsDataStore.updateLinkedDatabaseFile(
            uriString = uri.toString(),
            displayName = displayName,
            syncedAt = syncedAt
        )
        displayName
    }

    suspend fun syncLinkedDatabaseNow(): Result<Unit> {
        val current = settingsDataStore.getSettingsOnce()
        dao.upsertAppSettings(current.toEntity())
        return syncToLinkedDatabaseIfConfigured(current.linkedDbUri)
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        settingsDataStore.updateThemeMode(mode)
        mirrorSettingsToRoomAndSync()
    }

    suspend fun updateNightSchedule(startMinuteOfDay: Int, endMinuteOfDay: Int) {
        settingsDataStore.updateNightSchedule(startMinuteOfDay, endMinuteOfDay)
        mirrorSettingsToRoomAndSync()
    }

    suspend fun updateFirstDayOfWeek(dayOfWeek: DayOfWeek) {
        settingsDataStore.updateFirstDayOfWeek(dayOfWeek)
        mirrorSettingsToRoomAndSync()
    }

    suspend fun updateGoal(goal: GoalConfig) {
        settingsDataStore.updateGoal(goal)
        mirrorSettingsToRoomAndSync()
    }

    fun validateBackupJson(json: String): Result<ParsedBackup> {
        return BackupSerializer.decodeAndValidate(json)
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
            applyParsedBackupLocally(parsed)
            syncToLinkedDatabaseIfConfigured()
            parsed.entries.size
        }
    }

    private suspend fun applyParsedBackupLocally(parsed: ParsedBackup) {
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

            dao.upsertAppSettings(parsed.settings.toEntity())
        }
        settingsDataStore.replaceAllSettings(parsed.settings)
    }
}
