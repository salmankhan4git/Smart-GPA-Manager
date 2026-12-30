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
import org.junit.Assert.assertNull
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
    fun testBuildBandsExactPairing() {
        val list8 = (1..8).map { createDummySemester(1L, it, 3) }

        // N = 1
        val bands1 = PdfExporter.buildBands(list8.take(1))
        assertEquals(1, bands1.size)
        assertEquals(1, bands1[0].left?.semester?.semester?.semesterNumber)
        assertNull(bands1[0].right)

        // N = 2 -> (1|2)
        val bands2 = PdfExporter.buildBands(list8.take(2))
        assertEquals(1, bands2.size)
        assertEquals(1, bands2[0].left?.semester?.semester?.semesterNumber)
        assertEquals(2, bands2[0].right?.semester?.semester?.semesterNumber)

        // N = 3 -> (1|3), (2|null)
        val bands3 = PdfExporter.buildBands(list8.take(3))
        assertEquals(2, bands3.size)
        assertEquals(1, bands3[0].left?.semester?.semester?.semesterNumber)
        assertEquals(3, bands3[0].right?.semester?.semester?.semesterNumber)
        assertEquals(2, bands3[1].left?.semester?.semester?.semesterNumber)
        assertNull(bands3[1].right)

        // N = 4 -> (1|3), (2|4)
        val bands4 = PdfExporter.buildBands(list8.take(4))
        assertEquals(2, bands4.size)
        assertEquals(1, bands4[0].left?.semester?.semester?.semesterNumber)
        assertEquals(3, bands4[0].right?.semester?.semester?.semesterNumber)
        assertEquals(2, bands4[1].left?.semester?.semester?.semesterNumber)
        assertEquals(4, bands4[1].right?.semester?.semester?.semesterNumber)

        // N = 5 -> (1|4), (2|5), (3|null)
        val bands5 = PdfExporter.buildBands(list8.take(5))
        assertEquals(3, bands5.size)
        assertEquals(1, bands5[0].left?.semester?.semester?.semesterNumber)
        assertEquals(4, bands5[0].right?.semester?.semester?.semesterNumber)
        assertEquals(2, bands5[1].left?.semester?.semester?.semesterNumber)
        assertEquals(5, bands5[1].right?.semester?.semester?.semesterNumber)
        assertEquals(3, bands5[2].left?.semester?.semester?.semesterNumber)
        assertNull(bands5[2].right)

        // N = 6 -> (1|4), (2|5), (3|6)
        val bands6 = PdfExporter.buildBands(list8.take(6))
        assertEquals(3, bands6.size)
        assertEquals(1, bands6[0].left?.semester?.semester?.semesterNumber)
        assertEquals(4, bands6[0].right?.semester?.semester?.semesterNumber)

        // N = 7 -> (1|5), (2|6), (3|7), (4|null)
        val bands7 = PdfExporter.buildBands(list8.take(7))
        assertEquals(4, bands7.size)
        assertEquals(1, bands7[0].left?.semester?.semester?.semesterNumber)
        assertEquals(5, bands7[0].right?.semester?.semester?.semesterNumber)
        assertNull(bands7[3].right)

        // N = 8 -> (1|5), (2|6), (3|7), (4|8)
        val bands8 = PdfExporter.buildBands(list8)
        assertEquals(4, bands8.size)
        assertEquals(1, bands8[0].left?.semester?.semester?.semesterNumber)
        assertEquals(5, bands8[0].right?.semester?.semester?.semesterNumber)
        assertEquals(4, bands8[3].left?.semester?.semester?.semesterNumber)
        assertEquals(8, bands8[3].right?.semester?.semester?.semesterNumber)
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
