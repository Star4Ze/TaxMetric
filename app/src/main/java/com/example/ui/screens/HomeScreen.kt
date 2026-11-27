package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.Formatters
import com.example.domain.GoalPeriod
import com.example.ui.HomeUiState
import com.example.ui.components.MiniSevenDayBarChart
import com.example.ui.components.TaxiCard
import com.example.ui.components.TrendBadge
import com.example.ui.components.YellowPrimaryButton
import com.example.ui.theme.TaxiTheme

private enum class HomeSummaryPeriod(
    val titleRu: String,
    val suffixRu: String,
    val goalPeriod: GoalPeriod
) {
    TODAY("Сегодня", "сегодня", GoalPeriod.DAY),
    WEEK("За неделю", "за неделю", GoalPeriod.WEEK),
    MONTH("За месяц", "за месяц", GoalPeriod.MONTH);

    fun next(): HomeSummaryPeriod = when (this) {
        TODAY -> WEEK
        WEEK -> MONTH
        MONTH -> TODAY
    }
}

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onOpenAnalytics: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenGoals: () -> Unit,
    onAddEntry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaxiTheme.colors
    var summaryPeriod by remember { mutableStateOf(HomeSummaryPeriod.TODAY) }

    val displayedMetrics = when (summaryPeriod) {
        HomeSummaryPeriod.TODAY -> uiState.todayMetrics
        HomeSummaryPeriod.WEEK -> uiState.weekMetrics
        HomeSummaryPeriod.MONTH -> uiState.monthMetrics
    }

    val isDisplayedAboveAvgHourly = if (displayedMetrics.grossPerHourKopecks != null &&
        uiState.sevenDayAvgHourlyKopecks != null
    ) {
        displayedMetrics.grossPerHourKopecks >= uiState.sevenDayAvgHourlyKopecks
    } else {
        null
    }

    val displayedGoalProgress = uiState.allGoalProgresses
        .firstOrNull { it.goal.period == summaryPeriod.goalPeriod && it.goal.enabled && it.goal.amountKopecks > 0L }
        ?: uiState.primaryGoalProgress

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Заголовок «Деньги»
            item {
                Text(
                    text = stringResource(R.string.home_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.primaryText,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
            }

            // 2. Блок «Сегодня / За неделю / За месяц» (тап по сумме переключает все показатели на экране; тап по плашке -> Аналитика)
            item {
                TaxiCard(
                    onClick = onOpenAnalytics,
                    modifier = Modifier.testTag("home_today_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1.2f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { summaryPeriod = summaryPeriod.next() }
                                .padding(end = 6.dp, top = 2.dp, bottom = 2.dp)
                                .testTag("home_period_cycle_area")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = summaryPeriod.titleRu,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.secondaryText,
                                    modifier = Modifier.testTag("home_period_label")
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    HomeSummaryPeriod.entries.forEach { p ->
                                        Box(
                                            modifier = Modifier
                                                .size(if (p == summaryPeriod) 5.dp else 4.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (p == summaryPeriod) colors.accentBlue
                                                    else colors.secondaryText.copy(alpha = 0.35f)
                                                )
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = Formatters.formatMoney(displayedMetrics.revenueKopecks),
                                style = MaterialTheme.typography.displayLarge,
                                color = colors.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("home_today_revenue")
                            )
                            if (displayedMetrics.tipsKopecks > 0L) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "в т.ч. чаевые ${Formatters.formatMoney(displayedMetrics.tipsKopecks)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        MiniSevenDayBarChart(
                            items = uiState.last7DaysBars,
                            modifier = Modifier.weight(0.95f)
                        )
                    }
                }
            }

            // 3. Плашка «История записей»
            item {
                TaxiCard(
                    onClick = onOpenHistory,
                    modifier = Modifier.testTag("home_history_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(colors.cardTonal),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = stringResource(R.string.home_history_card),
                                    tint = colors.primaryText,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.home_history_card),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.primaryText
                                )
                                Text(
                                    text = if (displayedMetrics.entryCount > 0) {
                                        "${summaryPeriod.titleRu} записей: ${displayedMetrics.entryCount}"
                                    } else {
                                        "Все смены и редактирование"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Перейти в историю",
                            tint = colors.secondaryText
                        )
                    }
                }
            }

            // 4. Плашка «Ваш средний доход» (обновляется вместе с периодом)
            item {
                TaxiCard(
                    onClick = onOpenAnalytics,
                    modifier = Modifier.testTag("home_avg_hourly_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.home_avg_hourly_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.primaryText
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (uiState.sevenDayAvgHourlyKopecks != null) {
                                    "${summaryPeriod.titleRu} · 7 дн: ${Formatters.formatHourlyRate(uiState.sevenDayAvgHourlyKopecks)}"
                                } else {
                                    summaryPeriod.titleRu
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = Formatters.formatHourlyRateLong(displayedMetrics.grossPerHourKopecks),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.primaryText
                            )
                            isDisplayedAboveAvgHourly?.let { isAbove ->
                                TrendBadge(isPositive = isAbove)
                            }
                        }
                    }
                }
            }

            // 5. Плашка «Чистый доход» (обновляется вместе с периодом: топливо + другие расходы)
            item {
                TaxiCard(modifier = Modifier.testTag("home_net_today_card")) {
                    Text(
                        text = "Чистый доход ${summaryPeriod.suffixRu}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.secondaryText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = Formatters.formatMoney(displayedMetrics.netIncomeKopecks),
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (displayedMetrics.netIncomeKopecks < 0L) {
                            colors.trendNegative
                        } else {
                            colors.primaryText
                        }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Топливо ${Formatters.formatMoney(displayedMetrics.fuelCostKopecks)} · Другие расходы ${Formatters.formatMoney(displayedMetrics.extraExpensesKopecks)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
            }

            // 6. Плашка «Цель» (подстраивается под выбранный период если задана цель на этот период)
            item {
                val goalProgress = displayedGoalProgress
                if (goalProgress != null) {
                    val recommendation = uiState.goalRecommendations[goalProgress.goal.period]
                    TaxiCard(
                        onClick = onOpenGoals,
                        modifier = Modifier.testTag("home_goal_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Цель · ${goalProgress.goal.period.titleRu.lowercase()} (${goalProgress.goal.basis.titleRu.lowercase()})",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.primaryText
                            )
                            Text(
                                text = "${goalProgress.percentInt}%",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.accentBlue
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        LinearProgressIndicator(
                            progress = { goalProgress.progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (goalProgress.remainingKopecks == 0L) colors.trendPositive else colors.accentBlue,
                            trackColor = colors.cardTonal,
                            strokeCap = StrokeCap.Round
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (goalProgress.remainingKopecks == 0L) {
                                    "Цель выполнена"
                                } else {
                                    "Осталось ${Formatters.formatMoney(goalProgress.remainingKopecks)}"
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = colors.primaryText
                            )
                            Text(
                                text = "${Formatters.formatMoney(goalProgress.currentKopecks)} / ${Formatters.formatMoney(goalProgress.goal.amountKopecks)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        val forecastText = buildString {
                            if (goalProgress.remainingKopecks > 0L) {
                                val hoursEst = Formatters.formatHoursEstimate(goalProgress.estimatedHoursLeft)
                                append("Оценка: ещё $hoursEst при среднем темпе")
                            } else if (uiState.monthForecast.hasEnoughData) {
                                append("Оценка за месяц: ~${Formatters.formatMoney(uiState.monthForecast.projectedMonthNetKopecks)}")
                            } else {
                                append("Отличный результат!")
                            }
                        }
                        Text(
                            text = forecastText,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )

                        if (recommendation != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.accentBlue.copy(alpha = 0.09f))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lightbulb,
                                    contentDescription = null,
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = recommendation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.primaryText
                                )
                            }
                        }
                    }
                } else {
                    TaxiCard(
                        onClick = onOpenGoals,
                        modifier = Modifier.testTag("home_set_goal_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(colors.accentYellow.copy(alpha = 0.25f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Flag,
                                        contentDescription = stringResource(R.string.home_set_goal),
                                        tint = colors.primaryText,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = stringResource(R.string.home_set_goal),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.primaryText
                                    )
                                    Text(
                                        text = "На день, неделю или месяц",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Настроить цели",
                                tint = colors.secondaryText
                            )
                        }
                    }
                }
            }

            // 7. Плашка «Пробег и время» (обновляется вместе с периодом)
            item {
                TaxiCard(modifier = Modifier.testTag("home_mileage_time_card")) {
                    Text(
                        text = "Пробег и время ${summaryPeriod.suffixRu}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.secondaryText
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.cardTonal)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Route,
                                contentDescription = "Пробег",
                                tint = colors.accentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = Formatters.formatMileage(displayedMetrics.mileageKm),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.primaryText
                                )
                                Text(
                                    text = "Пробег",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.cardTonal)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = "Время",
                                tint = colors.accentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = Formatters.formatDuration(displayedMetrics.durationMin),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.primaryText
                                )
                                Text(
                                    text = "Время",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText
                                )
                            }
                        }
                    }
                }
            }
        }

        // 8. Крупная жёлтая кнопка «Добавить запись» внизу над навигацией
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(colors.background.copy(alpha = 0.94f))
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            YellowPrimaryButton(
                text = stringResource(R.string.home_add_entry),
                onClick = onAddEntry,
                modifier = Modifier.testTag("home_add_entry_button")
            )
        }
    }
}
