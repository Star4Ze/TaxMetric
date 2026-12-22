package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AppSettings
import com.example.domain.GoalBasis
import com.example.domain.GoalConfig
import com.example.domain.GoalPeriod
import com.example.domain.OnboardingSetupConfig
import com.example.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "taxi_tracker_settings"
)

class SettingsDataStore(context: Context) {

    private val dataStore = context.applicationContext.settingsDataStore

    private object Keys {
        val FUEL_PRICE = doublePreferencesKey("fuel_price")
        val FUEL_CONSUMPTION = doublePreferencesKey("fuel_consumption")
        val AUTO_FUEL_CALC_ENABLED = booleanPreferencesKey("auto_fuel_calc_enabled")
        val DAILY_MANDATORY_ENABLED = booleanPreferencesKey("daily_mandatory_enabled")
        val DAILY_MANDATORY_AMOUNT = longPreferencesKey("daily_mandatory_amount")
        val DAILY_MANDATORY_TITLE = stringPreferencesKey("daily_mandatory_title")
        val DAILY_MANDATORY_START_EPOCH_DAY = longPreferencesKey("daily_mandatory_start_epoch_day")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val LINKED_DB_URI = stringPreferencesKey("linked_db_uri")
        val LINKED_DB_DISPLAY_NAME = stringPreferencesKey("linked_db_display_name")
        val LAST_DB_SYNC_AT = longPreferencesKey("last_db_sync_at")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val NIGHT_START_MIN = intPreferencesKey("night_start_min")
        val NIGHT_END_MIN = intPreferencesKey("night_end_min")
        val FIRST_DAY_OF_WEEK = intPreferencesKey("first_day_of_week")

        val DAY_GOAL_ENABLED = booleanPreferencesKey("day_goal_enabled")
        val DAY_GOAL_AMOUNT = longPreferencesKey("day_goal_amount")
        val DAY_GOAL_BASIS = stringPreferencesKey("day_goal_basis")

        val WEEK_GOAL_ENABLED = booleanPreferencesKey("week_goal_enabled")
        val WEEK_GOAL_AMOUNT = longPreferencesKey("week_goal_amount")
        val WEEK_GOAL_BASIS = stringPreferencesKey("week_goal_basis")

        val MONTH_GOAL_ENABLED = booleanPreferencesKey("month_goal_enabled")
        val MONTH_GOAL_AMOUNT = longPreferencesKey("month_goal_amount")
        val MONTH_GOAL_BASIS = stringPreferencesKey("month_goal_basis")
    }

    val settingsFlow: Flow<AppSettings> = dataStore.data.map { prefs ->
        val defaults = AppSettings()
        AppSettings(
            fuelPrice = prefs[Keys.FUEL_PRICE] ?: defaults.fuelPrice,
            fuelConsumption = prefs[Keys.FUEL_CONSUMPTION] ?: defaults.fuelConsumption,
            autoFuelCalculationEnabled = prefs[Keys.AUTO_FUEL_CALC_ENABLED] ?: defaults.autoFuelCalculationEnabled,
            dailyMandatoryPaymentEnabled = prefs[Keys.DAILY_MANDATORY_ENABLED] ?: defaults.dailyMandatoryPaymentEnabled,
            dailyMandatoryPaymentKopecks = (prefs[Keys.DAILY_MANDATORY_AMOUNT] ?: defaults.dailyMandatoryPaymentKopecks)
                .coerceAtLeast(0L),
            dailyMandatoryPaymentTitle = prefs[Keys.DAILY_MANDATORY_TITLE]?.ifBlank { null }
                ?: defaults.dailyMandatoryPaymentTitle,
            dailyMandatoryPaymentStartEpochDay = prefs[Keys.DAILY_MANDATORY_START_EPOCH_DAY],
            isOnboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            linkedDbUri = prefs[Keys.LINKED_DB_URI],
            linkedDbDisplayName = prefs[Keys.LINKED_DB_DISPLAY_NAME],
            lastDbSyncAt = prefs[Keys.LAST_DB_SYNC_AT],
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: defaults.themeMode,
            nightStartMinuteOfDay = prefs[Keys.NIGHT_START_MIN] ?: defaults.nightStartMinuteOfDay,
            nightEndMinuteOfDay = prefs[Keys.NIGHT_END_MIN] ?: defaults.nightEndMinuteOfDay,
            firstDayOfWeek = prefs[Keys.FIRST_DAY_OF_WEEK]?.let {
                runCatching { DayOfWeek.of(it) }.getOrNull()
            } ?: defaults.firstDayOfWeek,
            dayGoal = GoalConfig(
                period = GoalPeriod.DAY,
                enabled = prefs[Keys.DAY_GOAL_ENABLED] ?: defaults.dayGoal.enabled,
                amountKopecks = prefs[Keys.DAY_GOAL_AMOUNT] ?: defaults.dayGoal.amountKopecks,
                basis = prefs[Keys.DAY_GOAL_BASIS]?.let { runCatching { GoalBasis.valueOf(it) }.getOrNull() }
                    ?: defaults.dayGoal.basis
            ),
            weekGoal = GoalConfig(
                period = GoalPeriod.WEEK,
                enabled = prefs[Keys.WEEK_GOAL_ENABLED] ?: defaults.weekGoal.enabled,
                amountKopecks = prefs[Keys.WEEK_GOAL_AMOUNT] ?: defaults.weekGoal.amountKopecks,
                basis = prefs[Keys.WEEK_GOAL_BASIS]?.let { runCatching { GoalBasis.valueOf(it) }.getOrNull() }
                    ?: defaults.weekGoal.basis
            ),
            monthGoal = GoalConfig(
                period = GoalPeriod.MONTH,
                enabled = prefs[Keys.MONTH_GOAL_ENABLED] ?: defaults.monthGoal.enabled,
                amountKopecks = prefs[Keys.MONTH_GOAL_AMOUNT] ?: defaults.monthGoal.amountKopecks,
                basis = prefs[Keys.MONTH_GOAL_BASIS]?.let { runCatching { GoalBasis.valueOf(it) }.getOrNull() }
                    ?: defaults.monthGoal.basis
            )
        )
    }

