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
        val rawClean = rawQuery.trim()
        if (rawClean.isBlank()) {
            return AssistantResponse("Please type a question about your academic performance.")
        }

        var normalized = normalizeText(rawClean)

        // Handle follow-up queries like "aur semester 2?" or "and sem 3?"
        if ((normalized.startsWith("aur") || normalized.startsWith("and") || normalized.startsWith("what about")) && lastTopic != null) {
            val stripped = normalized.removePrefix("aur").removePrefix("and").removePrefix("what about").trim()
            if (stripped.isNotBlank()) {
                normalized = "$lastTopic $stripped"
            }
        }

        val isUrdu = isRomanUrdu(rawClean)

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

        // Small-talk layer
        val smallTalkReply = checkSmallTalk(normalized, isUrdu)
        if (smallTalkReply != null) {
            return AssistantResponse(smallTalkReply)
        }

        // 1. Total Semesters Count (e.g., "total semester", "studied total semester", "how many semesters")
        if (containsMatch(normalized, "total semester") || containsMatch(normalized, "how many semester") || containsMatch(normalized, "kitne semester") || containsMatch(normalized, "count semester")) {
            lastTopic = "semesters"
            val text = if (isUrdu) {
                "Aap ke pas kul ${semesters.size} semester hain (${overview.totalCompletedSemesters} mukammal, ${overview.countedSemestersCount} CGPA mein shamil)."
            } else {
                "You have ${semesters.size} total semester(s) (${overview.totalCompletedSemesters} completed, ${overview.countedSemestersCount} counted in CGPA)."
            }
            return AssistantResponse(text)
        }

        // 2. List All Subjects (Grouped/All, max 30 per page + Show more)
        if (containsMatch(normalized, "list of all subject") || containsMatch(normalized, "all subject") || containsMatch(normalized, "list subject") || containsMatch(normalized, "tamam subject") || containsMatch(normalized, "sab subject")) {
            lastTopic = "subjects"
            if (allSubjects.isEmpty()) {
                return AssistantResponse(if (isUrdu) "Koyi subject shamil nahi hai." else "No subjects found in your records.")
            }
            val displayList = allSubjects.take(30)
            val hasMore = allSubjects.size > 30
            val text = if (isUrdu) {
                "Aap ke tamam ${allSubjects.size} subjects ki fehrist:" + (if (hasMore) " (Pehle 30 dikhaye ja rahe hain)" else "")
            } else {
                "List of all ${allSubjects.size} subject(s) across all semesters:" + (if (hasMore) " (Showing first 30)" else "")
            }
            val suggestions = if (hasMore) listOf("Show more subjects") else emptyList()
            return AssistantResponse(text, subjectItems = displayList, suggestions = suggestions)
        }

        // 3. List All Semesters
        if (containsMatch(normalized, "list of all semester") || containsMatch(normalized, "all semester") || containsMatch(normalized, "list semester") || containsMatch(normalized, "tamam semester") || containsMatch(normalized, "sab semester")) {
            lastTopic = "semesters"
            if (semesters.isEmpty()) {
                return AssistantResponse(if (isUrdu) "Koyi semester shamil nahi hai." else "No semesters added yet.")
            }
            val sb = StringBuilder(if (isUrdu) "Aap ke tamam semesters ki fehrist:\n" else "List of All Semesters:\n")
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

        // 4. Semester Comparison
        if (containsMatch(normalized, "compare") || containsMatch(normalized, "vs") || containsMatch(normalized, "muqabla") || containsMatch(normalized, "difference")) {
            val numbers = Regex("\\d+").findAll(normalized).mapNotNull { it.value.toIntOrNull() }.toList()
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
                    val winner = if (gpa1 > gpa2) sem1.semester.name else if (gpa2 > gpa1) sem2.semester.name else "Equal"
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

        // 5. Trend / Is GPA Improving?
        if (containsMatch(normalized, "improving") || containsMatch(normalized, "improvement") || containsMatch(normalized, "trend") || containsMatch(normalized, "behtar ho raha") || containsMatch(normalized, "gpa barh") || containsMatch(normalized, "progress")) {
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

        // 6. Failed Papers
        if (containsMatch(normalized, "fail") || containsMatch(normalized, "failed") || containsMatch(normalized, "nakam") || containsMatch(normalized, "zero gpa")) {
            lastTopic = "fail"
            val failed = allGradedSubjects.filter { it.subject.calculatedGpa == 0.0 || it.subject.percentage < 50.0 }
            return if (failed.isEmpty()) {
                AssistantResponse(if (isUrdu) "Zabardast! Aap ka koyi subject fail nahi hai." else "Great news! You have 0 failed subjects across all semesters.")
            } else {
                AssistantResponse(if (isUrdu) "Aap ke ${failed.size} fail subject(s) hain:" else "You have ${failed.size} failed paper(s):", subjectItems = failed)
            }
        }

        // 7. Best Papers / Top N
        if (containsMatch(normalized, "best") || containsMatch(normalized, "ache") || containsMatch(normalized, "achay") || containsMatch(normalized, "behtar") || containsMatch(normalized, "top") || containsMatch(normalized, "highest gpa")) {
            lastTopic = "best"
            val n = Regex("top\\s*(\\d+)").find(normalized)?.groupValues?.get(1)?.toIntOrNull() ?: 5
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

        // 8. Lowest Marks Subject
        if (containsMatch(normalized, "lowest") || containsMatch(normalized, "kam marks") || containsMatch(normalized, "sab se kam") || containsMatch(normalized, "minimum marks") || containsMatch(normalized, "worst")) {
            lastTopic = "lowest"
            val lowest = allGradedSubjects.minByOrNull { it.subject.percentage }
            return if (lowest == null) {
                AssistantResponse("No graded subjects found yet.")
            } else {
                AssistantResponse("Subject with the lowest marks:", subjectItems = listOf(lowest))
            }
        }

        // 9. Average Marks
        if (containsMatch(normalized, "average") || containsMatch(normalized, "avg") || containsMatch(normalized, "ausat")) {
            lastTopic = "average"
            if (allGradedSubjects.isEmpty()) return AssistantResponse("No graded subjects found yet.")
            val avgMarks = allGradedSubjects.map { it.subject.percentage }.average()
            return AssistantResponse("Your overall average marks across all graded subjects is ${GpaCalculator.formatPercentage(avgMarks)}.")
        }

        // 10. Specific Subject Lookup by Name
        val matchedSubject = allGradedSubjects.find { subInfo ->
            val name = normalizeText(subInfo.subject.name)
            name.isNotBlank() && (normalized.contains(name) || (name.length >= 3 && normalized.contains(name.take(4))))
        }
        if (matchedSubject != null && !containsMatch(normalized, "semester") && !containsMatch(normalized, "cgpa")) {
            lastTopic = "subject"
            val sub = matchedSubject.subject
            val text = "${sub.name} (${matchedSubject.semesterName}): Marks ${GpaCalculator.formatMarks(sub.totalMarks)} (${GpaCalculator.formatPercentage(sub.percentage)}), GPA ${GpaCalculator.formatGpa(sub.calculatedGpa, decimalPlaces)}, Grade ${sub.gradeLetter}, ${sub.creditHours.toInt()} CH."
            return AssistantResponse(text, subjectItems = listOf(matchedSubject))
        }

        // 11. Specific Semester Lookup
        val semNum = parseSemesterNumber(normalized)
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

        // 12. Target CGPA / Required GPA calculation
        if (containsMatch(normalized, "target") || containsMatch(normalized, "required") || containsMatch(normalized, "next semester") || containsMatch(normalized, "chahiye") || containsMatch(normalized, "target cgpa")) {
            lastTopic = "target"
            val targetCgpa = parseTargetFromQuery(normalized) ?: goalConfig.targetCgpa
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

        // 13. CGPA & Overall Summary
        if (containsMatch(normalized, "cgpa") || containsMatch(normalized, "overall gpa") || containsMatch(normalized, "current gpa") || containsMatch(normalized, "my gpa")) {
            lastTopic = "cgpa"
            val cgpaStr = GpaCalculator.formatGpa(overview.currentCgpa, decimalPlaces)
            val pctStr = GpaCalculator.formatPercentage(overview.overallPercentage)
            return AssistantResponse("Your overall CGPA is $cgpaStr ($pctStr), based on ${overview.countedSemestersCount} counted semester(s) and ${GpaCalculator.formatMarks(overview.completedCreditHours)} completed credit hours.")
        }

        // 14. Credit Hours
        if (containsMatch(normalized, "credit") || containsMatch(normalized, "credits") || containsMatch(normalized, "ch")) {
            lastTopic = "credits"
            val totalCr = GpaCalculator.formatMarks(overview.totalCreditHours)
            val compCr = GpaCalculator.formatMarks(overview.completedCreditHours)
            return AssistantResponse("Completed Credits: $compCr (out of $totalCr total registered credit hours).")
        }

        // Unrecognized query: suggest 3 closest intents in user's language
        val fallbackText = if (isUrdu) {
            "Mujhe yeh samajh nahi aaya. Kya aap yeh poochna chahte thay:"
        } else {
            "I'm not sure I got that. Did you mean:"
        }
        val suggestions = if (isUrdu) {
            listOf("Tamam semesters ki fehrist", "Kul kitne semester hain", "Sab se ache paper")
        } else {
            listOf("List of all semesters", "Total number of semesters", "Best performing papers")
        }

        return AssistantResponse(text = fallbackText, suggestions = suggestions)
    }

    private fun normalizeText(text: String): String {
        val clean = text.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        val words = clean.split(" ").filter { it.isNotBlank() }
        val mapped = words.map { word ->
            when (word) {
                "sem", "sems", "semesters", "semestrs", "term", "terms" -> "semester"
                "subjects", "papers", "paper", "courses", "course", "sub", "subs", "subjcts" -> "subject"
                "currentgpa", "overallgpa" -> "cgpa"
                "ch", "credit", "credits" -> "credit"
                "number", "numbers", "marks", "mark", "score" -> "marks"
                "percent", "pct" -> "percentage"
                "kitne", "kitnay", "kitni", "count" -> "total"
                "dikhao", "batao", "sunao", "show", "give" -> "list"
                else -> word
            }
        }
        return mapped.joinToString(" ")
    }

    private fun isRomanUrdu(text: String): Boolean {
        val lower = text.lowercase(Locale.US)
        val urduWords = listOf("kya", "hai", "hain", "ka", "ke", "ki", "ko", "mein", "me", "aaya", "kaise", "kitne", "kitnay", "batao", "dikhao", "sab", "tamam", "bohot", "shukriya", "shamil")
        return urduWords.any { lower.contains(it) }
    }

    private fun checkSmallTalk(text: String, isUrdu: Boolean): String? {
        if (containsMatch(text, "hello") || containsMatch(text, "hi") || containsMatch(text, "salam") || containsMatch(text, "hey")) {
            return if (isUrdu) "Walaikum Assalam! Main aap ka Academic Assistant hoon. Kese madad karoon?" else "Hello! I am your Academic Assistant. How can I help you today?"
        }
        if (containsMatch(text, "how are you") || containsMatch(text, "kya haal hai") || containsMatch(text, "kaise ho")) {
            return if (isUrdu) "Main bilkul theek hoon! Aap ka GPA kaisa chal raha hai?" else "I'm doing great! How is your academic preparation going?"
        }
        if (containsMatch(text, "who made you") || containsMatch(text, "who created you") || containsMatch(text, "what is your name") || containsMatch(text, "who are you")) {
            return "I am the Smart GPA Manager Academic Assistant, built to help you track and improve your grades!"
        }
        if (containsMatch(text, "thanks") || containsMatch(text, "thank you") || containsMatch(text, "shukriya")) {
            return if (isUrdu) "Aap ka buhut shukriya! Koi aur sawal ho toh zaroor poochen." else "You're welcome! Feel free to ask anything else about your grades."
        }
        return null
    }

    private fun containsMatch(text: String, keyword: String): Boolean {
        return text.contains(keyword) || levenshteinMatch(text, keyword)
    }

    private fun levenshteinMatch(text: String, target: String): Boolean {
        val words = text.split(" ")
        val targetWords = target.split(" ")
        for (tw in targetWords) {
            val matched = words.any { w ->
                if (tw.length in 4..6) levenshteinDistance(w, tw) <= 1
                else if (tw.length >= 7) levenshteinDistance(w, tw) <= 2
                else false
            }
            if (!matched) return false
        }
        return true
    }

    private fun levenshteinDistance(s1: String, s2: String): Int {
        val dp = IntArray(s2.length + 1) { it }
        for (i in 1..s1.length) {
            var lastValue = i - 1
            dp[0] = i
            for (j in 1..s2.length) {
                val newValue = if (s1[i - 1] == s2[j - 1]) lastValue else minOf(dp[j] + 1, dp[j - 1] + 1, lastValue + 1)
                lastValue = dp[j]
                dp[j] = newValue
            }
        }
        return dp[s2.length]
    }

    private fun parseTargetFromQuery(text: String): Double? {
        val match = Regex("(\\d+\\.\\d+)").find(text)
        return match?.groupValues?.get(1)?.toDoubleOrNull()
    }

    private fun parseSemesterNumber(text: String): Int? {
        val matches = Regex("(?:semester|sem|s)\\s*(\\d+)").findAll(text).mapNotNull { it.groupValues[1].toIntOrNull() }.toList()
        if (matches.isNotEmpty()) return matches.last()

        if (text.contains("1st") || text.contains("pehla") || text.contains("one")) return 1
        if (text.contains("2nd") || text.contains("dusra") || text.contains("doosra") || text.contains("two")) return 2
        if (text.contains("3rd") || text.contains("teesra") || text.contains("three")) return 3
        if (text.contains("4th") || text.contains("chautha") || text.contains("four")) return 4
        if (text.contains("5th") || text.contains("pachwa") || text.contains("five")) return 5
        if (text.contains("6th") || text.contains("chatha") || text.contains("six")) return 6
        if (text.contains("7th") || text.contains("satwa") || text.contains("seven")) return 7
        if (text.contains("8th") || text.contains("athwa") || text.contains("eight")) return 8
        return null
    }
}
