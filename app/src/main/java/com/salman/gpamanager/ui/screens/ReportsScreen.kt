package com.salman.gpamanager.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.salman.gpamanager.domain.calculator.GpaCalculator
import com.salman.gpamanager.domain.model.AcademicOverview
import com.salman.gpamanager.domain.model.SemesterWithSubjects
import com.salman.gpamanager.domain.model.SubjectSortOption
import com.salman.gpamanager.domain.model.SubjectWithSemesterInfo
import com.salman.gpamanager.domain.model.UserProfile
import com.salman.gpamanager.ui.components.SubjectResultCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    contentPadding: PaddingValues,
    user: UserProfile,
    overview: AcademicOverview,
    semesters: List<SemesterWithSubjects>,
    searchQuery: String,
    sortOption: SubjectSortOption,
    decimalPlaces: Int,
    onSearchQueryChange: (String) -> Unit,
    onSortOptionChange: (SubjectSortOption) -> Unit,
    onSharePdf: (List<SemesterWithSubjects>) -> Unit,
    onSavePdf: (List<SemesterWithSubjects>) -> Unit,
    onShareDocx: (List<SemesterWithSubjects>) -> Unit,
    onSaveDocx: (List<SemesterWithSubjects>) -> Unit,
    onShareXlsx: (List<SemesterWithSubjects>) -> Unit,
    onSaveXlsx: (List<SemesterWithSubjects>) -> Unit,
    onUpdateExtendedProfile: (fullName: String, rollNumber: String, gmail: String, fatherName: String, cnicNumber: String, department: String, session: String, degreeName: String, universityName: String, location: String) -> Unit,
    onCheckForUpdates: () -> Unit
) {
    val currentUserId = remember(semesters) { semesters.firstOrNull()?.semester?.userId ?: user.id }
    var inspectingSubject by remember(currentUserId) { mutableStateOf<SubjectWithSemesterInfo?>(null) }
    var showExportBottomSheet by remember(currentUserId) { mutableStateOf(false) }

    var selectedSemesterIds by remember(semesters) {
        mutableStateOf(semesters.map { it.semester.id }.toSet())
    }

    val isAllSelected = selectedSemesterIds.size == semesters.size

    val selectedSemestersList = remember(semesters, selectedSemesterIds) {
        semesters.filter { it.semester.id in selectedSemesterIds }
    }

    val filteredSubjects = remember(semesters, searchQuery, selectedSemesterIds, sortOption) {
        val q = searchQuery.trim().lowercase()
        val raw = semesters
            .filter { it.semester.id in selectedSemesterIds }
            .flatMap { sem ->
                sem.subjects.map { sub ->
                    SubjectWithSemesterInfo(
                        subject = sub,
                        semesterName = sem.semester.name,
                        semesterNumber = sem.semester.semesterNumber
                    )
                }
            }
            .filter { item ->
                q.isBlank() || item.subject.name.lowercase().contains(q)
            }

        when (sortOption) {
            SubjectSortOption.NAME_ASC -> raw.sortedBy { it.subject.name.lowercase() }
            SubjectSortOption.GPA_DESC -> raw.sortedByDescending { it.subject.calculatedGpa }
            SubjectSortOption.GPA_ASC -> raw.sortedBy { it.subject.calculatedGpa }
            SubjectSortOption.MARKS_DESC -> raw.sortedByDescending { it.subject.totalMarks }
            SubjectSortOption.CREDITS_DESC -> raw.sortedByDescending { it.subject.creditHours }
        }
    }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Reports & Transcripts",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Transcripts, PDF & Excel exports",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { if (selectedSemesterIds.isNotEmpty()) showExportBottomSheet = true },
                    enabled = selectedSemesterIds.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.IosShare, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (selectedSemesterIds.isEmpty()) "Select at least 1 semester" else "Export")
                }
            }
        }

        // Compact Summary Header
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        if (user.fullName.isNotBlank()) {
                            Text(
                                text = user.fullName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        val rollStr = if (user.rollNumber.isNotBlank()) "Roll: ${user.rollNumber} • " else ""
                        Text(
                            text = "${rollStr}Completed Credits: ${GpaCalculator.formatMarks(overview.completedCreditHours)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Overall CGPA",
                            style = MaterialTheme.typography.labelSmall
                        )
                        Text(
                            text = "${GpaCalculator.formatGpa(overview.currentCgpa, decimalPlaces)} (${GpaCalculator.formatPercentage(overview.overallPercentage)})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search transcript subjects...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Task 4: Multi-select semester chips row with Select All / Unselect All toggle button & counter
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.clickable {
                            selectedSemesterIds = if (isAllSelected) {
                                emptySet()
                            } else {
                                semesters.map { it.semester.id }.toSet()
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isAllSelected) Icons.Outlined.DoneAll else Icons.Outlined.Checklist,
                                contentDescription = "Select or unselect all semesters",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${selectedSemesterIds.size}/${semesters.size}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    FilterChip(
                        selected = isAllSelected,
                        onClick = {
                            selectedSemesterIds = if (isAllSelected) emptySet() else semesters.map { it.semester.id }.toSet()
                        },
                        label = { Text("All Semesters") }
                    )

                    semesters.forEach { sem ->
                        val semId = sem.semester.id
                        val isSelected = semId in selectedSemesterIds
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                val next = selectedSemesterIds.toMutableSet()
                                if (isSelected) {
                                    next.remove(semId)
                                } else {
                                    next.add(semId)
                                }
                                selectedSemesterIds = next
                            },
                            label = { Text(sem.semester.name) }
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SubjectSortOption.entries.forEach { opt ->
                        FilterChip(
                            selected = sortOption == opt,
                            onClick = { onSortOptionChange(opt) },
                            label = { Text(opt.label) }
                        )
                    }
                }
            }
        }

        if (filteredSubjects.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Description, contentDescription = null)
                        Text(
                            text = "No subject records match your search filter.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        } else {
            items(filteredSubjects, key = { it.subject.id }) { item ->
                SubjectResultCard(
                    item = item,
                    decimalPlaces = decimalPlaces,
                    onClick = { inspectingSubject = item }
                )
            }
        }

        // Version & Check for updates footer
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Smart GPA Manager v4.0.1",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = onCheckForUpdates) {
                    Text("Check for updates", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    if (showExportBottomSheet) {
        var univText by remember { mutableStateOf(user.universityName) }
        var nameText by remember { mutableStateOf(user.fullName) }
        var rollText by remember { mutableStateOf(user.rollNumber) }
        var fatherText by remember { mutableStateOf(user.fatherName) }
        var deptText by remember { mutableStateOf(user.department) }
        var sessionText by remember { mutableStateOf(user.session) }
        val rawDeg = user.degreeName
        var degreeText by remember { mutableStateOf(if (rawDeg.equals("title", true) || rawDeg.equals("degree", true)) "" else rawDeg) }
        var locationText by remember { mutableStateOf(user.location) }

        var selectedFormat by remember { mutableStateOf("PDF") }

        fun saveProfileDetails() {
            onUpdateExtendedProfile(
                nameText, rollText, user.gmail, fatherText, "", deptText, sessionText, degreeText, univText, locationText
            )
        }

        ModalBottomSheet(
            onDismissRequest = { showExportBottomSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            modifier = Modifier.imePadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header row: Title on left, chip "N semesters" on right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Export transcript",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${selectedSemestersList.size} semester${if (selectedSemestersList.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Student section header
                Text("Student", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)

                // Field 1: University Name (Full width)
                OutlinedTextField(
                    value = univText,
                    onValueChange = { univText = it; saveProfileDetails() },
                    label = { Text("University Name") },
                    placeholder = { Text("e.g. Stanford University") },
                    supportingText = {
                        if (univText.isBlank()) {
                            Text("Shown in the PDF header", style = MaterialTheme.typography.labelSmall)
                        }
                    },
                    leadingIcon = { Icon(Icons.Outlined.School, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    maxLines = 1,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                )

                // Row 2: Full Name | Father's Name
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = nameText,
                        onValueChange = { nameText = it; saveProfileDetails() },
                        label = { Text("Full Name") },
                        placeholder = { Text("John Doe") },
                        singleLine = true,
                        maxLines = 1,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                    )
                    OutlinedTextField(
                        value = fatherText,
                        onValueChange = { fatherText = it; saveProfileDetails() },
                        label = { Text("Father's Name") },
                        placeholder = { Text("Robert Doe") },
                        singleLine = true,
                        maxLines = 1,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                    )
                }

                // Academic section header
                Spacer(Modifier.height(2.dp))
                Text("Academic", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)

                // Row 3: Roll / Reg No | Session
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = rollText,
                        onValueChange = { rollText = it; saveProfileDetails() },
                        label = { Text("Roll / Reg No") },
                        placeholder = { Text("CS-12345") },
                        singleLine = true,
                        maxLines = 1,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                    )
                    OutlinedTextField(
                        value = sessionText,
                        onValueChange = { sessionText = it; saveProfileDetails() },
                        label = { Text("Session") },
                        placeholder = { Text("Fall 2021") },
                        singleLine = true,
                        maxLines = 1,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                    )
                }

                // Field 4: Department (Full width)
                OutlinedTextField(
                    value = deptText,
                    onValueChange = { deptText = it; saveProfileDetails() },
                    label = { Text("Department") },
                    placeholder = { Text("Computer Science") },
                    singleLine = true,
                    maxLines = 1,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                )

                // Field 5: Program (Full width)
                OutlinedTextField(
                    value = degreeText,
                    onValueChange = { degreeText = it; saveProfileDetails() },
                    label = { Text("Program") },
                    placeholder = { Text("BS Computer Science") },
                    singleLine = true,
                    maxLines = 1,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                )

                Spacer(Modifier.height(4.dp))

                // Format Selector Dropdown ("Export as")
                var expandedFormat by remember { mutableStateOf(false) }
                val formats = listOf("PDF", "MS Word", "Excel")

                ExposedDropdownMenuBox(
                    expanded = expandedFormat,
                    onExpandedChange = { expandedFormat = it },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = when (selectedFormat) {
                            "MS Word" -> "MS Word (.docx)"
                            "Excel" -> "Excel (.xlsx)"
                            else -> "PDF (.pdf)"
                        },
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Export as") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedFormat) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                    )
                    ExposedDropdownMenu(
                        expanded = expandedFormat,
                        onDismissRequest = { expandedFormat = false }
                    ) {
                        formats.forEach { fmt ->
                            DropdownMenuItem(
                                text = {
                                    val ext = when (fmt) {
                                        "MS Word" -> ".docx"
                                        "Excel" -> ".xlsx"
                                        else -> ".pdf"
                                    }
                                    Text("$fmt ($ext)")
                                },
                                onClick = {
                                    selectedFormat = fmt
                                    expandedFormat = false
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                if (selectedSemestersList.isEmpty()) {
                    Text(
                        text = "Select at least one semester",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Two Equal-Width Buttons: Export (Filled) | Share (Outlined), 48dp high, 12dp apart
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            if (selectedSemestersList.isNotEmpty()) {
                                showExportBottomSheet = false
                                when (selectedFormat) {
                                    "MS Word" -> onSaveDocx(selectedSemestersList)
                                    "Excel" -> onSaveXlsx(selectedSemestersList)
                                    else -> onSavePdf(selectedSemestersList)
                                }
                            }
                        },
                        enabled = selectedSemestersList.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            if (selectedSemestersList.isNotEmpty()) {
                                showExportBottomSheet = false
                                when (selectedFormat) {
                                    "MS Word" -> onShareDocx(selectedSemestersList)
                                    "Excel" -> onShareXlsx(selectedSemestersList)
                                    else -> onSharePdf(selectedSemestersList)
                                }
                            }
                        },
                        enabled = selectedSemestersList.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (inspectingSubject != null) {
        val item = inspectingSubject!!
        val sub = item.subject
        AlertDialog(
            onDismissRequest = { inspectingSubject = null },
            title = { Text(sub.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Semester: ${item.semesterName}")
                    Text("Credit Hours: ${GpaCalculator.formatMarks(sub.creditHours)}")
                    Text("Percentage: ${GpaCalculator.formatPercentage(sub.percentage)}")
                    Text("Entry Method: ${sub.entryMode.name}")
                    if (sub.sessionalMarks != null) Text("Sessional: ${GpaCalculator.formatMarks(sub.sessionalMarks)} / ${GpaCalculator.formatMarks(sub.maxSessionalMarks)}")
                    if (sub.midtermMarks != null) Text("Midterm: ${GpaCalculator.formatMarks(sub.midtermMarks)} / ${GpaCalculator.formatMarks(sub.maxMidtermMarks)}")
                    if (sub.finalMarks != null) Text("Final: ${GpaCalculator.formatMarks(sub.finalMarks)} / ${GpaCalculator.formatMarks(sub.maxFinalMarks)}")
                    Text("Total Marks: ${GpaCalculator.formatMarks(sub.totalMarks)} / ${GpaCalculator.formatMarks(sub.maxTotalMarks)}")
                    Text(
                        text = if (sub.hasCompleteResult) {
                            "GPA: ${GpaCalculator.formatGpa(sub.calculatedGpa, decimalPlaces)} (Grade ${sub.gradeLetter})"
                        } else {
                            "Status: Result Pending"
                        },
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectingSubject = null }) { Text("Done") }
            }
        )
    }
}
