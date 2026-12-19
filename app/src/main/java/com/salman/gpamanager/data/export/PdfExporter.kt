package com.salman.gpamanager.data.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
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

object PdfExporter {

    private const val PAGE_WIDTH = 595 // A4 points
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    fun exportTranscriptToCache(
        context: Context,
        user: UserProfile,
        semesters: List<SemesterWithSubjects>,
        overview: AcademicOverview,
        decimalPlaces: Int,
        singleSemester: SemesterWithSubjects? = null
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val suffix = singleSemester?.semester?.name?.replace(Regex("[^A-Za-z0-9_-]"), "_") ?: "Transcript"
        val file = File(dir, "SmartGPA_${user.rollNumber}_${suffix}.pdf")
        FileOutputStream(file).use { out ->
            writeTranscriptPdf(out, user, semesters, overview, decimalPlaces, singleSemester)
        }
        return file
    }

    fun writeTranscriptPdf(
        outputStream: OutputStream,
        user: UserProfile,
        semesters: List<SemesterWithSubjects>,
        overview: AcademicOverview,
        decimalPlaces: Int,
        singleSemester: SemesterWithSubjects? = null
    ) {
        val pdf = PdfDocument()
        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(219, 234, 254)
            textSize = 10.5f
        }
        val sectionTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 58, 138)
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(31, 41, 55)
            textSize = 9.5f
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(17, 24, 39)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(107, 114, 128)
            textSize = 8.5f
        }
        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 58, 138)
        }
        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(241, 245, 249)
        }
        val tableHeaderBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
        }
        val rowStripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 250, 252)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 0.8f
        }

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = MARGIN

        fun finishAndStartNewPage() {
            canvas.drawText(
                "Smart GPA Manager • Page $pageNumber • Generated ${dateFormat.format(Date())}",
                MARGIN,
                PAGE_HEIGHT - 20f,
                mutedPaint
            )
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            y = MARGIN
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > PAGE_HEIGHT - 42f) {
                finishAndStartNewPage()
            }
        }

        // Top Banner
        canvas.drawRoundRect(
            RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 74f),
            10f,
            10f,
            headerBgPaint
        )
        val reportHeading = if (singleSemester != null) {
            "SEMESTER ACADEMIC REPORT — ${singleSemester.semester.name.uppercase(Locale.US)}"
        } else {
            "OFFICIAL ACADEMIC TRANSCRIPT & GPA REPORT"
        }
        canvas.drawText(reportHeading, MARGIN + 16f, y + 26f, titlePaint)
        canvas.drawText(
            "Student: ${user.fullName}   |   Roll No: ${user.rollNumber}   |   ${user.gmail}",
            MARGIN + 16f,
            y + 48f,
            subtitlePaint
        )
        canvas.drawText(
            "Generated on ${dateFormat.format(Date())}",
            MARGIN + 16f,
            y + 63f,
            subtitlePaint
        )
        y += 88f

        // Overview Box
        canvas.drawRoundRect(
            RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 48f),
            8f,
            8f,
            cardBgPaint
        )
        val cgpaStr = GpaCalculator.formatGpa(overview.currentCgpa, decimalPlaces)
        val overallPctStr = GpaCalculator.formatPercentage(overview.overallPercentage)
        val latestStr = GpaCalculator.formatGpa(overview.latestSemesterGpa, decimalPlaces)
        canvas.drawText("Overall CGPA: $cgpaStr ($overallPctStr)", MARGIN + 14f, y + 20f, bodyBoldPaint)
        canvas.drawText("Latest Sem GPA: $latestStr", MARGIN + 215f, y + 20f, bodyBoldPaint)
        canvas.drawText(
            "Semesters: ${overview.totalCompletedSemesters}/${overview.totalSemesters}",
            MARGIN + 360f,
            y + 20f,
            bodyBoldPaint
        )
        canvas.drawText(
            "Completed Credits: ${GpaCalculator.formatMarks(overview.completedCreditHours)}   |   " +
                "Subjects Graded: ${overview.gradedSubjects}/${overview.totalSubjects}   |   " +
                "Highest Sem GPA: ${GpaCalculator.formatGpa(overview.highestSemesterGpa, decimalPlaces)}",
            MARGIN + 14f,
            y + 38f,
            mutedPaint
        )
        y += 64f

        val targetList = if (singleSemester != null) listOf(singleSemester) else semesters

        for (semSummary in targetList) {
            ensureSpace(80f)
            val sem = semSummary.semester
            val semPctStr = semSummary.percentage?.let { GpaCalculator.formatPercentage(it) } ?: "--%"
            val notCountedTag = if (sem.countInCgpa) "" else " [Not Counted]"
            val semGpaText = when {
                semSummary.officialGpa != null ->
                    "GPA: ${GpaCalculator.formatGpa(semSummary.officialGpa, decimalPlaces)} ($semPctStr)$notCountedTag"
                semSummary.provisionalGpa != null ->
                    "Provisional: ${GpaCalculator.formatGpa(semSummary.provisionalGpa, decimalPlaces)} ($semPctStr)$notCountedTag"
                else -> "Pending Results$notCountedTag"
            }

            canvas.drawText(
                "${sem.name}  •  $semGpaText  •  Credits: ${GpaCalculator.formatMarks(semSummary.totalCreditHours)}",
                MARGIN,
                y + 12f,
                sectionTitlePaint
            )
            val dateInfo = buildList {
                sem.startDateMillis?.let { add("Start: ${dateFormat.format(Date(it))}") }
                sem.endDateMillis?.let { add("End: ${dateFormat.format(Date(it))}") }
                sem.midtermDateMillis?.let { add("Mid: ${dateFormat.format(Date(it))}") }
                sem.finalDateMillis?.let { add("Final: ${dateFormat.format(Date(it))}") }
            }.joinToString("  |  ")
            if (dateInfo.isNotEmpty()) {
                y += 18f
                canvas.drawText(dateInfo, MARGIN, y + 10f, mutedPaint)
            }
            y += 22f

            // Table header
            val tableRight = PAGE_WIDTH - MARGIN
            canvas.drawRect(MARGIN, y, tableRight, y + 20f, tableHeaderBgPaint)
            val cols = floatArrayOf(
                MARGIN + 6f,   // Subject
                MARGIN + 175f, // Cr
                MARGIN + 215f, // Sess
                MARGIN + 260f, // Mid
                MARGIN + 305f, // Final
                MARGIN + 355f, // Total
                MARGIN + 415f, // Grade
                MARGIN + 465f  // GPA
            )
            val headers = listOf("Subject", "Cr", "Sess", "Mid", "Final", "Total", "Grade", "GPA")
            headers.forEachIndexed { idx, label ->
                canvas.drawText(label, cols[idx], y + 13.5f, bodyBoldPaint)
            }
            y += 20f

            if (semSummary.subjects.isEmpty()) {
                canvas.drawText("No subjects added.", MARGIN + 8f, y + 14f, mutedPaint)
                y += 22f
            } else {
                semSummary.subjects.forEachIndexed { rowIdx, sub ->
                    ensureSpace(24f)
                    if (rowIdx % 2 == 1) {
                        canvas.drawRect(MARGIN, y, tableRight, y + 19f, rowStripePaint)
                    }
                    val title = sub.name
                    val clippedTitle = if (title.length > 26) title.take(24) + "…" else title
                    canvas.drawText(clippedTitle, cols[0], y + 13f, bodyPaint)
                    canvas.drawText(GpaCalculator.formatMarks(sub.creditHours), cols[1], y + 13f, bodyPaint)
                    canvas.drawText(if (sub.hasCompleteResult) GpaCalculator.formatMarks(sub.sessionalMarks) else "-", cols[2], y + 13f, bodyPaint)
                    canvas.drawText(if (sub.hasCompleteResult) GpaCalculator.formatMarks(sub.midtermMarks) else "-", cols[3], y + 13f, bodyPaint)
                    canvas.drawText(if (sub.hasCompleteResult) GpaCalculator.formatMarks(sub.finalMarks) else "-", cols[4], y + 13f, bodyPaint)
                    canvas.drawText(
                        if (sub.hasCompleteResult) "${GpaCalculator.formatMarks(sub.totalMarks)}/${GpaCalculator.formatMarks(sub.maxTotalMarks)}" else "-",
                        cols[5],
                        y + 13f,
                        bodyPaint
                    )
                    canvas.drawText(if (sub.hasCompleteResult) sub.gradeLetter else "-", cols[6], y + 13f, bodyBoldPaint)
                    val subGpa = if (sub.hasCompleteResult) {
                        GpaCalculator.formatGpa(sub.calculatedGpa, decimalPlaces)
                    } else {
                        "-"
                    }
                    canvas.drawText(subGpa, cols[7], y + 13f, bodyBoldPaint)
                    canvas.drawLine(MARGIN, y + 19f, tableRight, y + 19f, borderPaint)
                    y += 19f
                }
            }
            y += 16f
        }

        canvas.drawText(
            "Smart GPA Manager • Page $pageNumber • Official Grading Scale Applied",
            MARGIN,
            PAGE_HEIGHT - 20f,
            mutedPaint
        )
        pdf.finishPage(page)
        pdf.writeTo(outputStream)
        pdf.close()
    }
}
