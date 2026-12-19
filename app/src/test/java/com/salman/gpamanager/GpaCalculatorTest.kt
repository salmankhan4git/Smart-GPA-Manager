package com.salman.gpamanager

import com.salman.gpamanager.data.export.XlsxExporter
import com.salman.gpamanager.data.repository.AcademicBackupPayload
import com.salman.gpamanager.data.repository.SemesterBackupEntry
import com.salman.gpamanager.data.security.PasswordHasher
import com.salman.gpamanager.domain.calculator.GpaCalculator
import com.salman.gpamanager.domain.model.GpaGoalConfig
import com.salman.gpamanager.domain.model.HypotheticalSubject
import com.salman.gpamanager.domain.model.MarksEntryMode
import com.salman.gpamanager.domain.model.SemesterRecord
import com.salman.gpamanager.domain.model.SubjectRecord
import com.salman.gpamanager.domain.model.UserProfile
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class GpaCalculatorTest {

    @Test
    fun officialExcelGpaConversionMatchesEveryThreshold() {
        val expected = mapOf(
            100.0 to 4.0,
            85.0 to 4.0,
            84.0 to 3.9,
            83.0 to 3.8,
            82.0 to 3.7,
            81.0 to 3.6,
            80.0 to 3.5,
            79.0 to 3.4,
            78.0 to 3.33,
            77.0 to 3.2,
            76.0 to 3.17,
            75.0 to 3.08,
            74.0 to 3.0,
            73.0 to 2.92,
            72.0 to 2.83,
            71.0 to 2.75,
            70.0 to 2.67,
            69.0 to 2.58,
            68.0 to 2.5,
            67.0 to 2.42,
            66.0 to 2.33,
            65.0 to 2.25,
            64.0 to 2.217,
            63.0 to 2.08,
            62.0 to 2.0,
            61.0 to 1.92,
            60.0 to 1.83,
            59.0 to 1.75,
            58.0 to 1.67,
            57.0 to 1.58,
            56.0 to 1.5,
            55.0 to 1.42,
            54.0 to 1.33,
            53.0 to 1.25,
            52.0 to 1.17,
            51.0 to 1.08,
            50.0 to 1.0,
            49.0 to 0.0,
            0.0 to 0.0
        )

        expected.forEach { (marks, gpa) ->
            assertEquals("Mismatch for marks=$marks", gpa, GpaCalculator.calculateSubjectGpa(marks), 0.0001)
        }
    }

    @Test
    fun componentAndDirectModesNeverDoubleCount() {
        val componentSub = GpaCalculator.evaluateSubject(
            SubjectRecord(
                userId = 1L,
                semesterId = 1L,
                name = "Algorithms",
                creditHours = 3.0,
                entryMode = MarksEntryMode.COMPONENT_BASED,
                sessionalMarks = 20.0,
                midtermMarks = 22.0,
                finalMarks = 43.0,
                directTotalMarks = 99.0 // must be ignored in COMPONENT_BASED mode
            )
        )
        assertEquals(85.0, componentSub.totalMarks, 0.001)
        assertEquals(4.0, componentSub.calculatedGpa, 0.001)

        val directSub = GpaCalculator.evaluateSubject(
            SubjectRecord(
                userId = 1L,
                semesterId = 1L,
                name = "Operating Systems",
                creditHours = 4.0,
                entryMode = MarksEntryMode.DIRECT_TOTAL,
                sessionalMarks = 20.0,
                midtermMarks = 20.0,
                finalMarks = 40.0,
                directTotalMarks = 64.0 // must use direct total only
            )
        )
        assertEquals(64.0, directSub.totalMarks, 0.001)
        assertEquals(2.217, directSub.calculatedGpa, 0.0001)
    }

    @Test
    fun semesterGpaAndOverallCgpaUseCreditWeightingNotAverage() {
        val sem1 = SemesterRecord(id = 1L, userId = 1L, name = "Semester 1", semesterNumber = 1)
        val sem1Subjects = listOf(
            SubjectRecord(
                userId = 1L, semesterId = 1L, name = "Math", creditHours = 4.0,
                entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = 85.0
            ), // GPA 4.0 * 4 = 16.0
            SubjectRecord(
                userId = 1L, semesterId = 1L, name = "Lab", creditHours = 1.0,
                entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = 50.0
            )  // GPA 1.0 * 1 = 1.0
        )
        val sem2 = SemesterRecord(id = 2L, userId = 1L, name = "Semester 2", semesterNumber = 2)
        val sem2Subjects = listOf(
            SubjectRecord(
                userId = 1L, semesterId = 2L, name = "Physics", creditHours = 3.0,
                entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = 74.0
            ) // GPA 3.0 * 3 = 9.0
        )

        val summary1 = GpaCalculator.summarizeSemester(sem1, sem1Subjects)
        val summary2 = GpaCalculator.summarizeSemester(sem2, sem2Subjects)
        assertEquals(17.0 / 5.0, summary1.officialGpa!!, 0.0001)
        assertEquals(3.0, summary2.officialGpa!!, 0.0001)

        val overview = GpaCalculator.buildAcademicOverview(listOf(summary1, summary2))
        // Weighted CGPA = (16 + 1 + 9) / (4 + 1 + 3) = 26 / 8 = 3.25
        // Note: Simple average of (3.4 + 3.0)/2 would wrongly be 3.20
        assertEquals(3.25, overview.currentCgpa!!, 0.0001)
    }

    @Test
    fun incompleteSemesterDoesNotProduceMisleadingFinalGpa() {
        val sem = SemesterRecord(id = 1L, userId = 1L, name = "Semester 3", semesterNumber = 3)
        val subjects = listOf(
            SubjectRecord(
                userId = 1L, semesterId = 1L, name = "Databases", creditHours = 3.0,
                entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = 85.0, isResultFinalized = true
            ),
            SubjectRecord(
                userId = 1L, semesterId = 1L, name = "Networks", creditHours = 3.0,
                entryMode = MarksEntryMode.COMPONENT_BASED, sessionalMarks = 20.0, midtermMarks = null, finalMarks = null
            )
        )
        val summary = GpaCalculator.summarizeSemester(sem, subjects)
        assertFalse(summary.isCompleted)
        assertNull(summary.officialGpa)
        assertNotNull(summary.provisionalGpa)
        assertEquals(4.0, summary.provisionalGpa!!, 0.0001)

        val overview = GpaCalculator.buildAcademicOverview(listOf(summary))
        assertEquals(0, overview.totalCompletedSemesters)
        assertNull(overview.currentCgpa)
    }

    @Test
    fun whatIfAndRequiredGpaCalculationsAreAccurate() {
        val req = GpaCalculator.calculateRequiredNextGpa(
            currentQualityPoints = 90.0, // 30 cr * 3.00
            currentCredits = 30.0,
            targetCgpa = 3.20,
            plannedCredits = 15.0
        )
        // Needed total = 3.20 * 45 = 144 -> needed in 15 cr = 54 / 15 = 3.60
        assertTrue(req.isAchievable)
        assertEquals(3.60, req.requiredGpa, 0.0001)

        val whatIf = GpaCalculator.calculateHypotheticalScenario(
            currentQualityPoints = 90.0,
            currentCredits = 30.0,
            hypotheticalSubjects = listOf(
                HypotheticalSubject("1", "AI", 3.0, 85.0),
                HypotheticalSubject("2", "Cloud", 3.0, 85.0)
            )
        )
        // (90 + 24) / 36 = 114 / 36 = 3.1666...
        assertEquals(4.0, whatIf.estimatedSemesterGpa, 0.0001)
        assertEquals(114.0 / 36.0, whatIf.estimatedNewCgpa, 0.0001)
    }

    @Test
    fun xlsxExporterCreatesFiveValidWorksheets() {
        val user = UserProfile(id = 1L, fullName = "Salman Khan", rollNumber = "CS-101", gmail = "salman@gmail.com")
        val sem = SemesterRecord(id = 1L, userId = 1L, name = "Semester 1", semesterNumber = 1)
        val sub = SubjectRecord(
            id = 1L, userId = 1L, semesterId = 1L, name = "Programming",
            creditHours = 3.0, entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = 85.0
        )
        val summary = GpaCalculator.summarizeSemester(sem, listOf(sub))
        val overview = GpaCalculator.buildAcademicOverview(listOf(summary))

        val baos = ByteArrayOutputStream()
        XlsxExporter.writeWorkbook(baos, user, listOf(summary), overview)

        val entries = mutableSetOf<String>()
        ZipInputStream(ByteArrayInputStream(baos.toByteArray())).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries.add(entry.name)
                entry = zis.nextEntry
            }
        }
        assertTrue(entries.contains("xl/workbook.xml"))
        assertTrue(entries.contains("xl/worksheets/sheet1.xml"))
        assertTrue(entries.contains("xl/worksheets/sheet2.xml"))
        assertTrue(entries.contains("xl/worksheets/sheet3.xml"))
        assertTrue(entries.contains("xl/worksheets/sheet4.xml"))
        assertTrue(entries.contains("xl/worksheets/sheet5.xml"))
    }

    @Test
    fun passwordHasherVerifiesValidAndRejectsInvalidPasswords() {
        val salt = PasswordHasher.generateSalt()
        val hash = PasswordHasher.hashPassword("Secret123!", salt)
        assertTrue(PasswordHasher.verifyPassword("Secret123!", salt, hash))
        assertFalse(PasswordHasher.verifyPassword("WrongPass", salt, hash))
    }

    @Test
    fun backupJsonRoundTripPreservesAcademicRecords() {
        val user = UserProfile(id = 1L, fullName = "Salman", rollNumber = "2024-CS-01", gmail = "salman@gmail.com")
        val sem = SemesterRecord(id = 2L, userId = 1L, name = "Semester 1", semesterNumber = 1)
        val sub = GpaCalculator.evaluateSubject(
            SubjectRecord(
                id = 3L, userId = 1L, semesterId = 2L, name = "Calculus", creditHours = 3.0,
                entryMode = MarksEntryMode.COMPONENT_BASED, sessionalMarks = 20.0, midtermMarks = 20.0, finalMarks = 38.0
            )
        )
        val payload = AcademicBackupPayload(
            userProfile = user,
            semesters = listOf(SemesterBackupEntry(sem, listOf(sub))),
            goalConfig = GpaGoalConfig(userId = 1L, targetCgpa = 3.7)
        )
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val encoded = json.encodeToString(payload)
        val decoded = json.decodeFromString<AcademicBackupPayload>(encoded)

        assertEquals("Salman", decoded.userProfile.fullName)
        assertEquals(1, decoded.semesters.size)
        assertEquals(78.0, decoded.semesters.first().subjects.first().totalMarks, 0.001)
        assertEquals(3.33, decoded.semesters.first().subjects.first().calculatedGpa, 0.001)
        assertEquals(3.7, decoded.goalConfig!!.targetCgpa, 0.001)
    }

    @Test
    fun ungradedSubjectsDoNotCountAsZero() {
        val sem = SemesterRecord(id = 1L, userId = 1L, name = "Semester 1", semesterNumber = 1)
        val subUngraded = SubjectRecord(
            id = 1L, userId = 1L, semesterId = 1L, name = "Subject 1", creditHours = 3.0,
            entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = null
        )
        val evaluated = GpaCalculator.evaluateSubject(subUngraded)
        assertFalse(evaluated.hasCompleteResult)
        assertEquals("-", evaluated.gradeLetter)
        assertEquals(0.0, evaluated.calculatedGpa, 0.0001)

        val summary = GpaCalculator.summarizeSemester(sem, listOf(evaluated))
        assertNull(summary.officialGpa)
        assertNull(summary.provisionalGpa)

        val overview = GpaCalculator.buildAcademicOverview(listOf(summary))
        assertNull(overview.currentCgpa)
    }

    @Test
    fun notCountedSemesterIsExcludedFromCgpaAndOverview() {
        val sem1 = SemesterRecord(id = 1L, userId = 1L, name = "Semester 1", semesterNumber = 1, countInCgpa = true)
        val sub1 = SubjectRecord(
            id = 1L, userId = 1L, semesterId = 1L, name = "Math", creditHours = 3.0,
            entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = 85.0
        ) // GPA 4.0

        val sem2 = SemesterRecord(id = 2L, userId = 1L, name = "Future Semester", semesterNumber = 2, countInCgpa = false)
        val sub2 = SubjectRecord(
            id = 2L, userId = 1L, semesterId = 2L, name = "Physics", creditHours = 3.0,
            entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = 50.0
        ) // GPA 1.0 (should be excluded from CGPA)

        val summary1 = GpaCalculator.summarizeSemester(sem1, listOf(sub1))
        val summary2 = GpaCalculator.summarizeSemester(sem2, listOf(sub2))

        val overview = GpaCalculator.buildAcademicOverview(listOf(summary1, summary2))

        assertEquals(1, overview.countedSemestersCount)
        assertEquals(2, overview.totalSemesters)
        assertEquals(4.0, overview.currentCgpa!!, 0.0001)
        assertEquals(3.0, overview.completedCreditHours, 0.0001)
    }
}
