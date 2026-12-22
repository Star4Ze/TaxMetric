package com.example.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object Formatters {
    private val RU_LOCALE: Locale = Locale.forLanguageTag("ru-RU")
    private const val NBSP = '\u00A0'

    private val intSymbols = DecimalFormatSymbols(RU_LOCALE).apply {
        groupingSeparator = NBSP
        decimalSeparator = ','
    }

    private val intFormatLocal = ThreadLocal.withInitial { DecimalFormat("#,##0", intSymbols) }
    private val decimal2FormatLocal = ThreadLocal.withInitial { DecimalFormat("#,##0.00", intSymbols) }
    private val decimal1FormatLocal = ThreadLocal.withInitial { DecimalFormat("#,##0.#", intSymbols) }

    private fun intFormat(): DecimalFormat = intFormatLocal.get()!!
    private fun decimal2Format(): DecimalFormat = decimal2FormatLocal.get()!!
    private fun decimal1Format(): DecimalFormat = decimal1FormatLocal.get()!!

    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", RU_LOCALE)
    private val dayMonthGenitiveFormatter = DateTimeFormatter.ofPattern("d MMMM", RU_LOCALE)
    private val dayShortMonthFormatter = DateTimeFormatter.ofPattern("d MMM", RU_LOCALE)
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("d MMM, HH:mm", RU_LOCALE)

    /**
     * Форматирование денег: целые рубли с неразрывным пробелом «3 538 ₽».
     * Копейки показываются, только если они ненулевые.
     */
    fun formatMoney(kopecks: Long): String {
        val negative = kopecks < 0L
        val absKop = abs(kopecks)
        val rub = absKop / 100L
        val kop = absKop % 100L
        val formatted = if (kop == 0L) {
            intFormat().format(rub)
        } else {
            decimal2Format().format(absKop / 100.0)
        }
        val sign = if (negative) "−" else ""
        return "$sign$formatted${NBSP}₽"
    }

    /**
     * Компактное отображение над столбиками графика (без символа ₽).
     */
    fun formatMoneyCompact(kopecks: Long): String {
        if (kopecks == 0L) return "0"
        val negative = kopecks < 0L
        val absRub = abs(kopecks) / 100.0
        val sign = if (negative) "−" else ""
        return when {
            absRub >= 100_000 -> "${sign}${decimal1Format().format(absRub / 1000.0)}к"
            absRub >= 10_000 -> "${sign}${intFormat().format(absRub.roundToLong())}"
            else -> "${sign}${intFormat().format(absRub.roundToLong())}"
        }
    }

    fun formatMoneyForInput(kopecks: Long): String {
        if (kopecks == 0L) return ""
        val rub = kopecks / 100L
        val kop = abs(kopecks % 100L)
        return if (kop == 0L) {
            rub.toString()
        } else {
            String.format(Locale.US, "%.2f", kopecks / 100.0)
        }
    }

    fun formatHourlyRate(kopecksPerHour: Long?): String {
        if (kopecksPerHour == null) return "—"
        return "${formatMoney(kopecksPerHour)}/ч"
    }

    fun formatHourlyRateLong(kopecksPerHour: Long?): String {
        if (kopecksPerHour == null) return "— ₽ в час"
        return "${formatMoney(kopecksPerHour)} в час"
    }

    fun formatPerKm(kopecksPerKm: Long?): String {
        if (kopecksPerKm == null) return "—"
        return "${formatMoney(kopecksPerKm)}/км"
    }

    fun formatDuration(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        if (safe > 24 * 60) {
            val d = safe / (24 * 60)
            val remAfterDays = safe % (24 * 60)
            val h = remAfterDays / 60
            val m = remAfterDays % 60
            return when {
                h > 0 && m > 0 -> "$d д $h ч $m м"
                h > 0 -> "$d д $h ч"
                m > 0 -> "$d д $m мин"
                else -> "$d д"
            }
        }
        val h = safe / 60
        val m = safe % 60
        return when {
            h > 0 && m > 0 -> "$h ч $m мин"
            h > 0 -> "$h ч"
            else -> "$m мин"
        }
    }

    fun formatDurationClock(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return String.format(Locale.US, "%d:%02d", h, m)
    }

    fun formatMileage(km: Double): String {
        val safe = km.coerceAtLeast(0.0)
        return "${decimal1Format().format(safe)}${NBSP}км"
    }

    fun formatDoubleTrimmed(value: Double): String {
        return decimal1Format().format(value)
    }

    fun formatPercent(value: Double?): String {
        if (value == null) return "—"
        return "${decimal1Format().format(value)}%"
    }

    fun formatDeltaPercent(delta: Double?): String? {
        if (delta == null) return null
        val rounded = delta.roundToLong()
        val sign = if (rounded > 0) "+" else if (rounded < 0) "−" else ""
        return "$sign${abs(rounded)}%"
    }

    fun formatTime(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return Instant.ofEpochMilli(epochMs).atZone(zoneId).format(timeFormatter)
    }

    fun formatMinuteOfDay(minuteOfDay: Int): String {
        val normalized = ((minuteOfDay % 1440) + 1440) % 1440
        return String.format(Locale.US, "%02d:%02d", normalized / 60, normalized % 60)
    }

    fun formatDateTime(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return Instant.ofEpochMilli(epochMs).atZone(zoneId).format(dateTimeFormatter)
    }

    fun formatDateHeader(date: LocalDate, today: LocalDate = LocalDate.now()): String {
        return when (date) {
            today -> "Сегодня"
            today.minusDays(1) -> "Вчера"
            else -> {
                val dm = date.format(dayMonthGenitiveFormatter)
                val dow = shortWeekday(date.dayOfWeek).lowercase(RU_LOCALE)
                "$dm, $dow"
            }
        }
    }

    fun formatDayShortMonth(date: LocalDate): String {
        val raw = date.format(dayShortMonthFormatter).replace(".", "")
        return raw.replaceFirstChar { it.uppercase(RU_LOCALE) }
    }

    fun formatWeekShortRange(start: LocalDate, end: LocalDate): String {
        return "${start.dayOfMonth}–${end.dayOfMonth}"
    }

    fun formatWeekFullTitle(start: LocalDate, end: LocalDate): String {
        return if (start.month == end.month) {
            val monthShort = end.month.getDisplayName(TextStyle.SHORT, RU_LOCALE).replace(".", "")
            "Неделя ${start.dayOfMonth}–${end.dayOfMonth} $monthShort."
        } else {
            val sMonth = start.month.getDisplayName(TextStyle.SHORT, RU_LOCALE).replace(".", "")
            val eMonth = end.month.getDisplayName(TextStyle.SHORT, RU_LOCALE).replace(".", "")
            "Неделя ${start.dayOfMonth} $sMonth – ${end.dayOfMonth} $eMonth"
        }
    }

    fun formatMonthShort(ym: YearMonth): String {
        return ym.month.getDisplayName(TextStyle.SHORT_STANDALONE, RU_LOCALE)
            .replace(".", "")
            .replaceFirstChar { it.uppercase(RU_LOCALE) }
    }

    fun formatMonthShort3(ym: YearMonth): String = when (ym.month) {
        Month.JANUARY -> "Янв"
        Month.FEBRUARY -> "Фев"
        Month.MARCH -> "Мар"
        Month.APRIL -> "Апр"
        Month.MAY -> "Май"
        Month.JUNE -> "Июн"
        Month.JULY -> "Июл"
        Month.AUGUST -> "Авг"
        Month.SEPTEMBER -> "Сен"
        Month.OCTOBER -> "Окт"
        Month.NOVEMBER -> "Ноя"
        Month.DECEMBER -> "Дек"
    }

    fun formatMonthFullTitle(ym: YearMonth, currentYear: Int): String {
        val monthName = ym.month.getDisplayName(TextStyle.FULL_STANDALONE, RU_LOCALE)
            .replaceFirstChar { it.uppercase(RU_LOCALE) }
        return if (ym.year == currentYear) monthName else "$monthName ${ym.year}"
    }

    fun shortWeekday(dow: DayOfWeek): String = when (dow) {
        DayOfWeek.MONDAY -> "Пн"
        DayOfWeek.TUESDAY -> "Вт"
        DayOfWeek.WEDNESDAY -> "Ср"
        DayOfWeek.THURSDAY -> "Чт"
        DayOfWeek.FRIDAY -> "Пт"
        DayOfWeek.SATURDAY -> "Сб"
        DayOfWeek.SUNDAY -> "Вс"
    }

    fun fullWeekday(dow: DayOfWeek): String = when (dow) {
        DayOfWeek.MONDAY -> "Понедельник"
        DayOfWeek.TUESDAY -> "Вторник"
        DayOfWeek.WEDNESDAY -> "Среда"
        DayOfWeek.THURSDAY -> "Четверг"
        DayOfWeek.FRIDAY -> "Пятница"
        DayOfWeek.SATURDAY -> "Суббота"
        DayOfWeek.SUNDAY -> "Воскресенье"
    }

    fun formatHoursEstimate(hours: Double?): String {
        if (hours == null) return "—"
        if (hours <= 0.0) return "Цель достигнута"
        val totalMinutes = (hours * 60.0).roundToLong().toInt()
        return "~${formatDuration(totalMinutes)}"
    }
}