    suspend fun getSettingsOnce(): AppSettings = settingsFlow.first()

    suspend fun updateFuelSettings(price: Double, consumption: Double) {
        dataStore.edit { prefs ->
            prefs[Keys.FUEL_PRICE] = price.coerceAtLeast(0.0)
            prefs[Keys.FUEL_CONSUMPTION] = consumption.coerceAtLeast(0.0)
        }
    }

    suspend fun updateAutoFuelCalculationEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.AUTO_FUEL_CALC_ENABLED] = enabled
        }
    }

    suspend fun updateDailyMandatoryPayment(
        enabled: Boolean,
        amountKopecks: Long,
        title: String,
        startEpochDay: Long?
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.DAILY_MANDATORY_ENABLED] = enabled
            prefs[Keys.DAILY_MANDATORY_AMOUNT] = amountKopecks.coerceAtLeast(0L)
            prefs[Keys.DAILY_MANDATORY_TITLE] = title.trim().ifEmpty { "Аренда" }
            if (startEpochDay != null) {
                prefs[Keys.DAILY_MANDATORY_START_EPOCH_DAY] = startEpochDay
            } else {
                prefs.remove(Keys.DAILY_MANDATORY_START_EPOCH_DAY)
            }
        }
    }

    suspend fun completeOnboardingSetup(config: OnboardingSetupConfig) {
        dataStore.edit { prefs ->
            prefs[Keys.AUTO_FUEL_CALC_ENABLED] = config.autoFuelCalculationEnabled
            if (config.fuelPrice != null && config.fuelConsumption != null) {
                prefs[Keys.FUEL_PRICE] = config.fuelPrice.coerceAtLeast(0.0)
                prefs[Keys.FUEL_CONSUMPTION] = config.fuelConsumption.coerceAtLeast(0.0)
            }
            prefs[Keys.DAILY_MANDATORY_ENABLED] = config.dailyMandatoryPaymentEnabled
            prefs[Keys.DAILY_MANDATORY_AMOUNT] = if (config.dailyMandatoryPaymentEnabled) {
                config.dailyMandatoryPaymentKopecks.coerceAtLeast(0L)
            } else {
                0L
            }
            prefs[Keys.DAILY_MANDATORY_TITLE] = config.dailyMandatoryPaymentTitle.trim().ifEmpty { "Аренда" }
            if (config.dailyMandatoryPaymentEnabled && config.dailyMandatoryPaymentStartEpochDay != null) {
                prefs[Keys.DAILY_MANDATORY_START_EPOCH_DAY] = config.dailyMandatoryPaymentStartEpochDay
            } else {
                prefs.remove(Keys.DAILY_MANDATORY_START_EPOCH_DAY)
            }
            prefs[Keys.ONBOARDING_COMPLETED] = true
        }
    }

    suspend fun updateLinkedDatabaseFile(uriString: String, displayName: String, syncedAt: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.LINKED_DB_URI] = uriString
            prefs[Keys.LINKED_DB_DISPLAY_NAME] = displayName
            prefs[Keys.LAST_DB_SYNC_AT] = syncedAt
            prefs[Keys.ONBOARDING_COMPLETED] = true
        }
    }

    suspend fun updateLastDbSyncAt(syncedAt: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_DB_SYNC_AT] = syncedAt
        }
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun updateNightSchedule(startMinuteOfDay: Int, endMinuteOfDay: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.NIGHT_START_MIN] = ((startMinuteOfDay % 1440) + 1440) % 1440
            prefs[Keys.NIGHT_END_MIN] = ((endMinuteOfDay % 1440) + 1440) % 1440
        }
    }

    suspend fun updateFirstDayOfWeek(dayOfWeek: DayOfWeek) {
        dataStore.edit { prefs ->
            prefs[Keys.FIRST_DAY_OF_WEEK] = dayOfWeek.value
        }
    }

    suspend fun updateGoal(goal: GoalConfig) {
        dataStore.edit { prefs ->
            when (goal.period) {
                GoalPeriod.DAY -> {
                    prefs[Keys.DAY_GOAL_ENABLED] = goal.enabled
                    prefs[Keys.DAY_GOAL_AMOUNT] = goal.amountKopecks.coerceAtLeast(0L)
                    prefs[Keys.DAY_GOAL_BASIS] = goal.basis.name
                }
                GoalPeriod.WEEK -> {
                    prefs[Keys.WEEK_GOAL_ENABLED] = goal.enabled
                    prefs[Keys.WEEK_GOAL_AMOUNT] = goal.amountKopecks.coerceAtLeast(0L)
                    prefs[Keys.WEEK_GOAL_BASIS] = goal.basis.name
                }
                GoalPeriod.MONTH -> {
                    prefs[Keys.MONTH_GOAL_ENABLED] = goal.enabled
                    prefs[Keys.MONTH_GOAL_AMOUNT] = goal.amountKopecks.coerceAtLeast(0L)
                    prefs[Keys.MONTH_GOAL_BASIS] = goal.basis.name
                }
            }
        }
    }

    suspend fun replaceAllSettings(settings: AppSettings) {
        dataStore.edit { prefs ->
            prefs[Keys.FUEL_PRICE] = settings.fuelPrice.coerceAtLeast(0.0)
            prefs[Keys.FUEL_CONSUMPTION] = settings.fuelConsumption.coerceAtLeast(0.0)
            prefs[Keys.AUTO_FUEL_CALC_ENABLED] = settings.autoFuelCalculationEnabled
            prefs[Keys.DAILY_MANDATORY_ENABLED] = settings.dailyMandatoryPaymentEnabled
            prefs[Keys.DAILY_MANDATORY_AMOUNT] = settings.dailyMandatoryPaymentKopecks.coerceAtLeast(0L)
            prefs[Keys.DAILY_MANDATORY_TITLE] = settings.dailyMandatoryPaymentTitle.trim().ifEmpty { "Аренда" }
            val startDay = settings.dailyMandatoryPaymentStartEpochDay
            if (startDay != null) {
                prefs[Keys.DAILY_MANDATORY_START_EPOCH_DAY] = startDay
            } else {
                prefs.remove(Keys.DAILY_MANDATORY_START_EPOCH_DAY)
            }
            prefs[Keys.ONBOARDING_COMPLETED] = true
            prefs[Keys.THEME_MODE] = settings.themeMode.name
            prefs[Keys.NIGHT_START_MIN] = settings.nightStartMinuteOfDay
            prefs[Keys.NIGHT_END_MIN] = settings.nightEndMinuteOfDay
            prefs[Keys.FIRST_DAY_OF_WEEK] = settings.firstDayOfWeek.value

            prefs[Keys.DAY_GOAL_ENABLED] = settings.dayGoal.enabled
            prefs[Keys.DAY_GOAL_AMOUNT] = settings.dayGoal.amountKopecks
            prefs[Keys.DAY_GOAL_BASIS] = settings.dayGoal.basis.name

            prefs[Keys.WEEK_GOAL_ENABLED] = settings.weekGoal.enabled
            prefs[Keys.WEEK_GOAL_AMOUNT] = settings.weekGoal.amountKopecks
            prefs[Keys.WEEK_GOAL_BASIS] = settings.weekGoal.basis.name

            prefs[Keys.MONTH_GOAL_ENABLED] = settings.monthGoal.enabled
            prefs[Keys.MONTH_GOAL_AMOUNT] = settings.monthGoal.amountKopecks
            prefs[Keys.MONTH_GOAL_BASIS] = settings.monthGoal.basis.name
        }
    }
}
