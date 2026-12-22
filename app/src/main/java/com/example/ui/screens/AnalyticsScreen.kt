package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AnalyticsGranularity
import com.example.domain.Formatters
import com.example.domain.PeriodBarBucket
import com.example.domain.PeriodMetrics
import com.example.ui.AnalyticsUiState
import com.example.ui.HistoryFilterPreset
import com.example.ui.components.ComparisonBarChart
import com.example.ui.components.DailyEarningsCalendarSheet
import com.example.ui.components.HourlyHeatmapChart
import com.example.ui.components.RadioSelectionRow
import com.example.ui.components.SegmentedPillSwitch
import com.example.ui.components.TaxiCard
import com.example.ui.components.WeekdayHorizontalBars
import com.example.ui.theme.TaxiTheme
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    uiState: AnalyticsUiState,
    dailyRevenueMap: Map<LocalDate, Long>,
    today: LocalDate,
    onSelectGranularity: (AnalyticsGranularity) -> Unit,
    onSelectBucket: (PeriodBarBucket) -> Unit,
    onSelectDateRange: (LocalDate, LocalDate) -> Unit,
    onClearCustomRange: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaxiTheme.colors

    var selectedTabIndex by remember { mutableIntStateOf(0) } // 0 = Сравнение, 1 = Детализация
    var showGranularitySheet by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showCalendarSheet by remember { mutableStateOf(false) }

    val metrics = uiState.activeMetrics
    val activeTitle = uiState.activePeriodTitle
    val isCustomRange = uiState.customRange != null

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // Top Segmented Switch + Calendar button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SegmentedPillSwitch(
                options = listOf(
                    stringResource(R.string.analytics_tab_comparison),
                    stringResource(R.string.analytics_tab_details)
                ),
                selectedIndex = selectedTabIndex,
                onSelect = { selectedTabIndex = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("analytics_tab_switch")
            )

            Surface(
                onClick = { showCalendarSheet = true },
                shape = RoundedCornerShape(14.dp),
                color = if (isCustomRange) colors.accentBlue.copy(alpha = 0.14f) else colors.cardSurface,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("analytics_calendar_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = "Выбрать период",
                        tint = if (isCustomRange) colors.accentBlue else colors.primaryText
                    )
                }
            }
        }

        if (isCustomRange) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onClearCustomRange,
                    shape = RoundedCornerShape(12.dp),
                    color = colors.cardSurface
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Период: $activeTitle",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentBlue
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Сбросить период",
                            tint = colors.accentBlue,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (selectedTabIndex == 0) {
                // === ВКЛАДКА «СРАВНЕНИЕ» (уменьшенная высота секции графика ~на 1/3) ===
                item {
                    TaxiCard(contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = activeTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.secondaryText,
                                    modifier = Modifier.testTag("analytics_selected_period_title")
                                )
                                IconButton(
                                    onClick = { showInfoDialog = true },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = "Что входит в сумму",
                                        tint = colors.secondaryText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            // Granularity dropdown pill
                            Surface(
                                onClick = { showGranularitySheet = true },
                                shape = RoundedCornerShape(12.dp),
                                color = colors.cardTonal,
                                modifier = Modifier.testTag("analytics_granularity_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = uiState.granularity.titleRu,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.primaryText
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Изменить детализацию",
                                        tint = colors.primaryText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = Formatters.formatMoney(metrics.revenueKopecks),
                                style = MaterialTheme.typography.headlineLarge,
                                color = colors.primaryText,
                                modifier = Modifier.testTag("analytics_selected_revenue")
                            )

                            val deltaText = Formatters.formatDeltaPercent(uiState.revenueDeltaPercent)
                            if (deltaText != null) {
                                val positive = (uiState.revenueDeltaPercent ?: 0.0) >= 0.0
                                val badgeColor = if (positive) colors.trendPositive else colors.trendNegative
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(badgeColor.copy(alpha = 0.14f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = deltaText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = badgeColor
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        ComparisonBarChart(
                            buckets = uiState.buckets,
                            selectedIndex = uiState.selectedBucketIndex,
                            onSelectIndex = { idx ->
                                uiState.buckets.getOrNull(idx)?.let(onSelectBucket)
                            }
                        )
                    }
                }

                // Метрики выбранного периода (плашки)
                item {
                    ComparisonMetricsGrid(metrics = metrics)
                }
            } else {
                // === ВКЛАДКА «ДЕТАЛИЗАЦИЯ» ===
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = activeTitle,
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.primaryText
                            )
                            Text(
                                text = "Записей: ${metrics.entryCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        Surface(
                            onClick = { showGranularitySheet = true },
                            shape = RoundedCornerShape(14.dp),
                            color = colors.cardSurface,
                            modifier = Modifier.testTag("details_granularity_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = uiState.granularity.titleRu,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.primaryText
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Выбрать детализацию",
                                    tint = colors.primaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                item {
                    DetailsBreakdownSection(metrics = metrics)
                }
            }

            // === РАЗДЕЛ «КОГДА ЛУЧШЕ РАБОТАЛОСЬ» ===
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.analytics_when_better),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.primaryText,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            // 1. Тепловая карта (день недели × час)
            item {
                TaxiCard {
                    Text(
                        text = stringResource(R.string.analytics_heatmap_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primaryText
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Распределение выручки по часам суток",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    HourlyHeatmapChart(
                        cells = uiState.heatmapCells,
                        firstDayOfWeek = uiState.firstDayOfWeek
                    )
                }
            }

            // 2. Дни недели
            item {
                TaxiCard {
                    val bestDay = uiState.weekdayStats.firstOrNull { it.isBest }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.analytics_weekdays_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText
                        )
                        if (bestDay != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.accentBlue.copy(alpha = 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Лучший: ${Formatters.shortWeekday(bestDay.dayOfWeek)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.accentBlue
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Средняя выручка за рабочий день",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    WeekdayHorizontalBars(stats = uiState.weekdayStats)
                }
            }

            // 3. Лучшие часы старта (топ-3)
            item {
                TaxiCard {
                    Text(
                        text = stringResource(R.string.analytics_best_hours_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primaryText
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (uiState.bestStartHours.isEmpty()) {
                        Text(
                            text = "Недостаточно данных для расчёта",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.secondaryText
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.bestStartHours.forEachIndexed { idx, slot ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.cardTonal)
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(if (idx == 0) colors.accentYellow else colors.cardSurface),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${idx + 1}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = if (idx == 0) colors.onAccentYellow else colors.primaryText
                                            )
                                        }
                                        Text(
                                            text = "%02d:00 – %02d:00".format(slot.startHour, slot.endHour),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.primaryText
                                        )
                                    }
                                    Text(
                                        text = Formatters.formatHourlyRate(slot.revenuePerHourKopecks),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = colors.accentBlue
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Сравнение с прошлым периодом
            item {
                TaxiCard {
                    Text(
                        text = "Сравнение с прошлым периодом",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primaryText
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val revDelta = Formatters.formatDeltaPercent(uiState.revenueDeltaPercent)
                    val hourDelta = Formatters.formatDeltaPercent(uiState.hourlyDeltaPercent)
                    if (revDelta == null && hourDelta == null) {
                        Text(
                            text = "Нет данных за предыдущий период для сравнения",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.secondaryText
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            DeltaComparisonRow(
                                label = "Выручка ${uiState.previousPeriodLabel}",
                                deltaPercent = uiState.revenueDeltaPercent
                            )
                            DeltaComparisonRow(
                                label = "₽/час ${uiState.previousPeriodLabel}",
                                deltaPercent = uiState.hourlyDeltaPercent
                            )
                        }
                    }
                }
            }

            // 5. Прогноз на месяц (оценка)
            item {
                TaxiCard(modifier = Modifier.testTag("analytics_forecast_card")) {
                    Text(
                        text = stringResource(R.string.analytics_forecast_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primaryText
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val f = uiState.monthForecast
                    if (!f.hasEnoughData) {
                        Text(
                            text = "Недостаточно данных",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.secondaryText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Для расчёта оценки за месяц нужно минимум 3 рабочих дня с записями (сейчас: ${f.workingDaysSoFar}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    } else {
                        Text(
                            text = Formatters.formatMoney(f.projectedMonthNetKopecks),
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.primaryText
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Оценка чистого дохода за текущий месяц: в среднем ${Formatters.formatMoney(f.avgNetPerWorkingDayKopecks)} за рабочий день × ~${Formatters.formatDoubleTrimmed(f.expectedWorkingDays)} рабочих дней (на основе ${f.workingDaysSoFar} дн.).",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    }
                }
            }
        }
    }

    // Bottom Sheet «Детализация»: 1-tap instant apply (без лишней кнопки «Выбрать»)
    if (showGranularitySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = { showGranularitySheet = false },
            sheetState = sheetState,
            containerColor = colors.cardSurface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    text = stringResource(R.string.analytics_granularity_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.primaryText
                )
                Spacer(modifier = Modifier.height(12.dp))

                AnalyticsGranularity.entries.forEach { option ->
                    RadioSelectionRow(
                        title = option.titleRu,
                        selected = uiState.granularity == option,
                        onClick = {
                            onSelectGranularity(option)
                            showGranularitySheet = false
                        },
                        modifier = Modifier.testTag("granularity_option_${option.name.lowercase()}")
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            containerColor = colors.cardSurface,
            title = { Text("Что входит в сумму", color = colors.primaryText) },
            text = {
                Text(
                    text = "Показана общая выручка за выбранный период: доход за заказы плюс чаевые (до вычета топлива и дополнительных расходов). Чистый доход и расходы показаны в плашках ниже.",
                    color = colors.secondaryText
                )
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) {
                    Text("Понятно", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    // Range calendar bottom sheet: pick 2 days for a custom period, or double-tap 1 day for a single-day period
    if (showCalendarSheet) {
        DailyEarningsCalendarSheet(
            dailyRevenueMap = dailyRevenueMap,
            today = today,
            firstDayOfWeek = uiState.firstDayOfWeek,
            isRangeMode = true,
            initialSelectedDate = uiState.customRange?.first ?: uiState.selectedBucket?.startDate ?: today,
            activePreset = if (isCustomRange) HistoryFilterPreset.CUSTOM else null,
            initialRangeStart = uiState.customRange?.first,
            initialRangeEnd = uiState.customRange?.second,
            onSelectRange = { start, end ->
                onSelectDateRange(start, end)
            },
            onDismiss = { showCalendarSheet = false }
        )
    }
}

@Composable
private fun ComparisonMetricsGrid(metrics: PeriodMetrics) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CompactMetricCard(
                title = "Чистый доход",
                value = Formatters.formatMoney(metrics.netIncomeKopecks),
                subtitle = "Расходы ${Formatters.formatMoney(metrics.totalExpensesKopecks)}",
                modifier = Modifier.weight(1f)
            )
            CompactMetricCard(
                title = "₽/час",
                value = Formatters.formatHourlyRate(metrics.grossPerHourKopecks),
                subtitle = "чистыми ${Formatters.formatHourlyRate(metrics.netPerHourKopecks)}",
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CompactMetricCard(
                title = "Время и пробег",
                value = Formatters.formatDuration(metrics.durationMin),
                subtitle = "${Formatters.formatMileage(metrics.mileageKm)} · ${Formatters.formatPerKm(metrics.grossPerKmKopecks)}",
                modifier = Modifier.weight(1f)
            )
            CompactMetricCard(
                title = "Чаевые",
                value = if (metrics.tipsKopecks > 0L) Formatters.formatMoney(metrics.tipsKopecks) else "—",
                subtitle = if (metrics.tipsKopecks > 0L) "Доля ${Formatters.formatPercent(metrics.tipsSharePercent)}" else "Нет за период",
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CompactMetricCard(
                title = "Заказы",
                value = metrics.ordersTotal?.toString() ?: "—",
                subtitle = if (metrics.avgCheckKopecks != null) "Средний чек ${Formatters.formatMoney(metrics.avgCheckKopecks)}" else "Не указаны",
                modifier = Modifier.weight(1f)
            )
            CompactMetricCard(
                title = "Расходы",
                value = Formatters.formatMoney(metrics.totalExpensesKopecks),
                subtitle = if (metrics.mandatoryPaymentKopecks > 0L) {
                    if (metrics.fuelCostKopecks > 0L) {
                        "${metrics.mandatoryPaymentTitle} ${Formatters.formatMoney(metrics.mandatoryPaymentKopecks)} · Топливо ${Formatters.formatMoney(metrics.fuelCostKopecks)}"
                    } else {
                        "${metrics.mandatoryPaymentTitle} ${Formatters.formatMoney(metrics.mandatoryPaymentKopecks)}"
                    }
                } else {
                    "Топливо ${Formatters.formatMoney(metrics.fuelCostKopecks)}"
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CompactMetricCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val colors = TaxiTheme.colors
    TaxiCard(
        modifier = modifier,
        contentPadding = 16.dp,
        cornerRadius = 22.dp
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = colors.secondaryText
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = colors.secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DetailsBreakdownSection(metrics: PeriodMetrics) {
    val colors = TaxiTheme.colors

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TaxiCard {
            Text("Выручка", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
            Spacer(modifier = Modifier.height(10.dp))
            DetailLineRow("Всего выручка", Formatters.formatMoney(metrics.revenueKopecks), bold = true)
            Spacer(modifier = Modifier.height(6.dp))
            DetailLineRow("Доход за заказы", Formatters.formatMoney(metrics.incomeKopecks))
            Spacer(modifier = Modifier.height(6.dp))
            DetailLineRow("Чаевые", Formatters.formatMoney(metrics.tipsKopecks))
        }

        TaxiCard(modifier = Modifier.testTag("details_tips_card")) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Чаевые", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                    Text(
                        text = if (metrics.tipsKopecks > 0L) {
                            "Доля от выручки: ${Formatters.formatPercent(metrics.tipsSharePercent)}"
                        } else {
                            "За выбранный период чаевых не было"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
                Text(
                    text = if (metrics.tipsKopecks > 0L) Formatters.formatMoney(metrics.tipsKopecks) else "—",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText
                )
            }
        }

        TaxiCard {
            Text("Расходы", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
            Spacer(modifier = Modifier.height(10.dp))
            DetailLineRow("Всего расходы", Formatters.formatMoney(metrics.totalExpensesKopecks), bold = true)
            Spacer(modifier = Modifier.height(6.dp))
            DetailLineRow("Топливо", Formatters.formatMoney(metrics.fuelCostKopecks))
            if (metrics.mandatoryPaymentKopecks > 0L) {
                Spacer(modifier = Modifier.height(6.dp))
                DetailLineRow(
                    label = "${metrics.mandatoryPaymentTitle} (${metrics.mandatoryPaymentDays} дн.)",
                    value = Formatters.formatMoney(metrics.mandatoryPaymentKopecks)
                )
            }
            if (metrics.extraExpensesByTitle.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = colors.divider)
                Spacer(modifier = Modifier.height(8.dp))
                metrics.extraExpensesByTitle.forEach { (title, sum) ->
                    DetailLineRow(title, Formatters.formatMoney(sum))
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }

        TaxiCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Чистый доход", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                Text(
                    text = Formatters.formatMoney(metrics.netIncomeKopecks),
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (metrics.netIncomeKopecks < 0L) colors.trendNegative else colors.trendPositive
                )
            }
        }

        TaxiCard {
            Text("Эффективность и пробег", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
            Spacer(modifier = Modifier.height(10.dp))
            DetailLineRow("Время работы", Formatters.formatDuration(metrics.durationMin))
            Spacer(modifier = Modifier.height(6.dp))
            DetailLineRow("Пробег", Formatters.formatMileage(metrics.mileageKm))
            Spacer(modifier = Modifier.height(6.dp))
            DetailLineRow("₽/час (выручка)", Formatters.formatHourlyRate(metrics.grossPerHourKopecks), bold = true)
            Spacer(modifier = Modifier.height(6.dp))
            DetailLineRow("₽/час (чистыми)", Formatters.formatHourlyRate(metrics.netPerHourKopecks), bold = true)
            Spacer(modifier = Modifier.height(6.dp))
            DetailLineRow("₽/км", Formatters.formatPerKm(metrics.grossPerKmKopecks))
        }

        if (metrics.ordersTotal != null) {
            TaxiCard {
                Text("Заказы", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                Spacer(modifier = Modifier.height(10.dp))
                DetailLineRow("Количество заказов", metrics.ordersTotal.toString(), bold = true)
                Spacer(modifier = Modifier.height(6.dp))
                DetailLineRow(
                    "Средний чек",
                    metrics.avgCheckKopecks?.let { Formatters.formatMoney(it) } ?: "—"
                )
            }
        }
    }
}

@Composable
private fun DetailLineRow(
    label: String,
    value: String,
    bold: Boolean = false
) {
    val colors = TaxiTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium) else MaterialTheme.typography.bodyMedium,
            color = if (bold) colors.primaryText else colors.secondaryText
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = colors.primaryText
        )
    }
}

@Composable
private fun DeltaComparisonRow(
    label: String,
    deltaPercent: Double?
) {
    val colors = TaxiTheme.colors
    val formatted = Formatters.formatDeltaPercent(deltaPercent)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.cardTonal)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
        if (formatted != null) {
            val positive = (deltaPercent ?: 0.0) >= 0.0
            Text(
                text = formatted,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (positive) colors.trendPositive else colors.trendNegative
            )
        } else {
            Text(text = "—", style = MaterialTheme.typography.titleMedium, color = colors.secondaryText)
        }
    }
}
