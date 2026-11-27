package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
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

data class MiniDayBarItem(
    val date: LocalDate,
    val revenueKopecks: Long,
    val isToday: Boolean
)

/**
 * Мини-график последних 7 дней на Главной (в стиле Яндекс Про).
 */
@Composable
fun MiniSevenDayBarChart(
    items: List<MiniDayBarItem>,
    modifier: Modifier = Modifier
) {
    val colors = TaxiTheme.colors
    val maxVal = remember(items) { max(items.maxOfOrNull { it.revenueKopecks } ?: 0L, 1L) }

    Column(
        modifier = modifier,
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
            val barWidth = (slotWidth * 0.46f).coerceAtMost(10.dp.toPx()).coerceAtLeast(4.dp.toPx())
            val zeroHeight = 2.dp.toPx()
            val minNonZeroHeight = 6.dp.toPx()

            items.forEachIndexed { index, item ->
                val centerX = slotWidth * index + slotWidth / 2f
                val left = centerX - barWidth / 2f
                val barColor = if (item.isToday) colors.accentBlue else colors.inactiveBar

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
                    text = item.date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = if (item.isToday) FontWeight.Bold else FontWeight.Normal
                    ),
                    color = if (item.isToday) colors.accentBlue else colors.secondaryText,
                    textAlign = TextAlign.Center,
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
 * Тепловая карта «день недели × час суток (0–23)» по ₽/час на Canvas с выбором ячейки.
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
    val hScrollState = rememberScrollState()

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            // Fixed weekday labels column
            Column(
                modifier = Modifier
                    .width(30.dp)
                    .padding(top = 20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                orderedDays.forEach { dow ->
                    Box(
                        modifier = Modifier.height(22.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = Formatters.shortWeekday(dow),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryText
                        )
                    }
                }
            }

            // Horizontally scrollable 24-hour grid
            Column(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(hScrollState)
            ) {
                val cellSizeDp = 22.dp
                val gapDp = 4.dp
                val gridWidthDp = (cellSizeDp + gapDp) * 24 - gapDp
                val gridHeightDp = (cellSizeDp + gapDp) * 7 - gapDp

                // Hour header labels
                Row(
                    modifier = Modifier
                        .width(gridWidthDp)
                        .height(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(gapDp)
                ) {
                    for (hour in 0..23) {
                        Box(
                            modifier = Modifier.width(cellSizeDp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (hour % 2 == 0) {
                                Text(
                                    text = hour.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = colors.secondaryText
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Canvas(
                    modifier = Modifier
                        .width(gridWidthDp)
                        .height(gridHeightDp)
                        .pointerInput(orderedDays, cellMap) {
                            detectTapGestures { offset ->
                                val stepX = size.width / 24f
                                val stepY = size.height / 7f
                                val col = (offset.x / stepX).toInt().coerceIn(0, 23)
                                val row = (offset.y / stepY).toInt().coerceIn(0, 6)
                                val dow = orderedDays[row]
                                selectedCell = cellMap[dow to col]
                            }
                        }
                        .testTag("hourly_heatmap_canvas")
                ) {
                    val gapPx = gapDp.toPx()
                    val cellW = (size.width - gapPx * 23) / 24f
                    val cellH = (size.height - gapPx * 6) / 7f
                    val corner = CornerRadius(5.dp.toPx(), 5.dp.toPx())

                    orderedDays.forEachIndexed { row, dow ->
                        for (hour in 0..23) {
                            val cell = cellMap[dow to hour]
                            val left = hour * (cellW + gapPx)
                            val top = row * (cellH + gapPx)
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
                                // Subtle small dot marking < 1 hour data
                                drawCircle(
                                    color = colors.secondaryText.copy(alpha = 0.55f),
                                    radius = 1.8.dp.toPx(),
                                    center = Offset(left + cellW - 4.dp.toPx(), top + 4.dp.toPx())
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
                                    style = Stroke(width = 2.dp.toPx())
                                )
                            }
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
