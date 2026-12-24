package com.salman.gpamanager.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.salman.gpamanager.domain.calculator.GpaCalculator
import com.salman.gpamanager.domain.model.MarksEntryMode
import com.salman.gpamanager.domain.model.SemesterRecord
import com.salman.gpamanager.domain.model.SemesterWithSubjects
import com.salman.gpamanager.domain.model.SubjectRecord
import com.salman.gpamanager.domain.model.SubjectSortOption
import com.salman.gpamanager.ui.theme.SuccessGreen
import com.salman.gpamanager.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SemestersScreen(
    contentPadding: PaddingValues,
    userId: Long,
    semesters: List<SemesterWithSubjects>,
    searchQuery: String,
    sortOption: SubjectSortOption,
    showArchived: Boolean,
    collapsedSemesterIds: Set<Long> = emptySet(),
    decimalPlaces: Int,
    onSearchQueryChange: (String) -> Unit,
    onSortOptionChange: (SubjectSortOption) -> Unit,
    onShowArchivedChange: (Boolean) -> Unit,
    onToggleSemesterExpanded: (Long) -> Unit,
    onAddOneTapSemester: () -> Unit,
    onAddOneTapSubject: (semesterId: Long) -> Unit,
    onSaveSemester: (SemesterRecord) -> Unit,
    onToggleArchiveSemester: (SemesterRecord) -> Unit,
    onDeleteSemester: (SemesterRecord) -> Unit,
    onSaveSubject: (SubjectRecord) -> Unit,
    onDeleteSubject: (SubjectRecord) -> Unit
) {
    val currentUserId = remember(semesters) { semesters.firstOrNull()?.semester?.userId }
    var editingSemester by remember(currentUserId) { mutableStateOf<SemesterRecord?>(null) }
    var showSemesterSheet by remember(currentUserId) { mutableStateOf(false) }
    var deletingSemester by remember(currentUserId) { mutableStateOf<SemesterRecord?>(null) }

    var editingSubject by remember(currentUserId) { mutableStateOf<SubjectRecord?>(null) }
    var targetSemesterIdForSubject by remember(currentUserId) { mutableStateOf<Long?>(null) }
    var deletingSubject by remember(currentUserId) { mutableStateOf<SubjectRecord?>(null) }

    val visibleSemesters = remember(semesters, searchQuery, sortOption, showArchived) {
        semesters
            .filter { showArchived || !it.semester.isArchived }
            .mapNotNull { summary ->
                val query = searchQuery.trim().lowercase()
                val filteredSubjects = if (query.isBlank()) {
                    summary.subjects
                } else {
                    summary.subjects.filter { sub ->
                        sub.name.lowercase().contains(query) ||
                            summary.semester.name.lowercase().contains(query)
                    }
                }
                if (query.isNotBlank() && filteredSubjects.isEmpty() && !summary.semester.name.lowercase().contains(query)) {
                    null
                } else {
                    val sorted = when (sortOption) {
                        SubjectSortOption.NAME_ASC -> filteredSubjects.sortedBy { it.name.lowercase() }
                        SubjectSortOption.GPA_DESC -> filteredSubjects.sortedByDescending { it.calculatedGpa }
                        SubjectSortOption.GPA_ASC -> filteredSubjects.sortedBy { it.calculatedGpa }
                        SubjectSortOption.MARKS_DESC -> filteredSubjects.sortedByDescending { it.totalMarks }
                        SubjectSortOption.CREDITS_DESC -> filteredSubjects.sortedByDescending { it.creditHours }
                    }
                    summary.copy(subjects = sorted)
                }
            }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddOneTapSemester,
                modifier = Modifier.padding(bottom = contentPadding.calculateBottomPadding())
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add Semester")
                    Text("Add Semester", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding() + 10.dp,
                bottom = contentPadding.calculateBottomPadding() + inner.calculateBottomPadding() + 86.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Semesters & Subjects",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("Search subjects or semester name...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = showArchived,
                            onClick = { onShowArchivedChange(!showArchived) },
                            label = { Text(if (showArchived) "Showing Archived" else "Active Only") }
                        )
                        SubjectSortOption.entries.forEach { option ->
                            FilterChip(
                                selected = sortOption == option,
                                onClick = { onSortOptionChange(option) },
                                label = { Text(option.label) }
                            )
                        }
                    }
                }
            }

            if (visibleSemesters.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (semesters.isEmpty()) "No Semesters Added Yet" else "No Matching Semesters",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (semesters.isEmpty()) {
                                    "Tap 'Add Semester' to create Semester 1 with 6 default subjects automatically!"
                                } else {
                                    "Try clearing your search filter or showing archived semesters."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (semesters.isEmpty()) {
                                Button(
                                    onClick = onAddOneTapSemester,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Add Semester 1")
                                }
                            }
                        }
                    }
                }
            } else {
                items(visibleSemesters, key = { it.semester.id }) { summary ->
                    val sem = summary.semester
                    val expanded = sem.id !in collapsedSemesterIds
                    SemesterCard(
                        summary = summary,
                        expanded = expanded,
                        decimalPlaces = decimalPlaces,
                        onToggleExpand = { onToggleSemesterExpanded(sem.id) },
                        onEditSemester = {
                            editingSemester = sem
                            showSemesterSheet = true
                        },
                        onSaveSemester = onSaveSemester,
                        onToggleArchive = { onToggleArchiveSemester(sem) },
                        onDeleteSemester = { deletingSemester = sem },
                        onAddOneTapSubject = { onAddOneTapSubject(sem.id) },
                        onEditSubject = { subject ->
                            targetSemesterIdForSubject = sem.id
                            editingSubject = subject
                        },
                        onDeleteSubject = { subject ->
                            deletingSubject = subject
                        }
                    )
                }
            }
        }
    }

    if (showSemesterSheet && editingSemester != null) {
        SemesterEditorSheet(
            initial = editingSemester!!,
            onDismiss = { showSemesterSheet = false },
            onSave = { saved ->
                onSaveSemester(saved)
                showSemesterSheet = false
            }
        )
    }

    if (editingSubject != null && targetSemesterIdForSubject != null) {
        SubjectEditorSheet(
            initial = editingSubject!!,
            onDismiss = {
                editingSubject = null
                targetSemesterIdForSubject = null
            },
            onSave = { saved ->
                onSaveSubject(saved)
                editingSubject = null
                targetSemesterIdForSubject = null
            }
        )
    }

    if (deletingSemester != null) {
        AlertDialog(
            onDismissRequest = { deletingSemester = null },
            title = { Text("Delete ${deletingSemester!!.name}?") },
            text = {
                Text("This permanently deletes ${deletingSemester!!.name} and all its subjects. Your CGPA will be recalculated automatically.")
            },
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
            text = {
                Text("Remove this subject from the semester? Semester GPA and overall CGPA will update automatically.")
            },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SemesterCard(
    summary: SemesterWithSubjects,
    expanded: Boolean,
    decimalPlaces: Int,
    onToggleExpand: () -> Unit,
    onEditSemester: () -> Unit,
    onSaveSemester: (SemesterRecord) -> Unit,
    onToggleArchive: () -> Unit,
    onDeleteSemester: () -> Unit,
    onAddOneTapSubject: () -> Unit,
    onEditSubject: (SubjectRecord) -> Unit,
    onDeleteSubject: (SubjectRecord) -> Unit
) {
    val sem = summary.semester
    val dateFormat = remember { SimpleDateFormat("dd MMM yy", Locale.US) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (sem.isArchived || !sem.countInCgpa) {
                MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.75f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (sem.isArchived || !sem.countInCgpa) 0.dp else 1.5.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val semPct = summary.percentage?.let { GpaCalculator.formatPercentage(it) } ?: "--%"
                    val countNote = if (sem.countInCgpa) "" else " (Excluded)"
                    val gpaSummary = when {
                        summary.officialGpa != null ->
                            "GPA ${GpaCalculator.formatGpa(summary.officialGpa, decimalPlaces)} ($semPct)$countNote"
                        summary.provisionalGpa != null ->
                            "Provisional ${GpaCalculator.formatGpa(summary.provisionalGpa, decimalPlaces)} ($semPct)$countNote"
                        summary.subjects.isNotEmpty() ->
                            "Pending (${summary.subjects.size} subjects)$countNote"
                        else -> "No subjects$countNote"
                    }
                    Text(
                        text = "$gpaSummary • ${GpaCalculator.formatMarks(summary.totalCreditHours)} credits",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (summary.isCompleted && sem.countInCgpa) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onSaveSemester(sem.copy(countInCgpa = !sem.countInCgpa)) }
                    ) {
                        Icon(
                            imageVector = if (sem.countInCgpa) Icons.Rounded.CheckCircle else Icons.Rounded.CheckCircleOutline,
                            contentDescription = if (sem.countInCgpa) "Counted in CGPA" else "Excluded from CGPA",
                            tint = if (sem.countInCgpa) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onEditSemester) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit Semester", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onToggleArchive) {
                        Icon(
                            imageVector = if (sem.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                            contentDescription = "Archive Toggle",
                            tint = if (sem.isArchived) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onDeleteSemester) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Delete Semester",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null
                    )
                }
            }

            val dateChips = buildList {
                sem.startDateMillis?.let { add("Start: ${dateFormat.format(Date(it))}") }
                sem.endDateMillis?.let { add("End: ${dateFormat.format(Date(it))}") }
                sem.midtermDateMillis?.let { add("Mid: ${dateFormat.format(Date(it))}") }
                sem.finalDateMillis?.let { add("Final: ${dateFormat.format(Date(it))}") }
            }
            if (dateChips.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    dateChips.forEach { label ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider()
                    if (summary.subjects.isEmpty()) {
                        Text(
                            text = "No subjects in ${sem.name} yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        summary.subjects.forEach { subject ->
                            SubjectRowItem(
                                subject = subject,
                                decimalPlaces = decimalPlaces,
                                onEdit = { onEditSubject(subject) },
                                onDelete = { onDeleteSubject(subject) }
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onAddOneTapSubject,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Subject")
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectRowItem(
    subject: SubjectRecord,
    decimalPlaces: Int,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val pctStr = GpaCalculator.formatPercentage(subject.percentage)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = subject.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val totalStr = GpaCalculator.formatMarks(subject.totalMarks)
                val chStr = GpaCalculator.formatMarks(subject.creditHours)
                Text(
                    text = "Marks $totalStr  CH $chStr",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = if (subject.hasCompleteResult) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        WarningAmber.copy(alpha = 0.16f)
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (subject.hasCompleteResult) {
                            "${GpaCalculator.formatGpa(subject.calculatedGpa, decimalPlaces)} (${subject.gradeLetter})"
                        } else {
                            "Pending"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (subject.hasCompleteResult) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            WarningAmber
                        },
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = "Delete subject",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SemesterEditorSheet(
    initial: SemesterRecord,
    onDismiss: () -> Unit,
    onSave: (SemesterRecord) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var numberText by remember { mutableStateOf(initial.semesterNumber.toString()) }
    var startMillis by remember { mutableStateOf(initial.startDateMillis) }
    var endMillis by remember { mutableStateOf(initial.endDateMillis) }
    var midtermMillis by remember { mutableStateOf(initial.midtermDateMillis) }
    var finalMillis by remember { mutableStateOf(initial.finalDateMillis) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var pickingDateFor by remember { mutableStateOf<String?>(null) }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial.id == 0L) "Add Semester" else "Edit Semester",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it; errorMsg = null },
                label = { Text("Semester Name") },
                placeholder = { Text("e.g., Semester 1 or Fall 2026") },
                singleLine = true,
                trailingIcon = {
                    if (name.isNotEmpty()) {
                        IconButton(onClick = { name = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear name")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = numberText,
                onValueChange = { numberText = it.filter { ch -> ch.isDigit() }; errorMsg = null },
                label = { Text("Semester Number (for chronological order)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Optional Dates (leave blank if not needed)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OptionalDateRow(
                label = "Semester Start Date",
                millis = startMillis,
                dateFormat = dateFormat,
                onPick = { pickingDateFor = "start" },
                onClear = { startMillis = null }
            )
            OptionalDateRow(
                label = "Semester End Date",
                millis = endMillis,
                dateFormat = dateFormat,
                onPick = { pickingDateFor = "end" },
                onClear = { endMillis = null }
            )
            OptionalDateRow(
                label = "Midterm Exam Date",
                millis = midtermMillis,
                dateFormat = dateFormat,
                onPick = { pickingDateFor = "midterm" },
                onClear = { midtermMillis = null }
            )
            OptionalDateRow(
                label = "Final Exam Date",
                millis = finalMillis,
                dateFormat = dateFormat,
                onPick = { pickingDateFor = "final" },
                onClear = { finalMillis = null }
            )

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val cleanName = name.trim()
                        val num = numberText.toIntOrNull()
                        if (cleanName.isBlank()) {
                            errorMsg = "Semester name is required."
                            return@Button
                        }
                        if (num == null || num < 1) {
                            errorMsg = "Semester number must be 1 or greater."
                            return@Button
                        }
                        onSave(
                            initial.copy(
                                name = cleanName,
                                semesterNumber = num,
                                startDateMillis = startMillis,
                                endDateMillis = endMillis,
                                midtermDateMillis = midtermMillis,
                                finalDateMillis = finalMillis
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save Semester")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (pickingDateFor != null) {
        val initialSelection = when (pickingDateFor) {
            "start" -> startMillis
            "end" -> endMillis
            "midterm" -> midtermMillis
            else -> finalMillis
        }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialSelection)
        DatePickerDialog(
            onDismissRequest = { pickingDateFor = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val chosen = pickerState.selectedDateMillis
                        when (pickingDateFor) {
                            "start" -> startMillis = chosen
                            "end" -> endMillis = chosen
                            "midterm" -> midtermMillis = chosen
                            "final" -> finalMillis = chosen
                        }
                        pickingDateFor = null
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { pickingDateFor = null }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun OptionalDateRow(
    label: String,
    millis: Long?,
    dateFormat: SimpleDateFormat,
    onPick: () -> Unit,
    onClear: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            AssistChip(
                onClick = onPick,
                label = { Text(millis?.let { dateFormat.format(Date(it)) } ?: "Set Date") },
                leadingIcon = { Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            if (millis != null) {
                IconButton(onClick = onClear, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear date", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubjectEditorSheet(
    initial: SubjectRecord,
    onDismiss: () -> Unit,
    onSave: (SubjectRecord) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var selectedCreditHours by remember { mutableStateOf(if (initial.creditHours > 0) initial.creditHours else 3.0) }
    var entryMode by remember { mutableStateOf(initial.entryMode) }
    var isFinalized by remember { mutableStateOf(initial.isResultFinalized) }

    var sessionalText by remember { mutableStateOf(initial.sessionalMarks?.let { GpaCalculator.formatMarks(it) } ?: "") }
    var midtermText by remember { mutableStateOf(initial.midtermMarks?.let { GpaCalculator.formatMarks(it) } ?: "") }
    var finalText by remember { mutableStateOf(initial.finalMarks?.let { GpaCalculator.formatMarks(it) } ?: "") }
    var directTotalText by remember { mutableStateOf(initial.directTotalMarks?.let { GpaCalculator.formatMarks(it) } ?: "") }

    var maxSessionalText by remember { mutableStateOf(GpaCalculator.formatMarks(initial.maxSessionalMarks)) }
    var maxMidtermText by remember { mutableStateOf(GpaCalculator.formatMarks(initial.maxMidtermMarks)) }
    var maxFinalText by remember { mutableStateOf(GpaCalculator.formatMarks(initial.maxFinalMarks)) }
    var maxTotalText by remember { mutableStateOf(GpaCalculator.formatMarks(initial.maxTotalMarks)) }
    var showMaxConfig by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val sessionalVal = sessionalText.toDoubleOrNull()
    val midtermVal = midtermText.toDoubleOrNull()
    val finalVal = finalText.toDoubleOrNull()
    val directVal = directTotalText.toDoubleOrNull()
    val maxSess = maxSessionalText.toDoubleOrNull() ?: 25.0
    val maxMid = maxMidtermText.toDoubleOrNull() ?: 25.0
    val maxFin = maxFinalText.toDoubleOrNull() ?: 50.0
    val maxTot = if (entryMode == MarksEntryMode.COMPONENT_BASED) {
        maxSess + maxMid + maxFin
    } else {
        maxTotalText.toDoubleOrNull() ?: 100.0
    }

    val previewSubject = GpaCalculator.evaluateSubject(
        initial.copy(
            name = name,
            creditHours = selectedCreditHours,
            entryMode = entryMode,
            sessionalMarks = sessionalVal,
            midtermMarks = midtermVal,
            finalMarks = finalVal,
            directTotalMarks = directVal,
            maxSessionalMarks = maxSess,
            maxMidtermMarks = maxMid,
            maxFinalMarks = maxFin,
            maxTotalMarks = maxTot,
            isResultFinalized = isFinalized
        )
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial.id == 0L) "Add Subject" else "Edit Subject",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it; errorMsg = null },
                label = { Text("Subject Name") },
                placeholder = { Text("e.g., Data Structures & Algorithms") },
                singleLine = true,
                trailingIcon = {
                    if (name.isNotEmpty()) {
                        IconButton(onClick = { name = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear name")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Text("Credit Hours", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            val creditOptions = remember(initial.creditHours) {
                val defaults = listOf(2.0, 3.0, 4.0)
                if (initial.creditHours in defaults || initial.creditHours <= 0) defaults
                else (defaults + initial.creditHours).sorted()
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                creditOptions.forEach { ch ->
                    FilterChip(
                        selected = selectedCreditHours == ch,
                        onClick = { selectedCreditHours = ch },
                        label = { Text("${GpaCalculator.formatMarks(ch)} CH") }
                    )
                }
            }

            Text(
                text = "Marks Entry Method",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = entryMode == MarksEntryMode.COMPONENT_BASED,
                    onClick = { entryMode = MarksEntryMode.COMPONENT_BASED; errorMsg = null },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) {
                    Text("Components")
                }
                SegmentedButton(
                    selected = entryMode == MarksEntryMode.DIRECT_TOTAL,
                    onClick = { entryMode = MarksEntryMode.DIRECT_TOTAL; errorMsg = null },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) {
                    Text("Direct Total")
                }
            }

            if (entryMode == MarksEntryMode.COMPONENT_BASED) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sessionalText,
                        onValueChange = { sessionalText = it; errorMsg = null },
                        label = { Text("Sess /${GpaCalculator.formatMarks(maxSess)}") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = midtermText,
                        onValueChange = { midtermText = it; errorMsg = null },
                        label = { Text("Mid /${GpaCalculator.formatMarks(maxMid)}") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = finalText,
                        onValueChange = { finalText = it; errorMsg = null },
                        label = { Text("Final /${GpaCalculator.formatMarks(maxFin)}") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                OutlinedTextField(
                    value = directTotalText,
                    onValueChange = { directTotalText = it; errorMsg = null },
                    label = { Text("Total Marks / ${GpaCalculator.formatMarks(maxTot)})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { showMaxConfig = !showMaxConfig }) {
                    Text(if (showMaxConfig) "Hide Limits" else "Configure Max Marks")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Finalized", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.width(6.dp))
                    Switch(checked = isFinalized, onCheckedChange = { isFinalized = it })
                }
            }

            AnimatedVisibility(visible = showMaxConfig) {
                if (entryMode == MarksEntryMode.COMPONENT_BASED) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = maxSessionalText,
                            onValueChange = { maxSessionalText = it },
                            label = { Text("Max Sess") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxMidtermText,
                            onValueChange = { maxMidtermText = it },
                            label = { Text("Max Mid") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxFinalText,
                            onValueChange = { maxFinalText = it },
                            label = { Text("Max Final") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = maxTotalText,
                        onValueChange = { maxTotalText = it },
                        label = { Text("Max Total Marks") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Calculated Score: ${GpaCalculator.formatPercentage(previewSubject.percentage)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Total: ${GpaCalculator.formatMarks(previewSubject.totalMarks)} / ${GpaCalculator.formatMarks(maxTot)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Text(
                        text = if (previewSubject.hasCompleteResult) {
                            "GPA ${GpaCalculator.formatGpa(previewSubject.calculatedGpa, 2)} (${previewSubject.gradeLetter})"
                        } else {
                            "Pending"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val cleanName = name.trim()
                        val credits = selectedCreditHours
                        if (cleanName.isBlank()) {
                            errorMsg = "Subject name is required."
                            return@Button
                        }
                        if (credits == null || credits <= 0.0 || credits > 15.0) {
                            errorMsg = "Credit hours must be between 0.5 and 15."
                            return@Button
                        }

                        if (entryMode == MarksEntryMode.COMPONENT_BASED) {
                            if (maxSess <= 0 || maxMid <= 0 || maxFin <= 0) {
                                errorMsg = "Max marks must be greater than 0."
                                return@Button
                            }
                            if ((sessionalVal != null && (sessionalVal < 0 || sessionalVal > maxSess)) ||
                                (midtermVal != null && (midtermVal < 0 || midtermVal > maxMid)) ||
                                (finalVal != null && (finalVal < 0 || finalVal > maxFin))
                            ) {
                                errorMsg = "Component marks must be between 0 and configured max."
                                return@Button
                            }
                            if (sessionalText.isNotBlank() && sessionalVal == null ||
                                midtermText.isNotBlank() && midtermVal == null ||
                                finalText.isNotBlank() && finalVal == null
                            ) {
                                errorMsg = "Enter valid numeric marks."
                                return@Button
                            }
                        } else {
                            if (maxTot <= 0) {
                                errorMsg = "Max total marks must be greater than 0."
                                return@Button
                            }
                            if (directVal != null && (directVal < 0 || directVal > maxTot)) {
                                errorMsg = "Total marks must be between 0 and ${GpaCalculator.formatMarks(maxTot)}."
                                return@Button
                            }
                            if (directTotalText.isNotBlank() && directVal == null) {
                                errorMsg = "Enter valid numeric total marks."
                                return@Button
                            }
                        }

                        onSave(
                            initial.copy(
                                name = cleanName,
                                creditHours = credits,
                                entryMode = entryMode,
                                sessionalMarks = if (entryMode == MarksEntryMode.COMPONENT_BASED) sessionalVal else null,
                                midtermMarks = if (entryMode == MarksEntryMode.COMPONENT_BASED) midtermVal else null,
                                finalMarks = if (entryMode == MarksEntryMode.COMPONENT_BASED) finalVal else null,
                                directTotalMarks = if (entryMode == MarksEntryMode.DIRECT_TOTAL) directVal else null,
                                maxSessionalMarks = maxSess,
                                maxMidtermMarks = maxMid,
                                maxFinalMarks = maxFin,
                                maxTotalMarks = maxTot,
                                isResultFinalized = isFinalized
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save Subject")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
