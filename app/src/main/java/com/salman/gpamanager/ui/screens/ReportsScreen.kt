package com.salman.gpamanager.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.salman.gpamanager.domain.calculator.GpaCalculator
import com.salman.gpamanager.domain.model.AcademicOverview
import com.salman.gpamanager.domain.model.SemesterWithSubjects
import com.salman.gpamanager.domain.model.SubjectSortOption
import com.salman.gpamanager.domain.model.SubjectWithSemesterInfo
import com.salman.gpamanager.domain.model.UserProfile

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
                    onClick = { showExportBottomSheet = true },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.IosShare, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export")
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
                        Text(
                            text = user.fullName.ifBlank { "Student Name" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Roll: ${user.rollNumber.ifBlank { "Roll No" }} • Completed Credits: ${GpaCalculator.formatMarks(overview.completedCreditHours)}",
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

                // Multi-select semester chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = isAllSelected,
                        onClick = {
                            selectedSemesterIds = semesters.map { it.semester.id }.toSet()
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
                                    if (next.isEmpty()) {
                                        next.addAll(semesters.map { it.semester.id })
                                    }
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
                com.salman.gpamanager.ui.components.SubjectResultCard(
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
                    text = "Smart GPA Manager v3.1.1",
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
        var cnicText by remember { mutableStateOf(user.cnicNumber) }
        var deptText by remember { mutableStateOf(user.department) }
        var sessionText by remember { mutableStateOf(user.session) }
        var degreeText by remember { mutableStateOf(user.degreeName) }
        var locationText by remember { mutableStateOf(user.location) }

        val infiniteTransition = rememberInfiniteTransition()
        val blinkAlpha by infiniteTransition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(animation = tween(600), repeatMode = RepeatMode.Reverse)
        )

        val hasMissingFields = nameText.isBlank() || rollText.isBlank() || deptText.isBlank()

        fun saveProfileDetails() {
            onUpdateExtendedProfile(
                nameText, rollText, user.gmail, fatherText, cnicText, deptText, sessionText, degreeText, univText, locationText
            )
        }

        ModalBottomSheet(
            onDismissRequest = { showExportBottomSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Export Academic Transcript",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = if (isAllSelected || selectedSemestersList.size == semesters.size) {
                        "Exporting complete academic history (${semesters.size} semesters)"
                    } else if (selectedSemestersList.size == 1) {
                        "Exporting for: ${selectedSemestersList.first().semester.name}"
                    } else {
                        "Exporting for ${selectedSemestersList.size} selected semesters"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (hasMissingFields) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = blinkAlpha),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Warning: Required transcript fields (Name, Roll No, Department) are missing. Please fill them in below before exporting.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = nameText,
                            onValueChange = { nameText = it; saveProfileDetails() },
                            label = { Text("Full Name") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .then(if (nameText.isBlank()) Modifier.border(2.dp, Color.Red.copy(alpha = blinkAlpha), RoundedCornerShape(8.dp)) else Modifier)
                        )
                        OutlinedTextField(
                            value = rollText,
                            onValueChange = { rollText = it; saveProfileDetails() },
                            label = { Text("Roll / Reg No") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .then(if (rollText.isBlank()) Modifier.border(2.dp, Color.Red.copy(alpha = blinkAlpha), RoundedCornerShape(8.dp)) else Modifier)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = fatherText,
                            onValueChange = { fatherText = it; saveProfileDetails() },
                            label = { Text("Father's Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = deptText,
                            onValueChange = { deptText = it; saveProfileDetails() },
                            label = { Text("Department") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .then(if (deptText.isBlank()) Modifier.border(2.dp, Color.Red.copy(alpha = blinkAlpha), RoundedCornerShape(8.dp)) else Modifier)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sessionText,
                            onValueChange = { sessionText = it; saveProfileDetails() },
                            label = { Text("Session (e.g. Fall 2021)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = degreeText,
                            onValueChange = { degreeText = it; saveProfileDetails() },
                            label = { Text("Degree Title") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            showExportBottomSheet = false
                            onSavePdf(selectedSemestersList)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save PDF")
                    }
                    OutlinedButton(
                        onClick = {
                            showExportBottomSheet = false
                            onSharePdf(selectedSemestersList)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share PDF")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            showExportBottomSheet = false
                            onSaveXlsx(selectedSemestersList)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Excel")
                    }
                    OutlinedButton(
                        onClick = {
                            showExportBottomSheet = false
                            onShareXlsx(selectedSemestersList)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share Excel")
                    }
                }

                Spacer(Modifier.height(12.dp))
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
