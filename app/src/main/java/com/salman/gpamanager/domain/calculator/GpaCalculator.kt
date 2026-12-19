package com.salman.gpamanager.domain.calculator

import com.salman.gpamanager.domain.model.AcademicOverview
import com.salman.gpamanager.domain.model.GpaScaleEntry
import com.salman.gpamanager.domain.model.HypotheticalSubject
import com.salman.gpamanager.domain.model.MarksEntryMode
import com.salman.gpamanager.domain.model.RequiredGpaResult
import com.salman.gpamanager.domain.model.SemesterProgressPoint
import com.salman.gpamanager.domain.model.SemesterRecord
import com.salman.gpamanager.domain.model.SemesterWithSubjects
import com.salman.gpamanager.domain.model.SubjectRecord
import com.salman.gpamanager.domain.model.SubjectWithSemesterInfo
import com.salman.gpamanager.domain.model.WhatIfComparisonResult
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure Kotlin GPA & CGPA calculation engine implementing the exact university grading formula:
 * =IFERROR(IFS(F11>=85,4,F11=84,3.9,F11=83,3.8,F11=82,3.7,F11=81,3.6,F11=80,3.5,F11=79,3.4,
 *   F11=78,3.33,F11=77,3.2,F11=76,3.17,F11=75,3.08,F11=74,3,F11=73,2.92,F11=72,2.83,
 *   F11=71,2.75,F11=70,2.67,F11=69,2.58,F11=68,2.5,F11=67,2.42,F11=66,2.33,F11=65,2.25,
 *   F11=64,2.217,F11=63,2.08,F11=62,2,F11=61,1.92,F11=60,1.83,F11=59,1.75,F11=58,1.67,
 *   F11=57,1.58,F11=56,1.5,F11=55,1.42,F11=54,1.33,F11=53,1.25,F11=52,1.17,F11=51,1.08,
 *   F11=50,1,F11<50,0),0)
 */
object GpaCalculator {

    private val exactScoreGpaMap: Map<Int, Double> = mapOf(
        84 to 3.9,
        83 to 3.8,
        82 to 3.7,
        81 to 3.6,
        80 to 3.5,
        79 to 3.4,
        78 to 3.33,
        77 to 3.2,
        76 to 3.17,
        75 to 3.08,
        74 to 3.0,
        73 to 2.92,
        72 to 2.83,
        71 to 2.75,
        70 to 2.67,
        69 to 2.58,
        68 to 2.5,
        67 to 2.42,
        66 to 2.33,
        65 to 2.25,
        64 to 2.217,
        63 to 2.08,
        62 to 2.0,
        61 to 1.92,
        60 to 1.83,
        59 to 1.75,
        58 to 1.67,
        57 to 1.58,
        56 to 1.5,
        55 to 1.42,
        54 to 1.33,
        53 to 1.25,
        52 to 1.17,
        51 to 1.08,
        50 to 1.0
    )

    fun defaultGpaScale(): List<GpaScaleEntry> {
        val entries = mutableListOf<GpaScaleEntry>()
        entries += GpaScaleEntry(minMarks = 85, gpa = 4.0, gradeLetter = "A")
        for (score in 84 downTo 50) {
            entries += GpaScaleEntry(
                minMarks = score,
                gpa = exactScoreGpaMap[score] ?: 0.0,
                gradeLetter = defaultLetterForScore(score)
            )
        }
        entries += GpaScaleEntry(minMarks = 0, gpa = 0.0, gradeLetter = "F")
        return entries
    }

    private fun defaultLetterForScore(score: Int): String = when {
        score >= 85 -> "A"
        score >= 80 -> "A-"
        score >= 75 -> "B+"
        score >= 70 -> "B"
        score >= 65 -> "B-"
        score >= 60 -> "C+"
        score >= 55 -> "C"
        score >= 50 -> "D"
        else -> "F"
    }

    fun calculatePercentage(totalMarks: Double, maxTotalMarks: Double = 100.0): Double {
        if (maxTotalMarks <= 0.0 || totalMarks.isNaN() || totalMarks <= 0.0) return 0.0
        return ((totalMarks / maxTotalMarks) * 100.0).coerceIn(0.0, 100.0)
    }

