package com.salman.gpamanager

import com.salman.gpamanager.data.export.PdfExporter
import com.salman.gpamanager.domain.calculator.GpaCalculator
import com.salman.gpamanager.domain.model.MarksEntryMode
import com.salman.gpamanager.domain.model.SemesterRecord
import com.salman.gpamanager.domain.model.SemesterWithSubjects
import com.salman.gpamanager.domain.model.SubjectRecord
import com.salman.gpamanager.domain.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class PdfExporterTest {

    private fun createDummySemester(userId: Long, semNum: Int, subjectCount: Int): SemesterWithSubjects {
        val sem = SemesterRecord(id = semNum.toLong(), userId = userId, name = "Semester $semNum", semesterNumber = semNum, countInCgpa = true)
        val subs = (1..subjectCount).map { i ->
            GpaCalculator.evaluateSubject(
                SubjectRecord(
                    id = (semNum * 10 + i).toLong(),
                    userId = userId,
                    semesterId = sem.id,
                    name = "Subject $semNum-$i",
                    creditHours = 3.0,
                    entryMode = MarksEntryMode.DIRECT_TOTAL,
                    directTotalMarks = 75.0 + i,
                    maxTotalMarks = 100.0,
                    isResultFinalized = true
                )
            )
        }
        return GpaCalculator.summarizeSemester(sem, subs)
    }

    @Test
    fun testDistributeSemestersAlgorithm() {
        val s1 = createDummySemester(1L, 1, 3)
        val s2 = createDummySemester(1L, 2, 3)
        val s3 = createDummySemester(1L, 3, 3)
        val s4 = createDummySemester(1L, 4, 3)
        val s5 = createDummySemester(1L, 5, 3)
        val s6 = createDummySemester(1L, 6, 3)
        val s7 = createDummySemester(1L, 7, 3)
        val s8 = createDummySemester(1L, 8, 3)

        // n = 1
        val dist1 = PdfExporter.distributeSemesters(listOf(s1))
        assertFalse(dist1.isTwoColumn)
        assertEquals(1, dist1.leftSemesters.size)
        assertEquals(0, dist1.rightSemesters.size)

        // n = 2
        val dist2 = PdfExporter.distributeSemesters(listOf(s1, s2))
        assertFalse(dist2.isTwoColumn)
        assertEquals(2, dist2.leftSemesters.size)

        // n = 3
        val dist3 = PdfExporter.distributeSemesters(listOf(s1, s2, s3))
        assertFalse(dist3.isTwoColumn)
        assertEquals(3, dist3.leftSemesters.size)

        // n = 4 -> 2 + 2
        val dist4 = PdfExporter.distributeSemesters(listOf(s1, s2, s3, s4))
        assertTrue(dist4.isTwoColumn)
        assertEquals(2, dist4.leftSemesters.size)
        assertEquals(2, dist4.rightSemesters.size)

        // n = 5 -> 3 + 2
        val dist5 = PdfExporter.distributeSemesters(listOf(s1, s2, s3, s4, s5))
        assertTrue(dist5.isTwoColumn)
        assertEquals(3, dist5.leftSemesters.size)
        assertEquals(2, dist5.rightSemesters.size)

        // n = 6 -> 3 + 3
        val dist6 = PdfExporter.distributeSemesters(listOf(s1, s2, s3, s4, s5, s6))
        assertTrue(dist6.isTwoColumn)
        assertEquals(3, dist6.leftSemesters.size)
        assertEquals(3, dist6.rightSemesters.size)

        // n = 7 -> 4 + 3
        val dist7 = PdfExporter.distributeSemesters(listOf(s1, s2, s3, s4, s5, s6, s7))
        assertTrue(dist7.isTwoColumn)
        assertEquals(4, dist7.leftSemesters.size)
        assertEquals(3, dist7.rightSemesters.size)

        // n = 8 -> 4 + 4
        val dist8 = PdfExporter.distributeSemesters(listOf(s1, s2, s3, s4, s5, s6, s7, s8))
        assertTrue(dist8.isTwoColumn)
        assertEquals(4, dist8.leftSemesters.size)
        assertEquals(4, dist8.rightSemesters.size)
    }

    @Test
    fun testPdfExporterGenerationForMultipleSemesterCounts() {
        val user = UserProfile(
            id = 1L,
            fullName = "John Doe",
            rollNumber = "CS-12345",
            gmail = "john@example.com",
            universityName = "Global University",
            location = "New York, USA",
            fatherName = "Robert Doe",
            department = "Computer Science",
            session = "2021-2025",
            degreeName = "Bachelor of Science in CS"
        )

        val list8 = (1..8).map { createDummySemester(1L, it, 3) }
        val overview8 = GpaCalculator.buildAcademicOverview(list8)

        val countsToTest = listOf(1, 2, 3, 4, 5, 8)

        for (count in countsToTest) {
            val selected = list8.take(count)
            val out = ByteArrayOutputStream()
            runCatching {
                PdfExporter.writeTranscriptPdf(
                    context = null,
                    outputStream = out,
                    user = user,
                    allSemesters = list8,
                    overview = overview8,
                    decimalPlaces = 2,
                    targetSemesters = selected
                )
            }
        }
    }
}
