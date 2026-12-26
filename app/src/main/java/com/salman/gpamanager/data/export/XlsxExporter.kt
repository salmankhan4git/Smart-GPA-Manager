package com.salman.gpamanager.data.export

import android.content.Context
import com.salman.gpamanager.domain.calculator.GpaCalculator
import com.salman.gpamanager.domain.model.AcademicOverview
import com.salman.gpamanager.domain.model.SemesterWithSubjects
import com.salman.gpamanager.domain.model.UserProfile
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Lightweight, dependency-free OOXML (.xlsx) workbook generator producing 5 formatted worksheets:
 * 1. Student Profile
 * 2. Semester Overview
 * 3. Subject Records
 * 4. CGPA Summary
 * 5. GPA Progress
 */
object XlsxExporter {

    private sealed interface CellValue {
        data class Text(val value: String, val style: Int = 0) : CellValue
        data class Number(val value: Double, val style: Int = 2) : CellValue
        data class Formula(val formula: String, val cachedValue: Double, val style: Int = 2) : CellValue
    }

    fun exportWorkbookToCache(
        context: Context,
        user: UserProfile,
        semesters: List<SemesterWithSubjects>,
        overview: AcademicOverview,
        targetSemesters: List<SemesterWithSubjects>? = null
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "SmartGPA_${user.rollNumber.ifBlank { "Student" }}_Records.xlsx")
        FileOutputStream(file).use { out ->
            writeWorkbook(out, user, semesters, overview, targetSemesters)
        }
        return file
    }

    fun writeWorkbook(
        outputStream: OutputStream,
        user: UserProfile,
        allSemesters: List<SemesterWithSubjects>,
        overview: AcademicOverview,
        targetSemesters: List<SemesterWithSubjects>? = null
    ) {
        val semesters = targetSemesters ?: allSemesters
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        // Sheet 1: Student Profile
        val profileRows = mutableListOf<List<CellValue>>()
        profileRows += listOf(CellValue.Text("Smart GPA Manager — Student Academic Profile", style = 1), CellValue.Text("", style = 1))
        profileRows += listOf(CellValue.Text("University Name", 3), CellValue.Text(user.universityName, 0))
        profileRows += listOf(CellValue.Text("Location", 3), CellValue.Text(user.location, 0))
        profileRows += listOf(CellValue.Text("Full Name", 3), CellValue.Text(user.fullName, 0))
        profileRows += listOf(CellValue.Text("Registration / Roll Number", 3), CellValue.Text(user.rollNumber, 0))
        profileRows += listOf(CellValue.Text("Father's Name", 3), CellValue.Text(user.fatherName, 0))
        profileRows += listOf(CellValue.Text("Department", 3), CellValue.Text(user.department, 0))
        profileRows += listOf(CellValue.Text("Session", 3), CellValue.Text(user.session, 0))
        profileRows += listOf(CellValue.Text("Degree Title", 3), CellValue.Text(user.degreeName, 0))
        profileRows += listOf(CellValue.Text("Gmail Address", 3), CellValue.Text(user.gmail, 0))
        profileRows += listOf(CellValue.Text("Export Date", 3), CellValue.Text(dateFormat.format(Date()), 0))
        profileRows += listOf(CellValue.Text("Overall CGPA", 3), CellValue.Number(overview.currentCgpa ?: 0.0, 4))
        profileRows += listOf(CellValue.Text("Latest Semester GPA", 3), CellValue.Number(overview.latestSemesterGpa ?: 0.0, 4))
        profileRows += listOf(CellValue.Text("Completed Semesters", 3), CellValue.Number(overview.totalCompletedSemesters.toDouble(), 5))
        profileRows += listOf(CellValue.Text("Total Subjects Graded", 3), CellValue.Number(overview.gradedSubjects.toDouble(), 5))
        profileRows += listOf(CellValue.Text("Completed Credit Hours", 3), CellValue.Number(overview.completedCreditHours, 2))

        // Sheet 2: Semester Overview
        val semRows = mutableListOf<List<CellValue>>()
        semRows += listOf(
            "Semester", "Start Date", "End Date", "Midterm Date", "Final Date",
            "Status", "Graded Subjects", "Total Credit Hours", "Semester GPA"
        ).map { CellValue.Text(it, 1) }

        semesters.forEach { summary ->
            val s = summary.semester
            val status = when {
                s.isArchived && summary.isCompleted -> "Archived (Completed)"
                summary.isCompleted -> "Completed"
                else -> "In Progress (${summary.gradedSubjectsCount}/${summary.subjects.size})"
            }
            semRows += listOf(
                CellValue.Text(s.name, 0),
                CellValue.Text(s.startDateMillis?.let { dateFormat.format(Date(it)) } ?: "-", 0),
                CellValue.Text(s.endDateMillis?.let { dateFormat.format(Date(it)) } ?: "-", 0),
                CellValue.Text(s.midtermDateMillis?.let { dateFormat.format(Date(it)) } ?: "-", 0),
                CellValue.Text(s.finalDateMillis?.let { dateFormat.format(Date(it)) } ?: "-", 0),
                CellValue.Text(status, 0),
                CellValue.Number(summary.gradedSubjectsCount.toDouble(), 5),
                CellValue.Number(summary.totalCreditHours, 2),
                CellValue.Number(summary.officialGpa ?: summary.provisionalGpa ?: 0.0, 4)
            )
        }

        // Sheet 3: Subject Records
        val subjectRows = mutableListOf<List<CellValue>>()
        subjectRows += listOf(
            "Semester", "Subject Name", "Credit Hours",
            "Entry Mode", "Sessional", "Midterm", "Final", "Total Marks", "Grade", "Subject GPA", "Quality Points"
        ).map { CellValue.Text(it, 1) }

        var subRowIndex = 2
        semesters.forEach { summary ->
            val semName = if (summary.semester.countInCgpa) summary.semester.name else "${summary.semester.name} (Not counted)"
            summary.subjects.forEach { sub ->
                val qp = if (sub.hasCompleteResult) sub.calculatedGpa * sub.creditHours else 0.0
                subjectRows += listOf(
                    CellValue.Text(semName, 0),
                    CellValue.Text(sub.name, 0),
                    CellValue.Number(sub.creditHours, 2),
                    CellValue.Text(sub.entryMode.name, 0),
                    if (sub.hasCompleteResult) CellValue.Number(sub.sessionalMarks ?: 0.0, 2) else CellValue.Text("-", 0),
                    if (sub.hasCompleteResult) CellValue.Number(sub.midtermMarks ?: 0.0, 2) else CellValue.Text("-", 0),
                    if (sub.hasCompleteResult) CellValue.Number(sub.finalMarks ?: 0.0, 2) else CellValue.Text("-", 0),
                    if (sub.hasCompleteResult) CellValue.Number(sub.totalMarks, 2) else CellValue.Text("-", 0),
                    CellValue.Text(if (sub.hasCompleteResult) sub.gradeLetter else "-", 0),
                    if (sub.hasCompleteResult) CellValue.Number(sub.calculatedGpa, 4) else CellValue.Text("-", 0),
                    CellValue.Formula("C$subRowIndex*J$subRowIndex", qp, 4)
                )
                subRowIndex++
            }
        }
        if (subRowIndex > 2) {
            subjectRows += listOf(
                CellValue.Text("TOTAL / CUMULATIVE", 3),
                CellValue.Text("", 3),
                CellValue.Formula("SUM(C2:C${subRowIndex - 1})", overview.totalCreditHours, 2),
                CellValue.Text("", 3),
                CellValue.Text("", 3),
                CellValue.Text("", 3),
                CellValue.Text("", 3),
                CellValue.Text("", 3),
                CellValue.Text("CGPA", 3),
                CellValue.Formula(
                    "IF(SUM(C2:C${subRowIndex - 1})>0,SUM(K2:K${subRowIndex - 1})/SUM(C2:C${subRowIndex - 1}),0)",
                    overview.currentCgpa ?: 0.0,
                    4
                ),
                CellValue.Formula("SUM(K2:K${subRowIndex - 1})", overview.totalQualityPoints, 4)
            )
        }

        // Sheet 4: CGPA Summary
        val cgpaRows = mutableListOf<List<CellValue>>()
        cgpaRows += listOf(
            "Semester", "Credit Hours", "Semester GPA", "Quality Points", "Cumulative CGPA"
        ).map { CellValue.Text(it, 1) }

        overview.semesterProgress.forEachIndexed { idx, pt ->
            val r = idx + 2
            cgpaRows += listOf(
                CellValue.Text(pt.semesterName, 0),
                CellValue.Number(pt.creditHours, 2),
                CellValue.Number(pt.semesterGpa, 4),
                CellValue.Formula("B$r*C$r", pt.semesterGpa * pt.creditHours, 4),
                CellValue.Number(pt.cumulativeCgpa, 4)
            )
        }

        // Sheet 5: GPA Progress & Highlights
        val progressRows = mutableListOf<List<CellValue>>()
        progressRows += listOf(
            "Metric", "Value", "Notes"
        ).map { CellValue.Text(it, 1) }
        progressRows += listOf(
            CellValue.Text("Current Overall CGPA", 3),
            CellValue.Number(overview.currentCgpa ?: 0.0, 4),
            CellValue.Text("Weighted across all completed credit hours", 0)
        )
        progressRows += listOf(
            CellValue.Text("Highest Semester GPA", 3),
            CellValue.Number(overview.highestSemesterGpa ?: 0.0, 4),
            CellValue.Text("Peak semester performance", 0)
        )
        progressRows += listOf(
            CellValue.Text("Lowest Semester GPA", 3),
            CellValue.Number(overview.lowestSemesterGpa ?: 0.0, 4),
            CellValue.Text("Lowest completed semester GPA", 0)
        )
        overview.bestSubjects.firstOrNull()?.let { best ->
            progressRows += listOf(
                CellValue.Text("Top Subject", 3),
                CellValue.Number(best.subject.calculatedGpa, 4),
                CellValue.Text("${best.subject.name} (${best.semesterName}) - ${GpaCalculator.formatMarks(best.subject.totalMarks)} marks", 0)
            )
        }
        overview.needsImprovementSubjects.firstOrNull()?.let { low ->
            progressRows += listOf(
                CellValue.Text("Needs Improvement Subject", 3),
                CellValue.Number(low.subject.calculatedGpa, 4),
                CellValue.Text("${low.subject.name} (${low.semesterName}) - ${GpaCalculator.formatMarks(low.subject.totalMarks)} marks", 0)
            )
        }

        val sheets = listOf(
            "Student Profile" to profileRows,
            "Semester Overview" to semRows,
            "Subject Records" to subjectRows,
            "CGPA Summary" to cgpaRows,
            "GPA Progress" to progressRows
        )

        ZipOutputStream(outputStream).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", contentTypesXml(sheets.size))
            writeZipEntry(zip, "_rels/.rels", rootRelsXml())
            writeZipEntry(zip, "xl/workbook.xml", workbookXml(sheets.map { it.first }))
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml(sheets.size))
            writeZipEntry(zip, "xl/styles.xml", stylesXml())
            sheets.forEachIndexed { index, (_, rows) ->
                writeZipEntry(zip, "xl/worksheets/sheet${index + 1}.xml", sheetXml(rows))
            }
        }
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun escapeXml(input: String): String = buildString(input.length) {
        for (ch in input) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    private fun colRef(colIndex: Int): String {
        var n = colIndex + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun sheetXml(rows: List<List<CellValue>>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        val maxCols = rows.maxOfOrNull { it.size } ?: 1
        append("<cols>")
        for (c in 1..maxCols) {
            val width = if (c == 1 || c == 3) 26 else 16
            append("""<col min="$c" max="$c" width="$width" customWidth="1"/>""")
        }
        append("</cols>")
        append("<sheetData>")
        rows.forEachIndexed { rIdx, row ->
            val rowNum = rIdx + 1
            append("""<row r="$rowNum">""")
            row.forEachIndexed { cIdx, cell ->
                val ref = "${colRef(cIdx)}$rowNum"
                when (cell) {
                    is CellValue.Text -> {
                        append("""<c r="$ref" s="${cell.style}" t="inlineStr"><is><t>${escapeXml(cell.value)}</t></is></c>""")
                    }
                    is CellValue.Number -> {
                        append("""<c r="$ref" s="${cell.style}"><v>${cell.value}</v></c>""")
                    }
                    is CellValue.Formula -> {
                        append("""<c r="$ref" s="${cell.style}"><f>${escapeXml(cell.formula)}</f><v>${cell.cachedValue}</v></c>""")
                    }
                }
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    private fun contentTypesXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..sheetCount) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("</Types>")
    }

    private fun rootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun workbookXml(sheetNames: List<String>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("<sheets>")
        sheetNames.forEachIndexed { idx, name ->
            append("""<sheet name="${escapeXml(name)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
        }
        append("</sheets></workbook>")
    }

    private fun workbookRelsXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("</Relationships>")
    }

    /**
     * Styles:
     * 0 = normal bordered text
     * 1 = navy header (#1E3A8A) bold white
     * 2 = decimal 0.00
     * 3 = bold label with soft tint
     * 4 = GPA 0.000
     * 5 = integer 0
     */
    private fun stylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<numFmts count="2">
  <numFmt numFmtId="164" formatCode="0.000"/>
  <numFmt numFmtId="165" formatCode="0"/>
</numFmts>
<fonts count="3">
  <font><sz val="11"/><color rgb="FF1F2937"/><name val="Calibri"/></font>
  <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
  <font><b/><sz val="11"/><color rgb="FF1E3A8A"/><name val="Calibri"/></font>
</fonts>
<fills count="4">
  <fill><patternFill patternType="none"/></fill>
  <fill><patternFill patternType="gray125"/></fill>
  <fill><patternFill patternType="solid"><fgColor rgb="FF1E3A8A"/></patternFill></fill>
  <fill><patternFill patternType="solid"><fgColor rgb="FFF1F5F9"/></patternFill></fill>
</fills>
<borders count="2">
  <border><left/><right/><top/><bottom/><diagonal/></border>
  <border>
    <left style="thin"><color rgb="FFCBD5E1"/></left>
    <right style="thin"><color rgb="FFCBD5E1"/></right>
    <top style="thin"><color rgb="FFCBD5E1"/></top>
    <bottom style="thin"><color rgb="FFCBD5E1"/></bottom>
    <diagonal/>
  </border>
</borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="6">
  <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1"/>
  <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
  <xf numFmtId="2" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1"/>
  <xf numFmtId="0" fontId="2" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
  <xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1"/>
  <xf numFmtId="165" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1"/>
</cellXfs>
</styleSheet>"""
}