    fun calculateSubjectGpa(
        totalMarks: Double,
        maxTotalMarks: Double = 100.0,
        customScale: List<GpaScaleEntry>? = null
    ): Double {
        if (maxTotalMarks <= 0.0 || totalMarks.isNaN() || totalMarks < 0.0) return 0.0
        val percentage = if (maxTotalMarks == 100.0) {
            totalMarks
        } else {
            (totalMarks / maxTotalMarks) * 100.0
        }

        if (!customScale.isNullOrEmpty()) {
            val sorted = customScale.sortedByDescending { it.minMarks }
            val score = percentage.roundToInt()
            return sorted.firstOrNull { score >= it.minMarks }?.gpa ?: 0.0
        }

        if (percentage >= 85.0) return 4.0
        if (percentage < 50.0) return 0.0
        val roundedScore = percentage.roundToInt()
        if (roundedScore >= 85) return 4.0
        if (roundedScore < 50) return 0.0
        return exactScoreGpaMap[roundedScore] ?: 0.0
    }

    fun letterGrade(
        totalMarks: Double,
        maxTotalMarks: Double = 100.0,
        customScale: List<GpaScaleEntry>? = null
    ): String {
        if (maxTotalMarks <= 0.0 || totalMarks < 0.0) return "F"
        val percentage = if (maxTotalMarks == 100.0) {
            totalMarks
        } else {
            (totalMarks / maxTotalMarks) * 100.0
        }

        if (!customScale.isNullOrEmpty()) {
            val sorted = customScale.sortedByDescending { it.minMarks }
            val score = percentage.roundToInt()
            return sorted.firstOrNull { score >= it.minMarks }?.gradeLetter ?: "F"
        }

        val score = if (percentage >= 85.0) 85 else if (percentage < 50.0) 49 else percentage.roundToInt()
        return defaultLetterForScore(score)
    }

    fun resolveTotalMarks(
        entryMode: MarksEntryMode,
        sessionalMarks: Double?,
        midtermMarks: Double?,
        finalMarks: Double?,
        directTotalMarks: Double?
    ): Double {
        return when (entryMode) {
            MarksEntryMode.COMPONENT_BASED ->
                (sessionalMarks ?: 0.0) + (midtermMarks ?: 0.0) + (finalMarks ?: 0.0)
            MarksEntryMode.DIRECT_TOTAL ->
                directTotalMarks ?: 0.0
        }
    }

    fun effectiveMaxMarks(subject: SubjectRecord): Double {
        return when (subject.entryMode) {
            MarksEntryMode.COMPONENT_BASED -> {
                val sumMax = subject.maxSessionalMarks + subject.maxMidtermMarks + subject.maxFinalMarks
                if (sumMax > 0.0) sumMax else subject.maxTotalMarks
            }
            MarksEntryMode.DIRECT_TOTAL -> subject.maxTotalMarks
        }
    }

    fun evaluateSubject(
        subject: SubjectRecord,
        customScale: List<GpaScaleEntry>? = null
    ): SubjectRecord {
        val resolvedTotal = resolveTotalMarks(
            entryMode = subject.entryMode,
            sessionalMarks = subject.sessionalMarks,
            midtermMarks = subject.midtermMarks,
            finalMarks = subject.finalMarks,
            directTotalMarks = subject.directTotalMarks
        ).coerceAtLeast(0.0)

        val effectiveMax = effectiveMaxMarks(subject)
        val pct = calculatePercentage(resolvedTotal, effectiveMax)

        val gpa = if (subject.hasCompleteResult) {
            calculateSubjectGpa(resolvedTotal, effectiveMax, customScale)
        } else {
            0.0
        }

        val grade = if (subject.hasCompleteResult) {
            letterGrade(resolvedTotal, effectiveMax, customScale)
        } else {
            "-"
        }

        return subject.copy(
            maxTotalMarks = effectiveMax,
            totalMarks = if (subject.hasCompleteResult) resolvedTotal else 0.0,
            percentage = if (subject.hasCompleteResult) pct else 0.0,
            calculatedGpa = gpa,
            gradeLetter = grade
        )
    }

    fun summarizeSemester(
        semester: SemesterRecord,
        subjects: List<SubjectRecord>,
        customScale: List<GpaScaleEntry>? = null
    ): SemesterWithSubjects {
        val evaluated = subjects.map { evaluateSubject(it, customScale) }
        val graded = evaluated.filter { it.hasCompleteResult && it.creditHours > 0.0 }
        val totalCredits = evaluated.sumOf { it.creditHours.coerceAtLeast(0.0) }
        val gradedCredits = graded.sumOf { it.creditHours }
        val qualityPoints = graded.sumOf { it.calculatedGpa * it.creditHours }

        val obtainedSum = graded.sumOf { it.totalMarks }
        val maxSum = graded.sumOf { effectiveMaxMarks(it) }
        val semPercentage = if (maxSum > 0.0) (obtainedSum / maxSum) * 100.0 else null

        val isCompleted = evaluated.isNotEmpty() && graded.size == evaluated.size && gradedCredits > 0.0
        val provisionalGpa = if (gradedCredits > 0.0) qualityPoints / gradedCredits else null
        val officialGpa = if (isCompleted) provisionalGpa else null

        return SemesterWithSubjects(
            semester = semester,
            subjects = evaluated,
            gradedSubjectsCount = graded.size,
            totalCreditHours = totalCredits,
            gradedCreditHours = gradedCredits,
            qualityPoints = qualityPoints,
            obtainedMarksSum = obtainedSum,
            maxMarksSum = maxSum,
            percentage = semPercentage,
            officialGpa = officialGpa,
            provisionalGpa = provisionalGpa,
            isCompleted = isCompleted
        )
    }

