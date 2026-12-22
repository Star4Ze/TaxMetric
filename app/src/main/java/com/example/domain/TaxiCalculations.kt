package com.example.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

object TaxiCalculations {

    const val MIN_DURATION_MIN = 1
    const val MAX_DURATION_MIN = 24 * 60

    /**
     * Вычисляет момент начала работы отсчётом назад от [endAt] на [durationMin] минут.
     */
    fun calculateStartAt(endAt: Long, durationMin: Int): Long {
        require(durationMin in MIN_DURATION_MIN..MAX_DURATION_MIN) {
            "Duration must be between $MIN_DURATION_MIN and $MAX_DURATION_MIN minutes"
        }
        return endAt - durationMin.toLong() * 60_000L
    }

    /**
     * Запись относится к локальной дате окончания работы ([endAt]).
     */
    fun entryLocalDate(endAt: Long, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate {
        return Instant.ofEpochMilli(endAt).atZone(zoneId).toLocalDate()
    }

    /**
     * Распределяет смену пропорционально по календарным дням, если она пересекает полночь.
     * Например, смена 12 часов с окончанием в 02:00 (начало в 14:00 предыдущего дня)
     * раскладывается на 10 часов (10/12 суммы, пробега, топлива и заказов) в предыдущий день
     * и 2 часа (2/12) в день окончания. Сумма частей в точности равна исходной записи.
     */
    fun splitEntryByCalendarDay(
        entry: WorkEntryData,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<DailyWorkSlice> {
        if (entry.endAt <= entry.startAt || entry.durationMin <= 0) {
            return listOf(
                DailyWorkSlice(
                    date = entryLocalDate(entry.endAt, zoneId),
                    originalEntryId = entry.id,
                    isSplitAcrossDays = false,
                    originalDurationMin = entry.durationMin,
                    entry = entry
                )
            )
        }

        data class RawDayPart(
            val date: LocalDate,
            val startMs: Long,
            val endMs: Long,
            val durationMs: Long
        )

        val parts = ArrayList<RawDayPart>(2)
        var cursorMs = entry.startAt
        while (cursorMs < entry.endAt) {
            val cursorZoned = Instant.ofEpochMilli(cursorMs).atZone(zoneId)
            val dayDate = cursorZoned.toLocalDate()
            val nextDayStartMs = dayDate.plusDays(1)
                .atStartOfDay(zoneId)
                .toInstant()
                .toEpochMilli()
            val sliceEndMs = min(entry.endAt, nextDayStartMs)
            val sliceMs = (sliceEndMs - cursorMs).coerceAtLeast(0L)
            if (sliceMs > 0L) {
                parts.add(RawDayPart(dayDate, cursorMs, sliceEndMs, sliceMs))
            }
            cursorMs = if (sliceEndMs > cursorMs) sliceEndMs else cursorMs + 60_000L
        }

        if (parts.size <= 1) {
            val singleDate = parts.firstOrNull()?.date ?: entryLocalDate(entry.endAt, zoneId)
            return listOf(
                DailyWorkSlice(
                    date = singleDate,
                    originalEntryId = entry.id,
                    isSplitAcrossDays = false,
                    originalDurationMin = entry.durationMin,
                    entry = entry
                )
            )
        }

        val weights = parts.map { it.durationMs }
        val totalWeight = weights.sum().coerceAtLeast(1L).toDouble()

        val durations = allocateProportionalLong(entry.durationMin.toLong(), weights).map { it.toInt() }
        val incomes = allocateProportionalLong(entry.incomeKopecks, weights)
        val tips = allocateProportionalLong(entry.tipsKopecks, weights)
        val fuels = allocateProportionalLong(entry.fuelCostKopecks, weights)
        val ordersPerPart = entry.orders?.let { totalOrders ->
            allocateProportionalLong(totalOrders.toLong(), weights).map { it.toInt() }
        }
        val extraExpensesPerExpense = entry.extraExpenses.map { exp ->
            exp to allocateProportionalLong(exp.amountKopecks, weights)
        }

        return parts.mapIndexed { idx, part ->
            val fraction = part.durationMs.toDouble() / totalWeight
            val partExpenses = extraExpensesPerExpense.map { (exp, amounts) ->
                exp.copy(amountKopecks = amounts[idx])
            }
            val slicedEntry = entry.copy(
                startAt = part.startMs,
                endAt = part.endMs,
                durationMin = durations[idx],
                incomeKopecks = incomes[idx],
                tipsKopecks = tips[idx],
                mileageKm = entry.mileageKm * fraction,
                orders = ordersPerPart?.get(idx),
                fuelCostKopecks = fuels[idx],
                extraExpenses = partExpenses
            )
            DailyWorkSlice(
                date = part.date,
                originalEntryId = entry.id,
                isSplitAcrossDays = true,
                originalDurationMin = entry.durationMin,
                entry = slicedEntry
            )
        }
    }

    fun splitEntriesByCalendarDay(
        entries: List<WorkEntryData>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<DailyWorkSlice> {
        if (entries.isEmpty()) return emptyList()
        val result = ArrayList<DailyWorkSlice>(entries.size + 4)
        for (entry in entries) {
            result.addAll(splitEntryByCalendarDay(entry, zoneId))
        }
        return result
    }

    /**
     * Пропорциональное распределение целой суммы методом наибольших остатков (Гамильтона),
     * чтобы сумма всех частей всегда в точности совпадала с исходным значением.
     */
    private fun allocateProportionalLong(total: Long, weights: List<Long>): List<Long> {
        if (weights.isEmpty()) return emptyList()
        if (total == 0L) return List(weights.size) { 0L }
        val totalWeight = weights.sum().coerceAtLeast(1L).toDouble()
        val exact = weights.map { total.toDouble() * it.toDouble() / totalWeight }
        val floors = exact.map { floor(it).toLong() }.toMutableList()
        var remainder = total - floors.sum()
        if (remainder > 0L) {
            val order = exact.indices.sortedByDescending { idx -> exact[idx] - floors[idx] }
            var i = 0
            while (remainder > 0L && i < order.size) {
                floors[order[i]] += 1L
                remainder -= 1L
                i++
            }
        }
        return floors
    }

    /**
     * fuelCost = mileageKm * fuelConsumptionSnapshot / 100 * fuelPriceSnapshot
     * Возвращает стоимость в копейках без накопления ошибки округления.
     */
    fun calculateFuelCostKopecks(
        mileageKm: Double,
        fuelConsumptionPer100Km: Double,
        fuelPriceRub: Double
    ): Long {
        if (mileageKm <= 0.0 || fuelConsumptionPer100Km <= 0.0 || fuelPriceRub <= 0.0) return 0L
        val km = BigDecimal.valueOf(mileageKm)
        val consumption = BigDecimal.valueOf(fuelConsumptionPer100Km)
        val price = BigDecimal.valueOf(fuelPriceRub)
        // rubles = km * consumption * price / 100; kopecks = rubles * 100 = km * consumption * price
        val kopecks = km.multiply(consumption).multiply(price)
            .setScale(0, RoundingMode.HALF_UP)
        return kopecks.toLong().coerceAtLeast(0L)
    }

    /**
     * Конвертирует рубли (строка или Double) в копейки с округлением HALF_UP.
     */
    fun rublesToKopecks(rubles: Double): Long {
        if (rubles <= 0.0 || rubles.isNaN() || rubles.isInfinite()) return 0L
        return BigDecimal.valueOf(rubles)
            .multiply(BigDecimal.valueOf(100))
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()
    }

    fun parseRublesToKopecks(input: String): Long? {
        val cleaned = input.trim().replace(',', '.').replace(" ", "").replace("\u00A0", "")
        if (cleaned.isEmpty()) return 0L
        val bd = cleaned.toBigDecimalOrNull() ?: return null
        if (bd < BigDecimal.ZERO) return null
        return bd.multiply(BigDecimal.valueOf(100))
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()
    }

    fun parseDoubleOrZero(input: String): Double? {
        val cleaned = input.trim().replace(',', '.').replace(" ", "").replace("\u00A0", "")
        if (cleaned.isEmpty()) return 0.0
        val value = cleaned.toDoubleOrNull() ?: return null
        return if (value < 0.0 || value.isNaN() || value.isInfinite()) null else value
    }

    /**
     * Считает количество календарных дней в периоде [periodStart]..[periodEnd],
     * на которые начисляется ежедневный обязательный платёж (например, аренда авто).
     * Будущие дни (после [today]) не учитываются.
     */
    fun countMandatoryPaymentDays(
        periodStart: LocalDate,
        periodEnd: LocalDate,
        today: LocalDate,
        earliestActivityDate: LocalDate?,
        settings: AppSettings
    ): Int {
        if (!settings.dailyMandatoryPaymentEnabled || settings.dailyMandatoryPaymentKopecks <= 0L) {
            return 0
        }
        val effectiveEnd = if (periodEnd.isAfter(today)) today else periodEnd
        if (effectiveEnd.isBefore(periodStart)) return 0

        val activeFrom = settings.dailyMandatoryPaymentStartEpochDay?.let { LocalDate.ofEpochDay(it) }
            ?: earliestActivityDate?.let { if (it.isBefore(today)) it else today }
            ?: today

        val effectiveStart = if (periodStart.isBefore(activeFrom)) activeFrom else periodStart
        if (effectiveEnd.isBefore(effectiveStart)) return 0
        return (ChronoUnit.DAYS.between(effectiveStart, effectiveEnd).toInt() + 1).coerceAtLeast(0)
    }

    /**
     * Считает все производные метрики за период. При делении на 0 возвращает null.
     */
    fun calculatePeriodMetrics(
        entries: List<WorkEntryData>,
        mandatoryPaymentKopecks: Long = 0L,
        mandatoryPaymentDays: Int = 0,
        mandatoryPaymentTitle: String = "Аренда"
    ): PeriodMetrics {
        val safeMandatory = mandatoryPaymentKopecks.coerceAtLeast(0L)
        val safeMandatoryDays = if (safeMandatory > 0L) mandatoryPaymentDays.coerceAtLeast(0) else 0
        if (entries.isEmpty()) {
            return if (safeMandatory > 0L) {
                PeriodMetrics(
                    mandatoryPaymentKopecks = safeMandatory,
                    mandatoryPaymentDays = safeMandatoryDays,
                    mandatoryPaymentTitle = mandatoryPaymentTitle,
                    totalExpensesKopecks = safeMandatory,
                    netIncomeKopecks = -safeMandatory
                )
            } else {
                PeriodMetrics()
            }
        }

        var income = 0L
        var tips = 0L
        var fuel = 0L
        var extra = 0L
        var durationMin = 0
        var mileage = 0.0
        var ordersSum = 0
        var hasOrders = false
        var incomeWithOrders = 0L
        val expensesByTitle = linkedMapOf<String, Long>()

        for (entry in entries) {
            income += entry.incomeKopecks
            tips += entry.tipsKopecks
            fuel += entry.fuelCostKopecks
            durationMin += entry.durationMin
            mileage += entry.mileageKm

            for (exp in entry.extraExpenses) {
                extra += exp.amountKopecks
                val key = exp.title.trim().ifEmpty { "Прочее" }
                expensesByTitle[key] = (expensesByTitle[key] ?: 0L) + exp.amountKopecks
            }

            val entryOrders = entry.orders
            if (entryOrders != null && entryOrders > 0) {
                hasOrders = true
                ordersSum += entryOrders
                incomeWithOrders += entry.incomeKopecks
            }
        }

        val revenue = income + tips
        val totalExpenses = fuel + extra + safeMandatory
        val netIncome = revenue - totalExpenses

        val hours = durationMin / 60.0
        val grossPerHour = if (hours > 0.0) (revenue / hours).roundToLong() else null
        val netPerHour = if (hours > 0.0) (netIncome / hours).roundToLong() else null
        val grossPerKm = if (mileage > 0.0) (revenue / mileage).roundToLong() else null
        val tipsShare = if (revenue > 0L) (tips.toDouble() / revenue.toDouble()) * 100.0 else null
        val avgCheck = if (hasOrders && ordersSum > 0) {
            (incomeWithOrders.toDouble() / ordersSum.toDouble()).roundToLong()
        } else {
            null
        }

        val sortedExtraByTitle = expensesByTitle.entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }

        val seenNonZeroIds = HashSet<Long>(entries.size)
        var uniqueEntryCount = 0
        for (entry in entries) {
            if (entry.id == 0L) {
                uniqueEntryCount++
            } else if (seenNonZeroIds.add(entry.id)) {
                uniqueEntryCount++
            }
        }

        return PeriodMetrics(
            entryCount = uniqueEntryCount,
            incomeKopecks = income,
            tipsKopecks = tips,
            revenueKopecks = revenue,
            fuelCostKopecks = fuel,
            mandatoryPaymentKopecks = safeMandatory,
            mandatoryPaymentDays = safeMandatoryDays,
            mandatoryPaymentTitle = mandatoryPaymentTitle,
            extraExpensesKopecks = extra,
            totalExpensesKopecks = totalExpenses,
            netIncomeKopecks = netIncome,
            durationMin = durationMin,
            mileageKm = mileage,
            grossPerHourKopecks = grossPerHour,
            netPerHourKopecks = netPerHour,
            grossPerKmKopecks = grossPerKm,
            tipsSharePercent = tipsShare,
            ordersTotal = if (hasOrders) ordersSum else null,
            avgCheckKopecks = avgCheck,
            extraExpensesByTitle = sortedExtraByTitle
        )
    }

    /**
     * Распределение дохода и времени по календарным часам [startAt, endAt] с переходом через полночь.
     */
    fun buildHourlyHeatmap(
        entries: List<WorkEntryData>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<HeatmapCell> {
        val revenueAcc = Array(7) { DoubleArray(24) }
        val minutesAcc = Array(7) { DoubleArray(24) }

        for (entry in entries) {
            val totalMs = (entry.endAt - entry.startAt).coerceAtLeast(1L)
            if (entry.endAt <= entry.startAt) continue
            val totalRevenue = entry.revenueKopecks.toDouble()

            var cursorMs = entry.startAt
            while (cursorMs < entry.endAt) {
                val cursorZoned = Instant.ofEpochMilli(cursorMs).atZone(zoneId)
                val nextHourStartMs = cursorZoned
                    .truncatedTo(ChronoUnit.HOURS)
                    .plusHours(1)
                    .toInstant()
                    .toEpochMilli()

                val sliceEndMs = min(entry.endAt, nextHourStartMs)
                val sliceMs = (sliceEndMs - cursorMs).coerceAtLeast(0L)
                if (sliceMs > 0L) {
                    val fraction = sliceMs.toDouble() / totalMs.toDouble()
                    val dayIdx = cursorZoned.dayOfWeek.value - 1 // 0..6 (Mon..Sun)
                    val hourIdx = cursorZoned.hour // 0..23
                    revenueAcc[dayIdx][hourIdx] += totalRevenue * fraction
                    minutesAcc[dayIdx][hourIdx] += sliceMs.toDouble() / 60_000.0
                }
                cursorMs = if (sliceEndMs > cursorMs) sliceEndMs else cursorMs + 60_000L
            }
        }

        val cells = ArrayList<HeatmapCell>(7 * 24)
        for (dayIdx in 0 until 7) {
            val dow = DayOfWeek.of(dayIdx + 1)
            for (hour in 0 until 24) {
                val mins = minutesAcc[dayIdx][hour]
                val revKopecks = revenueAcc[dayIdx][hour].roundToLong()
                val perHour = if (mins > 0.001) {
                    (revenueAcc[dayIdx][hour] / (mins / 60.0)).roundToLong()
                } else {
                    null
                }
                cells.add(
                    HeatmapCell(
                        dayOfWeek = dow,
                        hourOfDay = hour,
                        distributedRevenueKopecks = revKopecks,
                        distributedMinutes = mins,
                        revenuePerHourKopecks = perHour,
                        isUnreliable = mins > 0.0 && mins < 60.0
                    )
                )
            }
        }
        return cells
    }

    /**
     * Средняя дневная выручка по дням недели.
     */
    fun buildWeekdayStats(
        entries: List<WorkEntryData>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY
    ): List<WeekdayStat> {
        val dailyRevenue = splitEntriesByCalendarDay(entries, zoneId)
            .groupBy { it.date }
            .mapValues { (_, list) -> list.sumOf { it.entry.revenueKopecks } }

        val byDow = dailyRevenue.entries.groupBy { it.key.dayOfWeek }

        val orderedDays = orderedDaysOfWeek(firstDayOfWeek)
        val raw = orderedDays.map { dow ->
            val days = byDow[dow].orEmpty()
            val avg = if (days.isNotEmpty()) {
                (days.sumOf { it.value }.toDouble() / days.size.toDouble()).roundToLong()
            } else {
                0L
            }
            WeekdayStat(
                dayOfWeek = dow,
                avgDailyRevenueKopecks = avg,
                workingDaysCount = days.size,
                isBest = false
            )
        }

        val maxAvg = raw.maxOfOrNull { it.avgDailyRevenueKopecks } ?: 0L
        return if (maxAvg > 0L) {
            raw.map { it.copy(isBest = it.avgDailyRevenueKopecks == maxAvg) }
        } else {
            raw
        }
    }

    /**
     * Топ-3 лучших часа суток по ₽/час (по распределённым данным).
     */
    fun buildBestStartHours(
        heatmapCells: List<HeatmapCell>,
        topN: Int = 3
    ): List<BestStartHour> {
        val byHour = heatmapCells.groupBy { it.hourOfDay }
        val candidates = byHour.mapNotNull { (hour, cells) ->
            val totalMins = cells.sumOf { it.distributedMinutes }
            if (totalMins <= 0.001) return@mapNotNull null
            val totalRev = cells.sumOf { it.distributedRevenueKopecks }
            val perHour = (totalRev.toDouble() / (totalMins / 60.0)).roundToLong()
            BestStartHour(
                startHour = hour,
                endHour = (hour + 1) % 24,
                revenuePerHourKopecks = perHour,
                totalMinutes = totalMins
            )
        }

        // Prefer hours with >= 60 min data if available, otherwise include all with data
        val reliable = candidates.filter { it.totalMinutes >= 60.0 }
        val pool = if (reliable.size >= topN) reliable else candidates
        return pool.sortedByDescending { it.revenuePerHourKopecks }.take(topN)
    }

    /**
     * Прогноз чистого дохода за текущий месяц.
     * Минимум 3 рабочих дня данных в месяце, иначе hasEnoughData = false.
     * Учитывает ежедневный обязательный платёж за все активные календарные дни месяца.
     */
    fun calculateMonthForecast(
        entries: List<WorkEntryData>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        settings: AppSettings = AppSettings()
    ): MonthForecast {
        val yearMonth = YearMonth.from(today)
        val allSlices = splitEntriesByCalendarDay(entries, zoneId)
        val earliestDate = allSlices.minOfOrNull { it.date }
        val monthSlices = allSlices.filter {
            it.date.year == yearMonth.year && it.date.month == yearMonth.month && !it.date.isAfter(today)
        }
        val byDay = monthSlices.groupBy { it.date }
        val workingDaysSoFar = byDay.size
        if (workingDaysSoFar < 3) {
            return MonthForecast(
                hasEnoughData = false,
                workingDaysSoFar = workingDaysSoFar,
                expectedWorkingDays = 0.0,
                avgNetPerWorkingDayKopecks = 0L,
                projectedMonthNetKopecks = 0L
            )
        }

        val totalShiftNet = byDay.values.sumOf { dayList -> dayList.sumOf { it.entry.netIncomeKopecks } }
        val avgShiftNetPerWorkingDay = (totalShiftNet.toDouble() / workingDaysSoFar.toDouble()).roundToLong()

        val daysElapsed = today.dayOfMonth.coerceAtLeast(1)
        val totalDaysInMonth = yearMonth.lengthOfMonth()
        val workingDayShare = workingDaysSoFar.toDouble() / daysElapsed.toDouble()
        val expectedWorkingDays = (workingDayShare * totalDaysInMonth.toDouble())
            .coerceIn(workingDaysSoFar.toDouble(), totalDaysInMonth.toDouble())

        val monthStart = yearMonth.atDay(1)
        val monthEnd = yearMonth.atEndOfMonth()
        val fullMonthMandatoryDays = countMandatoryPaymentDays(
            periodStart = monthStart,
            periodEnd = monthEnd,
            today = monthEnd,
            earliestActivityDate = earliestDate,
            settings = settings
        )
        val fullMonthMandatoryKopecks = fullMonthMandatoryDays.toLong() * settings.dailyMandatoryPaymentKopecks
        val projected = (avgShiftNetPerWorkingDay.toDouble() * expectedWorkingDays).roundToLong() - fullMonthMandatoryKopecks
        val effectiveAvgNet = (projected.toDouble() / expectedWorkingDays.coerceAtLeast(1.0)).roundToLong()

        return MonthForecast(
            hasEnoughData = true,
            workingDaysSoFar = workingDaysSoFar,
            expectedWorkingDays = expectedWorkingDays,
            avgNetPerWorkingDayKopecks = if (fullMonthMandatoryKopecks > 0L) effectiveAvgNet else avgShiftNetPerWorkingDay,
            projectedMonthNetKopecks = projected
        )
    }

    /**
     * Расчёт прогресса цели и оценки оставшихся часов при среднем ₽/час за период.
     */
    fun calculateGoalProgress(
        goal: GoalConfig,
        periodMetrics: PeriodMetrics,
        fallbackRatePerHourKopecks: Long? = null
    ): GoalProgress {
        val current = when (goal.basis) {
            GoalBasis.GROSS -> periodMetrics.revenueKopecks
            GoalBasis.NET -> periodMetrics.netIncomeKopecks
        }
        val target = goal.amountKopecks.coerceAtLeast(1L)
        val remaining = max(0L, target - current)
        val fraction = (current.toFloat() / target.toFloat()).coerceIn(0f, 1f)
        val percent = ((current.toDouble() / target.toDouble()) * 100.0).roundToLong().toInt().coerceAtLeast(0)

        val ratePerHour = when (goal.basis) {
            GoalBasis.GROSS -> periodMetrics.grossPerHourKopecks
            GoalBasis.NET -> periodMetrics.netPerHourKopecks
        } ?: fallbackRatePerHourKopecks

        val estimatedHoursLeft = if (remaining == 0L) {
            0.0
        } else if (ratePerHour != null && ratePerHour > 0L) {
            remaining.toDouble() / ratePerHour.toDouble()
        } else {
            null
        }

        return GoalProgress(
            goal = goal,
            currentKopecks = current,
            remainingKopecks = remaining,
            progressFraction = fraction,
            percentInt = percent,
            estimatedHoursLeft = estimatedHoursLeft
        )
    }

    /**
     * Подсказка на основе истории аналитики: в какое время сегодня или в какие дни
     * недели/месяца лучше выйти, чтобы закрыть оставшуюся часть цели.
     */
    fun buildGoalRecommendation(
        progress: GoalProgress,
        heatmapCells: List<HeatmapCell>,
        weekdayStats: List<WeekdayStat>,
        today: LocalDate,
        nowTime: LocalTime,
        firstDayOfWeek: DayOfWeek
    ): String? {
        if (!progress.goal.enabled || progress.remainingKopecks <= 0L) return null

        return when (progress.goal.period) {
            GoalPeriod.DAY -> {
                val nowHour = nowTime.hour
                val todayDow = today.dayOfWeek
                // First try upcoming hours on today's weekday
                val todayUpcoming = heatmapCells
                    .filter { it.dayOfWeek == todayDow && it.hourOfDay >= nowHour && (it.revenuePerHourKopecks ?: 0L) > 0L }
                    .sortedByDescending { it.revenuePerHourKopecks }

                val chosenSlots = if (todayUpcoming.isNotEmpty()) {
                    todayUpcoming.take(2)
                } else {
                    // Fallback: overall best upcoming hours across all weekdays
                    heatmapCells
                        .filter { it.hourOfDay >= nowHour && (it.revenuePerHourKopecks ?: 0L) > 0L }
                        .groupBy { it.hourOfDay }
                        .mapNotNull { (hour, list) ->
                            val mins = list.sumOf { it.distributedMinutes }
                            if (mins <= 0.0) null else {
                                val rev = list.sumOf { it.distributedRevenueKopecks }
                                val rate = (rev.toDouble() / (mins / 60.0)).roundToLong()
                                HeatmapCell(todayDow, hour, rev, mins, rate, mins < 60.0)
                            }
                        }
                        .sortedByDescending { it.revenuePerHourKopecks }
                        .take(2)
                }

                if (chosenSlots.isEmpty()) return null
                val topRate = chosenSlots.first().revenuePerHourKopecks ?: return null
                val hoursStr = chosenSlots
                    .sortedBy { it.hourOfDay }
                    .joinToString(", ") { "%02d:00–%02d:00".format(it.hourOfDay, (it.hourOfDay + 1) % 24) }
                "По аналитике сегодня выгоднее выйти: $hoursStr (до ${Formatters.formatHourlyRate(topRate)})"
            }

            GoalPeriod.WEEK -> {
                val weekStart = startOfWeek(today, firstDayOfWeek)
                val weekEnd = weekStart.plusDays(6)
                val remainingDays = mutableListOf<DayOfWeek>()
                var cursor = today
                while (!cursor.isAfter(weekEnd)) {
                    remainingDays.add(cursor.dayOfWeek)
                    cursor = cursor.plusDays(1)
                }
                val statsByDow = weekdayStats.associateBy { it.dayOfWeek }
                val ranked = remainingDays
                    .mapNotNull { dow -> statsByDow[dow] }
                    .filter { it.workingDaysCount > 0 && it.avgDailyRevenueKopecks > 0L }
                    .sortedByDescending { it.avgDailyRevenueKopecks }
                    .take(2)

                if (ranked.isEmpty()) return null
                val daysStr = ranked.joinToString(", ") { Formatters.shortWeekday(it.dayOfWeek) }
                val bestAvg = ranked.first().avgDailyRevenueKopecks
                "Лучшие оставшиеся дни недели: $daysStr (в среднем до ${Formatters.formatMoney(bestAvg)}/день)"
            }

            GoalPeriod.MONTH -> {
                val ranked = weekdayStats
                    .filter { it.workingDaysCount > 0 && it.avgDailyRevenueKopecks > 0L }
                    .sortedByDescending { it.avgDailyRevenueKopecks }
                    .take(3)
                if (ranked.isEmpty()) return null
                val daysStr = ranked.joinToString(", ") { Formatters.shortWeekday(it.dayOfWeek) }
                val bestAvg = ranked.first().avgDailyRevenueKopecks
                "Лучшие дни для выхода в этом месяце: $daysStr (до ${Formatters.formatMoney(bestAvg)}/день)"
            }
        }
    }

    /**
     * Процентное изменение относительно предыдущего периода: (current - prev) / prev * 100.
     * Возвращает null если прошлый период равен 0.
     */
    fun calculateDeltaPercent(current: Long, previous: Long): Double? {
        if (previous == 0L) return null
        return ((current - previous).toDouble() / kotlin.math.abs(previous.toDouble())) * 100.0
    }

    /**
     * Проверка, активна ли ночная тема в режиме "Авто по времени".
     * Корректно обрабатывает переход через полночь (например 16:00 -> 07:00).
     */
    fun isAutoNightThemeActive(
        nowTime: LocalTime,
        nightStartMinuteOfDay: Int,
        nightEndMinuteOfDay: Int
    ): Boolean {
        val nowMin = nowTime.hour * 60 + nowTime.minute
        val start = ((nightStartMinuteOfDay % 1440) + 1440) % 1440
        val end = ((nightEndMinuteOfDay % 1440) + 1440) % 1440
        if (start == end) return false
        return if (start > end) {
            // Overnight interval e.g. 16:00 (960) to 07:00 (420)
            nowMin >= start || nowMin < end
        } else {
            // Same-day interval e.g. 09:00 to 17:00
            nowMin in start until end
        }
    }

    fun startOfWeek(date: LocalDate, firstDayOfWeek: DayOfWeek): LocalDate {
        return date.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
    }

    fun orderedDaysOfWeek(firstDayOfWeek: DayOfWeek): List<DayOfWeek> {
        val startIdx = firstDayOfWeek.value - 1
        return (0 until 7).map { offset ->
            DayOfWeek.of(((startIdx + offset) % 7) + 1)
        }
    }

    /**
     * Строит бакеты для столбчатой диаграммы Сравнения (по дням, неделям или месяцам).
     */
    fun buildComparisonBuckets(
        entries: List<WorkEntryData>,
        granularity: AnalyticsGranularity,
        anchorDate: LocalDate,
        today: LocalDate,
        firstDayOfWeek: DayOfWeek,
        zoneId: ZoneId = ZoneId.systemDefault(),
        settings: AppSettings = AppSettings()
    ): List<PeriodBarBucket> {
        val slices = splitEntriesByCalendarDay(entries, zoneId)
        val byDate = slices.groupBy({ it.date }, { it.entry })
        val earliestEntryDate = byDate.keys.minOrNull()
        val mandatoryTitle = settings.effectiveMandatoryPaymentTitle

        return when (granularity) {
            AnalyticsGranularity.DAY -> {
                val endDate = if (anchorDate.isAfter(today)) anchorDate else today
                val defaultStart = endDate.minusDays(29)
                val startDate = if (earliestEntryDate != null && earliestEntryDate.isBefore(defaultStart)) {
                    val capped = endDate.minusDays(89)
                    if (earliestEntryDate.isBefore(capped)) capped else earliestEntryDate
                } else {
                    defaultStart
                }
                val daysCount = ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1
                (0 until daysCount).map { i ->
                    val date = startDate.plusDays(i.toLong())
                    val dayEntries = byDate[date].orEmpty()
                    val mDays = countMandatoryPaymentDays(date, date, today, earliestEntryDate, settings)
                    PeriodBarBucket(
                        id = "D:$date",
                        label = Formatters.formatDayShortMonth(date),
                        fullTitle = Formatters.formatDateHeader(date, today),
                        startDate = date,
                        endDate = date,
                        metrics = calculatePeriodMetrics(
                            entries = dayEntries,
                            mandatoryPaymentKopecks = mDays.toLong() * settings.dailyMandatoryPaymentKopecks,
                            mandatoryPaymentDays = mDays,
                            mandatoryPaymentTitle = mandatoryTitle
                        ),
                        entries = dayEntries,
                        isCurrent = date == today
                    )
                }
            }

            AnalyticsGranularity.WEEK -> {
                val currentWeekStart = startOfWeek(today, firstDayOfWeek)
                val anchorWeekStart = startOfWeek(anchorDate, firstDayOfWeek)
                val endWeekStart = if (anchorWeekStart.isAfter(currentWeekStart)) anchorWeekStart else currentWeekStart
                val startWeekStart = endWeekStart.minusWeeks(11)
                (0 until 12).map { i ->
                    val wStart = startWeekStart.plusWeeks(i.toLong())
                    val wEnd = wStart.plusDays(6)
                    val weekEntries = slices
                        .filter { !it.date.isBefore(wStart) && !it.date.isAfter(wEnd) }
                        .map { it.entry }
                    val mDays = countMandatoryPaymentDays(wStart, wEnd, today, earliestEntryDate, settings)
                    PeriodBarBucket(
                        id = "W:$wStart",
                        label = Formatters.formatWeekShortRange(wStart, wEnd),
                        fullTitle = Formatters.formatWeekFullTitle(wStart, wEnd),
                        startDate = wStart,
                        endDate = wEnd,
                        metrics = calculatePeriodMetrics(
                            entries = weekEntries,
                            mandatoryPaymentKopecks = mDays.toLong() * settings.dailyMandatoryPaymentKopecks,
                            mandatoryPaymentDays = mDays,
                            mandatoryPaymentTitle = mandatoryTitle
                        ),
                        entries = weekEntries,
                        isCurrent = wStart == currentWeekStart
                    )
                }
            }

            AnalyticsGranularity.MONTH -> {
                val currentYm = YearMonth.from(today)
                val anchorYm = YearMonth.from(anchorDate)
                val endYm = if (anchorYm.isAfter(currentYm)) anchorYm else currentYm
                val startYm = endYm.minusMonths(11)
                (0 until 12).map { i ->
                    val ym = startYm.plusMonths(i.toLong())
                    val mStart = ym.atDay(1)
                    val mEnd = ym.atEndOfMonth()
                    val monthEntries = slices
                        .filter { !it.date.isBefore(mStart) && !it.date.isAfter(mEnd) }
                        .map { it.entry }
                    val mDays = countMandatoryPaymentDays(mStart, mEnd, today, earliestEntryDate, settings)
                    PeriodBarBucket(
                        id = "M:$ym",
                        label = Formatters.formatMonthShort(ym),
                        fullTitle = Formatters.formatMonthFullTitle(ym, today.year),
                        startDate = mStart,
                        endDate = mEnd,
                        metrics = calculatePeriodMetrics(
                            entries = monthEntries,
                            mandatoryPaymentKopecks = mDays.toLong() * settings.dailyMandatoryPaymentKopecks,
                            mandatoryPaymentDays = mDays,
                            mandatoryPaymentTitle = mandatoryTitle
                        ),
                        entries = monthEntries,
                        isCurrent = ym == currentYm
                    )
                }
            }
        }
    }
}
