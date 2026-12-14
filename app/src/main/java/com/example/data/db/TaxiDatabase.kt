package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        WorkEntryEntity::class,
        ExtraExpenseEntity::class,
        FuelHistoryEntity::class,
        AppSettingsEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class TaxiDatabase : RoomDatabase() {
    abstract fun taxiDao(): TaxiDao

    companion object {
        const val DB_NAME = "taxi_tracker.db"

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `app_settings` (
                        `id` INTEGER NOT NULL,
                        `fuelPrice` REAL NOT NULL,
                        `fuelConsumption` REAL NOT NULL,
                        `themeMode` TEXT NOT NULL,
                        `nightStartMinuteOfDay` INTEGER NOT NULL,
                        `nightEndMinuteOfDay` INTEGER NOT NULL,
                        `firstDayOfWeek` INTEGER NOT NULL,
                        `dayGoalEnabled` INTEGER NOT NULL,
                        `dayGoalAmountKopecks` INTEGER NOT NULL,
                        `dayGoalBasis` TEXT NOT NULL,
                        `weekGoalEnabled` INTEGER NOT NULL,
                        `weekGoalAmountKopecks` INTEGER NOT NULL,
                        `weekGoalBasis` TEXT NOT NULL,
                        `monthGoalEnabled` INTEGER NOT NULL,
                        `monthGoalAmountKopecks` INTEGER NOT NULL,
                        `monthGoalBasis` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)

        @Volatile
        private var INSTANCE: TaxiDatabase? = null

        fun getInstance(context: Context): TaxiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TaxiDatabase::class.java,
                    DB_NAME
                )
                    .setJournalMode(JournalMode.TRUNCATE)
                    .addMigrations(*MIGRATIONS)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