    fun buildAcademicOverview(
        semesterSummaries: List<SemesterWithSubjects>
    ): AcademicOverview {
        val chronological = semesterSummaries.sortedWith(
            compareBy<SemesterWithSubjects>(
                { it.semester.semesterNumber },
                { it.semester.startDateMillis ?: Long.MAX_VALUE },
                { it.semester.createdAt }
            )
        )

        val countedSemesters = chronological.filter { it.semester.countInCgpa }

        val completedSemesters = countedSemesters.filter { it.isCompleted }
        val completedSubjects = completedSemesters.flatMap { summary ->
            summary.subjects.filter { it.hasCompleteResult && it.creditHours > 0.0 }
        }
        val completedCredits = completedSubjects.sumOf { it.creditHours }
        val completedQualityPoints = completedSubjects.sumOf { it.calculatedGpa * it.creditHours }
        val currentCgpa = if (completedCredits > 0.0) completedQualityPoints / completedCredits else null

        val allGradedSubjects = countedSemesters.flatMap { summary ->
            summary.subjects.filter { it.hasCompleteResult && it.creditHours > 0.0 }
        }
        val allGradedCredits = allGradedSubjects.sumOf { it.creditHours }
        val allGradedQualityPoints = allGradedSubjects.sumOf { it.calculatedGpa * it.creditHours }
        val provisionalCgpa = if (allGradedCredits > 0.0) allGradedQualityPoints / allGradedCredits else null

        val totalObtainedAll = allGradedSubjects.sumOf { it.totalMarks }
        val totalMaxAll = allGradedSubjects.sumOf { effectiveMaxMarks(it) }
        val overallPercentage = if (totalMaxAll > 0.0) (totalObtainedAll / totalMaxAll) * 100.0 else null

        val progressPoints = mutableListOf<SemesterProgressPoint>()
        var runningQualityPoints = 0.0
        var runningCredits = 0.0
        for (summary in completedSemesters) {
            val semGpa = summary.officialGpa ?: continue
            runningQualityPoints += summary.qualityPoints
            runningCredits += summary.gradedCreditHours
            val cumulative = if (runningCredits > 0.0) runningQualityPoints / runningCredits else 0.0
            progressPoints.add(
                SemesterProgressPoint(
                    semesterId = summary.semester.id,
                    semesterName = summary.semester.name,
                    semesterNumber = summary.semester.semesterNumber,
                    semesterGpa = semGpa,
                    cumulativeCgpa = cumulative,
                    creditHours = summary.gradedCreditHours
                )
            )
        }

        val latestCompleted = completedSemesters.lastOrNull()
        val highestSemGpa = completedSemesters.mapNotNull { it.officialGpa }.maxOrNull()
        val lowestSemGpa = completedSemesters.mapNotNull { it.officialGpa }.minOrNull()

        val countedSubjectsWithSem = countedSemesters.flatMap { summary ->
            summary.subjects.map { subject ->
                SubjectWithSemesterInfo(
                    subject = subject,
                    semesterName = summary.semester.name,
                    semesterNumber = summary.semester.semesterNumber
                )
            }
        }
        val gradedWithSem = countedSubjectsWithSem.filter { it.subject.hasCompleteResult }

        val bestSubjects = gradedWithSem
            .sortedWith(
                compareByDescending<SubjectWithSemesterInfo> { it.subject.calculatedGpa }
                    .thenByDescending { it.subject.percentage }
            )
            .take(5)

        val needsImprovement = gradedWithSem
            .filter { it.subject.percentage < 70.0 }
            .sortedWith(
                compareBy<SubjectWithSemesterInfo> { it.subject.percentage }
                    .thenBy { it.subject.calculatedGpa }
            )
            .take(5)

        val gradeDistribution = linkedMapOf<String, Int>()
        gradedWithSem.forEach { item ->
            val key = item.subject.gradeLetter
            gradeDistribution[key] = (gradeDistribution[key] ?: 0) + 1
        }

        val allSubjectsTotal = chronological.flatMap { it.subjects }
        val allGradedTotal = allSubjectsTotal.filter { it.hasCompleteResult }

        return AcademicOverview(
            currentCgpa = currentCgpa,
            provisionalCgpa = provisionalCgpa,
            overallPercentage = overallPercentage,
            latestSemesterGpa = latestCompleted?.officialGpa,
            latestSemesterName = latestCompleted?.semester?.name,
            totalCompletedSemesters = completedSemesters.size,
            totalSemesters = chronological.size,
            countedSemestersCount = countedSemesters.size,
            totalSubjects = allSubjectsTotal.size,
            gradedSubjects = allGradedTotal.size,
            totalCreditHours = chronological.sumOf { it.totalCreditHours },
            completedCreditHours = completedCredits,
            totalQualityPoints = completedQualityPoints,
            highestSemesterGpa = highestSemGpa,
            lowestSemesterGpa = lowestSemGpa,
            semesterProgress = progressPoints,
            bestSubjects = bestSubjects,
            needsImprovementSubjects = needsImprovement,
            gradeDistribution = gradeDistribution
        )
    }

