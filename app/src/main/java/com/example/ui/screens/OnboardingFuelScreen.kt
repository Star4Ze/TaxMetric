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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import com.example.data.backup.ParsedBackup
import com.example.domain.AppSettings
import com.example.domain.Formatters
import com.example.domain.TaxiCalculations
import com.example.ui.components.TaxiCard
import com.example.ui.components.YellowPrimaryButton
import com.example.ui.theme.TaxiTheme

@Composable
fun OnboardingFuelScreen(
    initialSettings: AppSettings,
    pendingJsonBackup: ParsedBackup?,
    isBusy: Boolean,
    onCreateNewDatabase: (priceRub: Double, consumptionPer100Km: Double) -> Unit,
    onOpenExistingDatabase: () -> Unit,
    onPickJsonBackup: () -> Unit,
    onConfirmCreateDbFromJson: () -> Unit,
    onCancelPendingJson: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaxiTheme.colors
    val focusManager = LocalFocusManager.current

    // If upgrading from an older version where fuel was already configured, pre-fill those values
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
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val parsedPrice = priceText.replace(',', '.').toDoubleOrNull()
    val parsedConsumption = consumptionText.replace(',', '.').toDoubleOrNull()
    val isPreviewAvailable = parsedPrice != null && parsedPrice > 0.0 &&
        parsedConsumption != null && parsedConsumption > 0.0

    fun submitCreateNewDb() {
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
                onCreateNewDatabase(price, consumption)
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
        if (pendingJsonBackup != null) {
            // === STEP 2 OF JSON MIGRATION: CREATE NEW LINKED DATABASE FILE ===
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
                            imageVector = Icons.Rounded.Storage,
                            contentDescription = "Создание базы данных",
                            tint = colors.onAccentYellow,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = "Создайте файл базы данных",
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.primaryText
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Резервная копия JSON проверена. Теперь выберите, куда сохранить файл базы данных (.db) — все записи и настройки перенесутся в него и будут обновляться автоматически.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.secondaryText
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    TaxiCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = colors.trendPositive,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Данные из JSON готовы к переносу",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primaryText
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.cardTonal)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Записей о сменах",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText
                                )
                                Text(
                                    text = pendingJsonBackup.entries.size.toString(),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = colors.primaryText
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Параметры топлива",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText
                                )
                                Text(
                                    text = "${Formatters.formatDoubleTrimmed(pendingJsonBackup.settings.fuelPrice)} ₽/л · ${Formatters.formatDoubleTrimmed(pendingJsonBackup.settings.fuelConsumption)} л",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.primaryText
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "При будущей переустановке приложения достаточно будет открыть этот файл .db — все смены, цели и настройки восстановятся целиком.",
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
                        text = if (isBusy) "Создание базы..." else "Создать файл базы данных (.db)",
                        enabled = !isBusy,
                        onClick = onConfirmCreateDbFromJson,
                        modifier = Modifier.testTag("onboarding_create_db_from_json_button")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    TextButton(
                        onClick = onCancelPendingJson,
                        enabled = !isBusy,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("onboarding_cancel_json_button")
                    ) {
                        Text(
                            text = "Назад",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.secondaryText
                        )
                    }
                }
            }
        } else {
            // === MAIN ONBOARDING: FUEL SETUP + CREATE OR OPEN DATABASE FILE ===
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
                            imageVector = Icons.Rounded.LocalGasStation,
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
                        text = "Укажите параметры топлива и создайте файл базы данных (.db), чтобы все смены автоматически сохранялись в него. Либо откройте существующую базу.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.secondaryText
                    )

                    Spacer(modifier = Modifier.height(20.dp))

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
                            enabled = !isBusy,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { submitCreateNewDb() }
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
                                        .padding(top = 14.dp)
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
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.trendNegative,
                                modifier = Modifier.testTag("onboarding_error_text")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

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
                        .padding(top = 20.dp),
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
                        text = "Создать файл базы данных",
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
                                text = "Выбрать существующую базу (.db)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primaryText
                            )
                        }
                    }

                    TextButton(
                        onClick = onPickJsonBackup,
                        enabled = !isBusy,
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
                            text = "Восстановить из резервной копии (JSON)",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.secondaryText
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
