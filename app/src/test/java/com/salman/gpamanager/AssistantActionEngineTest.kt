package com.salman.gpamanager

import com.salman.gpamanager.domain.assistant.ActionOpType
import com.salman.gpamanager.domain.assistant.AssistantCommand
import com.salman.gpamanager.domain.assistant.CommandParser
import com.salman.gpamanager.domain.assistant.CommandPlanner
import com.salman.gpamanager.domain.assistant.FileImportParser
import com.salman.gpamanager.domain.assistant.UndoManager
import com.salman.gpamanager.domain.assistant.UndoToken
import com.salman.gpamanager.domain.calculator.GpaCalculator
import com.salman.gpamanager.domain.model.MarksEntryMode
import com.salman.gpamanager.domain.model.SemesterRecord
import com.salman.gpamanager.domain.model.SubjectRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AssistantActionEngineTest {

    private val userId = 100L
    private val sem1 = SemesterRecord(id = 1L, userId = userId, name = "Semester 1", semesterNumber = 1, countInCgpa = true)
    private val sem2 = SemesterRecord(id = 2L, userId = userId, name = "Semester 2", semesterNumber = 2, countInCgpa = true)

    private val sub1 = GpaCalculator.evaluateSubject(
        SubjectRecord(id = 10L, userId = userId, semesterId = 1L, name = "Math", creditHours = 3.0, entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = 85.0)
    )
    private val sub2 = GpaCalculator.evaluateSubject(
        SubjectRecord(id = 11L, userId = userId, semesterId = 1L, name = "Physics", creditHours = 3.0, entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = 70.0)
    )
    private val sub3 = GpaCalculator.evaluateSubject(
        SubjectRecord(id = 12L, userId = userId, semesterId = 2L, name = "Chemistry", creditHours = 4.0, entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = 60.0)
    )

    private val summary1 = GpaCalculator.summarizeSemester(sem1, listOf(sub1, sub2))
    private val summary2 = GpaCalculator.summarizeSemester(sem2, listOf(sub3))
    private val semesters = listOf(summary1, summary2)

    @Before
    fun setUp() {
        UndoManager.clear()
    }

    @Test
    fun testCommandParserExampleSentences() {
        val cmds1 = CommandParser.parse("add semester 3")
        assertTrue(cmds1.first() is AssistantCommand.AddSemester)
        assertEquals(3, (cmds1.first() as AssistantCommand.AddSemester).semesterNumber)

        val cmds2 = CommandParser.parse("naya semester banao")
        assertTrue(cmds2.first() is AssistantCommand.AddSemester)

        val cmds3 = CommandParser.parse("Semester 2 mein Math add karo CH 3 marks 85")
        assertTrue(cmds3.first() is AssistantCommand.AddSubject)
        val addCmd = cmds3.first() as AssistantCommand.AddSubject
        assertEquals(2, addCmd.targetSemesterNumber)
        assertEquals("Math", addCmd.subjectName)
        assertEquals(3.0, addCmd.creditHours!!, 0.01)
        assertEquals(85.0, addCmd.directTotalMarks!!, 0.01)

        val cmds4 = CommandParser.parse("update Math marks to 90")
        assertTrue(cmds4.first() is AssistantCommand.SetSubjectMarks)
        assertEquals("Math", (cmds4.first() as AssistantCommand.SetSubjectMarks).subjectName)
        assertEquals(90.0, (cmds4.first() as AssistantCommand.SetSubjectMarks).totalMarks!!, 0.01)

        val cmds5 = CommandParser.parse("Physics ka CH 4 karo")
        assertTrue(cmds5.first() is AssistantCommand.UpdateSubjectCreditHours)
        assertEquals("Physics", (cmds5.first() as AssistantCommand.UpdateSubjectCreditHours).subjectName)
        assertEquals(4.0, (cmds5.first() as AssistantCommand.UpdateSubjectCreditHours).creditHours, 0.01)

        val cmds6 = CommandParser.parse("rename Physics to Applied Physics")
        assertTrue(cmds6.first() is AssistantCommand.RenameSubject)
        assertEquals("Physics", (cmds6.first() as AssistantCommand.RenameSubject).subjectName)
        assertEquals("Applied Physics", (cmds6.first() as AssistantCommand.RenameSubject).newSubjectName)

        val cmds7 = CommandParser.parse("delete Chemistry")
        assertTrue(cmds7.first() is AssistantCommand.DeleteSubject)
        assertEquals("Chemistry", (cmds7.first() as AssistantCommand.DeleteSubject).subjectName)

        val cmds8 = CommandParser.parse("clear marks of Math")
        assertTrue(cmds8.first() is AssistantCommand.ClearSubjectMarks)

        val cmds9 = CommandParser.parse("delete all subjects of semester 2")
        assertTrue(cmds9.first() is AssistantCommand.DeleteAllSubjectsInSemester)

        val cmds10 = CommandParser.parse("exclude semester 3 from CGPA")
        assertTrue(cmds10.first() is AssistantCommand.SetSemesterCountInCgpa)
        assertFalse((cmds10.first() as AssistantCommand.SetSemesterCountInCgpa).countInCgpa)
    }

    @Test
    fun testPlanningAddSemester() {
        val cmds = listOf(AssistantCommand.AddSemester(semesterNumber = 3))
        val plan = CommandPlanner.plan(cmds, semesters, userId)
        assertEquals(1, plan.ops.size)
        assertEquals(ActionOpType.ADD, plan.ops.first().type)
        assertEquals("Semester 3", plan.ops.first().semesterToInsert?.name)
    }

    @Test
    fun testPlanningRenameSemester() {
        val cmds = listOf(AssistantCommand.RenameSemester(targetSemesterNumber = 1, newName = "Fall 2024"))
        val plan = CommandPlanner.plan(cmds, semesters, userId)
        assertEquals(1, plan.ops.size)
        assertEquals(ActionOpType.UPDATE, plan.ops.first().type)
        assertEquals("Fall 2024", plan.ops.first().semesterToUpdate?.name)
    }

    @Test
    fun testPlanningDeleteSemester() {
        val cmds = listOf(AssistantCommand.DeleteSemester(targetSemesterNumber = 1))
        val plan = CommandPlanner.plan(cmds, semesters, userId)
        assertEquals(1, plan.ops.size)
        assertEquals(ActionOpType.DELETE, plan.ops.first().type)
        assertTrue(plan.requiresExtraConfirmation)
    }

    @Test
    fun testPlanningSetSemesterCountInCgpa() {
        val cmds = listOf(AssistantCommand.SetSemesterCountInCgpa(targetSemesterNumber = 1, countInCgpa = false))
        val plan = CommandPlanner.plan(cmds, semesters, userId)
        assertEquals(1, plan.ops.size)
        assertFalse(plan.ops.first().semesterToUpdate!!.countInCgpa)
    }

    @Test
    fun testPlanningAddSubject() {
        val cmds = listOf(AssistantCommand.AddSubject(targetSemesterNumber = 1, subjectName = "Calculus", creditHours = 3.0, directTotalMarks = 80.0))
        val plan = CommandPlanner.plan(cmds, semesters, userId)
        assertEquals(1, plan.ops.size)
        val op = plan.ops.first()
        assertEquals(ActionOpType.ADD, op.type)
        assertEquals("Calculus", op.subjectToInsert?.name)
        assertEquals(3.0, op.subjectToInsert?.creditHours!!, 0.01)
        assertEquals(80.0, op.subjectToInsert?.directTotalMarks!!, 0.01)
    }

    @Test
    fun testPlanningUpdateMarksAndCH() {
        val cmds = listOf(AssistantCommand.SetSubjectMarks(subjectName = "Math", totalMarks = 95.0))
        val plan = CommandPlanner.plan(cmds, semesters, userId)
        assertEquals(1, plan.ops.size)
        assertEquals(95.0, plan.ops.first().subjectToUpdate?.directTotalMarks!!, 0.01)
    }

    @Test
    fun testPlanningMoveSubject() {
        val cmds = listOf(AssistantCommand.MoveSubject(subjectName = "Math", toSemesterNumber = 2))
        val plan = CommandPlanner.plan(cmds, semesters, userId)
        assertEquals(1, plan.ops.size)
        assertEquals(2L, plan.ops.first().subjectToUpdate?.semesterId)
    }

    @Test
    fun testBulkAddColonFormat() {
        val cmds = CommandParser.parse("Semester 2: Math 3 CH 85, Physics 3 CH 70, English 2 CH 78")
        assertEquals(1, cmds.size)
        assertTrue(cmds.first() is AssistantCommand.BulkAdd)
        val bulk = cmds.first() as AssistantCommand.BulkAdd
        assertEquals(3, bulk.items.size)

        val plan = CommandPlanner.plan(cmds, semesters, userId)
        assertEquals(3, plan.ops.size)
    }

    @Test
    fun testAmbiguityHandling() {
        val dupSem1 = SemesterRecord(id = 1L, userId = userId, name = "Semester 1", semesterNumber = 1)
        val dupSem2 = SemesterRecord(id = 2L, userId = userId, name = "Semester 2", semesterNumber = 2)
        val dupSub1 = SubjectRecord(id = 21L, userId = userId, semesterId = 1L, name = "English", creditHours = 3.0)
        val dupSub2 = SubjectRecord(id = 22L, userId = userId, semesterId = 2L, name = "English", creditHours = 3.0)

        val dupSemesters = listOf(
            GpaCalculator.summarizeSemester(dupSem1, listOf(dupSub1)),
            GpaCalculator.summarizeSemester(dupSem2, listOf(dupSub2))
        )

        val cmds = listOf(AssistantCommand.SetSubjectMarks(subjectName = "English", totalMarks = 90.0))
        val plan = CommandPlanner.plan(cmds, dupSemesters, userId)

        assertEquals(0, plan.ops.size)
        assertEquals(2, plan.ambiguityCandidates.size)
        assertNotNull(plan.ambiguityQuestion)
    }

    @Test
    fun testValidationInvalidValues() {
        val cmdsInvalidMarks = listOf(AssistantCommand.AddSubject(targetSemesterNumber = 1, subjectName = "Bio", creditHours = 3.0, directTotalMarks = 150.0))
        val plan1 = CommandPlanner.plan(cmdsInvalidMarks, semesters, userId)
        assertEquals(0, plan1.ops.size)
        assertTrue(plan1.skippedLines.isNotEmpty())

        val cmdsInvalidCH = listOf(AssistantCommand.AddSubject(targetSemesterNumber = 1, subjectName = "Bio", creditHours = 0.0, directTotalMarks = 80.0))
        val plan2 = CommandPlanner.plan(cmdsInvalidCH, semesters, userId)
        assertEquals(0, plan2.ops.size)
        assertTrue(plan2.skippedLines.isNotEmpty())
    }

    @Test
    fun testDuplicateSkipInSameSemester() {
        val cmds = listOf(AssistantCommand.AddSubject(targetSemesterNumber = 1, subjectName = "Math", creditHours = 3.0, directTotalMarks = 85.0))
        val plan = CommandPlanner.plan(cmds, semesters, userId)
        assertEquals(0, plan.ops.size)
        assertTrue(plan.skippedLines.any { it.contains("Skipped duplicate") })
    }

    @Test
    fun testUndoManager() {
        val token = UndoToken(id = "t1", description = "Add Math", userId = userId, originalSemesters = listOf(sem1), originalSubjects = listOf(sub1))
        UndoManager.pushToken(token)

        val popped = UndoManager.popToken(userId)
        assertNotNull(popped)
        assertEquals("t1", popped?.id)

        UndoManager.clear()
        assertNull(UndoManager.popToken(userId))
    }

    @Test
    fun testCsvParsingWithAndWithoutHeader() {
        val csvHeader = """
            Semester, Subject, CH, Marks
            Semester 1, Programming, 3, 85
            Semester 1, Algorithms, 3, 90
        """.trimIndent()

        val resHeader = FileImportParser.parseCsvOrText(csvHeader)
        assertEquals(2, resHeader.rows.size)
        assertEquals("Programming", resHeader.rows[0].subjectName)
        assertEquals(85.0, resHeader.rows[0].marks!!, 0.01)

        val csvSemicolon = """
            Semester 1; Calculus; 4; 78
            Semester 2; Physics; 3; 82
        """.trimIndent()

        val resSemi = FileImportParser.parseCsvOrText(csvSemicolon)
        assertEquals(2, resSemi.rows.size)
        assertEquals("Calculus", resSemi.rows[0].subjectName)
        assertEquals(4.0, resSemi.rows[0].creditHours!!, 0.01)
    }

    @Test
    fun testFileImportOverLimits() {
        val bigText = (1..600).joinToString("\n") { "Semester 1, Sub $it, 3, 80" }
        val res = FileImportParser.parseCsvOrText(bigText)
        assertNotNull(res.error)
        assertTrue(res.error!!.contains("500 rows limit"))
    }

    @Test
    fun testGpaDirectCalculationAfterAction() {
        val newSub = GpaCalculator.evaluateSubject(
            SubjectRecord(id = 15L, userId = userId, semesterId = 1L, name = "Data Structures", creditHours = 3.0, entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = 85.0)
        )
        val updatedSubjects = listOf(sub1, sub2, newSub)
        val updatedSummary = GpaCalculator.summarizeSemester(sem1, updatedSubjects)
        val updatedOverview = GpaCalculator.buildAcademicOverview(listOf(updatedSummary))

        val directOverview = GpaCalculator.buildAcademicOverview(listOf(GpaCalculator.summarizeSemester(sem1, updatedSubjects)))

        assertEquals(directOverview.currentCgpa, updatedOverview.currentCgpa)
        assertEquals(directOverview.completedCreditHours, updatedOverview.completedCreditHours, 0.01)
    }

    @Test
    fun testFlexibleAddSubjectSentences() {
        val testSentences = listOf(
            "add subject maths marks 88 into semester 3",
            "add maths 88 in sem 3",
            "semester 3 mein maths add karo marks 88",
            "maths ke 88 marks semester 3 mein jodo",
            "put Maths 3 CH 88 to semester 3"
        )

        for (sentence in testSentences) {
            val cmds = CommandParser.parse(sentence)
            assertTrue("Failed for sentence: '$sentence'", cmds.isNotEmpty())
            val cmd = cmds.first()
            assertTrue("Expected AddSubject for '$sentence'", cmd is AssistantCommand.AddSubject)
            val addCmd = cmd as AssistantCommand.AddSubject
            assertEquals("Maths", addCmd.subjectName)
            assertEquals(3, addCmd.targetSemesterNumber)
            assertEquals(88.0, addCmd.directTotalMarks!!, 0.01)
        }
    }

    @Test
    fun testNormalAnswersContainNoSuggestionChips() {
        val overview = GpaCalculator.buildAcademicOverview(semesters)
        val goal = com.salman.gpamanager.domain.model.GpaGoalConfig(userId = userId, targetCgpa = 3.5)

        val res1 = com.salman.gpamanager.domain.assistant.AssistantEngine.processQuery("What is my CGPA?", semesters, overview, goal)
        assertTrue(res1.suggestions.isEmpty())

        val res2 = com.salman.gpamanager.domain.assistant.AssistantEngine.processQuery("mere konse paper fail hain?", semesters, overview, goal)
        assertTrue(res2.suggestions.isEmpty())

        val res3 = com.salman.gpamanager.domain.assistant.AssistantEngine.processQuery("sab se ache paper", semesters, overview, goal)
        assertTrue(res3.suggestions.isEmpty())

        val res4 = com.salman.gpamanager.domain.assistant.AssistantEngine.processQuery("list of all semesters", semesters, overview, goal)
        assertTrue(res4.suggestions.isEmpty())

        val res5 = com.salman.gpamanager.domain.assistant.AssistantEngine.processQuery("unrecognized random query 123", semesters, overview, goal)
        assertTrue(res5.suggestions.isEmpty())
        assertEquals("I couldn't understand that. Tap the (i) icon for examples.", res5.text)
    }
}
