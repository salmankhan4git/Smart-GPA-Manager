package com.salman.gpamanager.domain.model

import com.salman.gpamanager.domain.calculator.GpaCalculator
import kotlinx.serialization.Serializable

enum class MarksEntryMode {
    COMPONENT_BASED,
    DIRECT_TOTAL
}

enum class SubjectSortOption(val label: String) {
    NAME_ASC("Name"),
    GPA_DESC("GPA High"),
    GPA_ASC("GPA Low"),
    MARKS_DESC("Marks High"),
    CREDITS_DESC("Credits")
}

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

@Serializable
data class GpaScaleEntry(
    val minMarks: Int,
    val gpa: Double,
    val gradeLetter: String
)

@Serializable
data class RememberedAccount(
    val email: String,
    val displayName: String,
    val lastLoginMillis: Long = System.currentTimeMillis()
) {
    val maskedEmail: String
        get() {
            val parts = email.split("@")
            if (parts.size != 2) return email
            val username = parts[0]
            val domain = parts[1]
            val maskedUser = if (username.length > 1) {
                username.first() + "***"
            } else {
                "***"
            }
            return "$maskedUser@$domain"
        }
}

@Serializable
data class UserProfile(
    val id: Long = 0L,
    val firebaseUid: String? = null,
    val isGuest: Boolean = false,
    val fullName: String,
    val rollNumber: String,
    val gmail: String,
    val fatherName: String = "",
    val cnicNumber: String = "",
    val department: String = "",
    val session: String = "",
    val degreeName: String = "",
    val universityName: String = "",
    val location: String = "",
    val totalDegreeCredits: Int? = null,
    val gpaScale: List<GpaScaleEntry>? = null,
    val lastSyncedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class SemesterRecord(
    val id: Long = 0L,
    val userId: Long,
    val name: String,
    val semesterNumber: Int,
    val startDateMillis: Long? = null,
    val endDateMillis: Long? = null,
    val midtermDateMillis: Long? = null,
    val finalDateMillis: Long? = null,
    val isArchived: Boolean = false,
    val countInCgpa: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class SubjectRecord(
    val id: Long = 0L,
    val userId: Long,
    val semesterId: Long,
    val name: String,
    val creditHours: Double,
    val entryMode: MarksEntryMode = MarksEntryMode.DIRECT_TOTAL,
    val sessionalMarks: Double? = null,
    val midtermMarks: Double? = null,
    val finalMarks: Double? = null,
    val directTotalMarks: Double? = null,
    val maxSessionalMarks: Double = 25.0,
    val maxMidtermMarks: Double = 25.0,
    val maxFinalMarks: Double = 50.0,
    val maxTotalMarks: Double = 100.0,
    val isResultFinalized: Boolean = true,
    val totalMarks: Double = 0.0,
    val percentage: Double = 0.0,
    val calculatedGpa: Double = 0.0,
    val gradeLetter: String = "-",
    val updatedAt: Long = System.currentTimeMillis()
) {
    val hasCompleteResult: Boolean
        get() = isResultFinalized && when (entryMode) {
            MarksEntryMode.COMPONENT_BASED ->
                sessionalMarks != null && midtermMarks != null && finalMarks != null
            MarksEntryMode.DIRECT_TOTAL ->
                directTotalMarks != null
        }
}

data class SemesterWithSubjects(
    val semester: SemesterRecord,
    val subjects: List<SubjectRecord>,
    val gradedSubjectsCount: Int,
    val totalCreditHours: Double,
    val gradedCreditHours: Double,
    val qualityPoints: Double,
    val obtainedMarksSum: Double,
    val maxMarksSum: Double,
    val percentage: Double?,
    val officialGpa: Double?,
    val provisionalGpa: Double?,
    val isCompleted: Boolean
)

data class SubjectWithSemesterInfo(
    val subject: SubjectRecord,
    val semesterName: String,
    val semesterNumber: Int
)

data class AcademicOverview(
    val currentCgpa: Double?,
    val provisionalCgpa: Double?,
    val overallPercentage: Double?,
    val latestSemesterGpa: Double?,
    val latestSemesterName: String?,
    val totalCompletedSemesters: Int,
    val totalSemesters: Int,
    val countedSemestersCount: Int,
    val totalSubjects: Int,
    val gradedSubjects: Int,
    val totalCreditHours: Double,
    val completedCreditHours: Double,
    val totalQualityPoints: Double,
    val highestSemesterGpa: Double?,
    val lowestSemesterGpa: Double?,
    val semesterProgress: List<SemesterProgressPoint>,
    val bestSubjects: List<SubjectWithSemesterInfo>,
    val needsImprovementSubjects: List<SubjectWithSemesterInfo>,
    val gradeDistribution: Map<String, Int>
)

data class SemesterProgressPoint(
    val semesterId: Long,
    val semesterName: String,
    val semesterNumber: Int,
    val semesterGpa: Double,
    val cumulativeCgpa: Double,
    val creditHours: Double
)

@Serializable
data class GpaGoalConfig(
    val userId: Long,
    val targetCgpa: Double = 3.5,
    val targetNextSemesterGpa: Double = 3.6,
    val plannedUpcomingCredits: Double = 15.0,
    val goalNotificationsEnabled: Boolean = true,
    val examRemindersEnabled: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
data class HypotheticalSubject(
    val id: String,
    val name: String,
    val creditHours: Double,
    val estimatedMarks: Double,
    val maxMarks: Double = 100.0
) {
    val estimatedGpa: Double
        get() = GpaCalculator.calculateSubjectGpa(
            totalMarks = estimatedMarks,
            maxTotalMarks = maxMarks
        )

    val estimatedGrade: String
        get() = GpaCalculator.letterGrade(
            totalMarks = estimatedMarks,
            maxTotalMarks = maxMarks
        )
}

data class RequiredGpaResult(
    val requiredGpa: Double,
    val isAchievable: Boolean,
    val alreadyMet: Boolean,
    val statusLabel: String
)

data class WhatIfComparisonResult(
    val estimatedSemesterGpa: Double,
    val estimatedNewCgpa: Double,
    val hypotheticalCredits: Double,
    val cgpaDelta: Double,
    val estimatedPercentage: Double? = null
)

@Serializable
data class UserPreferencesState(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val useDynamicColors: Boolean = false,
    val gpaDecimalPlaces: Int = 2,
    val compactDashboard: Boolean = false,
    val assistantFabYRatio: Float = 0.78f
)
