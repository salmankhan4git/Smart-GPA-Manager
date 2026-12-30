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
import kotlin.math.roundToInt

object DocxExporter {

    fun exportDocxToCache(
        context: Context,
        user: UserProfile,
        semesters: List<SemesterWithSubjects>,
        overview: AcademicOverview,
        decimalPlaces: Int,
        targetSemesters: List<SemesterWithSubjects>? = null
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val selected = targetSemesters ?: semesters
        val suffix = if (selected.size == 1) {
            selected.first().semester.name.replace(Regex("[^A-Za-z0-9_-]"), "_")
        } else {
            "Transcript"
        }
        val safeRoll = if (user.rollNumber.isNotBlank()) user.rollNumber else "Student"
        val file = File(dir, "SmartGPA_${safeRoll}_${suffix}.docx")
        FileOutputStream(file).use { out ->
            writeDocx(out, user, semesters, overview, decimalPlaces, targetSemesters)
        }
        return file
    }

    fun writeDocx(
        outputStream: OutputStream,
        user: UserProfile,
        allSemesters: List<SemesterWithSubjects>,
        overview: AcademicOverview,
        decimalPlaces: Int,
        targetSemesters: List<SemesterWithSubjects>? = null
    ) {
        val dateFormat = SimpleDateFormat("dd-MM-yyyy", Locale.US)
        val activeSemesters = (targetSemesters ?: allSemesters).sortedBy { it.semester.semesterNumber }
        val bands = PdfExporter.buildBands(activeSemesters)
        val isTwoColumn = activeSemesters.size >= 4

        val countedSemesters = activeSemesters.filter { it.semester.countInCgpa }
        val excludedSemesters = activeSemesters.filterNot { it.semester.countInCgpa }
        val gradedSubjects = countedSemesters.flatMap { sem -> sem.subjects.filter { it.hasCompleteResult } }
        val totalCredits = gradedSubjects.sumOf { it.creditHours }
        val totalGps = gradedSubjects.sumOf { it.calculatedGpa * it.creditHours }
        val totalObtained = gradedSubjects.sumOf { it.totalMarks }
        val totalMax = gradedSubjects.sumOf { it.maxTotalMarks }
        val countedOverview = GpaCalculator.buildAcademicOverview(countedSemesters)
        val cgpaStr = GpaCalculator.formatGpa(countedOverview.currentCgpa, decimalPlaces)
        val pctStr = GpaCalculator.formatPercentage(countedOverview.overallPercentage)

        fun esc(str: String?): String {
            if (str.isNullOrEmpty()) return ""
            return str.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;")
        }

        ZipOutputStream(outputStream).use { zip ->
            // [Content_Types].xml
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(
                """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                    <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                    <Default Extension="xml" ContentType="application/xml"/>
                    <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
                    <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
                    <Override PartName="/word/settings.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.settings+xml"/>
                </Types>
                """.trimIndent().toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            // _rels/.rels
            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(
                """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                    <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
                </Relationships>
                """.trimIndent().toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            // word/_rels/document.xml.rels
            zip.putNextEntry(ZipEntry("word/_rels/document.xml.rels"))
            zip.write(
                """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"/>
                """.trimIndent().toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            // word/styles.xml
            zip.putNextEntry(ZipEntry("word/styles.xml"))
            zip.write(
                """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                    <w:style w:type="paragraph" w:default="1" w:styleId="Normal">
                        <w:name w:val="Normal"/>
                        <w:rPr>
                            <w:rFonts w:ascii="Times New Roman" w:hAnsi="Times New Roman" w:cs="Times New Roman"/>
                            <w:sz w:val="18"/>
                            <w:color w:val="1A1A1A"/>
                        </w:rPr>
                    </w:style>
                </w:styles>
                """.trimIndent().toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            // word/settings.xml
            zip.putNextEntry(ZipEntry("word/settings.xml"))
            zip.write(
                """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <w:settings xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                    <w:background w:color="FBF8EC"/>
                    <w:displayBackgroundShape/>
                </w:settings>
                """.trimIndent().toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            // word/document.xml
            zip.putNextEntry(ZipEntry("word/document.xml"))
            val docXml = StringBuilder()
            docXml.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
            docXml.append("<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">\n")
            docXml.append("<w:body>\n")

            // University Name Header
            if (user.universityName.isNotBlank()) {
                docXml.append("<w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:after=\"60\"/></w:pPr><w:r><w:rPr><w:rFonts w:ascii=\"Old English Text MT\" w:hAnsi=\"Old English Text MT\"/><w:sz w:val=\"36\"/><w:color w:val=\"1A1A1A\"/><w:b/></w:rPr><w:t xml:space=\"preserve\">${esc(user.universityName)}</w:t></w:r></w:p>\n")
                docXml.append("<w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:after=\"120\"/></w:pPr><w:r><w:rPr><w:sz w:val=\"22\"/><w:color w:val=\"1A1A1A\"/><w:b/></w:rPr><w:t>Pakistan</w:t></w:r></w:p>\n")
            }

            // Document Title Block
            docXml.append("<w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:after=\"60\"/></w:pPr><w:r><w:rPr><w:sz w:val=\"28\"/><w:color w:val=\"1A1A1A\"/><w:b/></w:rPr><w:t>TRANSCRIPT</w:t></w:r></w:p>\n")
            docXml.append("<w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:after=\"200\"/></w:pPr><w:r><w:rPr><w:sz w:val=\"20\"/><w:color w:val=\"444444\"/><w:b/></w:rPr><w:t>OFFICIAL TRANSCRIPT OF RECORD</w:t></w:r></w:p>\n")

            // Student Metadata Table (2 Columns)
            docXml.append("<w:tbl><w:tblPr><w:tblW w:w=\"0\" w:type=\"auto\"/><w:tblBorders><w:top w:val=\"none\"/><w:left w:val=\"none\"/><w:bottom w:val=\"none\"/><w:right w:val=\"none\"/><w:insideH w:val=\"none\"/><w:insideV w:val=\"none\"/></w:tblBorders></w:tblPr>\n")
            docXml.append("<w:tr><w:tc><w:tcPr><w:tcW w:w=\"4500\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:spacing w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/><w:color w:val=\"333333\"/></w:rPr><w:t xml:space=\"preserve\">Name: </w:t></w:r><w:r><w:t xml:space=\"preserve\">${esc(user.fullName)}</w:t></w:r></w:p></w:tc>\n")
            docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"4500\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:spacing w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/><w:color w:val=\"333333\"/></w:rPr><w:t xml:space=\"preserve\">Father&apos;s Name: </w:t></w:r><w:r><w:t xml:space=\"preserve\">${esc(user.fatherName)}</w:t></w:r></w:p></w:tc></w:tr>\n")

            docXml.append("<w:tr><w:tc><w:tcPr><w:tcW w:w=\"4500\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:spacing w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/><w:color w:val=\"333333\"/></w:rPr><w:t xml:space=\"preserve\">Registration No: </w:t></w:r><w:r><w:t xml:space=\"preserve\">${esc(user.rollNumber)}</w:t></w:r></w:p></w:tc>\n")
            docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"4500\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:spacing w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/><w:color w:val=\"333333\"/></w:rPr><w:t xml:space=\"preserve\">Roll No: </w:t></w:r><w:r><w:t xml:space=\"preserve\">${esc(user.rollNumber)}</w:t></w:r></w:p></w:tc></w:tr>\n")

            docXml.append("<w:tr><w:tc><w:tcPr><w:tcW w:w=\"4500\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:spacing w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/><w:color w:val=\"333333\"/></w:rPr><w:t xml:space=\"preserve\">Program: </w:t></w:r><w:r><w:t xml:space=\"preserve\">${esc(user.degreeName)}</w:t></w:r></w:p></w:tc>\n")
            docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"4500\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:spacing w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/><w:color w:val=\"333333\"/></w:rPr><w:t xml:space=\"preserve\">Department: </w:t></w:r><w:r><w:t xml:space=\"preserve\">${esc(user.department)}</w:t></w:r></w:p></w:tc></w:tr>\n")

            docXml.append("<w:tr><w:tc><w:tcPr><w:tcW w:w=\"4500\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:spacing w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/><w:color w:val=\"333333\"/></w:rPr><w:t xml:space=\"preserve\">Session: </w:t></w:r><w:r><w:t xml:space=\"preserve\">${esc(user.session)}</w:t></w:r></w:p></w:tc>\n")
            docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"4500\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:spacing w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/><w:color w:val=\"333333\"/></w:rPr><w:t xml:space=\"preserve\">Status: </w:t></w:r><w:r><w:t>Completed</w:t></w:r></w:p></w:tc></w:tr>\n")

            docXml.append("<w:tr><w:tc><w:tcPr><w:tcW w:w=\"4500\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:spacing w:after=\"160\"/></w:pPr><w:r><w:rPr><w:b/><w:color w:val=\"333333\"/></w:rPr><w:t xml:space=\"preserve\">Date of Issue: </w:t></w:r><w:r><w:t>${dateFormat.format(Date())}</w:t></w:r></w:p></w:tc>\n")
            docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"4500\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:spacing w:after=\"160\"/></w:pPr></w:p></w:tc></w:tr>\n")
            docXml.append("</w:tbl>\n")

            // Course Records Table
            docXml.append("<w:p><w:pPr><w:spacing w:after=\"80\"/></w:pPr><w:r><w:rPr><w:i/><w:color w:val=\"555555\"/></w:rPr><w:t>The details of the courses taken are as follows:</w:t></w:r></w:p>\n")

            if (!isTwoColumn) {
                // 5 columns single block table
                docXml.append("<w:tbl><w:tblPr><w:tblBorders><w:top w:val=\"single\" w:sz=\"8\" w:space=\"0\" w:color=\"1A1A1A\"/><w:left w:val=\"single\" w:sz=\"8\" w:space=\"0\" w:color=\"1A1A1A\"/><w:bottom w:val=\"single\" w:sz=\"8\" w:space=\"0\" w:color=\"1A1A1A\"/><w:right w:val=\"single\" w:sz=\"8\" w:space=\"0\" w:color=\"1A1A1A\"/><w:insideH w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"D0D0D0\"/><w:insideV w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"1A1A1A\"/></w:tblBorders></w:tblPr>\n")
                // Header row
                docXml.append("<w:tr><w:tblHeader/><w:trPr><w:cantSplit/></w:trPr>")
                docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"5000\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:spacing w:before=\"40\" w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>Semester/Course Title</w:t></w:r></w:p></w:tc>")
                docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"1000\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"40\" w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>NG</w:t></w:r></w:p></w:tc>")
                docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"800\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"40\" w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>Cr.</w:t></w:r></w:p></w:tc>")
                docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"1200\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"40\" w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>GP</w:t></w:r></w:p></w:tc>")
                docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"1000\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"40\" w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>G</w:t></w:r></w:p></w:tc>")
                docXml.append("</w:tr>\n")

                for (band in bands) {
                    val summary = band.left?.semester ?: continue
                    val sem = summary.semester
                    // Semester sub-header row
                    docXml.append("<w:tr><w:trPr><w:cantSplit/></w:trPr><w:tc><w:tcPr><w:gridSpan w:val=\"5\"/></w:tcPr><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"60\" w:after=\"60\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>SEMESTER ${sem.semesterNumber}</w:t></w:r></w:p></w:tc></w:tr>\n")

                    for (sub in summary.subjects) {
                        val isGraded = sub.hasCompleteResult
                        val ngStr = if (isGraded) GpaCalculator.formatGpa(sub.calculatedGpa, decimalPlaces) else "-"
                        val crStr = "${sub.creditHours.toInt()}"
                        val gpVal = if (isGraded) sub.calculatedGpa * sub.creditHours else 0.0
                        val gpStr = if (isGraded) GpaCalculator.formatGpa(gpVal, decimalPlaces) else "-"
                        val gStr = if (isGraded) sub.gradeLetter else "-"

                        docXml.append("<w:tr><w:trPr><w:cantSplit/></w:trPr>")
                        docXml.append("<w:tc><w:p><w:pPr><w:spacing w:before=\"30\" w:after=\"30\"/></w:pPr><w:r><w:t>${esc(sub.name)}</w:t></w:r></w:p></w:tc>")
                        docXml.append("<w:tc><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"30\" w:after=\"30\"/></w:pPr><w:r><w:t>$ngStr</w:t></w:r></w:p></w:tc>")
                        docXml.append("<w:tc><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"30\" w:after=\"30\"/></w:pPr><w:r><w:t>$crStr</w:t></w:r></w:p></w:tc>")
                        docXml.append("<w:tc><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"30\" w:after=\"30\"/></w:pPr><w:r><w:t>$gpStr</w:t></w:r></w:p></w:tc>")
                        docXml.append("<w:tc><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"30\" w:after=\"30\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>$gStr</w:t></w:r></w:p></w:tc>")
                        docXml.append("</w:tr>\n")
                    }
                }
                docXml.append("</w:tbl>\n")
            } else {
                // 11 columns two-column table (Left 5 cols | Narrow divider col | Right 5 cols)
                docXml.append("<w:tbl><w:tblPr><w:tblBorders><w:top w:val=\"single\" w:sz=\"8\" w:space=\"0\" w:color=\"1A1A1A\"/><w:left w:val=\"single\" w:sz=\"8\" w:space=\"0\" w:color=\"1A1A1A\"/><w:bottom w:val=\"single\" w:sz=\"8\" w:space=\"0\" w:color=\"1A1A1A\"/><w:right w:val=\"single\" w:sz=\"8\" w:space=\"0\" w:color=\"1A1A1A\"/><w:insideH w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"D0D0D0\"/><w:insideV w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"1A1A1A\"/></w:tblBorders></w:tblPr>\n")

                // Header row
                docXml.append("<w:tr><w:tblHeader/><w:trPr><w:cantSplit/></w:trPr>")
                // Left 5
                docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"3000\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:spacing w:before=\"40\" w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>Semester/Course Title</w:t></w:r></w:p></w:tc>")
                docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"600\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"40\" w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>NG</w:t></w:r></w:p></w:tc>")
                docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"500\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"40\" w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>Cr.</w:t></w:r></w:p></w:tc>")
                docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"800\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"40\" w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>GP</w:t></w:r></w:p></w:tc>")
                docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"600\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"40\" w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>G</w:t></w:r></w:p></w:tc>")
                // Divider column
                docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"200\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:spacing w:before=\"40\" w:after=\"40\"/></w:pPr></w:p></w:tc>")
                // Right 5
                docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"3000\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:spacing w:before=\"40\" w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>Semester/Course Title</w:t></w:r></w:p></w:tc>")
                docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"600\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"40\" w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>NG</w:t></w:r></w:p></w:tc>")
                docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"500\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"40\" w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>Cr.</w:t></w:r></w:p></w:tc>")
                docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"800\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"40\" w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>GP</w:t></w:r></w:p></w:tc>")
                docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"600\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"40\" w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>G</w:t></w:r></w:p></w:tc>")
                docXml.append("</w:tr>\n")

                for (band in bands) {
                    val leftSummary = band.left?.semester
                    val rightSummary = band.right?.semester

                    // Semester sub-headers row
                    docXml.append("<w:tr><w:trPr><w:cantSplit/></w:trPr>")
                    // Left banner
                    if (leftSummary != null) {
                        docXml.append("<w:tc><w:tcPr><w:gridSpan w:val=\"5\"/></w:tcPr><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"60\" w:after=\"60\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>SEMESTER ${leftSummary.semester.semesterNumber}</w:t></w:r></w:p></w:tc>")
                    } else {
                        docXml.append("<w:tc><w:tcPr><w:gridSpan w:val=\"5\"/></w:tcPr><w:p/></w:tc>")
                    }
                    // Divider
                    docXml.append("<w:tc><w:p/></w:tc>")
                    // Right banner
                    if (rightSummary != null) {
                        docXml.append("<w:tc><w:tcPr><w:gridSpan w:val=\"5\"/></w:tcPr><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"60\" w:after=\"60\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>SEMESTER ${rightSummary.semester.semesterNumber}</w:t></w:r></w:p></w:tc>")
                    } else {
                        docXml.append("<w:tc><w:tcPr><w:gridSpan w:val=\"5\"/></w:tcPr><w:p/></w:tc>")
                    }
                    docXml.append("</w:tr>\n")

                    val maxRows = maxOf(leftSummary?.subjects?.size ?: 0, rightSummary?.subjects?.size ?: 0)
                    for (r in 0 until maxRows) {
                        val subLeft = leftSummary?.subjects?.getOrNull(r)
                        val subRight = rightSummary?.subjects?.getOrNull(r)

                        docXml.append("<w:tr><w:trPr><w:cantSplit/></w:trPr>")
                        // Left side cols
                        if (subLeft != null) {
                            val isGraded = subLeft.hasCompleteResult
                            val ngStr = if (isGraded) GpaCalculator.formatGpa(subLeft.calculatedGpa, decimalPlaces) else "-"
                            val crStr = "${subLeft.creditHours.toInt()}"
                            val gpVal = if (isGraded) subLeft.calculatedGpa * subLeft.creditHours else 0.0
                            val gpStr = if (isGraded) GpaCalculator.formatGpa(gpVal, decimalPlaces) else "-"
                            val gStr = if (isGraded) subLeft.gradeLetter else "-"
                            docXml.append("<w:tc><w:p><w:pPr><w:spacing w:before=\"30\" w:after=\"30\"/></w:pPr><w:r><w:t>${esc(subLeft.name)}</w:t></w:r></w:p></w:tc>")
                            docXml.append("<w:tc><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"30\" w:after=\"30\"/></w:pPr><w:r><w:t>$ngStr</w:t></w:r></w:p></w:tc>")
                            docXml.append("<w:tc><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"30\" w:after=\"30\"/></w:pPr><w:r><w:t>$crStr</w:t></w:r></w:p></w:tc>")
                            docXml.append("<w:tc><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"30\" w:after=\"30\"/></w:pPr><w:r><w:t>$gpStr</w:t></w:r></w:p></w:tc>")
                            docXml.append("<w:tc><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"30\" w:after=\"30\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>$gStr</w:t></w:r></w:p></w:tc>")
                        } else {
                            repeat(5) { docXml.append("<w:tc><w:p/></w:tc>") }
                        }
                        // Divider col
                        docXml.append("<w:tc><w:p/></w:tc>")
                        // Right side cols
                        if (subRight != null) {
                            val isGraded = subRight.hasCompleteResult
                            val ngStr = if (isGraded) GpaCalculator.formatGpa(subRight.calculatedGpa, decimalPlaces) else "-"
                            val crStr = "${subRight.creditHours.toInt()}"
                            val gpVal = if (isGraded) subRight.calculatedGpa * subRight.creditHours else 0.0
                            val gpStr = if (isGraded) GpaCalculator.formatGpa(gpVal, decimalPlaces) else "-"
                            val gStr = if (isGraded) subRight.gradeLetter else "-"
                            docXml.append("<w:tc><w:p><w:pPr><w:spacing w:before=\"30\" w:after=\"30\"/></w:pPr><w:r><w:t>${esc(subRight.name)}</w:t></w:r></w:p></w:tc>")
                            docXml.append("<w:tc><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"30\" w:after=\"30\"/></w:pPr><w:r><w:t>$ngStr</w:t></w:r></w:p></w:tc>")
                            docXml.append("<w:tc><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"30\" w:after=\"30\"/></w:pPr><w:r><w:t>$crStr</w:t></w:r></w:p></w:tc>")
                            docXml.append("<w:tc><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"30\" w:after=\"30\"/></w:pPr><w:r><w:t>$gpStr</w:t></w:r></w:p></w:tc>")
                            docXml.append("<w:tc><w:p><w:pPr><w:jc w:val=\"center\"/><w:spacing w:before=\"30\" w:after=\"30\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t>$gStr</w:t></w:r></w:p></w:tc>")
                        } else {
                            repeat(5) { docXml.append("<w:tc><w:p/></w:tc>") }
                        }
                        docXml.append("</w:tr>\n")
                    }
                }
                docXml.append("</w:tbl>\n")
            }

            // Summary Block
            docXml.append("<w:p><w:pPr><w:spacing w:before=\"240\" w:after=\"60\"/></w:pPr><w:r><w:rPr><w:b/><w:color w:val=\"333333\"/></w:rPr><w:t xml:space=\"preserve\">Credit Hours:        ${totalCredits.toInt()}</w:t></w:r></w:p>\n")
            docXml.append("<w:p><w:pPr><w:spacing w:after=\"60\"/></w:pPr><w:r><w:rPr><w:b/><w:color w:val=\"333333\"/></w:rPr><w:t xml:space=\"preserve\">Total GPs:           ${GpaCalculator.formatGpa(totalGps, decimalPlaces)}</w:t></w:r></w:p>\n")
            docXml.append("<w:p><w:pPr><w:spacing w:after=\"60\"/></w:pPr><w:r><w:rPr><w:b/><w:color w:val=\"333333\"/></w:rPr><w:t xml:space=\"preserve\">Total Credit Hours:  ${totalCredits.toInt()}</w:t></w:r></w:p>\n")
            docXml.append("<w:p><w:pPr><w:spacing w:after=\"60\"/></w:pPr><w:r><w:rPr><w:b/><w:color w:val=\"333333\"/></w:rPr><w:t xml:space=\"preserve\">CGPA:                $cgpaStr</w:t></w:r></w:p>\n")
            docXml.append("<w:p><w:pPr><w:spacing w:after=\"60\"/></w:pPr><w:r><w:rPr><w:b/><w:color w:val=\"333333\"/></w:rPr><w:t xml:space=\"preserve\">Marks Obtained / Total Marks: ${totalObtained.roundToInt()} / ${totalMax.roundToInt()}</w:t></w:r></w:p>\n")
            docXml.append("<w:p><w:pPr><w:spacing w:after=\"120\"/></w:pPr><w:r><w:rPr><w:b/><w:color w:val=\"333333\"/></w:rPr><w:t xml:space=\"preserve\">Percentage:          $pctStr</w:t></w:r></w:p>\n")

            if (excludedSemesters.isNotEmpty()) {
                val exclNames = excludedSemesters.joinToString(", ") { "* ${it.semester.name}" }
                docXml.append("<w:p><w:pPr><w:spacing w:after=\"120\"/></w:pPr><w:r><w:rPr><w:i/><w:color w:val=\"555555\"/></w:rPr><w:t>${esc(exclNames)} Not counted in CGPA</w:t></w:r></w:p>\n")
            }

            docXml.append("<w:p><w:pPr><w:spacing w:after=\"200\"/></w:pPr><w:r><w:rPr><w:i/><w:color w:val=\"555555\"/></w:rPr><w:t>Unofficial copy generated by Smart GPA Manager. Not an official university document.</w:t></w:r></w:p>\n")

            // Signatures row
            docXml.append("<w:tbl><w:tblPr><w:tblW w:w=\"0\" w:type=\"auto\"/><w:tblBorders><w:top w:val=\"none\"/><w:left w:val=\"none\"/><w:bottom w:val=\"none\"/><w:right w:val=\"none\"/><w:insideH w:val=\"none\"/><w:insideV w:val=\"none\"/></w:tblBorders></w:tblPr>\n")
            docXml.append("<w:tr><w:tc><w:tcPr><w:tcW w:w=\"4500\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:spacing w:before=\"100\" w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/><w:color w:val=\"333333\"/></w:rPr><w:t>Checked By</w:t></w:r></w:p></w:tc>\n")
            docXml.append("<w:tc><w:tcPr><w:tcW w:w=\"4500\" w:type=\"dxa\"/></w:tcPr><w:p><w:pPr><w:spacing w:before=\"100\" w:after=\"40\"/></w:pPr><w:r><w:rPr><w:b/><w:color w:val=\"333333\"/></w:rPr><w:t>Controller of Examinations</w:t></w:r></w:p></w:tc></w:tr>\n")
            docXml.append("</w:tbl>\n")

            docXml.append("</w:body>\n")
            docXml.append("</w:document>")

            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(docXml.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
    }
}
