package com.salman.gpamanager.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    val currentUserId = remember(semesters) { semesters.firstOrNull()?.semester?.userId }
    var editingSemester by remember(currentUserId) { mutableStateOf<SemesterRecord?>(null) }
    var deletingSemester by remember(currentUserId) { mutableStateOf<SemesterRecord?>(null) }
    var deletingSubject by remember(currentUserId) { mutableStateOf<SubjectRecord?>(null) }

    val expandedSemesterMap = remember(currentUserId) { mutableStateMapOf<Long, Boolean>() }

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
                        onToggleExpand = { expandedSemesterMap[sem.id] = !semExpanded },
                        onEditSemester = { editingSemester = sem },
                        onSaveSemester = onSaveSemester,
                        onDeleteSemester = { deletingSemester = sem },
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
    onToggleExpand: () -> Unit,
    onEditSemester: () -> Unit,
    onSaveSemester: (SemesterRecord) -> Unit,
    onDeleteSemester: () -> Unit,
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
                    Text(
                        text = sem.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val semGpaStr = summary.officialGpa ?: summary.provisionalGpa
                    val countNote = if (sem.countInCgpa) "" else " (Excluded)"
                    Text(
                        text = "GPA ${GpaCalculator.formatGpa(semGpaStr, decimalPlaces)} (${GpaCalculator.formatPercentage(summary.percentage)})$countNote • ${GpaCalculator.formatMarks(summary.totalCreditHours)} cr",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (summary.isCompleted && sem.countInCgpa) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onSaveSemester(sem.copy(countInCgpa = !sem.countInCgpa)) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (sem.countInCgpa) Icons.Rounded.CheckCircle else Icons.Rounded.CheckCircleOutline,
                            contentDescription = if (sem.countInCgpa) "Counted in CGPA" else "Excluded from CGPA",
                            tint = if (sem.countInCgpa) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(18.dp)
                        )
                    }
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
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                    summary.subjects.forEach { subject ->
                        GuestSubjectRow(
                            subject = subject,
                            decimalPlaces = decimalPlaces,
                            onSaveSubject = onSaveSubject,
                            onDeleteSubject = { onDeleteSubject(subject) }
                        )
                    }

                    AddGuestSubjectRow(
                        semesterId = sem.id,
                        userId = sem.userId,
                        onSaveSubject = onSaveSubject
                    )
                }
            }
        }
    }
}

@Composable
private fun GuestMarksTextField(
    marksValue: Int?,
    onMarksChanged: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Next
) {
    var isFocused by remember { mutableStateOf(false) }
    var textFieldValue by remember {
        val initialText = marksValue?.toString() ?: ""
        mutableStateOf(TextFieldValue(text = initialText))
    }

    LaunchedEffect(marksValue) {
        val externalText = marksValue?.toString() ?: ""
        if (externalText != textFieldValue.text && !isFocused) {
            textFieldValue = TextFieldValue(
                text = externalText,
                selection = TextRange(externalText.length)
            )
        }
    }

    val textStyle = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurface
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BasicTextField(
            value = textFieldValue,
            onValueChange = { newTfv ->
                val text = newTfv.text
                if (text.isEmpty()) {
                    textFieldValue = newTfv
                    onMarksChanged(null)
                } else if (text.all { it.isDigit() }) {
                    val p = text.toIntOrNull()
                    if (p != null && p in 0..100) {
                        textFieldValue = newTfv
                        onMarksChanged(p)
                    }
                }
            },
            modifier = modifier
                .width(56.dp)
                .height(36.dp)
                .onFocusChanged { focusState ->
                    if (focusState.isFocused && !isFocused) {
                        textFieldValue = textFieldValue.copy(
                            selection = TextRange(0, textFieldValue.text.length)
                        )
                    }
                    isFocused = focusState.isFocused
                },
            textStyle = textStyle,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = imeAction
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(
                            width = 1.dp,
                            color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .background(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 4.dp, vertical = 0.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (textFieldValue.text.isEmpty()) {
                        Text(
                            text = "-",
                            style = textStyle.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                        )
                    }
                    innerTextField()
                }
            }
        )
    }
}

