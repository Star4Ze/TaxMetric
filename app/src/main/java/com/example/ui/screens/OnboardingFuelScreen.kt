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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.domain.Formatters
import com.example.domain.TaxiCalculations
import com.example.ui.components.TaxiCard
import com.example.ui.components.YellowPrimaryButton
import com.example.ui.theme.TaxiTheme

@Composable
fun OnboardingFuelScreen(
    onComplete: (priceRub: Double, consumptionPer100Km: Double) -> Unit,
    onRestoreBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaxiTheme.colors
    val focusManager = LocalFocusManager.current

    var priceText by rememberSaveable { mutableStateOf("") }
    var consumptionText by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val parsedPrice = priceText.replace(',', '.').toDoubleOrNull()
    val parsedConsumption = consumptionText.replace(',', '.').toDoubleOrNull()
    val isPreviewAvailable = parsedPrice != null && parsedPrice > 0.0 &&
        parsedConsumption != null && parsedConsumption > 0.0

    fun submit() {
        val price = priceText.replace(',', '.').toDoubleOrNull()
        val consumption = consumptionText.replace(',', '.').toDoubleOrNull()
        when {
            price == null || price <= 0.0 -> {
                errorMessage = "Укажите цену литра топлива больше нуля"
            }
            price > 10_000.0 -> {
                errorMessage = "Проверьте цену литра топлива"
            }
            consumption == null || consumption <= 0.0 -> {
                errorMessage = "Укажите расход топлива на 100 км больше нуля"
            }
            consumption > 100.0 -> {
                errorMessage = "Проверьте расход топлива на 100 км"
            }
            else -> {
                errorMessage = null
                focusManager.clearFocus()
                onComplete(price, consumption)
            }
        }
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
                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(colors.accentYellow),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalGasStation,
                        contentDescription = stringResource(R.string.onboarding_title),
                        tint = colors.onAccentYellow,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = stringResource(R.string.onboarding_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.primaryText
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.onboarding_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryText
                )

                Spacer(modifier = Modifier.height(24.dp))

                TaxiCard {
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

                    Spacer(modifier = Modifier.height(14.dp))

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
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { submit() }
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
                                    .padding(top = 16.dp)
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

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.trendNegative,
                            modifier = Modifier.testTag("onboarding_error_text")
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = stringResource(R.string.onboarding_settings_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                YellowPrimaryButton(
                    text = stringResource(R.string.onboarding_continue),
                    onClick = { submit() },
                    modifier = Modifier.testTag("onboarding_continue_button")
                )

                Spacer(modifier = Modifier.height(8.dp))

                TextButton(
                    onClick = onRestoreBackup,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("onboarding_restore_backup_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = null,
                        tint = colors.secondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.onboarding_restore_backup),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.secondaryText
                    )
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
