package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.Formatters
import com.example.domain.TaxiCalculations
import com.example.ui.HistoryFilterPreset
import com.example.ui.theme.TaxiTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Кастомный календарь с отображением заработанной суммы под каждой датой.
 * - В режиме одиночного выбора ([isRangeMode] = false, Аналитика): нажатие на дату сразу применяет её и закрывает лист.
 * - В режиме выбора периода ([isRangeMode] = true, История): быстрые кнопки-пресеты применяются в одно нажатие;
 *   в календаре 1-е нажатие задаёт начало диапазона (повторное нажатие на тот же день или выбор 2-го дня сразу применяет период).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyEarningsCalendarSheet(
    dailyRevenueMap: Map<LocalDate, Long>,
    today: LocalDate,
    firstDayOfWeek: DayOfWeek,
    isRangeMode: Boolean,
    initialSelectedDate: LocalDate = today,
    activePreset: HistoryFilterPreset? = null,
    initialRangeStart: LocalDate? = null,
    initialRangeEnd: LocalDate? = null,
    onSelectPreset: ((HistoryFilterPreset) -> Unit)? = null,
    onSelectSingleDate: ((LocalDate) -> Unit)? = null,
    onSelectRange: ((LocalDate, LocalDate) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val colors = TaxiTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var visibleMonth by remember(initialSelectedDate) {
        mutableStateOf(YearMonth.from(initialRangeStart ?: initialSelectedDate))
    }
    var pendingStart by remember { mutableStateOf<LocalDate?>(null) }

    val orderedDays = remember(firstDayOfWeek) { TaxiCalculations.orderedDaysOfWeek(firstDayOfWeek) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.cardSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            // Instant 1-tap quick period chips in History range mode
            if (isRangeMode && onSelectPreset != null) {
                val quickPresets = listOf(
                    HistoryFilterPreset.ALL,
                    HistoryFilterPreset.TODAY,
                    HistoryFilterPreset.WEEK,
                    HistoryFilterPreset.MONTH
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickPresets.forEach { preset ->
                        val isSelected = activePreset == preset
                        Surface(
                            onClick = {
                                onSelectPreset(preset)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) colors.accentYellow else colors.cardTonal,
                            modifier = Modifier.testTag("calendar_preset_${preset.name.lowercase()}")
                        ) {
                            Text(
                                text = preset.titleRu,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) colors.onAccentYellow else colors.primaryText,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Month navigation header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { visibleMonth = visibleMonth.minusMonths(1) },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Предыдущий месяц",
                        tint = colors.primaryText
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = Formatters.formatMonthFullTitle(visibleMonth, today.year),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText
                    )
                    if (isRangeMode) {
                        Text(
                            text = if (pendingStart == null) {
                                "Выберите 2 дня для периода или дважды на 1 день"
                            } else {
                                "С ${Formatters.formatDayShortMonth(pendingStart!!)} — нажмите 2-ю дату (или ту же для 1 дня)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.accentBlue,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                IconButton(
                    onClick = { visibleMonth = visibleMonth.plusMonths(1) },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Следующий месяц",
                        tint = colors.primaryText
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Weekday header row
            Row(modifier = Modifier.fillMaxWidth()) {
                orderedDays.forEach { dow ->
                    Text(
                        text = Formatters.shortWeekday(dow),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Calendar day grid (6 rows max)
            val firstOfMonth = visibleMonth.atDay(1)
            val leadingEmpty = orderedDays.indexOf(firstOfMonth.dayOfWeek).coerceAtLeast(0)
            val daysInMonth = visibleMonth.lengthOfMonth()
            val totalCells = ((leadingEmpty + daysInMonth + 6) / 7) * 7
            val rows = totalCells / 7

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (row in 0 until rows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        for (col in 0 until 7) {
                            val cellIndex = row * 7 + col
                            val dayNum = cellIndex - leadingEmpty + 1
                            if (dayNum !in 1..daysInMonth) {
                                Spacer(modifier = Modifier.weight(1f).height(50.dp))
                            } else {
                                val date = visibleMonth.atDay(dayNum)
                                val dayRev = dailyRevenueMap[date] ?: 0L
                                val isToday = date == today

                                val isStartOrEnd = when {
                                    isRangeMode && pendingStart != null -> date == pendingStart
                                    isRangeMode && activePreset == HistoryFilterPreset.CUSTOM ->
                                        date == initialRangeStart || date == initialRangeEnd
                                    !isRangeMode -> date == initialSelectedDate
                                    else -> false
                                }
                                val isInRange = isRangeMode &&
                                    pendingStart == null &&
                                    activePreset == HistoryFilterPreset.CUSTOM &&
                                    initialRangeStart != null &&
                                    initialRangeEnd != null &&
                                    !date.isBefore(initialRangeStart) &&
                                    !date.isAfter(initialRangeEnd)

                                val bgColor = when {
                                    isStartOrEnd -> colors.accentBlue
                                    isInRange -> colors.accentBlue.copy(alpha = 0.14f)
                                    isToday -> colors.cardTonal
                                    else -> Color.Transparent
                                }
                                val dayTextColor = when {
                                    isStartOrEnd -> Color.White
                                    isToday -> colors.accentBlue
                                    else -> colors.primaryText
                                }
                                val sumTextColor = when {
                                    isStartOrEnd -> Color.White.copy(alpha = 0.9f)
                                    dayRev > 0L -> colors.trendPositive
                                    else -> Color.Transparent
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(bgColor)
                                        .clickable {
                                            if (!isRangeMode) {
                                                onSelectSingleDate?.invoke(date)
                                                onDismiss()
                                            } else {
                                                val first = pendingStart
                                                if (first == null) {
                                                    pendingStart = date
                                                } else {
                                                    val start = if (date.isBefore(first)) date else first
                                                    val end = if (date.isBefore(first)) first else date
                                                    onSelectRange?.invoke(start, end)
                                                    onDismiss()
                                                }
                                            }
                                        }
                                        .testTag("calendar_day_${date}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = dayNum.toString(),
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isStartOrEnd || isToday) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 14.sp
                                            ),
                                            color = dayTextColor
                                        )
                                        Text(
                                            text = if (dayRev > 0L) formatTinyCalendarMoney(dayRev) else "",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                lineHeight = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = sumTextColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Clip
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Helpful 1-tap button if user picked 1st day and wants just that single day immediately
            if (isRangeMode && pendingStart != null) {
                Spacer(modifier = Modifier.height(10.dp))
                YellowPrimaryButton(
                    text = "Показать только ${Formatters.formatDayShortMonth(pendingStart!!)}",
                    onClick = {
                        val d = pendingStart!!
                        onSelectRange?.invoke(d, d)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("calendar_single_day_confirm")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

private fun formatTinyCalendarMoney(kopecks: Long): String {
    val rub = abs(kopecks) / 100.0
    return when {
        rub >= 10_000 -> "${(rub / 1000.0).roundToLong()}к"
        rub >= 1_000 -> {
            val k = rub / 1000.0
            val roundedTenth = (k * 10.0).roundToLong() / 10.0
            if (roundedTenth % 1.0 == 0.0) {
                "${roundedTenth.toLong()}к"
            } else {
                String.format(java.util.Locale.forLanguageTag("ru-RU"), "%.1fк", roundedTenth)
            }
        }
        else -> "${rub.roundToLong()}"
    }
}