    fun calculateRequiredNextGpa(
        currentQualityPoints: Double,
        currentCredits: Double,
        targetCgpa: Double,
        plannedCredits: Double
    ): RequiredGpaResult {
        if (plannedCredits <= 0.0) {
            return RequiredGpaResult(
                requiredGpa = 0.0,
                isAchievable = false,
                alreadyMet = false,
                statusLabel = "Enter credits > 0"
            )
        }
        val clampedTarget = targetCgpa.coerceIn(0.0, 4.0)
        val totalCreditsAfter = currentCredits + plannedCredits
        val neededTotalPoints = clampedTarget * totalCreditsAfter
        val requiredGpa = (neededTotalPoints - currentQualityPoints) / plannedCredits

        return when {
            requiredGpa <= 0.0 -> RequiredGpaResult(
                requiredGpa = 0.0,
                isAchievable = true,
                alreadyMet = true,
                statusLabel = "Target already secured"
            )
            requiredGpa <= 4.0 -> RequiredGpaResult(
                requiredGpa = requiredGpa,
                isAchievable = true,
                alreadyMet = false,
                statusLabel = if (requiredGpa >= 3.7) "Challenging" else "Achievable"
            )
            else -> RequiredGpaResult(
                requiredGpa = requiredGpa,
                isAchievable = false,
                alreadyMet = false,
                statusLabel = "Exceeds 4.00 max"
            )
        }
    }

    fun calculateHypotheticalScenario(
        currentQualityPoints: Double,
        currentCredits: Double,
        hypotheticalSubjects: List<HypotheticalSubject>,
        customScale: List<GpaScaleEntry>? = null
    ): WhatIfComparisonResult {
        val valid = hypotheticalSubjects.filter { it.creditHours > 0.0 }
        val hypCredits = valid.sumOf { it.creditHours }
        val hypQualityPoints = valid.sumOf {
            calculateSubjectGpa(it.estimatedMarks, it.maxMarks, customScale) * it.creditHours
        }
        val estSemesterGpa = if (hypCredits > 0.0) hypQualityPoints / hypCredits else 0.0

        val combinedCredits = currentCredits + hypCredits
        val combinedQualityPoints = currentQualityPoints + hypQualityPoints
        val currentCgpa = if (currentCredits > 0.0) currentQualityPoints / currentCredits else 0.0
        val estNewCgpa = if (combinedCredits > 0.0) combinedQualityPoints / combinedCredits else 0.0

        return WhatIfComparisonResult(
            estimatedSemesterGpa = estSemesterGpa,
            estimatedNewCgpa = estNewCgpa,
            hypotheticalCredits = hypCredits,
            cgpaDelta = estNewCgpa - currentCgpa
        )
    }

    fun formatGpa(value: Double?, decimalPlaces: Int = 2): String {
        if (value == null || value.isNaN()) return "--"
        val decimals = decimalPlaces.coerceIn(2, 3)
        return String.format(Locale.US, "%.${decimals}f", value)
    }

    fun formatMarks(value: Double?): String {
        if (value == null || value.isNaN()) return "--"
        return if (value % 1.0 == 0.0) {
            value.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", value)
        }
    }

    fun formatPercentage(value: Double?): String {
        if (value == null || value.isNaN()) return "--"
        return String.format(Locale.US, "%.1f%%", value)
    }
}
