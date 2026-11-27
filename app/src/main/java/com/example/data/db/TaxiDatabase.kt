package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

@Database(
    entities = [
        WorkEntryEntity::class,
        ExtraExpenseEntity::class,
        FuelHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TaxiDatabase : RoomDatabase() {
    abstract fun taxiDao(): TaxiDao

    companion object {
        private const val DB_NAME = "taxi_tracker.db"

        // Ready for explicit schema migrations (e.g., Stage 2 car maintenance tables)
        val MIGRATIONS: Array<Migration> = emptyArray()

        @Volatile
        private var INSTANCE: TaxiDatabase? = null

        fun getInstance(context: Context): TaxiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TaxiDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(*MIGRATIONS)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
