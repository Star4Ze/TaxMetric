package com.example.data.db

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.backup.ParsedBackup
import com.example.domain.AppSettings
import com.example.domain.ExtraExpenseData
import com.example.domain.FuelSettingHistoryItem
import com.example.domain.GoalBasis
import com.example.domain.GoalConfig
import com.example.domain.GoalPeriod
import com.example.domain.TaxiCalculations
import com.example.domain.ThemeMode
import com.example.domain.WorkEntryData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.time.DayOfWeek

/**
 * Управляет привязанным внешним файлом SQLite базы данных (.db) через Storage Access Framework:
 * - Сохраняет постоянные права чтения/записи (persistable URI permissions).
 * - Автоматически синхронизирует локальную базу Room в выбранный пользователем файл .db.
 * - Безопасно читает и валидирует существующий файл .db без закрытия живого экземпляра Room.
 */
class ExternalDatabaseFileManager(
    private val context: Context,
    private val database: TaxiDatabase
) {
    private val appContext = context.applicationContext
    private val fileMutex = Mutex()

    fun takePersistablePermission(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(uri, flags)
        }
    }

    fun getDisplayName(uri: Uri): String {
        runCatching {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { null } ?: "taxi-tracker.db"
    }

    suspend fun writeLocalDatabaseToUri(uri: Uri): Result<Long> = withContext(Dispatchers.IO) {
        fileMutex.withLock {
            runCatching {
                // Ensure Room has initialized and flushed any pending journal data
                val sqliteDb = database.openHelper.writableDatabase
                runCatching {
                    sqliteDb.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
                }

                val localDbFile = appContext.getDatabasePath(TaxiDatabase.DB_NAME)
                if (!localDbFile.exists() || localDbFile.length() == 0L) {
                    error("Локальный файл базы данных не найден")
                }

                val outStream = try {
                    appContext.contentResolver.openOutputStream(uri, "wt")
                } catch (_: Exception) {
                    null
                } ?: appContext.contentResolver.openOutputStream(uri, "w")
                    ?: error("Нет доступа на запись в выбранный файл базы данных")

                outStream.use { out ->
                    FileInputStream(localDbFile).use { input ->
                        input.copyTo(out, bufferSize = 32 * 1024)
                    }
                    out.flush()
                }
                System.currentTimeMillis()
            }
        }
    }

    suspend fun readExternalDatabaseFromUri(uri: Uri): Result<ParsedBackup> = withContext(Dispatchers.IO) {
        fileMutex.withLock {
            var tempFile: File? = null
            var sqlite: SQLiteDatabase? = null
            try {
                val inputStream = appContext.contentResolver.openInputStream(uri)
                    ?: return@withContext Result.failure(
                        IllegalArgumentException("Не удалось открыть выбранный файл базы данных.")
                    )

                tempFile = File(appContext.cacheDir, "import_db_${System.currentTimeMillis()}.db")
                inputStream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        input.copyTo(output, bufferSize = 32 * 1024)
                    }
                }

                if (tempFile.length() < 100L) {
                    val sample = runCatching { tempFile.readText(Charsets.UTF_8).trimStart() }.getOrDefault("")
                    if (sample.startsWith("{")) {
                        return@withContext Result.failure(
                            IllegalArgumentException("Выбран файл JSON, а не файл базы данных (.db). Используйте «Восстановить из JSON».")
                        )
                    }
                    return@withContext Result.failure(
                        IllegalArgumentException("Файл слишком мал или пустой и не является базой данных.")
                    )
                }

                val header = ByteArray(16)
                FileInputStream(tempFile).use { it.read(header) }
                val headerStr = String(header, Charsets.US_ASCII)
                if (!headerStr.startsWith("SQLite format 3")) {
                    val trimmed = headerStr.trimStart()
                    if (trimmed.startsWith("{")) {
                        return@withContext Result.failure(
                            IllegalArgumentException("Выбран файл JSON, а не файл базы данных (.db). Используйте «Восстановить из JSON».")
                        )
                    }
                    return@withContext Result.failure(
                        IllegalArgumentException("Выбранный файл не является базой данных SQLite (.db).")
                    )
                }

                sqlite = SQLiteDatabase.openDatabase(
                    tempFile.absolutePath,
                    null,
                    SQLiteDatabase.OPEN_READONLY
                )

                val tables = mutableSetOf<String>()
                sqlite.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use { c ->
                    while (c.moveToNext()) {
                        tables.add(c.getString(0))
                    }
                }

                if ("work_entries" !in tables) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Этот файл SQLite не относится к приложению «Трекер таксиста».")
                    )
                }

                // 1. Read extra expenses grouped by entryId
                val expensesByEntryId = mutableMapOf<Long, MutableList<ExtraExpenseData>>()
                if ("extra_expenses" in tables) {
                    sqlite.rawQuery(
                        "SELECT entryId, title, amountKopecks FROM extra_expenses ORDER BY id ASC",
                        null
                    ).use { c ->
                        while (c.moveToNext()) {
                            val entryId = c.getLong(0)
                            val title = c.getString(1)?.trim().orEmpty().ifEmpty { "Прочее" }
                            val amount = c.getLong(2).coerceAtLeast(0L)
                            expensesByEntryId.getOrPut(entryId) { mutableListOf() }.add(
                                ExtraExpenseData(title = title, amountKopecks = amount)
                            )
                        }
                    }
                }

                // 2. Read work entries
                val entries = mutableListOf<WorkEntryData>()
                sqlite.rawQuery(
                    """
                    SELECT id, endAt, durationMin, startAt, incomeKopecks, tipsKopecks,
                           mileageKm, orders, fuelPriceSnapshot, fuelConsumptionSnapshot,
                           fuelCostKopecks, note, createdAt, updatedAt
                    FROM work_entries
                    ORDER BY endAt DESC, id DESC
                    """.trimIndent(),
                    null
                ).use { c ->
                    while (c.moveToNext()) {
                        val oldId = c.getLong(0)
                        val endAt = c.getLong(1)
                        val durationMin = c.getInt(2).coerceIn(
                            TaxiCalculations.MIN_DURATION_MIN,
                            TaxiCalculations.MAX_DURATION_MIN
                        )
                        val startAt = TaxiCalculations.calculateStartAt(endAt, durationMin)
                        val income = c.getLong(4).coerceAtLeast(0L)
                        val tips = c.getLong(5).coerceAtLeast(0L)
                        val mileage = c.getDouble(6).coerceAtLeast(0.0)
                        val orders = if (c.isNull(7)) null else c.getInt(7).coerceAtLeast(0)
                        val fuelPrice = c.getDouble(8).coerceAtLeast(0.0)
                        val fuelCons = c.getDouble(9).coerceAtLeast(0.0)
                        val fuelCost = c.getLong(10).coerceAtLeast(0L)
                        val note = if (c.isNull(11)) null else c.getString(11)
                        val createdAt = c.getLong(12)
                        val updatedAt = c.getLong(13)

                        entries.add(
                            WorkEntryData(
                                id = 0L,
                                endAt = endAt,
                                durationMin = durationMin,
                                startAt = startAt,
                                incomeKopecks = income,
                                tipsKopecks = tips,
                                mileageKm = mileage,
                                orders = orders,
                                fuelPriceSnapshot = fuelPrice,
                                fuelConsumptionSnapshot = fuelCons,
                                fuelCostKopecks = fuelCost,
                                note = note,
                                createdAt = createdAt,
                                updatedAt = updatedAt,
                                extraExpenses = expensesByEntryId[oldId].orEmpty()
                            )
                        )
                    }
                }

                // 3. Read fuel history
                val fuelHistory = mutableListOf<FuelSettingHistoryItem>()
                if ("fuel_history" in tables) {
                    sqlite.rawQuery(
                        "SELECT changedAt, fuelPrice, fuelConsumption FROM fuel_history ORDER BY changedAt DESC, id DESC",
                        null
                    ).use { c ->
                        while (c.moveToNext()) {
                            fuelHistory.add(
                                FuelSettingHistoryItem(
                                    changedAt = c.getLong(0),
                                    fuelPrice = c.getDouble(1).coerceAtLeast(0.0),
                                    fuelConsumption = c.getDouble(2).coerceAtLeast(0.0)
                                )
                            )
                        }
                    }
                }

                // 4. Read app settings if table present
                val defaults = AppSettings()
                var settings = defaults.copy(isOnboardingCompleted = true)
                var hasSettingsRow = false
                if ("app_settings" in tables) {
                    sqlite.rawQuery(
                        """
                        SELECT fuelPrice, fuelConsumption, themeMode,
                               nightStartMinuteOfDay, nightEndMinuteOfDay, firstDayOfWeek,
                               dayGoalEnabled, dayGoalAmountKopecks, dayGoalBasis,
                               weekGoalEnabled, weekGoalAmountKopecks, weekGoalBasis,
                               monthGoalEnabled, monthGoalAmountKopecks, monthGoalBasis
                        FROM app_settings
                        WHERE id = 1
                        LIMIT 1
                        """.trimIndent(),
                        null
                    ).use { c ->
                        if (c.moveToFirst()) {
                            hasSettingsRow = true
                            settings = AppSettings(
                                fuelPrice = c.getDouble(0).coerceAtLeast(0.0),
                                fuelConsumption = c.getDouble(1).coerceAtLeast(0.0),
                                isOnboardingCompleted = true,
                                themeMode = runCatching { ThemeMode.valueOf(c.getString(2)) }.getOrNull()
                                    ?: defaults.themeMode,
                                nightStartMinuteOfDay = c.getInt(3).coerceIn(0, 1439),
                                nightEndMinuteOfDay = c.getInt(4).coerceIn(0, 1439),
                                firstDayOfWeek = runCatching { DayOfWeek.of(c.getInt(5)) }.getOrNull()
                                    ?: defaults.firstDayOfWeek,
                                dayGoal = GoalConfig(
                                    period = GoalPeriod.DAY,
                                    enabled = c.getInt(6) != 0,
                                    amountKopecks = c.getLong(7).coerceAtLeast(0L),
                                    basis = runCatching { GoalBasis.valueOf(c.getString(8)) }.getOrNull()
                                        ?: defaults.dayGoal.basis
                                ),
                                weekGoal = GoalConfig(
                                    period = GoalPeriod.WEEK,
                                    enabled = c.getInt(9) != 0,
                                    amountKopecks = c.getLong(10).coerceAtLeast(0L),
                                    basis = runCatching { GoalBasis.valueOf(c.getString(11)) }.getOrNull()
                                        ?: defaults.weekGoal.basis
                                ),
                                monthGoal = GoalConfig(
                                    period = GoalPeriod.MONTH,
                                    enabled = c.getInt(12) != 0,
                                    amountKopecks = c.getLong(13).coerceAtLeast(0L),
                                    basis = runCatching { GoalBasis.valueOf(c.getString(14)) }.getOrNull()
                                        ?: defaults.monthGoal.basis
                                )
                            )
                        }
                    }
                }

                // Fallback for older v1 SQLite files without app_settings table
                if (!hasSettingsRow) {
                    val latestFuel = fuelHistory.firstOrNull()
                    val latestEntry = entries.firstOrNull()
                    settings = settings.copy(
                        fuelPrice = latestFuel?.fuelPrice ?: latestEntry?.fuelPriceSnapshot ?: defaults.fuelPrice,
                        fuelConsumption = latestFuel?.fuelConsumption ?: latestEntry?.fuelConsumptionSnapshot ?: defaults.fuelConsumption
                    )
                }

                Result.success(
                    ParsedBackup(
                        settings = settings,
                        entries = entries,
                        fuelHistory = fuelHistory
                    )
                )
            } catch (e: Exception) {
                Result.failure(
                    IllegalArgumentException(
                        "Ошибка чтения базы данных: ${e.localizedMessage ?: "файл повреждён"}"
                    )
                )
            } finally {
                runCatching { sqlite?.close() }
                runCatching { tempFile?.delete() }
            }
        }
    }
}
