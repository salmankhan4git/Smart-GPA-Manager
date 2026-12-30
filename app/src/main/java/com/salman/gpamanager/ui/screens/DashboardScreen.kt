package com.salman.gpamanager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.salman.gpamanager.domain.calculator.GpaCalculator
import com.salman.gpamanager.domain.model.AcademicOverview
import com.salman.gpamanager.domain.model.GpaGoalConfig
import com.salman.gpamanager.domain.model.SemesterWithSubjects
import com.salman.gpamanager.domain.model.SubjectWithSemesterInfo
import com.salman.gpamanager.domain.model.UserPreferencesState
import com.salman.gpamanager.domain.model.UserProfile
import com.salman.gpamanager.ui.components.CircularGpaGauge
import com.salman.gpamanager.ui.components.DashboardChartType
import com.salman.gpamanager.ui.components.GpaLineChart
import com.salman.gpamanager.ui.components.GradeDistributionChart
import com.salman.gpamanager.ui.components.SemesterPerformanceComparisonChart
import com.salman.gpamanager.ui.components.SubjectComparisonBarChart
import com.salman.gpamanager.ui.theme.DangerRed
import com.salman.gpamanager.ui.theme.SuccessGreen
import com.salman.gpamanager.ui.theme.WarningAmber

@Composable
fun DashboardScreen(
    contentPadding: PaddingValues,
    user: UserProfile,
    overview: AcademicOverview,
    semesters: List<SemesterWithSubjects>,
    goalConfig: GpaGoalConfig,
    preferences: UserPreferencesState,
    onNavigateToSemesters: () -> Unit,
    onUpdateTotalDegreeCredits: (Int?) -> Unit,
    onGuestRegisterClick: (() -> Unit)? = null
) {
    val decimals = preferences.gpaDecimalPlaces
    var selectedChart by remember(user.id) { mutableStateOf(DashboardChartType.SEMESTER_GPA) }
    var showDegreeCreditsDialog by remember { mutableStateOf(false) }

    val creditsPillValue = if (user.totalDegreeCredits != null) {
        "${overview.completedCreditHours.toInt()}/${user.totalDegreeCredits}"
    } else {
        GpaCalculator.formatMarks(overview.completedCreditHours)
    }
    val allSubjectsWithSem = remember(semesters) {
        semesters.flatMap { summary ->
            summary.subjects.map { subject ->
                SubjectWithSemesterInfo(
                    subject = subject,
                    semesterName = summary.semester.name,
                    semesterNumber = summary.semester.semesterNumber
                )
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 20.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Greeting Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hello, ${user.fullName.substringBefore(" ")}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Roll No: ${user.rollNumber} • Academic Dashboard",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = academicStandingLabel(overview.currentCgpa),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (user.isGuest) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Guest Session (Offline)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Create an account to backup & sync your grades safely.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Button(
                            onClick = { onGuestRegisterClick?.invoke() },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Create Account")
                        }
                    }
                }
            }
        }

        // Prominent CGPA Hero Card (Task 3 Redesign)
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)
                                )
                            )
                        )
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Left: Animated Ring with Percentage inside
                            CircularGpaGauge(
                                gpa = overview.currentCgpa,
                                decimalPlaces = decimals,
                                percentage = overview.overallPercentage
                            )

                            // Right: 2x2 grid of Mini Stat Tiles
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // 2x2 Grid of Mini Stat Tiles
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    MiniStatPill(
                                        label = "Credits",
                                        value = creditsPillValue,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { showDegreeCreditsDialog = true }
                                    )
                                    MiniStatPill(
                                        label = "Latest Sem",
                                        value = GpaCalculator.formatGpa(overview.latestSemesterGpa, decimals),
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    MiniStatPill(
                                        label = "Semesters",
                                        value = "${overview.countedSemestersCount}/${overview.totalSemesters}",
                                        modifier = Modifier.weight(1f)
                                    )
                                    MiniStatPill(
                                        label = "Subjects",
                                        value = "${overview.gradedSubjects}/${overview.totalSubjects}",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Target CGPA progress bar
                        val cgpaVal = overview.currentCgpa ?: 0.0
                        val target = goalConfig.targetCgpa.coerceIn(0.1, 4.0)
                        val progress = (cgpaVal / target).toFloat().coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Goal Progress (Target ${GpaCalculator.formatGpa(target, decimals)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Text(
                                    text = "${(progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        }
                    }
                }
            }
        }

        if (overview.totalSemesters == 0) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = "Start Building Your Academic Record",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Create your first semester, add subjects with credit hours and marks, and watch your GPA, CGPA, and analytics update live.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = onNavigateToSemesters) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Go to Semesters")
                        }
                    }
                }
            }
        }

        // Academic Overview Metrics Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Academic Overview",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                val gap = if (preferences.compactDashboard) 8.dp else 10.dp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    OverviewStatCard(
                        title = "Latest Sem GPA",
                        value = GpaCalculator.formatGpa(overview.latestSemesterGpa, decimals),
                        subtitle = overview.latestSemesterName ?: "No completed sem",
                        icon = Icons.Rounded.AutoGraph,
                        modifier = Modifier.weight(1f),
                        compact = preferences.compactDashboard
                    )
                    OverviewStatCard(
                        title = "Completed Sem",
                        value = "${overview.totalCompletedSemesters} / ${overview.totalSemesters}",
                        subtitle = "Semesters",
                        icon = Icons.Rounded.CheckCircle,
                        modifier = Modifier.weight(1f),
                        compact = preferences.compactDashboard
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    OverviewStatCard(
                        title = "Total Subjects",
                        value = "${overview.totalSubjects}",
                        subtitle = "${overview.gradedSubjects} graded",
                        icon = Icons.Rounded.Book,
                        modifier = Modifier.weight(1f),
                        compact = preferences.compactDashboard
                    )
                    val totalDegree = user.totalDegreeCredits
                    val completed = overview.completedCreditHours.toInt()
                    val crValueText = if (totalDegree != null) "$completed / $totalDegree" else GpaCalculator.formatMarks(overview.completedCreditHours)
                    val crSubtitleText = if (totalDegree != null) {
                        val remain = maxOf(0, totalDegree - completed)
                        if (completed >= totalDegree) "Degree completed" else "$remain remaining"
                    } else {
                        "Tap to set total"
                    }
                    OverviewStatCard(
                        title = "Credit Hours",
                        value = crValueText,
                        subtitle = crSubtitleText,
                        icon = Icons.Rounded.School,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { showDegreeCreditsDialog = true },
                        compact = preferences.compactDashboard
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    OverviewStatCard(
                        title = "Highest Sem GPA",
                        value = GpaCalculator.formatGpa(overview.highestSemesterGpa, decimals),
                        subtitle = "Peak semester",
                        icon = Icons.AutoMirrored.Rounded.TrendingUp,
                        modifier = Modifier.weight(1f),
                        compact = preferences.compactDashboard
                    )
                    OverviewStatCard(
                        title = "Lowest Sem GPA",
                        value = GpaCalculator.formatGpa(overview.lowestSemesterGpa, decimals),
                        subtitle = "Minimum completed",
                        icon = Icons.AutoMirrored.Rounded.TrendingDown,
                        modifier = Modifier.weight(1f),
                        compact = preferences.compactDashboard
                    )
                }
            }
        }

        // 3. Semester Overview Table Card (Task 2)
        if (semesters.isNotEmpty()) {
            item {
                SemesterOverviewTableCard(
                    semesters = semesters,
                    overview = overview,
                    decimalPlaces = decimals
                )
            }
        }

        // 4. Dynamic Interactive Performance Graphs
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Performance Analytics",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = Icons.Rounded.Flag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DashboardChartType.entries.forEach { chartType ->
                            FilterChip(
                                selected = selectedChart == chartType,
                                onClick = { selectedChart = chartType },
                                label = { Text(chartType.label) }
                            )
                        }
                    }

                    when (selectedChart) {
                        DashboardChartType.SEMESTER_GPA -> GpaLineChart(
                            points = overview.semesterProgress,
                            showCumulative = false,
                            targetGpa = goalConfig.targetNextSemesterGpa,
                            decimalPlaces = decimals
                        )
                        DashboardChartType.CGPA_GROWTH -> GpaLineChart(
                            points = overview.semesterProgress,
                            showCumulative = true,
                            targetGpa = goalConfig.targetCgpa,
                            decimalPlaces = decimals
                        )
                        DashboardChartType.SUBJECT_GPA -> SubjectComparisonBarChart(
                            subjects = allSubjectsWithSem,
                            decimalPlaces = decimals
                        )
                        DashboardChartType.COMPARISON -> SemesterPerformanceComparisonChart(
                            points = overview.semesterProgress,
                            decimalPlaces = decimals
                        )
                        DashboardChartType.GRADE_DIST -> GradeDistributionChart(
                            distribution = overview.gradeDistribution
                        )
                    }
                }
            }
        }

        // Subjects Needing Improvement Section (Phase 5: <70% subjects)
        item {
            HighlightSubjectsSection(
                title = "Subjects Needing Improvement",
                subtitle = "Courses below 70% marks where focus can lift CGPA",
                icon = Icons.Rounded.WarningAmber,
                accentColor = WarningAmber,
                subjects = overview.needsImprovementSubjects,
                emptyText = "No graded subjects below 70% marks.",
                decimalPlaces = decimals
            )
        }

        // Best Performing Subjects Section
        item {
            HighlightSubjectsSection(
                title = "Best Performing Subjects",
                subtitle = "Academic strengths with highest GPA",
                icon = Icons.Rounded.EmojiEvents,
                accentColor = SuccessGreen,
                subjects = overview.bestSubjects,
                emptyText = "Add graded subjects to highlight your top achievements.",
                decimalPlaces = decimals
            )
        }
    }

    if (showDegreeCreditsDialog) {
        var creditsInputText by remember { mutableStateOf(user.totalDegreeCredits?.toString() ?: "") }
        AlertDialog(
            onDismissRequest = { showDegreeCreditsDialog = false },
            title = { Text("Total Degree Credits") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Enter total required credit hours for your degree program (e.g. 130):",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = creditsInputText,
                        onValueChange = { text ->
                            if (text.isEmpty() || (text.all { it.isDigit() } && (text.toIntOrNull() ?: 0) in 1..400)) {
                                creditsInputText = text
                            }
                        },
                        placeholder = { Text("e.g. 130") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val creditsVal = creditsInputText.toIntOrNull()
                        onUpdateTotalDegreeCredits(creditsVal)
                        showDegreeCreditsDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onUpdateTotalDegreeCredits(null)
                        showDegreeCreditsDialog = false
                    }
                ) { Text("Clear / Reset") }
            }
        )
    }
}

