package com.example

import com.example.data.backup.BackupSerializer
import com.example.domain.AppSettings
import com.example.domain.ExtraExpenseData
import com.example.domain.Formatters
import com.example.domain.FuelSettingHistoryItem
import com.example.domain.GoalBasis
import com.example.domain.GoalConfig
import com.example.domain.GoalPeriod
import com.example.domain.TaxiCalculations
import com.example.domain.ThemeMode
import com.example.domain.WorkEntryData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class TaxiCalculationsTest {

    private val zone = ZoneId.of("Europe/Moscow")

    private fun epochMs(date: LocalDate, hour: Int, minute: Int = 0): Long {
        return LocalDateTime.of(date, LocalTime.of(hour, minute))
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
    }

    @Test
    fun startAt_sameDay_14_minus_4h_equals_10() {
        val date = LocalDate.of(2026, 11, 27)
        val endAt = epochMs(date, 14, 0)
        val startAt = TaxiCalculations.calculateStartAt(endAt, 4 * 60)

        val expectedStart = epochMs(date, 10, 0)
        assertEquals(expectedStart, startAt)
        assertEquals(date, TaxiCalculations.entryLocalDate(endAt, zone))
    }

    @Test
    fun startAt_crossingMidnight_06_minus_8h_equals_prevDay_22_and_belongsToToday() {
        val today = LocalDate.of(2026, 11, 27)
        val endAt = epochMs(today, 6, 0)
        val startAt = TaxiCalculations.calculateStartAt(endAt, 8 * 60)

        val expectedStart = epochMs(today.minusDays(1), 22, 0)
        assertEquals(expectedStart, startAt)
        // Entry belongs to endAt's local date (today)
        assertEquals(today, TaxiCalculations.entryLocalDate(endAt, zone))
    }

    @Test(expected = IllegalArgumentException::class)
    fun startAt_zeroDuration_throws() {
        val endAt = epochMs(LocalDate.of(2026, 11, 27), 14, 0)
        TaxiCalculations.calculateStartAt(endAt, 0)
    }

    @Test
    fun fuelCost_calculation_and_snapshotImmutability() {
        // 150 km * 10 L/100km * 43 rub/L = 645 rub = 64500 kopecks
        val oldFuelCost = TaxiCalculations.calculateFuelCostKopecks(
            mileageKm = 150.0,
            fuelConsumptionPer100Km = 10.0,
            fuelPriceRub = 43.0
        )
        assertEquals(645_00L, oldFuelCost)

        // Entry created with snapshot 43 rub/L
        val endAt = epochMs(LocalDate.of(2026, 11, 20), 18, 0)
        val oldEntry = WorkEntryData(
            id = 1L,
            endAt = endAt,
            durationMin = 240,
            startAt = TaxiCalculations.calculateStartAt(endAt, 240),
            incomeKopecks = 4000_00L,
            tipsKopecks = 200_00L,
            mileageKm = 150.0,
            fuelPriceSnapshot = 43.0,
            fuelConsumptionSnapshot = 10.0,
            fuelCostKopecks = oldFuelCost,
            createdAt = endAt,
            updatedAt = endAt
        )

        // Settings change to 58 rub/L -> new entry uses 58, old entry keeps 43
        val newSettingsPrice = 58.0
        val newFuelCost = TaxiCalculations.calculateFuelCostKopecks(150.0, 10.0, newSettingsPrice)
        assertEquals(870_00L, newFuelCost)
        assertEquals(645_00L, oldEntry.fuelCostKopecks)
        assertEquals(43.0, oldEntry.fuelPriceSnapshot, 0.0001)

        // Editing mileage on oldEntry recalculates using oldEntry's snapshot (43), not newSettingsPrice
        val recalculatedForEditedMileage = TaxiCalculations.calculateFuelCostKopecks(
            mileageKm = 200.0,
            fuelConsumptionPer100Km = oldEntry.fuelConsumptionSnapshot,
            fuelPriceRub = oldEntry.fuelPriceSnapshot
        )
        assertEquals(860_00L, recalculatedForEditedMileage)
    }

    @Test
    fun periodMetrics_multipleEntriesSameDay_and_divisionByZeroSafety() {
        // Empty list returns nulls for ratios (formatted as "—")
        val emptyMetrics = TaxiCalculations.calculatePeriodMetrics(emptyList())
        assertNull(emptyMetrics.grossPerHourKopecks)
        assertNull(emptyMetrics.netPerHourKopecks)
        assertNull(emptyMetrics.grossPerKmKopecks)
        assertNull(emptyMetrics.tipsSharePercent)
        assertNull(emptyMetrics.ordersTotal)
        assertNull(emptyMetrics.avgCheckKopecks)

        val date = LocalDate.of(2026, 11, 27)
        val e1End = epochMs(date, 13, 0)
        val e2End = epochMs(date, 21, 0)
        val e1 = WorkEntryData(
            id = 1L,
            endAt = e1End,
            durationMin = 180, // 3h
            startAt = TaxiCalculations.calculateStartAt(e1End, 180),
            incomeKopecks = 3000_00L,
            tipsKopecks = 300_00L,
            mileageKm = 100.0,
            orders = 10,
            fuelPriceSnapshot = 50.0,
            fuelConsumptionSnapshot = 10.0,
            fuelCostKopecks = 500_00L,
            createdAt = e1End,
            updatedAt = e1End,
            extraExpenses = listOf(ExtraExpenseData(title = "Мойка", amountKopecks = 400_00L))
        )
        val e2 = WorkEntryData(
            id = 2L,
            endAt = e2End,
            durationMin = 120, // 2h
            startAt = TaxiCalculations.calculateStartAt(e2End, 120),
            incomeKopecks = 2000_00L,
            tipsKopecks = 200_00L,
            mileageKm = 100.0,
            orders = null, // optional
            fuelPriceSnapshot = 50.0,
            fuelConsumptionSnapshot = 10.0,
            fuelCostKopecks = 500_00L,
            createdAt = e2End,
            updatedAt = e2End
        )

        val metrics = TaxiCalculations.calculatePeriodMetrics(listOf(e1, e2))
        assertEquals(5500_00L, metrics.revenueKopecks) // 5000 + 500 tips
        assertEquals(1400_00L, metrics.totalExpensesKopecks) // 1000 fuel + 400 wash
        assertEquals(4100_00L, metrics.netIncomeKopecks) // 5500 - 1400
        assertEquals(300, metrics.durationMin) // 5 hours
        assertEquals(1100_00L, metrics.grossPerHourKopecks) // 5500 / 5h
        assertEquals(820_00L, metrics.netPerHourKopecks) // 4100 / 5h
        assertEquals(27_50L, metrics.grossPerKmKopecks) // 5500 / 200 km
        assertEquals(10, metrics.ordersTotal)
        // Average check only counts entries with orders: 3000 / 10 = 300
        assertEquals(300_00L, metrics.avgCheckKopecks)
    }

    @Test
    fun hourlyHeatmap_distributesProportionallyAcrossMidnight() {
        // Friday 23:30 to Saturday 01:30 = 2 hours total, revenue = 2000 rub (1000 rub/h)
        // Expect: Fri 23:00 gets 30 min (unreliable < 1h), Sat 00:00 gets 60 min (reliable), Sat 01:00 gets 30 min (unreliable < 1h)
        val friday = LocalDate.of(2026, 11, 27) // Friday
        val saturday = friday.plusDays(1)
        val endAt = epochMs(saturday, 1, 30)
        val startAt = TaxiCalculations.calculateStartAt(endAt, 120)

        val entry = WorkEntryData(
            id = 1L,
            endAt = endAt,
            durationMin = 120,
            startAt = startAt,
            incomeKopecks = 2000_00L,
            tipsKopecks = 0L,
            mileageKm = 60.0,
            fuelPriceSnapshot = 60.0,
            fuelConsumptionSnapshot = 9.0,
            fuelCostKopecks = 324_00L,
            createdAt = endAt,
            updatedAt = endAt
        )

        val cells = TaxiCalculations.buildHourlyHeatmap(listOf(entry), zone)
        val fri23 = cells.first { it.dayOfWeek == DayOfWeek.FRIDAY && it.hourOfDay == 23 }
        val sat00 = cells.first { it.dayOfWeek == DayOfWeek.SATURDAY && it.hourOfDay == 0 }
        val sat01 = cells.first { it.dayOfWeek == DayOfWeek.SATURDAY && it.hourOfDay == 1 }

        assertEquals(30.0, fri23.distributedMinutes, 0.01)
        assertEquals(1000_00L, fri23.revenuePerHourKopecks)
        assertTrue(fri23.isUnreliable)

        assertEquals(60.0, sat00.distributedMinutes, 0.01)
        assertEquals(1000_00L, sat00.revenuePerHourKopecks)
        assertFalse(sat00.isUnreliable)

        assertEquals(30.0, sat01.distributedMinutes, 0.01)
        assertEquals(1000_00L, sat01.revenuePerHourKopecks)
        assertTrue(sat01.isUnreliable)
    }

    @Test
    fun monthForecast_requiresAtLeast3WorkingDays_andComputesProjection() {
        val today = LocalDate.of(2026, 11, 10) // 10 days elapsed in 30-day month
        fun makeDayEntry(day: Int, netTargetKopecks: Long): WorkEntryData {
            val endAt = epochMs(LocalDate.of(2026, 11, day), 18, 0)
            return WorkEntryData(
                id = day.toLong(),
                endAt = endAt,
                durationMin = 240,
                startAt = TaxiCalculations.calculateStartAt(endAt, 240),
                incomeKopecks = netTargetKopecks,
                tipsKopecks = 0L,
                mileageKm = 0.0,
                fuelPriceSnapshot = 60.0,
                fuelConsumptionSnapshot = 9.0,
                fuelCostKopecks = 0L,
                createdAt = endAt,
                updatedAt = endAt
            )
        }

        // Only 2 working days -> insufficient data
        val twoDaysForecast = TaxiCalculations.calculateMonthForecast(
            entries = listOf(makeDayEntry(1, 5000_00L), makeDayEntry(2, 5000_00L)),
            today = today,
            zoneId = zone
        )
        assertFalse(twoDaysForecast.hasEnoughData)
        assertEquals(2, twoDaysForecast.workingDaysSoFar)

        // 5 working days out of 10 elapsed -> expected = (5/10) * 30 = 15 working days
        // Avg net per working day = 4000 rub -> projected = 60 000 rub
        val fiveDays = listOf(1, 3, 5, 7, 9).map { makeDayEntry(it, 4000_00L) }
        val forecast = TaxiCalculations.calculateMonthForecast(fiveDays, today, zone)
        assertTrue(forecast.hasEnoughData)
        assertEquals(5, forecast.workingDaysSoFar)
        assertEquals(15.0, forecast.expectedWorkingDays, 0.01)
        assertEquals(4000_00L, forecast.avgNetPerWorkingDayKopecks)
        assertEquals(60_000_00L, forecast.projectedMonthNetKopecks)
    }

    @Test
    fun autoNightTheme_handlesOvernightSchedule_16to07() {
        val start = 16 * 60 // 16:00
        val end = 7 * 60    // 07:00

        assertFalse(TaxiCalculations.isAutoNightThemeActive(LocalTime.of(15, 59), start, end))
        assertTrue(TaxiCalculations.isAutoNightThemeActive(LocalTime.of(16, 0), start, end))
        assertTrue(TaxiCalculations.isAutoNightThemeActive(LocalTime.of(23, 30), start, end))
        assertTrue(TaxiCalculations.isAutoNightThemeActive(LocalTime.of(0, 0), start, end))
        assertTrue(TaxiCalculations.isAutoNightThemeActive(LocalTime.of(6, 59), start, end))
        assertFalse(TaxiCalculations.isAutoNightThemeActive(LocalTime.of(7, 0), start, end))
        assertFalse(TaxiCalculations.isAutoNightThemeActive(LocalTime.of(12, 0), start, end))
    }

    @Test
    fun backupSerializer_roundTrip_and_rejectsInvalidJson() {
        val date = LocalDate.of(2026, 11, 27)
        val endAt = epochMs(date, 14, 0)
        val settings = AppSettings(
            fuelPrice = 61.5,
            fuelConsumption = 8.8,
            themeMode = ThemeMode.DARK,
            nightStartMinuteOfDay = 17 * 60,
            nightEndMinuteOfDay = 6 * 60 + 30,
            firstDayOfWeek = DayOfWeek.MONDAY,
            dayGoal = GoalConfig(GoalPeriod.DAY, enabled = true, amountKopecks = 6000_00L, basis = GoalBasis.NET)
        )
        val entry = WorkEntryData(
            id = 10L,
            endAt = endAt,
            durationMin = 300,
            startAt = TaxiCalculations.calculateStartAt(endAt, 300),
            incomeKopecks = 5400_00L,
            tipsKopecks = 350_00L,
            mileageKm = 182.5,
            orders = 14,
            fuelPriceSnapshot = 61.5,
            fuelConsumptionSnapshot = 8.8,
            fuelCostKopecks = TaxiCalculations.calculateFuelCostKopecks(182.5, 8.8, 61.5),
            note = "Хороший день",
            createdAt = endAt,
            updatedAt = endAt,
            extraExpenses = listOf(ExtraExpenseData(title = "Мойка", amountKopecks = 500_00L))
        )
        val history = listOf(FuelSettingHistoryItem(changedAt = endAt, fuelPrice = 61.5, fuelConsumption = 8.8))

        val json = BackupSerializer.encode(settings, listOf(entry), history, appVersion = "1.0")
        val decoded = BackupSerializer.decodeAndValidate(json)
        assertTrue(decoded.isSuccess)
        val parsed = decoded.getOrThrow()
        assertEquals(61.5, parsed.settings.fuelPrice, 0.001)
        assertEquals(ThemeMode.DARK, parsed.settings.themeMode)
        assertTrue(parsed.settings.dayGoal.enabled)
        assertEquals(1, parsed.entries.size)
        assertEquals(5400_00L, parsed.entries[0].incomeKopecks)
        assertEquals(1, parsed.entries[0].extraExpenses.size)
        assertEquals("Мойка", parsed.entries[0].extraExpenses[0].title)

        // Corrupt JSON fails cleanly
        val badResult = BackupSerializer.decodeAndValidate("{ not valid json")
        assertTrue(badResult.isFailure)
        assertNotNull(badResult.exceptionOrNull()?.message)

        // Unsupported schema version fails cleanly
        val badSchema = BackupSerializer.decodeAndValidate(json.replace("\"schemaVersion\": 1", "\"schemaVersion\": 99"))
        assertTrue(badSchema.isFailure)
    }

    @Test
    fun formatters_moneyFormatMatchesSpec() {
        assertEquals("3\u00A0538\u00A0₽", Formatters.formatMoney(3538_00L))
        assertEquals("3\u00A0538,50\u00A0₽", Formatters.formatMoney(3538_50L))
        assertEquals("0\u00A0₽", Formatters.formatMoney(0L))
        assertEquals("5 ч 30 мин", Formatters.formatDuration(330))
        assertEquals("5:30", Formatters.formatDurationClock(330))
    }

    @Test
    fun goalRecommendation_suggestsBestHoursAndDaysFromAnalytics() {
        val friday = LocalDate.of(2026, 11, 27) // Friday
        val endAt = epochMs(friday, 20, 0)
        val entry = WorkEntryData(
            id = 1L,
            endAt = endAt,
            durationMin = 120, // 18:00 - 20:00
            startAt = TaxiCalculations.calculateStartAt(endAt, 120),
            incomeKopecks = 3000_00L, // 1500 rub/h
            tipsKopecks = 0L,
            mileageKm = 50.0,
            fuelPriceSnapshot = 60.0,
            fuelConsumptionSnapshot = 9.0,
            fuelCostKopecks = 270_00L,
            createdAt = endAt,
            updatedAt = endAt
        )
        val heatmap = TaxiCalculations.buildHourlyHeatmap(listOf(entry), zone)
        val weekdayStats = TaxiCalculations.buildWeekdayStats(listOf(entry), zone, DayOfWeek.MONDAY)

        val dayGoal = GoalConfig(GoalPeriod.DAY, enabled = true, amountKopecks = 5000_00L, basis = GoalBasis.GROSS)
        val dayProgress = TaxiCalculations.calculateGoalProgress(dayGoal, TaxiCalculations.calculatePeriodMetrics(emptyList()))
        val dayTip = TaxiCalculations.buildGoalRecommendation(
            progress = dayProgress,
            heatmapCells = heatmap,
            weekdayStats = weekdayStats,
            today = friday,
            nowTime = LocalTime.of(15, 0),
            firstDayOfWeek = DayOfWeek.MONDAY
        )
        assertNotNull(dayTip)
        assertTrue(dayTip!!.contains("18:00") || dayTip.contains("19:00"))

        val weekGoal = GoalConfig(GoalPeriod.WEEK, enabled = true, amountKopecks = 30000_00L, basis = GoalBasis.GROSS)
        val weekProgress = TaxiCalculations.calculateGoalProgress(weekGoal, TaxiCalculations.calculatePeriodMetrics(emptyList()))
        val weekTip = TaxiCalculations.buildGoalRecommendation(
            progress = weekProgress,
            heatmapCells = heatmap,
            weekdayStats = weekdayStats,
            today = friday,
            nowTime = LocalTime.of(15, 0),
            firstDayOfWeek = DayOfWeek.MONDAY
        )
        assertNotNull(weekTip)
        assertTrue(weekTip!!.contains("Пт"))
    }

    @Test
    fun splitEntryByCalendarDay_splits12hShiftEndingAt0200Into10hPrevDayAnd2hEndDay() {
        val day1 = LocalDate.of(2026, 12, 13)
        val day2 = LocalDate.of(2026, 12, 14)
        val endAt = epochMs(day2, 2, 0)
        val startAt = TaxiCalculations.calculateStartAt(endAt, 12 * 60) // day1 14:00

        val entry = WorkEntryData(
            id = 42L,
            endAt = endAt,
            durationMin = 12 * 60,
            startAt = startAt,
            incomeKopecks = 12_000_00L,
            tipsKopecks = 600_00L,
            mileageKm = 240.0,
            orders = 24,
            fuelPriceSnapshot = 60.0,
            fuelConsumptionSnapshot = 10.0,
            fuelCostKopecks = 1_440_00L,
            createdAt = endAt,
            updatedAt = endAt,
            extraExpenses = listOf(ExtraExpenseData(title = "Мойка", amountKopecks = 600_00L))
        )

        val slices = TaxiCalculations.splitEntryByCalendarDay(entry, zone)
        assertEquals(2, slices.size)

        val s1 = slices[0]
        val s2 = slices[1]
        assertEquals(day1, s1.date)
        assertEquals(day2, s2.date)
        assertTrue(s1.isSplitAcrossDays)
        assertTrue(s2.isSplitAcrossDays)
        assertEquals(42L, s1.originalEntryId)
        assertEquals(42L, s2.originalEntryId)

        // 10h on day1 (10/12), 2h on day2 (2/12)
        assertEquals(600, s1.entry.durationMin)
        assertEquals(120, s2.entry.durationMin)
        assertEquals(10_000_00L, s1.entry.incomeKopecks)
        assertEquals(2_000_00L, s2.entry.incomeKopecks)
        assertEquals(500_00L, s1.entry.tipsKopecks)
        assertEquals(100_00L, s2.entry.tipsKopecks)
        assertEquals(1_200_00L, s1.entry.fuelCostKopecks)
        assertEquals(240_00L, s2.entry.fuelCostKopecks)
        assertEquals(20, s1.entry.orders)
        assertEquals(4, s2.entry.orders)
        assertEquals(200.0, s1.entry.mileageKm, 0.001)
        assertEquals(40.0, s2.entry.mileageKm, 0.001)
        assertEquals(500_00L, s1.entry.extraExpenses.first().amountKopecks)
        assertEquals(100_00L, s2.entry.extraExpenses.first().amountKopecks)

        // Hourly rate on BOTH days equals the exact shift average (12 600 / 12h = 1 050 rub/h)
        val m1 = TaxiCalculations.calculatePeriodMetrics(listOf(s1.entry))
        val m2 = TaxiCalculations.calculatePeriodMetrics(listOf(s2.entry))
        assertEquals(1_050_00L, m1.grossPerHourKopecks)
        assertEquals(1_050_00L, m2.grossPerHourKopecks)

        // Combining both slices in a wider period preserves exact totals and counts as 1 unique shift
        val combined = TaxiCalculations.calculatePeriodMetrics(slices.map { it.entry })
        assertEquals(1, combined.entryCount)
        assertEquals(12 * 60, combined.durationMin)
        assertEquals(12_600_00L, combined.revenueKopecks)
        assertEquals(24, combined.ordersTotal)
    }

    @Test
    fun splitEntryByCalendarDay_exactMidnightEnd_belongsEntirelyToPrevDay() {
        val day1 = LocalDate.of(2026, 12, 13)
        val day2 = LocalDate.of(2026, 12, 14)
        val endAt = epochMs(day2, 0, 0) // 00:00
        val startAt = TaxiCalculations.calculateStartAt(endAt, 10 * 60) // day1 14:00

        val entry = WorkEntryData(
            id = 7L,
            endAt = endAt,
            durationMin = 10 * 60,
            startAt = startAt,
            incomeKopecks = 8_000_00L,
            tipsKopecks = 0L,
            mileageKm = 150.0,
            fuelPriceSnapshot = 60.0,
            fuelConsumptionSnapshot = 9.0,
            fuelCostKopecks = 810_00L,
            createdAt = endAt,
            updatedAt = endAt
        )

        val slices = TaxiCalculations.splitEntryByCalendarDay(entry, zone)
        assertEquals(1, slices.size)
        assertEquals(day1, slices[0].date)
        assertFalse(slices[0].isSplitAcrossDays)
        assertEquals(8_000_00L, slices[0].entry.incomeKopecks)
    }

    @Test
    fun splitEntryByCalendarDay_nonDivisibleAmountsPreserveExactSum() {
        val day1 = LocalDate.of(2026, 12, 13)
        val day2 = LocalDate.of(2026, 12, 14)
        val endAt = epochMs(day2, 1, 0)
        val startAt = TaxiCalculations.calculateStartAt(endAt, 3 * 60) // 2h day1, 1h day2

        val entry = WorkEntryData(
            id = 99L,
            endAt = endAt,
            durationMin = 180,
            startAt = startAt,
            incomeKopecks = 1_000_01L, // not evenly divisible by 3
            tipsKopecks = 100_01L,
            mileageKm = 100.0,
            orders = 10,
            fuelPriceSnapshot = 60.0,
            fuelConsumptionSnapshot = 9.0,
            fuelCostKopecks = 540_01L,
            createdAt = endAt,
            updatedAt = endAt
        )

        val slices = TaxiCalculations.splitEntryByCalendarDay(entry, zone)
        assertEquals(2, slices.size)
        assertEquals(entry.incomeKopecks, slices.sumOf { it.entry.incomeKopecks })
        assertEquals(entry.tipsKopecks, slices.sumOf { it.entry.tipsKopecks })
        assertEquals(entry.fuelCostKopecks, slices.sumOf { it.entry.fuelCostKopecks })
        assertEquals(entry.durationMin, slices.sumOf { it.entry.durationMin })
        assertEquals(entry.orders, slices.sumOf { it.entry.orders ?: 0 })
    }

    @Test
    fun formatters_durationOver24HoursConvertsToDays() {
        assertEquals("24 ч", Formatters.formatDuration(24 * 60))
        assertEquals("1 д 1 мин", Formatters.formatDuration(24 * 60 + 1))
        assertEquals("1 д 1 ч 30 м", Formatters.formatDuration(25 * 60 + 30))
        assertEquals("2 д", Formatters.formatDuration(48 * 60))
        assertEquals("2 д 4 ч", Formatters.formatDuration(52 * 60))
        assertEquals("~1 д 6 ч", Formatters.formatHoursEstimate(30.0))
        assertEquals("~2 д", Formatters.formatHoursEstimate(48.0))
        assertEquals("~5 ч 30 мин", Formatters.formatHoursEstimate(5.5))
    }

    @Test
    fun mandatoryPayment_countsActiveDaysAndDeductsFromMetricsAndForecast() {
        val today = LocalDate.of(2026, 11, 10)
        val settings = AppSettings(
            dailyMandatoryPaymentEnabled = true,
            dailyMandatoryPaymentKopecks = 2_000_00L,
            dailyMandatoryPaymentTitle = "Аренда",
            dailyMandatoryPaymentStartEpochDay = LocalDate.of(2026, 11, 5).toEpochDay()
        )

        // From Nov 1 to Nov 30, effective start is Nov 5 and capped at today (Nov 10) -> 6 days (5..10)
        val daysInMonthSoFar = TaxiCalculations.countMandatoryPaymentDays(
            periodStart = LocalDate.of(2026, 11, 1),
            periodEnd = LocalDate.of(2026, 11, 30),
            today = today,
            earliestActivityDate = LocalDate.of(2026, 10, 1),
            settings = settings
        )
        assertEquals(6, daysInMonthSoFar)

        // Period strictly before start date -> 0 days
        assertEquals(
            0,
            TaxiCalculations.countMandatoryPaymentDays(
                periodStart = LocalDate.of(2026, 11, 1),
                periodEnd = LocalDate.of(2026, 11, 4),
                today = today,
                earliestActivityDate = LocalDate.of(2026, 10, 1),
                settings = settings
            )
        )

        // Disabled -> 0 days
        assertEquals(
            0,
            TaxiCalculations.countMandatoryPaymentDays(
                periodStart = LocalDate.of(2026, 11, 1),
                periodEnd = LocalDate.of(2026, 11, 10),
                today = today,
                earliestActivityDate = LocalDate.of(2026, 11, 1),
                settings = settings.copy(dailyMandatoryPaymentEnabled = false)
            )
        )

        // Empty entries with mandatory payment still reflect expenses and negative net
        val emptyWithRent = TaxiCalculations.calculatePeriodMetrics(
            entries = emptyList(),
            mandatoryPaymentKopecks = 2_000_00L,
            mandatoryPaymentDays = 1,
            mandatoryPaymentTitle = "Аренда"
        )
        assertEquals(2_000_00L, emptyWithRent.mandatoryPaymentKopecks)
        assertEquals(2_000_00L, emptyWithRent.totalExpensesKopecks)
        assertEquals(-2_000_00L, emptyWithRent.netIncomeKopecks)

        // Month forecast deducts full month's mandatory payment days (Nov 5..Nov 30 = 26 days * 2000 = 52 000)
        val entries = listOf(1, 3, 5, 7, 9).map { day ->
            val endAt = epochMs(LocalDate.of(2026, 11, day), 18, 0)
            WorkEntryData(
                id = day.toLong(),
                endAt = endAt,
                durationMin = 240,
                startAt = TaxiCalculations.calculateStartAt(endAt, 240),
                incomeKopecks = 6_000_00L,
                tipsKopecks = 0L,
                mileageKm = 0.0,
                fuelPriceSnapshot = 60.0,
                fuelConsumptionSnapshot = 9.0,
                fuelCostKopecks = 0L,
                createdAt = endAt,
                updatedAt = endAt
            )
        }
        // 5/10 * 30 = 15 working days * 6000 = 90 000 gross/shift-net, minus 26 * 2000 = 52 000 -> 38 000
        val forecast = TaxiCalculations.calculateMonthForecast(entries, today, zone, settings)
        assertTrue(forecast.hasEnoughData)
        assertEquals(38_000_00L, forecast.projectedMonthNetKopecks)
    }

    @Test
    fun backupSerializer_legacyV13JsonDecodesWithV14Defaults_andRoundTripsV14Fields() {
        // Legacy v1.3 backup JSON without autoFuelCalculationEnabled / dailyMandatoryPayment* fields
        val legacyJson = """
            {
              "schemaVersion": 1,
              "exportedAt": 1760000000000,
              "appVersion": "1.3",
              "settings": {
                "fuelPrice": 58.5,
                "fuelConsumption": 9.2,
                "themeMode": "LIGHT",
                "nightStartMinuteOfDay": 960,
                "nightEndMinuteOfDay": 420,
                "firstDayOfWeek": 1,
                "goals": [
                  { "period": "DAY", "enabled": false, "amountKopecks": 500000, "basis": "NET" },
                  { "period": "WEEK", "enabled": false, "amountKopecks": 3000000, "basis": "NET" },
                  { "period": "MONTH", "enabled": false, "amountKopecks": 12000000, "basis": "NET" }
                ]
              },
              "entries": [],
              "fuelHistory": []
            }
        """.trimIndent()

        val legacyDecoded = BackupSerializer.decodeAndValidate(legacyJson)
        assertTrue(legacyDecoded.isSuccess)
        val legacySettings = legacyDecoded.getOrThrow().settings
        assertEquals(58.5, legacySettings.fuelPrice, 0.001)
        assertTrue(legacySettings.autoFuelCalculationEnabled)
        assertFalse(legacySettings.dailyMandatoryPaymentEnabled)
        assertEquals(0L, legacySettings.dailyMandatoryPaymentKopecks)
        assertEquals("Аренда", legacySettings.dailyMandatoryPaymentTitle)
        assertNull(legacySettings.dailyMandatoryPaymentStartEpochDay)

        // Round-trip v1.4 settings
        val v14Settings = AppSettings(
            fuelPrice = 62.0,
            fuelConsumption = 8.5,
            autoFuelCalculationEnabled = false,
            dailyMandatoryPaymentEnabled = true,
            dailyMandatoryPaymentKopecks = 2_500_00L,
            dailyMandatoryPaymentTitle = "Аренда авто",
            dailyMandatoryPaymentStartEpochDay = LocalDate.of(2026, 11, 1).toEpochDay()
        )
        val encoded = BackupSerializer.encode(v14Settings, emptyList(), emptyList(), appVersion = "1.4")
        val decoded = BackupSerializer.decodeAndValidate(encoded).getOrThrow()
        assertFalse(decoded.settings.autoFuelCalculationEnabled)
        assertTrue(decoded.settings.dailyMandatoryPaymentEnabled)
        assertEquals(2_500_00L, decoded.settings.dailyMandatoryPaymentKopecks)
        assertEquals("Аренда авто", decoded.settings.dailyMandatoryPaymentTitle)
        assertEquals(LocalDate.of(2026, 11, 1).toEpochDay(), decoded.settings.dailyMandatoryPaymentStartEpochDay)
    }
}

