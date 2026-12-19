package com.salman.gpamanager.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.salman.gpamanager.domain.calculator.GpaCalculator
import com.salman.gpamanager.domain.model.AcademicOverview
import com.salman.gpamanager.domain.model.MarksEntryMode
import com.salman.gpamanager.domain.model.SemesterRecord
import com.salman.gpamanager.domain.model.SemesterWithSubjects
import com.salman.gpamanager.domain.model.SubjectRecord
import com.salman.gpamanager.ui.theme.SuccessGreen
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GuestScreen(
    overview: AcademicOverview,
    semesters: List<SemesterWithSubjects>,
    decimalPlaces: Int,
    onAddSemester: () -> Unit,
    onAddSubject: (semesterId: Long) -> Unit,
    onSaveSemester: (SemesterRecord) -> Unit,
    onDeleteSemester: (SemesterRecord) -> Unit,
    onSaveSubject: (SubjectRecord) -> Unit,
    onDeleteSubject: (SubjectRecord) -> Unit,
    onExitGuestMode: () -> Unit
) {
    var editingSemester by remember { mutableStateOf<SemesterRecord?>(null) }
    var deletingSemester by remember { mutableStateOf<SemesterRecord?>(null) }
    var deletingSubject by remember { mutableStateOf<SubjectRecord?>(null) }

    val expandedSemesterMap = remember { mutableStateMapOf<Long, Boolean>() }
    val expandedSubjectMap = remember { mutableStateMapOf<Long, Boolean>() }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddSemester,
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add Semester")
                    Text("Add Semester", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                            MaterialTheme.colorScheme.background
                        )
                    )
                )
                .safeDrawingPadding()
                .imePadding(),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = innerPadding.calculateTopPadding() + 6.dp,
                bottom = innerPadding.calculateBottomPadding() + 80.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact Fixed Top Summary Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Guest Mode (Offline)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Saved on device",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = onExitGuestMode) {
                                Text("Login / Create account", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }

                        HorizontalDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "CGPA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = GpaCalculator.formatGpa(overview.currentCgpa ?: overview.provisionalCgpa, decimalPlaces),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Overall %",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = GpaCalculator.formatPercentage(overview.overallPercentage),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "${GpaCalculator.formatMarks(overview.completedCreditHours)} Credits",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "${overview.totalSemesters} Semesters",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "${overview.totalSubjects} Subjects",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // List of Semesters
            if (semesters.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "No Semesters Added",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Tap 'Add Semester' to create Semester 1.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = onAddSemester, shape = RoundedCornerShape(10.dp)) {
                                Text("Add Semester 1")
                            }
                        }
                    }
                }
            } else {
                items(semesters, key = { it.semester.id }) { summary ->
                    val sem = summary.semester
                    val semExpanded = expandedSemesterMap[sem.id] ?: true
                    GuestSemesterCard(
                        summary = summary,
                        expanded = semExpanded,
                        decimalPlaces = decimalPlaces,
                        expandedSubjectMap = expandedSubjectMap,
                        onToggleExpand = { expandedSemesterMap[sem.id] = !semExpanded },
                        onEditSemester = { editingSemester = sem },
                        onSaveSemester = onSaveSemester,
                        onDeleteSemester = { deletingSemester = sem },
                        onAddSubject = { onAddSubject(sem.id) },
                        onSaveSubject = onSaveSubject,
                        onDeleteSubject = { deletingSubject = it }
                    )
                }
            }
        }
    }

    if (editingSemester != null) {
        var semName by remember { mutableStateOf(editingSemester!!.name) }
        AlertDialog(
            onDismissRequest = { editingSemester = null },
            title = { Text("Rename Semester") },
            text = {
                OutlinedTextField(
                    value = semName,
                    onValueChange = { semName = it },
                    label = { Text("Semester Name") },
                    singleLine = true,
                    trailingIcon = {
                        if (semName.isNotEmpty()) {
                            IconButton(onClick = { semName = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (semName.isNotBlank()) {
                            onSaveSemester(editingSemester!!.copy(name = semName.trim()))
                            editingSemester = null
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSemester = null }) { Text("Cancel") }
            }
        )
    }

    if (deletingSemester != null) {
        AlertDialog(
            onDismissRequest = { deletingSemester = null },
            title = { Text("Delete ${deletingSemester!!.name}?") },
            text = { Text("Delete this semester and all its subjects?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSemester(deletingSemester!!)
                        deletingSemester = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSemester = null }) { Text("Cancel") }
            }
        )
    }

    if (deletingSubject != null) {
        AlertDialog(
            onDismissRequest = { deletingSubject = null },
            title = { Text("Delete ${deletingSubject!!.name}?") },
            text = { Text("Remove subject from semester?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSubject(deletingSubject!!)
                        deletingSubject = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSubject = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun GuestSemesterCard(
    summary: SemesterWithSubjects,
    expanded: Boolean,
    decimalPlaces: Int,
    expandedSubjectMap: MutableMap<Long, Boolean>,
    onToggleExpand: () -> Unit,
    onEditSemester: () -> Unit,
    onSaveSemester: (SemesterRecord) -> Unit,
    onDeleteSemester: () -> Unit,
    onAddSubject: () -> Unit,
    onSaveSubject: (SubjectRecord) -> Unit,
    onDeleteSubject: (SubjectRecord) -> Unit
) {
    val sem = summary.semester

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = sem.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        FilterChip(
                            selected = sem.countInCgpa,
                            onClick = { onSaveSemester(sem.copy(countInCgpa = !sem.countInCgpa)) },
                            label = { Text(if (sem.countInCgpa) "Counted" else "Not counted", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.height(26.dp)
                        )
                    }
                    val semGpaStr = summary.officialGpa ?: summary.provisionalGpa
                    val countNote = if (sem.countInCgpa) "" else " (Not counted)"
                    Text(
                        text = "GPA ${GpaCalculator.formatGpa(semGpaStr, decimalPlaces)} (${GpaCalculator.formatPercentage(summary.percentage)})$countNote • ${GpaCalculator.formatMarks(summary.totalCreditHours)} cr",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (summary.isCompleted && sem.countInCgpa) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEditSemester, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Rename", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDeleteSemester, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider()

                    summary.subjects.forEach { subject ->
                        val subExpanded = expandedSubjectMap[subject.id] ?: false
                        GuestCompactSubjectRow(
                            subject = subject,
                            decimalPlaces = decimalPlaces,
                            isExpanded = subExpanded,
                            onToggleExpand = { expandedSubjectMap[subject.id] = !subExpanded },
                            onSaveSubject = onSaveSubject,
                            onDeleteSubject = { onDeleteSubject(subject) }
                        )
                    }

                    OutlinedButton(
                        onClick = onAddSubject,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Subject", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun GuestCompactSubjectRow(
    subject: SubjectRecord,
    decimalPlaces: Int,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onSaveSubject: (SubjectRecord) -> Unit,
    onDeleteSubject: () -> Unit
) {
    val marksVal = (subject.directTotalMarks ?: 75.0).roundToInt().coerceIn(0, 100)
    var marksInputText by remember(marksVal) { mutableStateOf(marksVal.toString()) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Main Compact Single Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Name
                Text(
                    text = subject.name,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                // Stepper: - [75] +
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = {
                            val newM = (marksVal - 1).coerceIn(0, 100)
                            onSaveSubject(subject.copy(entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = newM.toDouble(), maxTotalMarks = 100.0))
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = "-", modifier = Modifier.size(18.dp))
                    }

                    OutlinedTextField(
                        value = marksInputText,
                        onValueChange = { text ->
                            marksInputText = text
                            val p = text.toIntOrNull()
                            if (p != null && p in 0..100) {
                                onSaveSubject(subject.copy(entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = p.toDouble(), maxTotalMarks = 100.0))
                            }
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(48.dp)
                    )

                    IconButton(
                        onClick = {
                            val newM = (marksVal + 1).coerceIn(0, 100)
                            onSaveSubject(subject.copy(entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = newM.toDouble(), maxTotalMarks = 100.0))
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Rounded.AddCircleOutline, contentDescription = "+", modifier = Modifier.size(18.dp))
                    }
                }

                // CH Chips
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    listOf(2.0, 3.0, 4.0).forEach { ch ->
                        FilterChip(
                            selected = subject.creditHours == ch,
                            onClick = {
                                onSaveSubject(subject.copy(creditHours = ch, entryMode = MarksEntryMode.DIRECT_TOTAL))
                            },
                            label = { Text("${ch.toInt()}c", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.height(28.dp)
                        )
                    }
                }

                // GPA Chip
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (subject.hasCompleteResult) GpaCalculator.formatGpa(subject.calculatedGpa, decimalPlaces) else "-",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }

                // Delete Icon
                IconButton(onClick = onDeleteSubject, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Expanded Slider (Only for the tapped subject row)
            AnimatedVisibility(visible = isExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("0", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = marksVal.toFloat(),
                        onValueChange = { newVal ->
                            val round = newVal.roundToInt()
                            onSaveSubject(subject.copy(entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = round.toDouble(), maxTotalMarks = 100.0))
                        },
                        valueRange = 0f..100f,
                        steps = 99,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp)
                    )
                    Text("100", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
