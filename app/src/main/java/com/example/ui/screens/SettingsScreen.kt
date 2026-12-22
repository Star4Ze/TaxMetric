package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.domain.AppSettings
import com.example.domain.Formatters
import com.example.domain.FuelSettingHistoryItem
import com.example.domain.TaxiCalculations
import com.example.domain.ThemeMode
import com.example.ui.components.RadioSelectionRow
import com.example.ui.components.TaxiCard
import com.example.ui.components.YellowPrimaryButton
import com.example.ui.theme.TaxiTheme
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    fuelHistory: List<FuelSettingHistoryItem>,
    dbSyncError: String?,
    onSaveFuelSettings: (Double, Double) -> Unit,
    onToggleAutoFuelCalculation: (Boolean) -> Unit,
    onSaveDailyMandatoryPayment: (enabled: Boolean, amountKopecks: Long, title: String, startEpochDay: Long?) -> Unit,
    onOpenGoals: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onUpdateNightSchedule: (Int, Int) -> Unit,
    onSelectFirstDayOfWeek: (DayOfWeek) -> Unit,
    onCreateNewDatabase: () -> Unit,
    onOpenExistingDatabase: () -> Unit,
    onSyncDatabaseNow: () -> Unit,
    onExportBackup: () -> Unit,
    onRequestImportBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaxiTheme.colors

    var priceText by remember { mutableStateOf(Formatters.formatDoubleTrimmed(settings.fuelPrice)) }
    var consumptionText by remember { mutableStateOf(Formatters.formatDoubleTrimmed(settings.fuelConsumption)) }
    var fuelError by remember { mutableStateOf<String?>(null) }
    var showFuelHistory by remember { mutableStateOf(false) }

    var mandatoryEnabled by remember { mutableStateOf(settings.dailyMandatoryPaymentEnabled) }
    var mandatoryAmountText by remember {
        mutableStateOf(Formatters.formatMoneyForInput(settings.dailyMandatoryPaymentKopecks))
    }
    var mandatoryTitleText by remember { mutableStateOf(settings.dailyMandatoryPaymentTitle) }
    var mandatoryStartEpochDay by remember { mutableStateOf(settings.dailyMandatoryPaymentStartEpochDay) }
    var mandatoryError by remember { mutableStateOf<String?>(null) }
    var pickingMandatoryStartDate by remember { mutableStateOf(false) }

    LaunchedEffect(settings.fuelPrice, settings.fuelConsumption) {
        priceText = Formatters.formatDoubleTrimmed(settings.fuelPrice).replace("\u00A0", "")
        consumptionText = Formatters.formatDoubleTrimmed(settings.fuelConsumption).replace("\u00A0", "")
    }

    LaunchedEffect(
        settings.dailyMandatoryPaymentEnabled,
        settings.dailyMandatoryPaymentKopecks,
        settings.dailyMandatoryPaymentTitle,
        settings.dailyMandatoryPaymentStartEpochDay
    ) {
        mandatoryEnabled = settings.dailyMandatoryPaymentEnabled
        mandatoryAmountText = Formatters.formatMoneyForInput(settings.dailyMandatoryPaymentKopecks)
        mandatoryTitleText = settings.dailyMandatoryPaymentTitle
        mandatoryStartEpochDay = settings.dailyMandatoryPaymentStartEpochDay
    }

    var pickingNightStart by remember { mutableStateOf(false) }
    var pickingNightEnd by remember { mutableStateOf(false) }
    var showFirstDaySheet by remember { mutableStateOf(false) }
    var showImportWarning by remember { mutableStateOf(false) }
    var showOpenDbWarning by remember { mutableStateOf(false) }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accentBlue,
        unfocusedBorderColor = colors.divider,
        focusedTextColor = colors.primaryText,
        unfocusedTextColor = colors.primaryText
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineLarge,
                color = colors.primaryText,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
            )
        }

        // 1. Топливо (авторасчёт по пробегу + параметры)
        item(key = "fuel") {
            TaxiCard {
                Text(
                    text = stringResource(R.string.settings_fuel_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.primaryText
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.cardTonal)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Авторасчёт топлива по пробегу",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primaryText
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (settings.autoFuelCalculationEnabled) {
                                "Считается автоматически по пробегу, цене литра и расходу"
                            } else {
                                "Отключён — заправку до полного бака можно указывать вручную за нужную смену"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    }
                    Switch(
                        checked = settings.autoFuelCalculationEnabled,
                        onCheckedChange = onToggleAutoFuelCalculation,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.onAccentYellow,
                            checkedTrackColor = colors.accentYellow
                        ),
                        modifier = Modifier.testTag("settings_auto_fuel_switch")
                    )
                }

                AnimatedVisibility(visible = settings.autoFuelCalculationEnabled) {
                    Column {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.settings_fuel_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = priceText,
                                onValueChange = { raw ->
                                    priceText = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(8)
                                    fuelError = null
                                },
                                label = { Text("Цена литра, ₽") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                colors = textFieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_fuel_price_input")
                            )

                            OutlinedTextField(
                                value = consumptionText,
                                onValueChange = { raw ->
                                    consumptionText = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(8)
                                    fuelError = null
                                },
                                label = { Text("Расход, л/100 км") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                colors = textFieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_fuel_consumption_input")
                            )
                        }

                        if (fuelError != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = fuelError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.trendNegative
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        val parsedPrice = TaxiCalculations.parseDoubleOrZero(priceText)
                        val parsedCons = TaxiCalculations.parseDoubleOrZero(consumptionText)
                        val isChanged = parsedPrice != null && parsedCons != null &&
                            (parsedPrice != settings.fuelPrice || parsedCons != settings.fuelConsumption)

                        YellowPrimaryButton(
                            text = "Сохранить параметры топлива",
                            enabled = isChanged,
                            onClick = {
                                if (parsedPrice == null || parsedCons == null) {
                                    fuelError = "Введите корректные положительные числа"
                                } else {
                                    onSaveFuelSettings(parsedPrice, parsedCons)
                                }
                            },
                            modifier = Modifier.testTag("settings_save_fuel_button")
                        )

                        if (fuelHistory.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { showFuelHistory = !showFuelHistory }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = colors.secondaryText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "История изменений (${fuelHistory.size})",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = colors.secondaryText
                                    )
                                }
                                Text(
                                    text = if (showFuelHistory) "Скрыть" else "Показать",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accentBlue
                                )
                            }

                            AnimatedVisibility(visible = showFuelHistory) {
                                Column(
                                    modifier = Modifier.padding(top = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val zoneId = ZoneId.systemDefault()
                                    fuelHistory.take(10).forEach { item ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(colors.cardTonal)
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = Formatters.formatDateTime(item.changedAt, zoneId),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.secondaryText
                                            )
                                            Text(
                                                text = "${Formatters.formatDoubleTrimmed(item.fuelPrice)} ₽/л · ${Formatters.formatDoubleTrimmed(item.fuelConsumption)} л",
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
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
        }

        // 2. Ежедневный обязательный платёж (например, аренда авто)
        item(key = "mandatory_payment") {
            TaxiCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f).padding(end = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsCar,
                            contentDescription = null,
                            tint = colors.accentBlue,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Ежедневный платёж",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.primaryText
                        )
                    }
                    Switch(
                        checked = mandatoryEnabled,
                        onCheckedChange = { checked ->
                            mandatoryEnabled = checked
                            mandatoryError = null
                            val parsedAmt = TaxiCalculations.parseRublesToKopecks(mandatoryAmountText) ?: 0L
                            val cleanTitle = mandatoryTitleText.trim().ifEmpty { "Аренда" }
                            if (!checked) {
                                onSaveDailyMandatoryPayment(false, parsedAmt, cleanTitle, mandatoryStartEpochDay)
                            } else if (parsedAmt > 0L) {
                                onSaveDailyMandatoryPayment(true, parsedAmt, cleanTitle, mandatoryStartEpochDay)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.onAccentYellow,
                            checkedTrackColor = colors.accentYellow
                        ),
                        modifier = Modifier.testTag("settings_mandatory_switch")
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Ежедневный обязательный расход (например, аренда авто) автоматически вычитается из чистого дохода за день, неделю, месяц и в аналитике.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )

                AnimatedVisibility(visible = mandatoryEnabled) {
                    Column {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = mandatoryAmountText,
                                onValueChange = { raw ->
                                    mandatoryAmountText = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(9)
                                    mandatoryError = null
                                },
                                label = { Text("Сумма в день, ₽") },
                                placeholder = { Text("2500", color = colors.secondaryText) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                colors = textFieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_mandatory_amount_input")
                            )

                            OutlinedTextField(
                                value = mandatoryTitleText,
                                onValueChange = { raw ->
                                    mandatoryTitleText = raw.take(24)
                                    mandatoryError = null
                                },
                                label = { Text("Название") },
                                placeholder = { Text("Аренда", color = colors.secondaryText) },
                                singleLine = true,
                                colors = textFieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_mandatory_title_input")
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val startDateLabel = mandatoryStartEpochDay?.let { epochDay ->
                            val d = LocalDate.ofEpochDay(epochDay)
                            val base = Formatters.formatDayShortMonth(d)
                            if (d.year != LocalDate.now().year) "$base ${d.year}" else base
                        } ?: "С первой записи (все дни)"

                        Surface(
                            onClick = { pickingMandatoryStartDate = true },
                            shape = RoundedCornerShape(14.dp),
                            color = colors.cardTonal,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_mandatory_start_date_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Учитывать с даты",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.secondaryText
                                    )
                                    Text(
                                        text = startDateLabel,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = colors.primaryText
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = "Выбрать дату начала",
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        if (mandatoryError != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = mandatoryError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.trendNegative
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        val parsedMandKopecks = TaxiCalculations.parseRublesToKopecks(mandatoryAmountText)
                        val cleanMandTitle = mandatoryTitleText.trim().ifEmpty { "Аренда" }
                        val isMandatoryChanged = parsedMandKopecks != null && parsedMandKopecks > 0L && (
                            !settings.dailyMandatoryPaymentEnabled ||
                                parsedMandKopecks != settings.dailyMandatoryPaymentKopecks ||
                                cleanMandTitle != settings.dailyMandatoryPaymentTitle ||
                                mandatoryStartEpochDay != settings.dailyMandatoryPaymentStartEpochDay
                            )

                        YellowPrimaryButton(
                            text = "Сохранить ежедневный платёж",
                            enabled = isMandatoryChanged,
                            onClick = {
                                if (parsedMandKopecks == null || parsedMandKopecks <= 0L) {
                                    mandatoryError = "Введите сумму в день больше нуля"
                                } else {
                                    onSaveDailyMandatoryPayment(
                                        true,
                                        parsedMandKopecks,
                                        cleanMandTitle,
                                        mandatoryStartEpochDay
                                    )
                                }
                            },
                            modifier = Modifier.testTag("settings_save_mandatory_button")
                        )
                    }
                }
            }
        }

        // 2. Цели
        item(key = "goals") {
            val activeCount = settings.activeGoals().size
            TaxiCard(
                onClick = onOpenGoals,
                modifier = Modifier.testTag("settings_goals_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Flag,
                            contentDescription = "Цели",
                            tint = colors.primaryText
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.settings_goals_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.primaryText
                            )
                            Text(
                                text = if (activeCount > 0) "Активных целей: $activeCount" else "Не настроены",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.secondaryText
                    )
                }
            }
        }

        // 3. Тема (все 4 режима + настройка часов для Авто)
        item(key = "theme") {
            TaxiCard {
                Text(
                    text = stringResource(R.string.settings_theme_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.primaryText
                )
                Spacer(modifier = Modifier.height(8.dp))

                ThemeMode.entries.forEach { mode ->
                    val subtitle = if (mode == ThemeMode.AUTO_TIME) {
                        "Ночная тема с ${Formatters.formatMinuteOfDay(settings.nightStartMinuteOfDay)} до ${Formatters.formatMinuteOfDay(settings.nightEndMinuteOfDay)}"
                    } else {
                        null
                    }
                    RadioSelectionRow(
                        title = mode.titleRu,
                        subtitle = subtitle,
                        selected = settings.themeMode == mode,
                        onClick = { onSelectThemeMode(mode) },
                        modifier = Modifier.testTag("settings_theme_${mode.name.lowercase()}")
                    )
                }

                AnimatedVisibility(visible = settings.themeMode == ThemeMode.AUTO_TIME) {
                    Column {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                onClick = { pickingNightStart = true },
                                shape = RoundedCornerShape(14.dp),
                                color = colors.cardTonal,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_night_start_button")
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                    Text("Ночь с", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                                    Text(
                                        text = Formatters.formatMinuteOfDay(settings.nightStartMinuteOfDay),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = colors.primaryText
                                    )
                                }
                            }
                            Surface(
                                onClick = { pickingNightEnd = true },
                                shape = RoundedCornerShape(14.dp),
                                color = colors.cardTonal,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_night_end_button")
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                    Text("До утра", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                                    Text(
                                        text = Formatters.formatMinuteOfDay(settings.nightEndMinuteOfDay),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = colors.primaryText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Файл базы данных (.db)
        item(key = "database_file") {
            val zoneId = remember { ZoneId.systemDefault() }
            TaxiCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Storage,
                        contentDescription = null,
                        tint = colors.accentBlue,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Файл базы данных (.db)",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.primaryText
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Все смены, расходы и настройки автоматически сохраняются в привязанный файл базы данных.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.cardTonal)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Текущий файл",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondaryText
                            )
                            Text(
                                text = settings.linkedDbDisplayName ?: "Не привязана",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primaryText
                            )
                        }
                        if (!settings.linkedDbUri.isNullOrBlank()) {
                            Surface(
                                onClick = onSyncDatabaseNow,
                                shape = RoundedCornerShape(12.dp),
                                color = colors.cardSurface,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("settings_sync_db_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Sync,
                                        contentDescription = "Синхронизировать базу данных",
                                        tint = colors.accentBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (dbSyncError != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = colors.trendNegative,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = dbSyncError,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.trendNegative
                            )
                        }
                    } else if (!settings.linkedDbUri.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = colors.trendPositive,
                                modifier = Modifier.size(16.dp)
                            )
                            val syncText = settings.lastDbSyncAt?.let { ts ->
                                "Автосохранение активно · ${Formatters.formatDateTime(ts, zoneId)}"
                            } ?: "Автосохранение активно"
                            Text(
                                text = syncText,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    onClick = onCreateNewDatabase,
                    shape = RoundedCornerShape(16.dp),
                    color = colors.cardTonal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("settings_create_db_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = colors.accentBlue
                        )
                        Text(
                            text = "Создать новый файл базы (.db)",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    onClick = { showOpenDbWarning = true },
                    shape = RoundedCornerShape(16.dp),
                    color = colors.cardTonal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("settings_open_db_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = colors.primaryText
                        )
                        Text(
                            text = "Открыть другой файл базы (.db)",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText
                        )
                    }
                }
            }
        }

        // 5. Резервная копия (JSON через SAF)
        item(key = "backup_json") {
            TaxiCard {
                Text(
                    text = stringResource(R.string.settings_backup_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.primaryText
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Дополнительный экспорт и импорт в формате JSON.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    onClick = onExportBackup,
                    shape = RoundedCornerShape(16.dp),
                    color = colors.cardTonal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("settings_export_backup_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Backup,
                            contentDescription = null,
                            tint = colors.accentBlue
                        )
                        Text(
                            text = stringResource(R.string.settings_backup_export),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    onClick = { showImportWarning = true },
                    shape = RoundedCornerShape(16.dp),
                    color = colors.cardTonal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("settings_import_backup_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Restore,
                            contentDescription = null,
                            tint = colors.primaryText
                        )
                        Text(
                            text = stringResource(R.string.settings_backup_import),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText
                        )
                    }
                }
            }
        }

        // 6. Первый день недели
        item(key = "first_day") {
            TaxiCard(
                onClick = { showFirstDaySheet = true },
                modifier = Modifier.testTag("settings_first_day_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.settings_first_day_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText
                        )
                        Text(
                            text = Formatters.fullWeekday(settings.firstDayOfWeek),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.secondaryText
                    )
                }
            }
        }

        // 7. О приложении
        item(key = "about") {
            TaxiCard {
                Text(
                    text = stringResource(R.string.settings_about_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.primaryText
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Трекер таксиста · версия ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryText
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Полностью офлайн, без доступа в интернет и сторонних сервисов.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
            }
        }

        item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(12.dp)) }
    }

    // TimePicker dialogs for night start / end
    if (pickingNightStart) {
        val state = rememberTimePickerState(
            initialHour = settings.nightStartMinuteOfDay / 60,
            initialMinute = settings.nightStartMinuteOfDay % 60,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { pickingNightStart = false },
            containerColor = colors.cardSurface,
            title = { Text("Начало ночной темы", color = colors.primaryText) },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = state)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateNightSchedule(state.hour * 60 + state.minute, settings.nightEndMinuteOfDay)
                        pickingNightStart = false
                    }
                ) {
                    Text("Сохранить", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pickingNightStart = false }) {
                    Text("Отмена", color = colors.secondaryText)
                }
            }
        )
    }

    if (pickingNightEnd) {
        val state = rememberTimePickerState(
            initialHour = settings.nightEndMinuteOfDay / 60,
            initialMinute = settings.nightEndMinuteOfDay % 60,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { pickingNightEnd = false },
            containerColor = colors.cardSurface,
            title = { Text("Окончание ночной темы", color = colors.primaryText) },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = state)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateNightSchedule(settings.nightStartMinuteOfDay, state.hour * 60 + state.minute)
                        pickingNightEnd = false
                    }
                ) {
                    Text("Сохранить", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pickingNightEnd = false }) {
                    Text("Отмена", color = colors.secondaryText)
                }
            }
        )
    }

    if (showFirstDaySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var draftDay by remember(settings.firstDayOfWeek) { mutableStateOf(settings.firstDayOfWeek) }
        ModalBottomSheet(
            onDismissRequest = { showFirstDaySheet = false },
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
                    text = stringResource(R.string.settings_first_day_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.primaryText
                )
                Spacer(modifier = Modifier.height(12.dp))
                DayOfWeek.entries.forEach { dow ->
                    RadioSelectionRow(
                        title = Formatters.fullWeekday(dow),
                        selected = draftDay == dow,
                        onClick = { draftDay = dow }
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                YellowPrimaryButton(
                    text = "Выбрать",
                    onClick = {
                        onSelectFirstDayOfWeek(draftDay)
                        showFirstDaySheet = false
                    }
                )
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (showImportWarning) {
        AlertDialog(
            onDismissRequest = { showImportWarning = false },
            containerColor = colors.cardSurface,
            title = { Text("Восстановить из JSON?", color = colors.primaryText) },
            text = {
                Text(
                    text = "Текущие записи, доп. расходы, цели и настройки будут полностью заменены данными из выбранного JSON-файла и сохранены в текущую базу данных.",
                    color = colors.secondaryText
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showImportWarning = false
                        onRequestImportBackup()
                    }
                ) {
                    Text("Выбрать файл", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportWarning = false }) {
                    Text("Отмена", color = colors.secondaryText)
                }
            }
        )
    }

    if (pickingMandatoryStartDate) {
        val initialDate = mandatoryStartEpochDay?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now()
        val initialUtcMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)

        DatePickerDialog(
            onDismissRequest = { pickingMandatoryStartDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedMillis = datePickerState.selectedDateMillis
                        if (selectedMillis != null) {
                            val picked = Instant.ofEpochMilli(selectedMillis).atZone(ZoneOffset.UTC).toLocalDate()
                            mandatoryStartEpochDay = picked.toEpochDay()
                        }
                        pickingMandatoryStartDate = false
                    }
                ) {
                    Text("Выбрать", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                Row {
                    if (mandatoryStartEpochDay != null) {
                        TextButton(
                            onClick = {
                                mandatoryStartEpochDay = null
                                pickingMandatoryStartDate = false
                            }
                        ) {
                            Text("Все дни", color = colors.primaryText)
                        }
                    }
                    TextButton(onClick = { pickingMandatoryStartDate = false }) {
                        Text("Отмена", color = colors.secondaryText)
                    }
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showOpenDbWarning) {
        AlertDialog(
            onDismissRequest = { showOpenDbWarning = false },
            containerColor = colors.cardSurface,
            title = { Text("Открыть другой файл базы?", color = colors.primaryText) },
            text = {
                Text(
                    text = "Приложение переключится на выбранный файл .db. Текущие данные на экране заменятся содержимым нового файла (прежний файл .db останется на устройстве).",
                    color = colors.secondaryText
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showOpenDbWarning = false
                        onOpenExistingDatabase()
                    }
                ) {
                    Text("Выбрать .db", color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showOpenDbWarning = false }) {
                    Text("Отмена", color = colors.secondaryText)
                }
            }
        )
    }
}