@Composable
private fun GuestSubjectRow(
    subject: SubjectRecord,
    decimalPlaces: Int,
    onSaveSubject: (SubjectRecord) -> Unit,
    onDeleteSubject: () -> Unit
) {
    val marksVal = subject.directTotalMarks?.roundToInt()
    var isEditingName by remember { mutableStateOf(false) }
    var nameInputText by remember(subject.name) { mutableStateOf(subject.name) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Subject Name (single line, ellipsis, tap to rename)
            if (isEditingName) {
                BasicTextField(
                    value = nameInputText,
                    onValueChange = { nameInputText = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (nameInputText.isNotBlank()) {
                            onSaveSubject(subject.copy(name = nameInputText.trim()))
                        }
                        isEditingName = false
                    }),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp),
                    decorationBox = { innerTextField ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                innerTextField()
                            }
                            IconButton(
                                onClick = {
                                    if (nameInputText.isNotBlank()) {
                                        onSaveSubject(subject.copy(name = nameInputText.trim()))
                                    }
                                    isEditingName = false
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = "Done", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                )
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = subject.name,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { isEditingName = true }
                    )
                }
            }

            // Marks field (custom BasicTextField with decorationBox ~56dp wide x 36dp high)
            GuestMarksTextField(
                marksValue = marksVal,
                onMarksChanged = { newMarks ->
                    onSaveSubject(
                        subject.copy(
                            entryMode = MarksEntryMode.DIRECT_TOTAL,
                            directTotalMarks = newMarks?.toDouble(),
                            maxTotalMarks = 100.0
                        )
                    )
                },
                imeAction = ImeAction.Next
            )

            // Single CH Chip (tapping cycles 2 -> 3 -> 4 -> 2)
            FilterChip(
                selected = true,
                onClick = {
                    val nextCh = when (subject.creditHours) {
                        2.0 -> 3.0
                        3.0 -> 4.0
                        else -> 2.0
                    }
                    onSaveSubject(subject.copy(creditHours = nextCh, entryMode = MarksEntryMode.DIRECT_TOTAL))
                },
                label = { Text("CH ${subject.creditHours.toInt()}", style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.height(36.dp)
            )

            // GPA Text (small colored text)
            val gpaStr = if (subject.hasCompleteResult) GpaCalculator.formatGpa(subject.calculatedGpa, decimalPlaces) else "-"
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(36.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = gpaStr,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = if (subject.hasCompleteResult) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Delete Icon
            IconButton(
                onClick = onDeleteSubject,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = "Delete",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun AddGuestSubjectRow(
    semesterId: Long,
    userId: Long,
    onSaveSubject: (SubjectRecord) -> Unit
) {
    var subName by remember { mutableStateOf("") }
    var selectedCh by remember { mutableStateOf(3.0) }
    var marksVal by remember { mutableStateOf<Int?>(null) }
    var isNameFocused by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BasicTextField(
                value = subName,
                onValueChange = { subName = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .onFocusChanged { isNameFocused = it.isFocused },
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .border(
                                1.dp,
                                if (isNameFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                RoundedCornerShape(8.dp)
                            )
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (subName.isEmpty()) {
                            Text(
                                "Add subject...",
                                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                            )
                        }
                        innerTextField()
                    }
                }
            )

            GuestMarksTextField(
                marksValue = marksVal,
                onMarksChanged = { marksVal = it },
                imeAction = ImeAction.Done
            )

            FilterChip(
                selected = true,
                onClick = {
                    selectedCh = when (selectedCh) {
                        2.0 -> 3.0
                        3.0 -> 4.0
                        else -> 2.0
                    }
                },
                label = { Text("CH ${selectedCh.toInt()}", style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.height(36.dp)
            )

            IconButton(
                onClick = {
                    val nameClean = subName.trim().ifBlank { "Subject" }
                    val newSub = SubjectRecord(
                        userId = userId,
                        semesterId = semesterId,
                        name = nameClean,
                        creditHours = selectedCh,
                        entryMode = MarksEntryMode.DIRECT_TOTAL,
                        directTotalMarks = marksVal?.toDouble(),
                        maxTotalMarks = 100.0,
                        isResultFinalized = true
                    )
                    val evaluated = GpaCalculator.evaluateSubject(newSub)
                    onSaveSubject(evaluated)
                    subName = ""
                    marksVal = null
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = "Add Subject",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
