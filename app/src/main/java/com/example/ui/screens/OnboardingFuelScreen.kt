package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AppSettings
import com.example.domain.Formatters
import com.example.domain.OnboardingSetupConfig
import com.example.domain.TaxiCalculations
import com.example.ui.components.TaxiCard
import com.example.ui.components.YellowPrimaryButton
import com.example.ui.theme.TaxiTheme
import java.time.LocalDate
import kotlin.math.roundToLong

@Composable
fun OnboardingFuelScreen(
    initialSettings: AppSettings,
    isBusy: Boolean,
    onCreateNewDatabase: (OnboardingSetupConfig) -> Unit,
    onOpenExistingDatabase: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaxiTheme.colors
    val focusManager = LocalFocusManager.current

    // Both toggles default to OFF on first launch as requested
    var autoFuelEnabled by rememberSaveable { mutableStateOf(false) }
    var priceText by rememberSaveable {
        mutableStateOf(
            if (initialSettings.isOnboardingCompleted && initialSettings.fuelPrice > 0.0) {
                Formatters.formatDoubleTrimmed(initialSettings.fuelPrice).replace("\u00A0", "")
            } else {
                ""
            }
        )
    }
    var consumptionText by rememberSaveable {
        mutableStateOf(
            if (initialSettings.isOnboardingCompleted && initialSettings.fuelConsumption > 0.0) {
                Formatters.formatDoubleTrimmed(initialSettings.fuelConsumption).replace("\u00A0", "")
            } else {
                ""
            }
        )
    }

    var mandatoryEnabled by rememberSaveable { mutableStateOf(false) }
    var mandatoryAmountText by rememberSaveable { mutableStateOf("") }
    var mandatoryTitleText by rememberSaveable { mutableStateOf("Аренда") }

    var errorMessage by remember { mutableStateOf<String?>(null) }

    val parsedPrice = priceText.replace(',', '.').toDoubleOrNull()
    val parsedConsumption = consumptionText.replace(',', '.').toDoubleOrNull()
    val isPreviewAvailable = autoFuelEnabled &&
        parsedPrice != null && parsedPrice > 0.0 &&
        parsedConsumption != null && parsedConsumption > 0.0

    fun submitCreateNewDb() {
        var resolvedPrice: Double? = null
        var resolvedConsumption: Double? = null

        if (autoFuelEnabled) {
            val price = priceText.replace(',', '.').toDoubleOrNull()
            val consumption = consumptionText.replace(',', '.').toDoubleOrNull()
            when {
                price == null || price <= 0.0 -> {
                    errorMessage = "Укажите цену литра топлива больше нуля"
                    return
                }
                price > 10_000.0 -> {
                    errorMessage = "Проверьте цену литра топлива"
                    return
                }
                consumption == null || consumption <= 0.0 -> {
                    errorMessage = "Укажите расход топлива на 100 км больше нуля"
                    return
                }
                consumption > 100.0 -> {
                    errorMessage = "Проверьте расход топлива на 100 км"
                    return
                }
            }
            resolvedPrice = price
            resolvedConsumption = consumption
        }

        var resolvedMandatoryKopecks = 0L
        var resolvedMandatoryTitle = "Аренда"
        var resolvedMandatoryStartEpochDay: Long? = null

        if (mandatoryEnabled) {
            val amountRub = mandatoryAmountText.replace(',', '.').toDoubleOrNull()
            if (amountRub == null || amountRub <= 0.0) {
                errorMessage = "Укажите сумму ежедневного платежа больше нуля"
                return
            }
            if (amountRub > 1_000_000.0) {
                errorMessage = "Проверьте сумму ежедневного платежа"
                return
            }
            resolvedMandatoryKopecks = (amountRub * 100.0).roundToLong()
            resolvedMandatoryTitle = mandatoryTitleText.trim().ifEmpty { "Аренда" }
            resolvedMandatoryStartEpochDay = LocalDate.now().toEpochDay()
        }

        errorMessage = null
        focusManager.clearFocus()
        onCreateNewDatabase(
            OnboardingSetupConfig(
                autoFuelCalculationEnabled = autoFuelEnabled,
                fuelPrice = resolvedPrice,
                fuelConsumption = resolvedConsumption,
                dailyMandatoryPaymentEnabled = mandatoryEnabled,
                dailyMandatoryPaymentKopecks = resolvedMandatoryKopecks,
                dailyMandatoryPaymentTitle = resolvedMandatoryTitle,
                dailyMandatoryPaymentStartEpochDay = resolvedMandatoryStartEpochDay
            )
        )
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accentBlue,
        unfocusedBorderColor = colors.divider,
        focusedTextColor = colors.primaryText,
        unfocusedTextColor = colors.primaryText,
        focusedLabelColor = colors.accentBlue,
        unfocusedLabelColor = colors.secondaryText,
        cursorColor = colors.accentBlue
    )

    val switchColors = SwitchDefaults.colors(
        checkedThumbColor = colors.onAccentYellow,
        checkedTrackColor = colors.accentYellow,
        uncheckedThumbColor = colors.secondaryText,
        uncheckedTrackColor = colors.cardTonal,
        uncheckedBorderColor = colors.divider
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(colors.accentYellow),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = stringResource(R.string.onboarding_title),
                        tint = colors.onAccentYellow,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = stringResource(R.string.onboarding_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.primaryText
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stringResource(R.string.onboarding_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryText
                )

                Spacer(modifier = Modifier.height(20.dp))

                // === CARD 1: AUTO FUEL CALCULATION TOGGLE ===
                TaxiCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.cardTonal),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalGasStation,
                                contentDescription = null,
                                tint = colors.primaryText,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Авторасчёт топлива по пробегу",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primaryText
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (autoFuelEnabled) {
                                    "Топливо будет списываться автоматически по пробегу смены"
                                } else {
                                    "Выключено — заправки можно указывать вручную в нужные смены"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        Switch(
                            checked = autoFuelEnabled,
                            onCheckedChange = { checked ->
                                autoFuelEnabled = checked
                                errorMessage = null
                            },
                            enabled = !isBusy,
                            colors = switchColors,
                            modifier = Modifier.testTag("onboarding_auto_fuel_switch")
                        )
                    }

                    AnimatedVisibility(visible = autoFuelEnabled) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Spacer(modifier = Modifier.height(16.dp))

                            OutlinedTextField(
                                value = priceText,
                                onValueChange = { raw ->
                                    priceText = filterDecimalInput(raw, maxLength = 8)
                                    errorMessage = null
                                },
                                label = { Text(stringResource(R.string.onboarding_fuel_price_label)) },
                                placeholder = { Text("Например, 60", color = colors.secondaryText) },
                                suffix = { Text("₽/л", color = colors.secondaryText) },
                                singleLine = true,
                                enabled = !isBusy,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                colors = textFieldColors,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_fuel_price_input")
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = consumptionText,
                                onValueChange = { raw ->
                                    consumptionText = filterDecimalInput(raw, maxLength = 7)
                                    errorMessage = null
                                },
                                label = { Text(stringResource(R.string.onboarding_fuel_consumption_label)) },
                                placeholder = { Text("Например, 9,5", color = colors.secondaryText) },
                                suffix = { Text("л/100 км", color = colors.secondaryText) },
                                singleLine = true,
                                enabled = !isBusy,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = if (mandatoryEnabled) ImeAction.Next else ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                    onDone = { focusManager.clearFocus() }
                                ),
                                colors = textFieldColors,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_fuel_consumption_input")
                            )

                            AnimatedVisibility(visible = isPreviewAvailable) {
                                if (parsedPrice != null && parsedConsumption != null) {
                                    val costPer100Km = TaxiCalculations.calculateFuelCostKopecks(
                                        mileageKm = 100.0,
                                        fuelConsumptionPer100Km = parsedConsumption,
                                        fuelPriceRub = parsedPrice
                                    )
                                    val costPer1Km = TaxiCalculations.calculateFuelCostKopecks(
                                        mileageKm = 1.0,
                                        fuelConsumptionPer100Km = parsedConsumption,
                                        fuelPriceRub = parsedPrice
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 12.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(colors.cardTonal)
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "Расход на 100 км",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colors.secondaryText
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = Formatters.formatMoney(costPer100Km),
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = colors.primaryText
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "Цена 1 км",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colors.secondaryText
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = Formatters.formatMoney(costPer1Km),
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = colors.primaryText
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // === CARD 2: DAILY MANDATORY PAYMENT TOGGLE ===
                TaxiCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.cardTonal),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = colors.primaryText,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ежедневный обязательный платёж",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primaryText
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (mandatoryEnabled) {
                                    "Будет учитываться как ежедневный расход с сегодняшнего дня"
                                } else {
                                    "Например, аренда авто — можно включить позже в настройках"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        Switch(
                            checked = mandatoryEnabled,
                            onCheckedChange = { checked ->
                                mandatoryEnabled = checked
                                errorMessage = null
                            },
                            enabled = !isBusy,
                            colors = switchColors,
                            modifier = Modifier.testTag("onboarding_mandatory_switch")
                        )
                    }

                    AnimatedVisibility(visible = mandatoryEnabled) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Spacer(modifier = Modifier.height(16.dp))

                            OutlinedTextField(
                                value = mandatoryAmountText,
                                onValueChange = { raw ->
                                    mandatoryAmountText = filterDecimalInput(raw, maxLength = 9)
                                    errorMessage = null
                                },
                                label = { Text("Сумма в день, ₽") },
                                placeholder = { Text("Например, 2500", color = colors.secondaryText) },
                                suffix = { Text("₽/день", color = colors.secondaryText) },
                                singleLine = true,
                                enabled = !isBusy,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                colors = textFieldColors,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_mandatory_amount_input")
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = mandatoryTitleText,
                                onValueChange = { raw ->
                                    if (raw.length <= 40) {
                                        mandatoryTitleText = raw
                                    }
                                },
                                label = { Text("Название расхода") },
                                placeholder = { Text("Аренда", color = colors.secondaryText) },
                                singleLine = true,
                                enabled = !isBusy,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { focusManager.clearFocus() }
                                ),
                                colors = textFieldColors,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_mandatory_title_input")
                            )
                        }
                    }
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.trendNegative,
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .testTag("onboarding_error_text")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.onboarding_settings_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        color = colors.accentBlue,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 3.dp
                    )
                }

                YellowPrimaryButton(
                    text = stringResource(R.string.onboarding_continue),
                    enabled = !isBusy,
                    onClick = { submitCreateNewDb() },
                    modifier = Modifier.testTag("onboarding_continue_button")
                )

                Surface(
                    onClick = onOpenExistingDatabase,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(26.dp),
                    color = colors.cardSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("onboarding_open_db_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = colors.accentBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.onboarding_open_existing_file),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primaryText
                        )
                    }
                }
            }
        }
    }
}

private fun filterDecimalInput(raw: String, maxLength: Int): String {
    var hasSeparator = false
    val sb = StringBuilder()
    for (ch in raw) {
        if (sb.length >= maxLength) break
        when {
            ch.isDigit() -> sb.append(ch)
            (ch == '.' || ch == ',') && !hasSeparator -> {
                hasSeparator = true
                sb.append(ch)
            }
        }
    }
    return sb.toString()
}