@Composable
private fun MiniStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false
            )
        }
    }
}

@Composable
private fun OverviewStatCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(if (compact) 10.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HighlightSubjectsSection(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: androidx.compose.ui.graphics.Color,
    subjects: List<SubjectWithSemesterInfo>,
    emptyText: String,
    decimalPlaces: Int
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = accentColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (subjects.isEmpty()) {
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                subjects.forEach { item ->
                    val sub = item.subject
                    val gpaColor = when {
                        sub.calculatedGpa >= 3.5 -> SuccessGreen
                        sub.calculatedGpa >= 2.5 -> MaterialTheme.colorScheme.primary
                        sub.calculatedGpa >= 1.5 -> WarningAmber
                        else -> DangerRed
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sub.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.semesterName} • ${GpaCalculator.formatMarks(sub.totalMarks)}/${GpaCalculator.formatMarks(sub.maxTotalMarks)} marks • ${GpaCalculator.formatMarks(sub.creditHours)} cr",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                color = gpaColor.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "${GpaCalculator.formatGpa(sub.calculatedGpa, decimalPlaces)} (${sub.gradeLetter})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = gpaColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SemesterOverviewTableCard(
    semesters: List<SemesterWithSubjects>,
    overview: AcademicOverview,
    decimalPlaces: Int
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Semester Overview",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Header Row (Fits screen completely, no horizontal scrolling)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp))
                        .padding(vertical = 6.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sem", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1.8f))
                    Text("CH", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1.0f))
                    Text("Min", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1.1f))
                    Text("Max", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1.1f))
                    Text("GPA", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1.2f))
                }

                semesters.forEachIndexed { index, semSummary ->
                    val isCounted = semSummary.semester.countInCgpa
                    val graded = semSummary.subjects.filter { it.hasCompleteResult }
                    val minGpa = graded.minOfOrNull { it.calculatedGpa }
                    val maxGpa = graded.maxOfOrNull { it.calculatedGpa }
                    val semGpa = semSummary.officialGpa ?: semSummary.provisionalGpa
                    val bg = if (index % 2 == 0) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.5f)
                    val alpha = if (isCounted) 1.0f else 0.45f

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bg, RoundedCornerShape(6.dp))
                            .padding(vertical = 6.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = semSummary.semester.name,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1.8f)
                        )
                        Text(
                            text = GpaCalculator.formatMarks(semSummary.totalCreditHours),
                            style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)),
                            maxLines = 1,
                            modifier = Modifier.weight(1.0f)
                        )
                        Text(
                            text = if (minGpa != null) GpaCalculator.formatGpa(minGpa, decimalPlaces) else "--",
                            style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)),
                            maxLines = 1,
                            modifier = Modifier.weight(1.1f)
                        )
                        Text(
                            text = if (maxGpa != null) GpaCalculator.formatGpa(maxGpa, decimalPlaces) else "--",
                            style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)),
                            maxLines = 1,
                            modifier = Modifier.weight(1.1f)
                        )
                        Text(
                            text = GpaCalculator.formatGpa(semGpa, decimalPlaces),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isCounted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                            maxLines = 1,
                            modifier = Modifier.weight(1.2f)
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                // Final Total / CGPA Row (Excludes not-counted semesters)
                val countedSemesters = semesters.filter { it.semester.countInCgpa }
                val countedGraded = countedSemesters.flatMap { it.subjects }.filter { it.hasCompleteResult }
                val overallMin = countedGraded.minOfOrNull { it.calculatedGpa }
                val overallMax = countedGraded.maxOfOrNull { it.calculatedGpa }
                val cgpa = overview.currentCgpa ?: overview.provisionalCgpa

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(vertical = 6.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Total / CGPA", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1.8f))
                    Text(GpaCalculator.formatMarks(overview.completedCreditHours), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1.0f))
                    Text(if (overallMin != null) GpaCalculator.formatGpa(overallMin, decimalPlaces) else "--", style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.weight(1.1f))
                    Text(if (overallMax != null) GpaCalculator.formatGpa(overallMax, decimalPlaces) else "--", style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.weight(1.1f))
                    Text(GpaCalculator.formatGpa(cgpa, decimalPlaces), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 1, modifier = Modifier.weight(1.2f))
                }
            }
        }
    }
}

private fun academicStandingLabel(cgpa: Double?): String = when {
    cgpa == null -> "Getting Started"
    cgpa >= 3.7 -> "Dean's Honors"
    cgpa >= 3.3 -> "First Class"
    cgpa >= 2.7 -> "Good Standing"
    cgpa >= 2.0 -> "Satisfactory"
    else -> "Needs Focus"
}
