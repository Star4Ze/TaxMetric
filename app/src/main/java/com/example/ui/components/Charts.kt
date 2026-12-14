package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.Formatters
import com.example.domain.HeatmapCell
import com.example.domain.PeriodBarBucket
import com.example.domain.TaxiCalculations
import com.example.domain.WeekdayStat
import com.example.ui.theme.TaxiTheme
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToInt

data class MiniBarItem(
    val label: String,
    val revenueKopecks: Long,
    val isCurrent: Boolean
)

/**
 * Мини-график на Главной (в стиле Яндекс Про):
 * подстраивается под выбранный период — дни, недели (диапазон чисел) или месяцы.
 */
@Composable
fun MiniPeriodBarChart(
    items: List<MiniBarItem>,
    modifier: Modifier = Modifier
) {
    val colors = TaxiTheme.colors
    val maxVal = remember(items) { max(items.maxOfOrNull { it.revenueKopecks } ?: 0L, 1L) }
    val hasWideLabels = remember(items) { items.any { it.label.length >= 4 } }

    Column(
        modifier = modifier.testTag("home_mini_bar_chart"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            if (items.isEmpty()) return@Canvas
            val count = items.size
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.46f).coerceAtMost(12.dp.toPx()).coerceAtLeast(4.dp.toPx())
            val zeroHeight = 2.dp.toPx()
            val minNonZeroHeight = 6.dp.toPx()

            items.forEachIndexed { index, item ->
                val centerX = slotWidth * index + slotWidth / 2f
                val left = centerX - barWidth / 2f
                val barColor = if (item.isCurrent) colors.accentBlue else colors.inactiveBar

                if (item.revenueKopecks <= 0L) {
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(left, size.height - zeroHeight),
                        size = Size(barWidth, zeroHeight),
                        cornerRadius = CornerRadius(zeroHeight / 2f, zeroHeight / 2f)
                    )
                } else {
                    val ratio = (item.revenueKopecks.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                    val barHeight = (ratio * size.height).coerceAtLeast(minNonZeroHeight)
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(left, size.height - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            items.forEach { item ->
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (hasWideLabels) 9.sp else 10.sp,
                        letterSpacing = if (hasWideLabels) (-0.3).sp else 0.sp,
                        fontWeight = if (item.isCurrent) FontWeight.Bold else FontWeight.Normal
                    ),
                    color = if (item.isCurrent) colors.accentBlue else colors.secondaryText,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Горизонтально прокручиваемая столбчатая диаграмма для вкладки «Сравнение».
 */
@Composable
fun ComparisonBarChart(
    buckets: List<PeriodBarBucket>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaxiTheme.colors
    val listState = rememberLazyListState()
    val maxVal = remember(buckets) { max(buckets.maxOfOrNull { it.metrics.revenueKopecks } ?: 0L, 1L) }

    LaunchedEffect(buckets.size, selectedIndex) {
        if (buckets.isNotEmpty() && selectedIndex in buckets.indices) {
            listState.animateScrollToItem((selectedIndex - 2).coerceAtLeast(0))
        }
    }

    LazyRow(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .testTag("comparison_bar_chart"),
        contentPadding = PaddingValues(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        itemsIndexed(buckets, key = { _, b -> b.id }) { index, bucket ->
            val selected = index == selectedIndex
            val barColor by animateColorAsState(
                targetValue = if (selected) colors.accentBlue else colors.inactiveBar,
                animationSpec = tween(durationMillis = 180),
                label = "barColor"
            )
            val labelColor = if (selected) colors.primaryText else colors.secondaryText
            val valueText = if (bucket.metrics.revenueKopecks > 0L) {
                Formatters.formatMoneyCompact(bucket.metrics.revenueKopecks)
            } else {
                ""
            }

            Column(
                modifier = Modifier
                    .width(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectIndex(index) }
                    .padding(vertical = 4.dp)
                    .testTag("comparison_bar_$index"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.sp
                    ),
                    color = if (selected) colors.accentBlue else colors.secondaryText,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.height(18.dp)
                )

                Spacer(modifier = Modifier.height(4.dp))

                Canvas(
                    modifier = Modifier
                        .width(32.dp)
                        .height(82.dp)
                ) {
                    val zeroHeight = 3.dp.toPx()
                    val minBarHeight = 10.dp.toPx()
                    val radius = CornerRadius(11.dp.toPx(), 11.dp.toPx())

                    if (bucket.metrics.revenueKopecks <= 0L) {
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(0f, size.height - zeroHeight),
                            size = Size(size.width, zeroHeight),
                            cornerRadius = CornerRadius(zeroHeight / 2f, zeroHeight / 2f)
                        )
                    } else {
                        val ratio = (bucket.metrics.revenueKopecks.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                        val barH = (ratio * size.height).coerceAtLeast(minBarHeight)
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(0f, size.height - barH),
                            size = Size(size.width, barH),
                            cornerRadius = radius
                        )
                    }
                }

                Spacer(modifier = Modifier.height(5.dp))

                Text(
                    text = bucket.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 11.sp
                    ),
                    color = labelColor,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Вертикальная тепловая карта «час суток (00–23) × день недели (Пн–Вс)» по ₽/час на Canvas.
 * Все 7 дней и все 24 часа видны целиком без горизонтальной прокрутки.
 */
@Composable
fun HourlyHeatmapChart(
    cells: List<HeatmapCell>,
    firstDayOfWeek: DayOfWeek,
    modifier: Modifier = Modifier
) {
    val colors = TaxiTheme.colors
    val orderedDays = remember(firstDayOfWeek) { TaxiCalculations.orderedDaysOfWeek(firstDayOfWeek) }
    val cellMap = remember(cells) { cells.associateBy { it.dayOfWeek to it.hourOfDay } }

    val rates = remember(cells) { cells.mapNotNull { it.revenuePerHourKopecks }.filter { it > 0L } }
    val minRate = remember(rates) { rates.minOrNull() ?: 0L }
    val maxRate = remember(rates) { rates.maxOrNull() ?: 1L }

    var selectedCell by remember { mutableStateOf<HeatmapCell?>(null) }

    val rowHeightDp = 18.dp
    val gapDp = 3.dp
    val gridHeightDp = (rowHeightDp + gapDp) * 24 - gapDp
    val hourLabelWidthDp = 28.dp

    Column(modifier = modifier.fillMaxWidth()) {
        // Top weekday column headers (Пн..Вс)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = hourLabelWidthDp + 4.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(gapDp)
        ) {
            orderedDays.forEach { dow ->
                Text(
                    text = Formatters.shortWeekday(dow),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.secondaryText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 24 vertical rows (00..23) × 7 full-width weekday columns
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            // Left column: hour labels 00..23
            Column(
                modifier = Modifier
                    .width(hourLabelWidthDp)
                    .padding(end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(gapDp)
            ) {
                for (hour in 0..23) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rowHeightDp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Text(
                            text = if (hour < 10) "0$hour" else "$hour",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (hour % 6 == 0) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (hour % 6 == 0) colors.primaryText.copy(alpha = 0.78f) else colors.secondaryText
                        )
                    }
                }
            }

            // Full-width Canvas: 7 columns (weekdays) × 24 rows (hours 0..23)
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(gridHeightDp)
                    .pointerInput(orderedDays, cellMap) {
                        detectTapGestures { offset ->
                            val stepX = size.width / 7f
                            val stepY = size.height / 24f
                            val col = (offset.x / stepX).toInt().coerceIn(0, 6)
                            val row = (offset.y / stepY).toInt().coerceIn(0, 23)
                            val dow = orderedDays[col]
                            selectedCell = cellMap[dow to row]
                        }
                    }
                    .testTag("hourly_heatmap_canvas")
            ) {
                val gapPx = gapDp.toPx()
                val cellW = (size.width - gapPx * 6) / 7f
                val cellH = (size.height - gapPx * 23) / 24f
                val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                val dotRadius = 1.8.dp.toPx()
                val dotInset = 4.dp.toPx()
                val strokeWidth = 2.dp.toPx()

                for (hour in 0..23) {
                    val top = hour * (cellH + gapPx)
                    orderedDays.forEachIndexed { col, dow ->
                        val cell = cellMap[dow to hour]
                        val left = col * (cellW + gapPx)
                        val rate = cell?.revenuePerHourKopecks

                        val fillColor: Color = if (rate == null || rate <= 0L) {
                            colors.cardTonal
                        } else {
                            val normalized = if (maxRate > minRate) {
                                ((rate - minRate).toFloat() / (maxRate - minRate).toFloat()).coerceIn(0f, 1f)
                            } else {
                                0.75f
                            }
                            val baseAlpha = 0.22f + normalized * 0.78f
                            val finalAlpha = if (cell.isUnreliable) baseAlpha * 0.45f else baseAlpha
                            colors.accentBlue.copy(alpha = finalAlpha)
                        }

                        drawRoundRect(
                            color = fillColor,
                            topLeft = Offset(left, top),
                            size = Size(cellW, cellH),
                            cornerRadius = corner
                        )

                        if (cell != null && cell.isUnreliable) {
                            drawCircle(
                                color = colors.secondaryText.copy(alpha = 0.55f),
                                radius = dotRadius,
                                center = Offset(left + cellW - dotInset, top + dotInset)
                            )
                        }

                        if (selectedCell != null &&
                            selectedCell?.dayOfWeek == dow &&
                            selectedCell?.hourOfDay == hour
                        ) {
                            drawRoundRect(
                                color = colors.primaryText,
                                topLeft = Offset(left, top),
                                size = Size(cellW, cellH),
                                cornerRadius = corner,
                                style = Stroke(width = strokeWidth)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Legend & selected cell info
        val sel = selectedCell
        if (sel != null) {
            val endH = (sel.hourOfDay + 1) % 24
            val timeRange = "%02d:00–%02d:00".format(sel.hourOfDay, endH)
            val minsRounded = sel.distributedMinutes.roundToInt()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.cardTonal)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${Formatters.fullWeekday(sel.dayOfWeek)}, $timeRange",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.primaryText
                    )
                    Text(
                        text = if (minsRounded > 0) {
                            val reliableNote = if (sel.isUnreliable) " · мало данных (< 1 ч)" else ""
                            "Данных: ${Formatters.formatDuration(minsRounded)}$reliableNote"
                        } else {
                            "Нет данных за этот час"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
                Text(
                    text = Formatters.formatHourlyRate(sel.revenuePerHourKopecks),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (sel.revenuePerHourKopecks != null) colors.accentBlue else colors.secondaryText
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Нажмите на ячейку для деталей · точка — < 1 ч",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(0.2f, 0.45f, 0.72f, 1f).forEach { a ->
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(colors.accentBlue.copy(alpha = a))
                        )
                    }
                }
            }
        }
    }
}

/**
 * Горизонтальные столбики средней дневной выручки по дням недели.
 */
@Composable
fun WeekdayHorizontalBars(
    stats: List<WeekdayStat>,
    modifier: Modifier = Modifier
) {
    val colors = TaxiTheme.colors
    val maxVal = remember(stats) { max(stats.maxOfOrNull { it.avgDailyRevenueKopecks } ?: 0L, 1L) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        stats.forEach { stat ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = Formatters.shortWeekday(stat.dayOfWeek),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (stat.isBest) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (stat.isBest) colors.accentBlue else colors.secondaryText,
                    modifier = Modifier.width(30.dp)
                )

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(14.dp)
                        .padding(horizontal = 8.dp)
                ) {
                    val corner = CornerRadius(size.height / 2f, size.height / 2f)
                    drawRoundRect(
                        color = colors.cardTonal,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = corner
                    )
                    if (stat.avgDailyRevenueKopecks > 0L) {
                        val frac = (stat.avgDailyRevenueKopecks.toFloat() / maxVal.toFloat()).coerceIn(0.06f, 1f)
                        drawRoundRect(
                            color = if (stat.isBest) colors.accentBlue else colors.inactiveBar,
                            topLeft = Offset.Zero,
                            size = Size(size.width * frac, size.height),
                            cornerRadius = corner
                        )
                    }
                }

                Text(
                    text = if (stat.workingDaysCount > 0) {
                        Formatters.formatMoney(stat.avgDailyRevenueKopecks)
                    } else {
                        "—"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (stat.isBest) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (stat.isBest) colors.primaryText else colors.secondaryText,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(78.dp)
                )
            }
        }
    }
}
