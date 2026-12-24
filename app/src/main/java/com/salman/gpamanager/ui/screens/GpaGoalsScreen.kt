package com.salman.gpamanager.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.salman.gpamanager.domain.calculator.GpaCalculator
import com.salman.gpamanager.domain.model.AcademicOverview
import com.salman.gpamanager.domain.model.GpaGoalConfig
import com.salman.gpamanager.domain.model.HypotheticalSubject
import com.salman.gpamanager.domain.model.WhatIfComparisonResult
import com.salman.gpamanager.ui.theme.DangerRed
import com.salman.gpamanager.ui.theme.SuccessGreen
import com.salman.gpamanager.ui.theme.WarningAmber

@Composable
fun GpaGoalsScreen(
    contentPadding: PaddingValues,
    overview: AcademicOverview,
    goalConfig: GpaGoalConfig,
    whatIfA: List<HypotheticalSubject>,
    whatIfB: List<HypotheticalSubject>,
    decimalPlaces: Int,
    onSaveGoalConfig: (GpaGoalConfig) -> Unit,
    onAddHypothetical: (isScenarioB: Boolean, name: String, credits: Double, marks: Double) -> Unit,
    onUpdateHypothetical: (isScenarioB: Boolean, updated: HypotheticalSubject) -> Unit,
    onRemoveHypothetical: (isScenarioB: Boolean, id: String) -> Unit
) {
    var targetCgpaText by remember(goalConfig.targetCgpa) {
        mutableStateOf(GpaCalculator.formatGpa(goalConfig.targetCgpa, 2))
    }
    var targetNextText by remember(goalConfig.targetNextSemesterGpa) {
        mutableStateOf(GpaCalculator.formatGpa(goalConfig.targetNextSemesterGpa, 2))
    }
    var plannedCreditsText by remember(goalConfig.plannedUpcomingCredits) {
        mutableStateOf(GpaCalculator.formatMarks(goalConfig.plannedUpcomingCredits))
    }

    var activeScenarioTab by remember(goalConfig.userId) { mutableIntStateOf(0) }
    var newSubName by remember(goalConfig.userId) { mutableStateOf("") }
    var newSubCredits by remember(goalConfig.userId) { mutableStateOf("3") }
    var newSubMarks by remember(goalConfig.userId) { mutableStateOf("82") }

    val targetCgpaVal = (targetCgpaText.toDoubleOrNull() ?: goalConfig.targetCgpa).coerceIn(0.0, 4.0)
    val targetNextVal = (targetNextText.toDoubleOrNull() ?: goalConfig.targetNextSemesterGpa).coerceIn(0.0, 4.0)
    val plannedCreditsVal = (plannedCreditsText.toDoubleOrNull() ?: goalConfig.plannedUpcomingCredits).coerceAtLeast(0.0)

    val requiredResult = GpaCalculator.calculateRequiredNextGpa(
        currentQualityPoints = overview.totalQualityPoints,
        currentCredits = overview.completedCreditHours,
        targetCgpa = targetCgpaVal,
        plannedCredits = plannedCreditsVal
    )

    val scenarioAResult = GpaCalculator.calculateHypotheticalScenario(
        currentQualityPoints = overview.totalQualityPoints,
        currentCredits = overview.completedCreditHours,
        hypotheticalSubjects = whatIfA
    )
    val scenarioBResult = GpaCalculator.calculateHypotheticalScenario(
        currentQualityPoints = overview.totalQualityPoints,
        currentCredits = overview.completedCreditHours,
        hypotheticalSubjects = whatIfB
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 10.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "GPA Goals & Simulator",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Estimated / What-If calculations do not alter real academic records.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Target Planner Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Target GPA Planner",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = targetCgpaText,
                            onValueChange = { targetCgpaText = it },
                            label = { Text("Target CGPA") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = targetNextText,
                            onValueChange = { targetNextText = it },
                            label = { Text("Next Sem Goal") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = plannedCreditsText,
                            onValueChange = { plannedCreditsText = it },
                            label = { Text("Next Credits") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val progress = ((overview.currentCgpa ?: 0.0) / targetCgpaVal.coerceAtLeast(0.1))
                        .toFloat().coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Current CGPA: ${GpaCalculator.formatGpa(overview.currentCgpa, decimalPlaces)}",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = "${(progress * 100).toInt()}% of goal",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }

                    val badgeColor = when {
                        requiredResult.alreadyMet -> SuccessGreen
                        requiredResult.isAchievable -> MaterialTheme.colorScheme.primary
                        else -> DangerRed
                    }
                    Surface(
                        color = badgeColor.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Required Next GPA (${GpaCalculator.formatMarks(plannedCreditsVal)} credits): ${GpaCalculator.formatGpa(requiredResult.requiredGpa, decimalPlaces)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor
                            )
                            Text(
                                text = requiredResult.statusLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Button(
                        onClick = {
                            onSaveGoalConfig(
                                goalConfig.copy(
                                    targetCgpa = targetCgpaVal,
                                    targetNextSemesterGpa = targetNextVal,
                                    plannedUpcomingCredits = plannedCreditsVal
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save Goals")
                    }
                }
            }
        }

        // Scenario A vs Scenario B Comparison
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.CompareArrows, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text(
                            text = "Scenario Comparison",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ScenarioSummaryBox(
                            title = "Scenario A",
                            result = scenarioAResult,
                            decimalPlaces = decimalPlaces,
                            highlighted = activeScenarioTab == 0,
                            modifier = Modifier.weight(1f)
                        )
                        ScenarioSummaryBox(
                            title = "Scenario B",
                            result = scenarioBResult,
                            decimalPlaces = decimalPlaces,
                            highlighted = activeScenarioTab == 1,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Simulator Section
        item {
            val isB = activeScenarioTab == 1
            val currentList = if (isB) whatIfB else whatIfA

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Marks Simulator",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = activeScenarioTab == 0,
                            onClick = { activeScenarioTab = 0 },
                            shape = SegmentedButtonDefaults.itemShape(0, 2)
                        ) { Text("Scenario A") }
                        SegmentedButton(
                            selected = activeScenarioTab == 1,
                            onClick = { activeScenarioTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(1, 2)
                        ) { Text("Scenario B") }
                    }

                    currentList.forEach { item ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${GpaCalculator.formatMarks(item.creditHours)} CH • Marks: ${item.estimatedMarks.toInt()} • GPA: ${GpaCalculator.formatGpa(item.estimatedGpa, decimalPlaces)} (${item.estimatedGrade})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = { onRemoveHypothetical(isB, item.id) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Remove", modifier = Modifier.size(18.dp))
                                    }
                                }
                                Slider(
                                    value = item.estimatedMarks.toFloat(),
                                    onValueChange = { newMarks ->
                                        onUpdateHypothetical(
                                            isB,
                                            item.copy(estimatedMarks = newMarks.toDouble().coerceIn(0.0, 100.0))
                                        )
                                    },
                                    valueRange = 0f..100f
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newSubName,
                            onValueChange = { newSubName = it },
                            label = { Text("Subject") },
                            singleLine = true,
                            modifier = Modifier.weight(1.6f)
                        )
                        OutlinedTextField(
                            value = newSubCredits,
                            onValueChange = { newSubCredits = it },
                            label = { Text("CH") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
                        OutlinedTextField(
                            value = newSubMarks,
                            onValueChange = { newSubMarks = it },
                            label = { Text("Marks") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val cr = newSubCredits.toDoubleOrNull() ?: 3.0
                            val mk = newSubMarks.toDoubleOrNull() ?: 80.0
                            onAddHypothetical(isB, newSubName, cr, mk)
                            newSubName = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Course")
                    }
                }
            }
        }
    }
}

@Composable
private fun ScenarioSummaryBox(
    title: String,
    result: WhatIfComparisonResult,
    decimalPlaces: Int,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Estimated $title",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Marks: ${GpaCalculator.formatPercentage(result.estimatedPercentage)}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "GPA: ${GpaCalculator.formatGpa(result.estimatedSemesterGpa, decimalPlaces)}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "CGPA: ${GpaCalculator.formatGpa(result.estimatedNewCgpa, decimalPlaces)}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            val deltaSign = if (result.cgpaDelta >= 0) "+" else ""
            Text(
                text = "Delta: $deltaSign${GpaCalculator.formatGpa(result.cgpaDelta, decimalPlaces)}",
                style = MaterialTheme.typography.labelSmall,
                color = if (result.cgpaDelta >= 0) SuccessGreen else WarningAmber,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
