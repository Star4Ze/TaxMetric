package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AppSettings
import com.example.domain.ExtraExpenseData
import com.example.domain.Formatters
import com.example.domain.TaxiCalculations
import com.example.domain.WorkEntryData
import com.example.ui.components.TaxiCard
import com.example.ui.components.WheelNumberPicker
import com.example.ui.components.YellowPrimaryButton
import com.example.ui.theme.TaxiTheme
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

private data class ExpenseDraft(
    val uid: Long,
    val title: String,
    val amountText: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryEditorScreen(
    editingEntryId: Long?,
    settings: AppSettings,
    recentExpenseTitles: List<String>,
    loadEntry: suspend (Long) -> WorkEntryData?,
    onSave: (WorkEntryData) -> Unit,
    onDelete: (Long) -> Unit,
    onBack: () -> Unit
) {
    val colors = TaxiTheme.colors
    val isEditMode = editingEntryId != null && editingEntryId > 0L
    val zoneId = ZoneId.systemDefault()

    var isLoaded by remember { mutableStateOf(!isEditMode) }
    var existingEntry by remember { mutableStateOf<WorkEntryData?>(null) }

    // Form fields
    var hours by remember { mutableIntStateOf(4) }
    var minutes by remember { mutableIntStateOf(0) }
    var incomeText by remember { mutableStateOf("") }
    var showTipsField by remember { mutableStateOf(false) }
    var tipsText by remember { mutableStateOf("") }
    var mileageText by remember { mutableStateOf("") }
    var ordersCount by remember { mutableIntStateOf(0) } // 0 means not specified (null)
    var noteText by remember { mutableStateOf("") }
    var manualFuelText by remember { mutableStateOf("") }

    // Fuel snapshot (initialized from settings on create; preserved from existing entry on edit)
    var fuelPriceSnapshot by remember { mutableStateOf(settings.fuelPrice) }
    var fuelConsumptionSnapshot by remember { mutableStateOf(settings.fuelConsumption) }

    // End time (defaults to "now" when saving unless customized by tapping the computed time banner)
    var customEndAtMs by remember { mutableStateOf<Long?>(null) }
    var referenceNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val expenseDrafts = remember { mutableStateListOf<ExpenseDraft>() }
    var nextDraftUid by remember { mutableLongStateOf(1L) }

    var validationError by remember { mutableStateOf<String?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var pendingPickedDate by remember { mutableStateOf<LocalDate?>(null) }
    var hasUserEdited by remember { mutableStateOf(false) }

    // Keep snapshot synced with current settings when creating a brand new entry before save
    LaunchedEffect(settings.fuelPrice, settings.fuelConsumption, isEditMode) {
        if (!isEditMode) {
            fuelPriceSnapshot = settings.fuelPrice
            fuelConsumptionSnapshot = settings.fuelConsumption
        }
    }

    LaunchedEffect(editingEntryId) {
        if (isEditMode && editingEntryId != null) {
            val loaded = loadEntry(editingEntryId)
            if (loaded != null) {
                existingEntry = loaded
                hours = loaded.durationMin / 60
                minutes = loaded.durationMin % 60
                incomeText = Formatters.formatMoneyForInput(loaded.incomeKopecks)
                if (loaded.tipsKopecks > 0L) {
                    showTipsField = true
                    tipsText = Formatters.formatMoneyForInput(loaded.tipsKopecks)
                }
                mileageText = if (loaded.mileageKm > 0.0) Formatters.formatDoubleTrimmed(loaded.mileageKm).replace("\u00A0", "") else ""
                ordersCount = loaded.orders ?: 0
                noteText = loaded.note.orEmpty()
                fuelPriceSnapshot = loaded.fuelPriceSnapshot
                fuelConsumptionSnapshot = loaded.fuelConsumptionSnapshot
                manualFuelText = Formatters.formatMoneyForInput(loaded.fuelCostKopecks)
                customEndAtMs = loaded.endAt
                expenseDrafts.clear()
                loaded.extraExpenses.forEach { exp ->
                    expenseDrafts.add(
                        ExpenseDraft(
                            uid = nextDraftUid++,
                            title = exp.title,
                            amountText = Formatters.formatMoneyForInput(exp.amountKopecks)
                        )
                    )
                }
            }
            isLoaded = true
        }
    }

    // Clamp minutes to 0 when hours == 24 (max 24:00)
    LaunchedEffect(hours) {
        if (hours >= 24 && minutes > 0) {
            minutes = 0
        }
    }

    val totalDurationMin = (hours * 60 + minutes).coerceIn(0, TaxiCalculations.MAX_DURATION_MIN)
    val effectiveEndAt = customEndAtMs ?: referenceNowMs
    val computedStartAt = if (totalDurationMin >= TaxiCalculations.MIN_DURATION_MIN) {
        TaxiCalculations.calculateStartAt(effectiveEndAt, totalDurationMin)
    } else {
        effectiveEndAt
    }

    val incomeKopecks = TaxiCalculations.parseRublesToKopecks(incomeText) ?: 0L
    val tipsKopecks = if (showTipsField) (TaxiCalculations.parseRublesToKopecks(tipsText) ?: 0L) else 0L
    val mileageKm = TaxiCalculations.parseDoubleOrZero(mileageText) ?: 0.0
    val computedFuelKopecks = if (settings.autoFuelCalculationEnabled) {
        TaxiCalculations.calculateFuelCostKopecks(
            mileageKm = mileageKm,
            fuelConsumptionPer100Km = fuelConsumptionSnapshot,
            fuelPriceRub = fuelPriceSnapshot
        )
    } else {
        TaxiCalculations.parseRublesToKopecks(manualFuelText) ?: 0L
    }
    val extraTotalKopecks = expenseDrafts.sumOf { TaxiCalculations.parseRublesToKopecks(it.amountText) ?: 0L }
    val liveNetKopecks = (incomeKopecks + tipsKopecks) - (computedFuelKopecks + extraTotalKopecks)

    val hasUnsavedChanges = hasUserEdited ||
        (!isEditMode && (incomeText.isNotBlank() || mileageText.isNotBlank() || tipsText.isNotBlank() || manualFuelText.isNotBlank() || expenseDrafts.isNotEmpty() || noteText.isNotBlank()))

    fun attemptClose() {
        if (hasUnsavedChanges) {
            showDiscardDialog = true
        } else {
            onBack()
        }
    }

    BackHandler { attemptClose() }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accentBlue,
        unfocusedBorderColor = colors.divider,
        focusedTextColor = colors.primaryText,
        unfocusedTextColor = colors.primaryText,
        cursorColor = colors.accentBlue,
        focusedContainerColor = colors.cardSurface,
        unfocusedContainerColor = colors.cardSurface
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { attemptClose() },
                    modifier = Modifier.testTag("editor_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Назад",
                        tint = colors.primaryText
                    )
                }
                Text(
                    text = stringResource(if (isEditMode) R.string.editor_edit_title else R.string.editor_new_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.primaryText
                )
            }

            if (isEditMode) {
                IconButton(
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier.testTag("editor_delete_icon")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.editor_delete),
                        tint = colors.trendNegative
                    )
                }
            }
        }

        if (!isLoaded) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Загрузка...", color = colors.secondaryText)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Отработано (компактные барабаны: часы и зацикленные минуты 0..59)
                item(key = "editor_duration_card") {
                    TaxiCard(contentPadding = 16.dp) {
                        Text(
                            text = stringResource(R.string.editor_worked_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            WheelNumberPicker(
                                value = hours,
                                range = 0..24,
                                circular = false,
                                onValueChange = {
                                    hours = it
                                    hasUserEdited = true
                                    validationError = null
                                },
                                label = "Часы",
                                formatValue = { it.toString() },
                                testTagPrefix = "wheel_hours",
                                modifier = Modifier.weight(1f)
                            )

                            Text(
                                text = ":",
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.secondaryText,
                                modifier = Modifier.padding(top = 18.dp)
                            )

                            WheelNumberPicker(
                                value = minutes,
                                range = if (hours >= 24) 0..0 else 0..59,
                                circular = hours < 24,
                                onValueChange = {
                                    minutes = it
                                    hasUserEdited = true
                                    validationError = null
                                },
                                label = "Минуты",
                                formatValue = { "%02d".format(it) },
                                testTagPrefix = "wheel_minutes",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val startDate = TaxiCalculations.entryLocalDate(computedStartAt, zoneId)
                        val endDate = TaxiCalculations.entryLocalDate(effectiveEndAt, zoneId)
                        val startStr = if (startDate != endDate) {
                            "${Formatters.formatDayShortMonth(startDate)}, ${Formatters.formatTime(computedStartAt, zoneId)}"
                        } else {
                            Formatters.formatTime(computedStartAt, zoneId)
                        }
                        val endStr = if (customEndAtMs != null) {
                            Formatters.formatDateTime(effectiveEndAt, zoneId)
                        } else {
                            Formatters.formatTime(effectiveEndAt, zoneId)
                        }

                        // Compact computed time banner (tappable if user wants to enter a backdated shift)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.cardTonal)
                                .clickable { showDatePicker = true }
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                                .testTag("editor_time_range_label"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (totalDurationMin >= 1) {
                                    "Начало $startStr · Окончание $endStr"
                                } else {
                                    "Укажите длительность от 0:01 до 24:00"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = if (totalDurationMin >= 1) colors.primaryText else colors.trendNegative,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Rounded.EditCalendar,
                                contentDescription = "Изменить дату и время",
                                tint = colors.secondaryText,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        if (totalDurationMin >= 1 && startDate != endDate) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Смена через полночь: время и сумма распределятся между двумя днями пропорционально часам",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.accentBlue,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                }

                // 2, 3, 4. Доход за смену + «+ Чаевые» + Пробег
                item(key = "editor_income_card") {
                    TaxiCard(contentPadding = 16.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = incomeText,
                                onValueChange = { raw ->
                                    incomeText = filterDecimalInput(raw)
                                    hasUserEdited = true
                                    validationError = null
                                },
                                label = { Text(stringResource(R.string.editor_income_label)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                colors = textFieldColors,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("editor_income_input")
                            )

                            if (!showTipsField) {
                                Surface(
                                    onClick = {
                                        showTipsField = true
                                        hasUserEdited = true
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    color = colors.cardTonal,
                                    modifier = Modifier
                                        .height(54.dp)
                                        .testTag("editor_add_tips_button")
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = stringResource(R.string.editor_add_tips),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.primaryText
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = showTipsField) {
                            Column {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = tipsText,
                                        onValueChange = { raw ->
                                            tipsText = filterDecimalInput(raw)
                                            hasUserEdited = true
                                        },
                                        label = { Text(stringResource(R.string.editor_tips_label)) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        colors = textFieldColors,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("editor_tips_input")
                                    )
                                    IconButton(
                                        onClick = {
                                            tipsText = ""
                                            showTipsField = false
                                            hasUserEdited = true
                                        },
                                        modifier = Modifier.testTag("editor_remove_tips_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Убрать чаевые",
                                            tint = colors.secondaryText
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = mileageText,
                            onValueChange = { raw ->
                                mileageText = filterDecimalInput(raw)
                                hasUserEdited = true
                            },
                            label = { Text(stringResource(R.string.editor_mileage_label)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = textFieldColors,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_mileage_input")
                        )
                    }
                }

                // 5. Заказов — компактное колесо сразу на экране (— / 1..35, ручной ввод до 999)
                item(key = "editor_orders_card") {
                    TaxiCard(contentPadding = 16.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.editor_orders_label),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.primaryText
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Прокрутите (1–35) или нажмите для ввода",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText
                                )
                            }

                            WheelNumberPicker(
                                value = ordersCount,
                                range = 0..35,
                                circular = true,
                                manualInputMax = 999,
                                onValueChange = {
                                    ordersCount = it
                                    hasUserEdited = true
                                },
                                label = "",
                                formatValue = { if (it == 0) "—" else it.toString() },
                                testTagPrefix = "wheel_orders",
                                modifier = Modifier.width(104.dp)
                            )
                        }
                    }
                }

                // 6. Блок «Расходы»: Топливо (без слова «автоматически») + доп. расходы
                item(key = "editor_expenses_card") {
                    TaxiCard(contentPadding = 16.dp) {
                        Text(
                            text = stringResource(R.string.editor_expenses_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        if (settings.autoFuelCalculationEnabled) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.cardTonal)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalGasStation,
                                        contentDescription = "Топливо",
                                        tint = colors.accentBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Топливо",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = colors.primaryText
                                        )
                                        Text(
                                            text = "${Formatters.formatDoubleTrimmed(fuelConsumptionSnapshot)} л/100 км · ${Formatters.formatDoubleTrimmed(fuelPriceSnapshot)} ₽/л",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.secondaryText
                                        )
                                    }
                                }
                                Text(
                                    text = Formatters.formatMoney(computedFuelKopecks),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.primaryText,
                                    modifier = Modifier.testTag("editor_fuel_cost_value")
                                )
                            }

                            // Apply current fuel settings button in edit mode (Section 4.2.4)
                            val snapshotDiffers = isEditMode &&
                                (fuelPriceSnapshot != settings.fuelPrice || fuelConsumptionSnapshot != settings.fuelConsumption)
                            if (snapshotDiffers) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    onClick = {
                                        fuelPriceSnapshot = settings.fuelPrice
                                        fuelConsumptionSnapshot = settings.fuelConsumption
                                        hasUserEdited = true
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = colors.accentYellow.copy(alpha = 0.25f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("editor_apply_current_fuel_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            tint = colors.primaryText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "${stringResource(R.string.editor_apply_current_fuel)} (${Formatters.formatDoubleTrimmed(settings.fuelPrice)} ₽/л, ${Formatters.formatDoubleTrimmed(settings.fuelConsumption)} л)",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.primaryText
                                        )
                                    }
                                }
                            }
                        } else {
                            // Авторасчёт топлива отключён — можно оставить пустым (0 ₽) или указать заправку до полного бака
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.cardTonal)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalGasStation,
                                        contentDescription = "Топливо вручную",
                                        tint = colors.accentBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Заправка (авторасчёт отключён)",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = colors.secondaryText
                                    )
                                }
                                OutlinedTextField(
                                    value = manualFuelText,
                                    onValueChange = { raw ->
                                        manualFuelText = filterDecimalInput(raw)
                                        hasUserEdited = true
                                        validationError = null
                                    },
                                    label = { Text("Топливо / заправка, ₽ (необязательно)") },
                                    placeholder = { Text("0", color = colors.secondaryText) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    colors = textFieldColors,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("editor_manual_fuel_input")
                                )
                            }
                        }

                        // Extra expenses list
                        if (expenseDrafts.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            val suggestions = remember(recentExpenseTitles) {
                                (recentExpenseTitles + listOf("Мойка", "Парковка", "Омывайка", "Комиссия", "Штраф"))
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                    .distinct()
                                    .take(8)
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                expenseDrafts.forEachIndexed { idx, draft ->
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = draft.title,
                                                onValueChange = { newTitle ->
                                                    expenseDrafts[idx] = draft.copy(title = newTitle)
                                                    hasUserEdited = true
                                                },
                                                label = { Text("Название") },
                                                singleLine = true,
                                                colors = textFieldColors,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .weight(1.3f)
                                                    .testTag("editor_expense_title_$idx")
                                            )
                                            OutlinedTextField(
                                                value = draft.amountText,
                                                onValueChange = { raw ->
                                                    expenseDrafts[idx] = draft.copy(amountText = filterDecimalInput(raw))
                                                    hasUserEdited = true
                                                },
                                                label = { Text("₽") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                colors = textFieldColors,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .weight(0.9f)
                                                    .testTag("editor_expense_amount_$idx")
                                            )
                                            IconButton(
                                                onClick = {
                                                    expenseDrafts.removeAt(idx)
                                                    hasUserEdited = true
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Удалить расход",
                                                    tint = colors.secondaryText
                                                )
                                            }
                                        }

                                        val matching = suggestions.filter {
                                            draft.title.isBlank() ||
                                                (it.contains(draft.title, ignoreCase = true) && !it.equals(draft.title, ignoreCase = true))
                                        }.take(5)

                                        if (matching.isNotEmpty()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                matching.forEach { hint ->
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .background(colors.cardTonal)
                                                            .clickable {
                                                                expenseDrafts[idx] = draft.copy(title = hint)
                                                                hasUserEdited = true
                                                            }
                                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                                    ) {
                                                        Text(
                                                            text = hint,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = colors.primaryText
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            onClick = {
                                expenseDrafts.add(ExpenseDraft(uid = nextDraftUid++, title = "", amountText = ""))
                                hasUserEdited = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = colors.cardTonal,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("editor_add_expense_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = colors.primaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.editor_add_expense),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.primaryText
                                )
                            }
                        }
                    }
                }

                // 7. Заметка (необязательно)
                item(key = "editor_note_card") {
                    TaxiCard(contentPadding = 16.dp) {
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = {
                                noteText = it
                                hasUserEdited = true
                            },
                            label = { Text("${stringResource(R.string.editor_note_label)} (необязательно)") },
                            maxLines = 3,
                            colors = textFieldColors,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_note_input")
                        )
                    }
                }

                // Delete button in edit mode
                if (isEditMode) {
                    item {
                        TextButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("editor_delete_button")
                        ) {
                            Text(
                                text = stringResource(R.string.editor_delete),
                                color = colors.trendNegative,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(8.dp)) }
            }
        }

        // Итог «Чистый доход» + Жёлтая кнопка «Сохранить»
        Surface(
            color = colors.cardSurface,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                HorizontalDivider(color = colors.divider, thickness = 1.dp)
                Spacer(modifier = Modifier.height(10.dp))

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.trendNegative,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Чистый доход:",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.secondaryText
                    )
                    Text(
                        text = Formatters.formatMoney(liveNetKopecks),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (liveNetKopecks < 0L) colors.trendNegative else colors.primaryText,
                        modifier = Modifier.testTag("editor_live_net_income")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                YellowPrimaryButton(
                    text = stringResource(R.string.editor_save),
                    onClick = {
                        if (totalDurationMin !in TaxiCalculations.MIN_DURATION_MIN..TaxiCalculations.MAX_DURATION_MIN) {
                            validationError = "Укажите отработанное время от 0:01 до 24:00"
                            return@YellowPrimaryButton
                        }
                        val parsedIncome = TaxiCalculations.parseRublesToKopecks(incomeText)
                        if (parsedIncome == null) {
                            validationError = "Проверьте сумму дохода"
                            return@YellowPrimaryButton
                        }
                        val parsedTips = if (showTipsField) {
                            TaxiCalculations.parseRublesToKopecks(tipsText)
                        } else {
                            0L
                        }
                        if (parsedTips == null) {
                            validationError = "Проверьте сумму чаевых"
                            return@YellowPrimaryButton
                        }
                        val parsedMileage = TaxiCalculations.parseDoubleOrZero(mileageText)
                        if (parsedMileage == null) {
                            validationError = "Проверьте пробег"
                            return@YellowPrimaryButton
                        }

                        val nowMs = System.currentTimeMillis()
                        val finalEndAt = customEndAtMs ?: nowMs
                        val finalStartAt = TaxiCalculations.calculateStartAt(finalEndAt, totalDurationMin)
                        val finalFuelCost = if (settings.autoFuelCalculationEnabled) {
                            TaxiCalculations.calculateFuelCostKopecks(
                                mileageKm = parsedMileage,
                                fuelConsumptionPer100Km = fuelConsumptionSnapshot,
                                fuelPriceRub = fuelPriceSnapshot
                            )
                        } else {
                            val parsedManual = TaxiCalculations.parseRublesToKopecks(manualFuelText)
                            if (parsedManual == null) {
                                validationError = "Проверьте сумму заправки"
                                return@YellowPrimaryButton
                            }
                            parsedManual
                        }

                        val finalExpenses = expenseDrafts.mapNotNull { draft ->
                            val amt = TaxiCalculations.parseRublesToKopecks(draft.amountText) ?: 0L
                            if (amt <= 0L && draft.title.isBlank()) {
                                null
                            } else {
                                ExtraExpenseData(
                                    title = draft.title.trim().ifEmpty { "Прочее" },
                                    amountKopecks = amt
                                )
                            }
                        }

                        val entry = WorkEntryData(
                            id = existingEntry?.id ?: 0L,
                            endAt = finalEndAt,
                            durationMin = totalDurationMin,
                            startAt = finalStartAt,
                            incomeKopecks = parsedIncome,
                            tipsKopecks = parsedTips,
                            mileageKm = parsedMileage,
                            orders = if (ordersCount > 0) ordersCount else null,
                            fuelPriceSnapshot = fuelPriceSnapshot,
                            fuelConsumptionSnapshot = fuelConsumptionSnapshot,
                            fuelCostKopecks = finalFuelCost,
                            note = noteText.trim().ifEmpty { null },
                            createdAt = existingEntry?.createdAt ?: nowMs,
                            updatedAt = nowMs,
                            extraExpenses = finalExpenses
                        )
                        onSave(entry)
                    },
                    modifier = Modifier.testTag("editor_save_button")
                )
            }
        }
    }

    // Optional DatePicker -> TimePicker (opened by tapping the time range banner for backdated shifts)
    if (showDatePicker) {
        val currentEndDate = Instant.ofEpochMilli(effectiveEndAt).atZone(zoneId).toLocalDate()
        val initialUtcMillis = currentEndDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedMillis = datePickerState.selectedDateMillis
                        if (selectedMillis != null) {
                            pendingPickedDate = Instant.ofEpochMilli(selectedMillis).atZone(ZoneOffset.UTC).toLocalDate()
                            showDatePicker = false
                            showTimePicker = true
                        } else {
                            showDatePicker = false
                        }
                    }
                ) {
                    Text("Далее", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Отмена", color = colors.secondaryText)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val currentEndTime = Instant.ofEpochMilli(effectiveEndAt).atZone(zoneId).toLocalTime()
        val timePickerState = rememberTimePickerState(
            initialHour = currentEndTime.hour,
            initialMinute = currentEndTime.minute,
            is24Hour = true
        )

        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = colors.cardSurface,
            title = {
                Text("Время окончания", style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
            },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val date = pendingPickedDate ?: Instant.ofEpochMilli(effectiveEndAt).atZone(zoneId).toLocalDate()
                        val ldt = LocalDateTime.of(date, LocalTime.of(timePickerState.hour, timePickerState.minute))
                        customEndAtMs = ldt.atZone(zoneId).toInstant().toEpochMilli()
                        hasUserEdited = true
                        showTimePicker = false
                    }
                ) {
                    Text("Выбрать", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Отмена", color = colors.secondaryText)
                }
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = colors.cardSurface,
            title = { Text("Выйти без сохранения?", color = colors.primaryText) },
            text = { Text("Введённые данные не будут сохранены.", color = colors.secondaryText) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onBack()
                    }
                ) {
                    Text("Выйти", color = colors.trendNegative, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Остаться", color = colors.primaryText)
                }
            }
        )
    }

    if (showDeleteDialog && editingEntryId != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = colors.cardSurface,
            title = { Text("Удалить запись?", color = colors.primaryText) },
            text = { Text("Запись и связанные с ней доп. расходы будут удалены без возможности отмены.", color = colors.secondaryText) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(editingEntryId)
                    }
                ) {
                    Text("Удалить", color = colors.trendNegative, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Отмена", color = colors.primaryText)
                }
            }
        )
    }
}

private fun filterDecimalInput(raw: String): String {
    var hasSeparator = false
    val sb = StringBuilder()
    for (c in raw) {
        if (c.isDigit()) {
            sb.append(c)
        } else if ((c == '.' || c == ',') && !hasSeparator) {
            hasSeparator = true
            sb.append(c)
        }
    }
    return sb.toString().take(12)
}
