package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.Formatters
import com.example.domain.GoalBasis
import com.example.domain.GoalConfig
import com.example.domain.GoalPeriod
import com.example.domain.GoalProgress
import com.example.domain.TaxiCalculations
import com.example.ui.components.SegmentedPillSwitch
import com.example.ui.components.TaxiCard
import com.example.ui.components.YellowPrimaryButton
import com.example.ui.theme.TaxiTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalsBottomSheet(
    goalProgresses: List<GoalProgress>,
    goalRecommendations: Map<GoalPeriod, String>,
    onSaveGoal: (GoalConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TaxiTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Цели",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.primaryText,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Text(
                text = "Настройте цели по выручке или чистому доходу",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.secondaryText,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            goalProgresses.forEach { progress ->
                GoalEditorCard(
                    progress = progress,
                    recommendation = goalRecommendations[progress.goal.period],
                    onSaveGoal = onSaveGoal
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            YellowPrimaryButton(
                text = "Готово",
                onClick = onDismiss,
                modifier = Modifier.testTag("goals_sheet_done_button")
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun GoalEditorCard(
    progress: GoalProgress,
    recommendation: String?,
    onSaveGoal: (GoalConfig) -> Unit
) {
    val colors = TaxiTheme.colors
    val goal = progress.goal

    var enabled by remember(goal.period, goal.enabled) { mutableStateOf(goal.enabled) }
    var amountText by remember(goal.period, goal.amountKopecks) {
        mutableStateOf(Formatters.formatMoneyForInput(goal.amountKopecks))
    }
    var basis by remember(goal.period, goal.basis) { mutableStateOf(goal.basis) }

    fun pushUpdate(newEnabled: Boolean, newAmountText: String, newBasis: GoalBasis) {
        val kopecks = TaxiCalculations.parseRublesToKopecks(newAmountText) ?: goal.amountKopecks
        onSaveGoal(
            goal.copy(
                enabled = newEnabled,
                amountKopecks = kopecks,
                basis = newBasis
            )
        )
    }

    TaxiCard(containerColor = colors.cardSurface) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = goal.period.titleRu,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText
                )
                if (enabled && goal.amountKopecks > 0L) {
                    Text(
                        text = "${progress.percentInt}% · ${Formatters.formatMoney(progress.currentKopecks)} из ${Formatters.formatMoney(goal.amountKopecks)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.accentBlue
                    )
                }
            }

            Switch(
                checked = enabled,
                onCheckedChange = { checked ->
                    enabled = checked
                    pushUpdate(checked, amountText, basis)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onAccentYellow,
                    checkedTrackColor = colors.accentYellow,
                    uncheckedThumbColor = colors.secondaryText,
                    uncheckedTrackColor = colors.cardTonal
                ),
                modifier = Modifier.testTag("goal_switch_${goal.period.name.lowercase()}")
            )
        }

        if (enabled) {
            Spacer(modifier = Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = { progress.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = if (progress.remainingKopecks == 0L) colors.trendPositive else colors.accentBlue,
                trackColor = colors.cardTonal,
                strokeCap = StrokeCap.Round
            )

            if (progress.remainingKopecks > 0L && recommendation != null) {
                Spacer(modifier = Modifier.height(10.dp))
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

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = amountText,
                onValueChange = { raw ->
                    val cleaned = raw.filter { it.isDigit() }.take(8)
                    amountText = cleaned
                    pushUpdate(enabled, cleaned, basis)
                },
                label = { Text("Сумма цели, ₽") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accentBlue,
                    unfocusedBorderColor = colors.divider,
                    focusedTextColor = colors.primaryText,
                    unfocusedTextColor = colors.primaryText
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("goal_amount_${goal.period.name.lowercase()}")
            )

            Spacer(modifier = Modifier.height(10.dp))

            SegmentedPillSwitch(
                options = listOf(GoalBasis.GROSS.titleRu, GoalBasis.NET.titleRu),
                selectedIndex = if (basis == GoalBasis.GROSS) 0 else 1,
                onSelect = { idx ->
                    val newBasis = if (idx == 0) GoalBasis.GROSS else GoalBasis.NET
                    basis = newBasis
                    pushUpdate(enabled, amountText, newBasis)
                }
            )
        }
    }
}
