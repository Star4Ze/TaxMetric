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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.Formatters
import com.example.domain.WorkEntryData
import com.example.ui.HistoryDayGroup
import com.example.ui.HistoryFilterPreset
import com.example.ui.HistoryFilterState
import com.example.ui.components.DailyEarningsCalendarSheet
import com.example.ui.components.TaxiCard
import com.example.ui.components.YellowPrimaryButton
import com.example.ui.theme.TaxiTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun HistoryScreen(
    groups: List<HistoryDayGroup>,
    dailyRevenueMap: Map<LocalDate, Long>,
    filterState: HistoryFilterState,
    today: LocalDate,
    firstDayOfWeek: DayOfWeek,
    onSelectFilter: (HistoryFilterState) -> Unit,
    onEditEntry: (Long) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    onAddEntry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaxiTheme.colors
    val zoneId = ZoneId.systemDefault()

    var showCalendarSheet by remember { mutableStateOf(false) }
    var entryToDelete by remember { mutableStateOf<WorkEntryData?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.history_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.primaryText
                )

                Surface(
                    onClick = { showCalendarSheet = true },
                    shape = RoundedCornerShape(14.dp),
                    color = if (filterState.preset != HistoryFilterPreset.ALL) {
                        colors.accentBlue.copy(alpha = 0.14f)
                    } else {
                        colors.cardSurface
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("history_filter_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = "Выбрать период",
                            tint = if (filterState.preset != HistoryFilterPreset.ALL) {
                                colors.accentBlue
                            } else {
                                colors.primaryText
                            }
                        )
                    }
                }
            }

            if (filterState.preset != HistoryFilterPreset.ALL) {
                val filterLabel = when (filterState.preset) {
                    HistoryFilterPreset.CUSTOM -> {
                        val s = filterState.customStart
                        val e = filterState.customEnd
                        if (s != null && e != null) {
                            if (s == e) {
                                Formatters.formatDayShortMonth(s)
                            } else {
                                "${Formatters.formatDayShortMonth(s)} – ${Formatters.formatDayShortMonth(e)}"
                            }
                        } else {
                            filterState.preset.titleRu
                        }
                    }
                    else -> filterState.preset.titleRu
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { onSelectFilter(HistoryFilterState()) },
                        shape = RoundedCornerShape(12.dp),
                        color = colors.cardSurface
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Период: $filterLabel",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accentBlue
                            )
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Сбросить фильтр",
                                tint = colors.accentBlue,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            if (groups.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = colors.secondaryText.copy(alpha = 0.55f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.history_empty),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.primaryText
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (filterState.preset != HistoryFilterPreset.ALL) {
                                "За выбранный период нет записей"
                            } else {
                                "Добавьте первую запись о работе — она появится здесь"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.secondaryText
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    groups.forEach { group ->
                        item(key = "header_${group.date}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = Formatters.formatDateHeader(group.date, today),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.primaryText
                                )
                                Text(
                                    text = Formatters.formatMoney(group.totalRevenueKopecks),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.secondaryText
                                )
                            }
                        }

                        items(group.entries, key = { it.id }) { entry ->
                            HistoryEntryCard(
                                entry = entry,
                                zoneId = zoneId,
                                onClick = { onEditEntry(entry.id) },
                                onRequestDelete = { entryToDelete = entry }
                            )
                        }
                    }
                }
            }
        }

        // Bottom add button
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
                modifier = Modifier.testTag("history_add_entry_button")
            )
        }
    }

    // Direct calendar bottom sheet with daily earnings under each date (no intermediate apply screen)
    if (showCalendarSheet) {
        DailyEarningsCalendarSheet(
            dailyRevenueMap = dailyRevenueMap,
            today = today,
            firstDayOfWeek = firstDayOfWeek,
            isRangeMode = true,
            activePreset = filterState.preset,
            initialRangeStart = filterState.customStart,
            initialRangeEnd = filterState.customEnd,
            onSelectPreset = { preset ->
                onSelectFilter(HistoryFilterState(preset = preset))
            },
            onSelectRange = { start, end ->
                onSelectFilter(
                    HistoryFilterState(
                        preset = HistoryFilterPreset.CUSTOM,
                        customStart = start,
                        customEnd = end
                    )
                )
            },
            onDismiss = { showCalendarSheet = false }
        )
    }

    entryToDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { entryToDelete = null },
            containerColor = colors.cardSurface,
            title = { Text("Удалить запись?", color = colors.primaryText) },
            text = {
                Text(
                    text = "Запись за ${Formatters.formatTime(entry.startAt, zoneId)}–${Formatters.formatTime(entry.endAt, zoneId)} (${Formatters.formatMoney(entry.revenueKopecks)}) будет удалена.",
                    color = colors.secondaryText
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteEntry(entry.id)
                        entryToDelete = null
                    }
                ) {
                    Text("Удалить", color = colors.trendNegative, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { entryToDelete = null }) {
                    Text("Отмена", color = colors.primaryText)
                }
            }
        )
    }
}

@Composable
private fun HistoryEntryCard(
    entry: WorkEntryData,
    zoneId: ZoneId,
    onClick: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val colors = TaxiTheme.colors

    TaxiCard(
        onClick = onClick,
        contentPadding = 16.dp,
        modifier = Modifier.testTag("history_entry_${entry.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${Formatters.formatTime(entry.startAt, zoneId)}–${Formatters.formatTime(entry.endAt, zoneId)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.primaryText
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${Formatters.formatDuration(entry.durationMin)} · ${Formatters.formatMileage(entry.mileageKm)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Formatters.formatMoney(entry.revenueKopecks),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText
                    )
                    Text(
                        text = "чистыми ${Formatters.formatMoney(entry.netIncomeKopecks)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (entry.netIncomeKopecks < 0L) colors.trendNegative else colors.trendPositive
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = onRequestDelete,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Удалить запись",
                        tint = colors.secondaryText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        val tags = buildList {
            if (entry.tipsKopecks > 0L) add("Чаевые ${Formatters.formatMoney(entry.tipsKopecks)}")
            if (entry.orders != null && entry.orders > 0) add("${entry.orders} зак.")
            if (entry.extraExpensesTotalKopecks > 0L) add("Доп. −${Formatters.formatMoney(entry.extraExpensesTotalKopecks)}")
        }
        if (tags.isNotEmpty() || !entry.note.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            if (tags.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    tags.forEach { tag ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.cardTonal)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondaryText
                            )
                        }
                    }
                }
            }
            if (!entry.note.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = entry.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    maxLines = 2
                )
            }
        }
    }
}
