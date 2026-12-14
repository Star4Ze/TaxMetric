package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaxiDao {

    @Transaction
    @Query("SELECT * FROM work_entries ORDER BY endAt DESC, id DESC")
    fun observeAllEntriesWithExpenses(): Flow<List<WorkEntryWithExpenses>>

    @Transaction
    @Query("SELECT * FROM work_entries ORDER BY endAt DESC, id DESC")
    suspend fun getAllEntriesWithExpensesOnce(): List<WorkEntryWithExpenses>

    @Transaction
    @Query("SELECT * FROM work_entries WHERE id = :id LIMIT 1")
    suspend fun getEntryWithExpensesById(id: Long): WorkEntryWithExpenses?

    @Query("SELECT DISTINCT title FROM extra_expenses WHERE TRIM(title) != '' ORDER BY id DESC LIMIT 30")
    fun observeRecentExpenseTitles(): Flow<List<String>>

    @Query("SELECT * FROM fuel_history ORDER BY changedAt DESC, id DESC LIMIT 30")
    fun observeFuelHistory(): Flow<List<FuelHistoryEntity>>

    @Query("SELECT * FROM fuel_history ORDER BY changedAt DESC, id DESC")
    suspend fun getAllFuelHistoryOnce(): List<FuelHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: WorkEntryEntity): Long

    @Update
    suspend fun updateEntry(entry: WorkEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenses(expenses: List<ExtraExpenseEntity>)

    @Query("DELETE FROM extra_expenses WHERE entryId = :entryId")
    suspend fun deleteExpensesForEntry(entryId: Long)

    @Query("DELETE FROM work_entries WHERE id = :entryId")
    suspend fun deleteEntryById(entryId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFuelHistory(item: FuelHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFuelHistoryAll(items: List<FuelHistoryEntity>)

    @Query("DELETE FROM extra_expenses")
    suspend fun clearAllExpenses()

    @Query("DELETE FROM work_entries")
    suspend fun clearAllEntries()

    @Query("DELETE FROM fuel_history")
    suspend fun clearAllFuelHistory()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppSettings(settings: AppSettingsEntity)

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    suspend fun getAppSettingsOnce(): AppSettingsEntity?

    @Transaction
    suspend fun upsertEntryWithExpenses(
        entry: WorkEntryEntity,
        expenses: List<ExtraExpenseEntity>
    ): Long {
        val entryId = if (entry.id == 0L) {
            insertEntry(entry)
        } else {
            updateEntry(entry)
            deleteExpensesForEntry(entry.id)
            entry.id
        }
        if (expenses.isNotEmpty()) {
            insertExpenses(expenses.map { it.copy(id = 0L, entryId = entryId) })
        }
        return entryId
    }
}
