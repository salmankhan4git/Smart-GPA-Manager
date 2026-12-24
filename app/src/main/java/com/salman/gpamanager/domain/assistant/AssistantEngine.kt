package com.salman.gpamanager.domain.assistant

import com.salman.gpamanager.domain.calculator.GpaCalculator
import com.salman.gpamanager.domain.model.AcademicOverview
import com.salman.gpamanager.domain.model.GpaGoalConfig
import com.salman.gpamanager.domain.model.SemesterWithSubjects
import com.salman.gpamanager.domain.model.SubjectWithSemesterInfo
import java.util.Locale

data class AssistantResponse(
    val text: String,
    val subjectItems: List<SubjectWithSemesterInfo> = emptyList(),
    val suggestions: List<String> = emptyList()
)

object AssistantEngine {

    private var lastTopic: String? = null

    fun clearState() {
        lastTopic = null
    }

    fun getLastTopicForTesting(): String? = lastTopic

    fun processQuery(
        rawQuery: String,
        semesters: List<SemesterWithSubjects>,
        overview: AcademicOverview,
        goalConfig: GpaGoalConfig,
        decimalPlaces: Int = 2
    ): AssistantResponse {
        var query = rawQuery.trim().lowercase(Locale.US)
        if (query.isBlank()) {
            return AssistantResponse("Please type a question about your academic performance.")
        }

        // Handle follow-up queries like "aur semester 2?" or "aur kitne?"
        if ((query.startsWith("aur") || query.startsWith("and") || query.startsWith("what about")) && lastTopic != null) {
            val stripped = query.removePrefix("aur").removePrefix("and").removePrefix("what about").trim()
            if (stripped.isNotBlank()) {
                query = "$lastTopic $stripped"
            }
        }

        val allGradedSubjects = semesters.flatMap { summary ->
            summary.subjects
                .filter { it.hasCompleteResult }
                .map { sub ->
                    val semName = if (summary.semester.countInCgpa) summary.semester.name else "${summary.semester.name} (not counted)"
                    SubjectWithSemesterInfo(sub, semName, summary.semester.semesterNumber)
                }
        }

        val allSubjects = semesters.flatMap { summary ->
            summary.subjects.map { sub ->
                val semName = if (summary.semester.countInCgpa) summary.semester.name else "${summary.semester.name} (not counted)"
                SubjectWithSemesterInfo(sub, semName, summary.semester.semesterNumber)
            }
        }

        // 1. Semester Comparison (e.g. "compare semester 1 and 2", "sem 1 vs sem 2")
        if (containsAny(query, "compare", "vs", "versus", "muqabla", "difference")) {
            val numbers = Regex("\\d+").findAll(query).mapNotNull { it.value.toIntOrNull() }.toList()
            if (numbers.size >= 2) {
                val num1 = numbers[0]
                val num2 = numbers[1]
                val sem1 = semesters.find { it.semester.semesterNumber == num1 || it.semester.name.contains("$num1") }
                val sem2 = semesters.find { it.semester.semesterNumber == num2 || it.semester.name.contains("$num2") }
                if (sem1 != null && sem2 != null) {
                    lastTopic = "compare"
                    val gpa1 = sem1.officialGpa ?: sem1.provisionalGpa ?: 0.0
                    val gpa2 = sem2.officialGpa ?: sem2.provisionalGpa ?: 0.0
                    val pct1 = GpaCalculator.formatPercentage(sem1.percentage)
                    val pct2 = GpaCalculator.formatPercentage(sem2.percentage)
                    val diff = kotlin.math.abs(gpa1 - gpa2)
                    val winner = if (gpa1 > gpa2) sem1.semester.name else if (gpa2 > gpa1) sem2.semester.name else "Both semesters are equal"
                    val text = """
                        Comparison: ${sem1.semester.name} vs ${sem2.semester.name}
                        • ${sem1.semester.name}: GPA ${GpaCalculator.formatGpa(gpa1, decimalPlaces)} ($pct1), ${GpaCalculator.formatMarks(sem1.totalCreditHours)} CH
                        • ${sem2.semester.name}: GPA ${GpaCalculator.formatGpa(gpa2, decimalPlaces)} ($pct2), ${GpaCalculator.formatMarks(sem2.totalCreditHours)} CH
                        • Difference: ${GpaCalculator.formatGpa(diff, decimalPlaces)} GPA
                        • Result: $winner performed better.
                    """.trimIndent()
                    return AssistantResponse(text)
                }
            }
        }

        // 2. Trend / Is GPA Improving?
        if (containsAny(query, "improving", "improvement", "trend", "behtar ho raha", "gpa barh", "progress")) {
            lastTopic = "trend"
            val points = overview.semesterProgress
            if (points.size < 2) {
                return AssistantResponse("Need at least 2 completed semesters to analyze your GPA trend.")
            }
            val firstGpa = points.first().semesterGpa
            val lastGpa = points.last().semesterGpa
            val diff = lastGpa - firstGpa
            val trendText = if (diff > 0.05) {
                "Your GPA is improving! (From ${GpaCalculator.formatGpa(firstGpa, decimalPlaces)} in ${points.first().semesterName} to ${GpaCalculator.formatGpa(lastGpa, decimalPlaces)} in ${points.last().semesterName}, +${GpaCalculator.formatGpa(diff, decimalPlaces)})."
            } else if (diff < -0.05) {
                "Your GPA has decreased slightly (From ${GpaCalculator.formatGpa(firstGpa, decimalPlaces)} to ${GpaCalculator.formatGpa(lastGpa, decimalPlaces)})."
            } else {
                "Your GPA is steady around ${GpaCalculator.formatGpa(lastGpa, decimalPlaces)} across semesters."
            }
            return AssistantResponse(trendText)
        }

        // 3. List All Semesters
        if (containsAny(query, "all semesters", "tamam semester", "sab semester", "semesters list", "list semesters")) {
            lastTopic = "semesters"
            if (semesters.isEmpty()) {
                return AssistantResponse("No semesters added yet.")
            }
            val sb = StringBuilder("List of All Semesters:\n")
            semesters.forEach { summary ->
                val sem = summary.semester
                val gpa = summary.officialGpa ?: summary.provisionalGpa
                val gpaStr = GpaCalculator.formatGpa(gpa, decimalPlaces)
                val pctStr = GpaCalculator.formatPercentage(summary.percentage)
                val countTag = if (sem.countInCgpa) "Counted" else "Excluded"
                sb.append("• ${sem.name}: GPA $gpaStr ($pctStr) • ${GpaCalculator.formatMarks(summary.totalCreditHours)} CH [$countTag]\n")
            }
            return AssistantResponse(sb.toString().trim())
        }

        // 4. Failed Papers
        if (containsAny(query, "fail", "failed", "nakam", "zero gpa", "0 gpa")) {
            lastTopic = "fail"
            val failed = allGradedSubjects.filter { it.subject.calculatedGpa == 0.0 || it.subject.percentage < 50.0 }
            return if (failed.isEmpty()) {
                AssistantResponse("Great news! You have 0 failed subjects across all semesters.")
            } else {
                AssistantResponse("You have ${failed.size} failed paper(s):", subjectItems = failed)
            }
        }

        // 5. Best Papers / Top N
        if (containsAny(query, "best", "ache", "achay", "behtar", "top", "highest gpa")) {
            lastTopic = "best"
            val n = Regex("top\\s*(\\d+)").find(query)?.groupValues?.get(1)?.toIntOrNull() ?: 5
            val best = allGradedSubjects
                .filter { it.subject.calculatedGpa >= 3.5 || it.subject.percentage >= 80.0 }
                .sortedWith(compareByDescending<SubjectWithSemesterInfo> { it.subject.calculatedGpa }.thenByDescending { it.subject.percentage })
                .take(n)
            return if (best.isEmpty()) {
                AssistantResponse("No subjects with GPA >= 3.5 found yet.")
            } else {
                AssistantResponse("Top ${best.size} performing paper(s):", subjectItems = best)
            }
        }

        // 6. Lowest Marks Subject
        if (containsAny(query, "lowest", "kam marks", "sab se kam", "minimum marks", "worst")) {
            lastTopic = "lowest"
            val lowest = allGradedSubjects.minByOrNull { it.subject.percentage }
            return if (lowest == null) {
                AssistantResponse("No graded subjects found yet.")
            } else {
                AssistantResponse("Subject with the lowest marks:", subjectItems = listOf(lowest))
            }
        }

        // 7. Highest Marks Subject / Average Marks
        if (containsAny(query, "average marks", "avg marks", "ausat marks", "average percentage")) {
            lastTopic = "average"
            if (allGradedSubjects.isEmpty()) return AssistantResponse("No graded subjects found yet.")
            val avgMarks = allGradedSubjects.map { it.subject.percentage }.average()
            return AssistantResponse("Your overall average marks across all graded subjects is ${GpaCalculator.formatPercentage(avgMarks)}.")
        }

        // 8. Specific Subject Lookup by Name
        val matchedSubject = allGradedSubjects.find { subInfo ->
            val name = subInfo.subject.name.lowercase()
            query.contains(name) || (name.length >= 3 && query.contains(name.take(4)))
        }
        if (matchedSubject != null && !containsAny(query, "semester", "cgpa", "gpa")) {
            lastTopic = "subject"
            val sub = matchedSubject.subject
            val text = "${sub.name} (${matchedSubject.semesterName}): Marks ${GpaCalculator.formatMarks(sub.totalMarks)} (${GpaCalculator.formatPercentage(sub.percentage)}), GPA ${GpaCalculator.formatGpa(sub.calculatedGpa, decimalPlaces)}, Grade ${sub.gradeLetter}, ${sub.creditHours.toInt()} CH."
            return AssistantResponse(text, subjectItems = listOf(matchedSubject))
        }

        // 9. Specific Semester Lookup
        val semNum = parseSemesterNumber(query)
        if (semNum != null) {
            val targetSem = semesters.find { it.semester.semesterNumber == semNum || it.semester.name.contains("$semNum", ignoreCase = true) }
            if (targetSem != null) {
                lastTopic = "semester $semNum"
                val gpaStr = GpaCalculator.formatGpa(targetSem.officialGpa ?: targetSem.provisionalGpa, decimalPlaces)
                val pctStr = GpaCalculator.formatPercentage(targetSem.percentage)
                val countNote = if (targetSem.semester.countInCgpa) "" else " (Excluded from CGPA)"
                val semSubjects = targetSem.subjects.map { sub ->
                    SubjectWithSemesterInfo(sub, targetSem.semester.name, targetSem.semester.semesterNumber)
                }
                return AssistantResponse(
                    text = "${targetSem.semester.name}: GPA $gpaStr ($pctStr)$countNote, ${GpaCalculator.formatMarks(targetSem.totalCreditHours)} credits, ${targetSem.subjects.size} subjects.",
                    subjectItems = semSubjects
                )
            }
        }

        // 10. Target CGPA / Required GPA calculation
        if (containsAny(query, "target", "required", "next semester", "chahiye", "3.5", "target cgpa", "bano", "bana")) {
            lastTopic = "target"
            val targetCgpa = parseTargetFromQuery(query) ?: goalConfig.targetCgpa
            val plannedCredits = goalConfig.plannedUpcomingCredits
            val req = GpaCalculator.calculateRequiredNextGpa(
                currentQualityPoints = overview.totalQualityPoints,
                currentCredits = overview.completedCreditHours,
                targetCgpa = targetCgpa,
                plannedCredits = plannedCredits
            )
            return if (req.isAchievable) {
                val reqGpaStr = GpaCalculator.formatGpa(req.requiredGpa, decimalPlaces)
                AssistantResponse("To reach a target CGPA of ${GpaCalculator.formatGpa(targetCgpa, decimalPlaces)}, you need a GPA of $reqGpaStr in your next ${GpaCalculator.formatMarks(plannedCredits)} credit hours.")
            } else {
                AssistantResponse("Target CGPA of ${GpaCalculator.formatGpa(targetCgpa, decimalPlaces)} is mathematically impossible in next ${GpaCalculator.formatMarks(plannedCredits)} credit hours (requires > 4.00 GPA).")
            }
        }

        // 11. CGPA & Overall Summary
        if (containsAny(query, "cgpa", "overall gpa", "current gpa", "my gpa")) {
            lastTopic = "cgpa"
            val cgpaStr = GpaCalculator.formatGpa(overview.currentCgpa, decimalPlaces)
            val pctStr = GpaCalculator.formatPercentage(overview.overallPercentage)
            return AssistantResponse("Your overall CGPA is $cgpaStr ($pctStr), based on ${overview.countedSemestersCount} counted semester(s) and ${GpaCalculator.formatMarks(overview.completedCreditHours)} completed credit hours.")
        }

        // 12. Credit Hours
        if (containsAny(query, "credit", "credits", "ch", "kitne credit")) {
            lastTopic = "credits"
            val totalCr = GpaCalculator.formatMarks(overview.totalCreditHours)
            val compCr = GpaCalculator.formatMarks(overview.completedCreditHours)
            return AssistantResponse("Completed Credits: $compCr (out of $totalCr total registered credit hours).")
        }

        // Fallback for unrecognized messages
        return AssistantResponse(
            text = "I couldn't understand that. Tap the (i) icon for examples.",
            suggestions = emptyList()
        )
    }

    private fun containsAny(text: String, vararg keywords: String): Boolean {
        return keywords.any { text.contains(it) }
    }

    private fun parseTargetFromQuery(text: String): Double? {
        val match = Regex("(\\d+\\.\\d+)").find(text)
        return match?.groupValues?.get(1)?.toDoubleOrNull()
    }

    private fun parseSemesterNumber(text: String): Int? {
        val matches = Regex("(?:semester|sem|s)\\s*(\\d+)").findAll(text).mapNotNull { it.groupValues[1].toIntOrNull() }.toList()
        if (matches.isNotEmpty()) return matches.last()

        if (text.contains("1st") || text.contains("pehla")) return 1
        if (text.contains("2nd") || text.contains("dusra") || text.contains("doosra")) return 2
        if (text.contains("3rd") || text.contains("teesra")) return 3
        if (text.contains("4th") || text.contains("chautha")) return 4
        if (text.contains("5th") || text.contains("pachwa")) return 5
        if (text.contains("6th") || text.contains("chatha")) return 6
        if (text.contains("7th") || text.contains("satwa")) return 7
        if (text.contains("8th") || text.contains("athwa")) return 8
        return null
    }
}
