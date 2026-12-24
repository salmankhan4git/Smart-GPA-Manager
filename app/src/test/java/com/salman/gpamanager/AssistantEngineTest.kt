package com.salman.gpamanager

import com.salman.gpamanager.domain.assistant.AssistantEngine
import com.salman.gpamanager.domain.calculator.GpaCalculator
import com.salman.gpamanager.domain.model.GpaGoalConfig
import com.salman.gpamanager.domain.model.MarksEntryMode
import com.salman.gpamanager.domain.model.SemesterRecord
import com.salman.gpamanager.domain.model.SubjectRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantEngineTest {

    private val sem1 = SemesterRecord(id = 1L, userId = 1L, name = "Semester 1", semesterNumber = 1, countInCgpa = true)
    private val sem2 = SemesterRecord(id = 2L, userId = 1L, name = "Semester 2", semesterNumber = 2, countInCgpa = true)

    private val subPass = GpaCalculator.evaluateSubject(
        SubjectRecord(id = 1L, userId = 1L, semesterId = 1L, name = "Algorithms", creditHours = 3.0, entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = 85.0)
    )
    private val subFail = GpaCalculator.evaluateSubject(
        SubjectRecord(id = 2L, userId = 1L, semesterId = 1L, name = "Chemistry", creditHours = 3.0, entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = 40.0)
    )
    private val subLow = GpaCalculator.evaluateSubject(
        SubjectRecord(id = 3L, userId = 1L, semesterId = 1L, name = "Physics", creditHours = 3.0, entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = 55.0)
    )

    private val subSem2 = GpaCalculator.evaluateSubject(
        SubjectRecord(id = 4L, userId = 1L, semesterId = 2L, name = "Databases", creditHours = 3.0, entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = 90.0)
    )

    private val summary1 = GpaCalculator.summarizeSemester(sem1, listOf(subPass, subFail, subLow))
    private val summary2 = GpaCalculator.summarizeSemester(sem2, listOf(subSem2))
    private val allSummaries = listOf(summary1, summary2)
    private val overview = GpaCalculator.buildAcademicOverview(allSummaries)
    private val goal = GpaGoalConfig(userId = 1L, targetCgpa = 3.5, plannedUpcomingCredits = 15.0)

    @Test
    fun failedSubjectsReturnsFailedList() {
        val res = AssistantEngine.processQuery("mere konse paper fail hain?", allSummaries, overview, goal)
        assertEquals(1, res.subjectItems.size)
        assertEquals("Chemistry", res.subjectItems.first().subject.name)
    }

    @Test
    fun bestSubjectsReturnsTopList() {
        val res = AssistantEngine.processQuery("sab se ache paper", allSummaries, overview, goal)
        assertTrue(res.subjectItems.isNotEmpty())
        assertEquals("Databases", res.subjectItems.first().subject.name)
    }

    @Test
    fun lowestMarksReturnsLowestSubject() {
        val res = AssistantEngine.processQuery("sab se kam marks wala subject", allSummaries, overview, goal)
        assertEquals(1, res.subjectItems.size)
        assertEquals("Chemistry", res.subjectItems.first().subject.name)
    }

    @Test
    fun semesterGpaReturnsSemesterDetails() {
        val res = AssistantEngine.processQuery("semester 1 ka gpa kitna hai?", allSummaries, overview, goal)
        assertTrue(res.text.contains("Semester 1"))
        assertEquals(3, res.subjectItems.size)
    }

    @Test
    fun targetGpaCalculationComputesRequiredGpa() {
        val res = AssistantEngine.processQuery("3.5 CGPA ke liye kitna GPA chahiye?", allSummaries, overview, goal)
        assertTrue(res.text.contains("3.50") || res.text.contains("target") || res.text.contains("impossible"))
    }

    @Test
    fun listOfAllSemestersReturnsFormattedList() {
        val res = AssistantEngine.processQuery("list of all semesters", allSummaries, overview, goal)
        assertTrue(res.text.contains("Semester 1"))
        assertTrue(res.text.contains("Semester 2"))
    }

    @Test
    fun compareTwoSemestersComputesComparison() {
        val res = AssistantEngine.processQuery("compare semester 1 and 2", allSummaries, overview, goal)
        assertTrue(res.text.contains("Comparison: Semester 1 vs Semester 2"))
        assertTrue(res.text.contains("Semester 2 performed better"))
    }

    @Test
    fun subjectLookupByNameReturnsSubjectInfo() {
        val res = AssistantEngine.processQuery("Algorithms ke kitne marks hain?", allSummaries, overview, goal)
        assertEquals(1, res.subjectItems.size)
        assertEquals("Algorithms", res.subjectItems.first().subject.name)
    }

    @Test
    fun topNSubjectsReturnsLimitedList() {
        val res = AssistantEngine.processQuery("top 2 subjects", allSummaries, overview, goal)
        assertEquals(2, res.subjectItems.size)
    }

    @Test
    fun averageMarksReturnsOverallAverage() {
        val res = AssistantEngine.processQuery("what is my average marks?", allSummaries, overview, goal)
        assertTrue(res.text.contains("average marks"))
    }

    @Test
    fun followUpQuestionUsesPreviousContext() {
        AssistantEngine.processQuery("semester 1 ka gpa?", allSummaries, overview, goal)
        val res = AssistantEngine.processQuery("aur semester 2?", allSummaries, overview, goal)
        assertTrue(res.text.contains("Semester 2"))
    }
}
