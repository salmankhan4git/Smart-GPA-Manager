package com.salman.gpamanager.data.export

import android.content.Context
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.res.ResourcesCompat
import com.salman.gpamanager.R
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
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

data class SemesterDistribution(
    val isTwoColumn: Boolean,
    val leftSemesters: List<SemesterWithSubjects>,
    val rightSemesters: List<SemesterWithSubjects>
)

object PdfExporter {

    private const val PAGE_WIDTH = 595 // A4 width pt
    private const val PAGE_HEIGHT = 842 // A4 height pt
    private const val MARGIN = 30f

    fun distributeSemesters(semesters: List<SemesterWithSubjects>): SemesterDistribution {
        val n = semesters.size
        if (n <= 3) {
            return SemesterDistribution(
                isTwoColumn = false,
                leftSemesters = semesters,
                rightSemesters = emptyList()
            )
        }
        val leftCount = ceil(n / 2.0).toInt()
        return SemesterDistribution(
            isTwoColumn = true,
            leftSemesters = semesters.take(leftCount),
            rightSemesters = semesters.drop(leftCount)
        )
    }

    fun exportTranscriptToCache(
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
        val file = File(dir, "SmartGPA_${user.rollNumber.ifBlank { "Student" }}_${suffix}.pdf")
        FileOutputStream(file).use { out ->
            writeTranscriptPdf(context, out, user, semesters, overview, decimalPlaces, targetSemesters)
        }
        return file
    }

    fun writeTranscriptPdf(
        context: Context?,
        outputStream: OutputStream,
        user: UserProfile,
        allSemesters: List<SemesterWithSubjects>,
        overview: AcademicOverview,
        decimalPlaces: Int,
        targetSemesters: List<SemesterWithSubjects>? = null
    ) {
        val pdf = PdfDocument()
        val dateFormat = SimpleDateFormat("dd MMMM, yyyy", Locale.US)

        val activeSemesters = (targetSemesters ?: allSemesters).sortedBy { it.semester.semesterNumber }

        // UnifrakturCook font for University Name
        val blackletterTypeface = if (context != null) {
            runCatching { ResourcesCompat.getFont(context, R.font.unifrakturcook_bold) }.getOrNull()
                ?: runCatching { Typeface.create(Typeface.SERIF, Typeface.BOLD) }.getOrNull()
                ?: Typeface.DEFAULT
        } else {
            runCatching { Typeface.create(Typeface.SERIF, Typeface.BOLD) }.getOrNull() ?: Typeface.DEFAULT
        }

        val serifBold = runCatching { Typeface.create(Typeface.SERIF, Typeface.BOLD) }.getOrNull() ?: Typeface.DEFAULT
        val serifNormal = runCatching { Typeface.create(Typeface.SERIF, Typeface.NORMAL) }.getOrNull() ?: Typeface.DEFAULT
        val sansBold = runCatching { Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }.getOrNull() ?: Typeface.DEFAULT
        val sansNormal = runCatching { Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL) }.getOrNull() ?: Typeface.DEFAULT

        val creamBgPaint = Paint().apply {
            color = 0xFFFBF8EC.toInt() // Warm cream #FBF8EC
        }

        val univNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1F2A5A.toInt() // Dark navy #1F2A5A
            textSize = 33f
            typeface = blackletterTypeface
        }

        val locationPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1E293B.toInt()
            textSize = 15f
            typeface = serifBold
        }

        val transcriptTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0F172A.toInt()
            textSize = 16f
            typeface = sansBold
        }

        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF334155.toInt()
            textSize = 10.5f
            typeface = serifBold
        }

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF64748B.toInt() // Grey #64748B
            textSize = 9.5f
            typeface = sansBold
        }

        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0F172A.toInt() // Dark #0F172A
            textSize = 9.5f
            typeface = sansNormal
        }

        val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0F172A.toInt()
            textSize = 9.5f
            typeface = sansBold
        }

        val tableSemHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0F172A.toInt()
            textSize = 10f
            typeface = sansBold
        }

        val tableBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1E293B.toInt()
            textSize = 9f
            typeface = sansNormal
        }

        val tableBodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0F172A.toInt()
            textSize = 9f
            typeface = sansBold
        }

        val boxBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF334155.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 1.1f
        }

        val lightBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
        }

        val italicPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF64748B.toInt()
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
        }

        // Left & right vertical blue gradient bands (~26pt wide, #C9DCF0 to transparent)
        val leftBandShader = LinearGradient(0f, 0f, 26f, 0f, 0xFFC9DCF0.toInt(), 0x00C9DCF0.toInt(), Shader.TileMode.CLAMP)
        val leftBandPaint = Paint().apply { shader = leftBandShader }

        val rightBandShader = LinearGradient(PAGE_WIDTH.toFloat() - 26f, 0f, PAGE_WIDTH.toFloat(), 0f, 0x00C9DCF0.toInt(), 0xFFC9DCF0.toInt(), Shader.TileMode.CLAMP)
        val rightBandPaint = Paint().apply { shader = rightBandShader }

        var pageNum = 1
        var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas

        fun drawPageBackground(c: android.graphics.Canvas) {
            c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), creamBgPaint)
            c.drawRect(0f, 0f, 26f, PAGE_HEIGHT.toFloat(), leftBandPaint)
            c.drawRect(PAGE_WIDTH - 26f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), rightBandPaint)
        }

        drawPageBackground(canvas)

        var y = 42f

        // A) University Name (Centered)
        if (user.universityName.isNotBlank()) {
            val uName = user.universityName
            val uWidth = univNamePaint.measureText(uName)
            canvas.drawText(uName, (PAGE_WIDTH - uWidth) / 2f, y, univNamePaint)
            y += 20f
        }

        // Location
        if (user.location.isNotBlank()) {
            val loc = user.location
            val locW = locationPaint.measureText(loc)
            canvas.drawText(loc, (PAGE_WIDTH - locW) / 2f, y, locationPaint)
            y += 18f
        }

        // Thin Double Horizontal Rule
        y += 4f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, boxBorderPaint)
        canvas.drawLine(MARGIN, y + 2f, PAGE_WIDTH - MARGIN, y + 2f, boxBorderPaint)
        y += 18f

        // Sub-Header Title
        val tTitle = "TRANSCRIPT"
        canvas.drawText(tTitle, (PAGE_WIDTH - transcriptTitlePaint.measureText(tTitle)) / 2f, y, transcriptTitlePaint)

        if (user.session.isNotBlank()) {
            y += 15f
            val sessText = "Enrollment Session: ${user.session}"
            canvas.drawText(sessText, (PAGE_WIDTH - subHeaderPaint.measureText(sessText)) / 2f, y, subHeaderPaint)
        }

        if (user.degreeName.isNotBlank()) {
            y += 15f
            val degText = user.degreeName
            canvas.drawText(degText, (PAGE_WIDTH - subHeaderPaint.measureText(degText)) / 2f, y, subHeaderPaint)
        }

        // Student Info Block (Two Columns)
        y += 22f
        val leftX = MARGIN + 4f
        val rightX = 310f

        fun drawField(c: android.graphics.Canvas, label: String, value: String, x: Float, yPos: Float) {
            c.drawText(label, x, yPos, labelPaint)
            val labelW = labelPaint.measureText(label)
            c.drawText(value, x + labelW + 4f, yPos, valPaint)
        }

        drawField(canvas, "Name:", user.fullName, leftX, y)
        drawField(canvas, "Registration No:", user.rollNumber, rightX, y)

        y += 15f
        drawField(canvas, "Father's Name:", user.fatherName, leftX, y)
        drawField(canvas, "Department:", user.department, rightX, y)

        y += 15f
        drawField(canvas, "Date:", dateFormat.format(Date()), rightX, y)

        y += 20f

        // Smart Semester Distribution (ONE BOX)
        val distribution = distributeSemesters(activeSemesters)
        val boxLeft = MARGIN
        val boxRight = PAGE_WIDTH - MARGIN
        val boxTopY = y

        fun calculateColumnHeight(semList: List<SemesterWithSubjects>): Float {
            var h = 18f // Table column headers height
            for (summary in semList) {
                h += 16f // Semester header row
                h += summary.subjects.size * 14f // Course rows
            }
            return h
        }

        val leftHeight = calculateColumnHeight(distribution.leftSemesters)
        val rightHeight = if (distribution.isTwoColumn) calculateColumnHeight(distribution.rightSemesters) else 0f
        val contentBoxHeight = maxOf(leftHeight, rightHeight)

        // Draw Outer Border Box around all semesters
        canvas.drawRect(RectF(boxLeft, boxTopY, boxRight, boxTopY + contentBoxHeight), boxBorderPaint)

        if (!distribution.isTwoColumn) {
            // Single Column Table inside box
            canvas.drawRect(RectF(boxLeft, boxTopY, boxRight, boxTopY + 18f), boxBorderPaint)
            canvas.drawText("Semester/Course Title", boxLeft + 8f, boxTopY + 13f, tableHeaderPaint)
            canvas.drawText("NG", boxRight - 150f, boxTopY + 13f, tableHeaderPaint)
            canvas.drawText("Cr.", boxRight - 110f, boxTopY + 13f, tableHeaderPaint)
            canvas.drawText("GP", boxRight - 75f, boxTopY + 13f, tableHeaderPaint)
            canvas.drawText("G", boxRight - 30f, boxTopY + 13f, tableHeaderPaint)

            var curY = boxTopY + 18f
            for (summary in distribution.leftSemesters) {
                val sem = summary.semester
                val semNameCap = if (sem.name.startsWith("Semester", ignoreCase = true)) sem.name.uppercase(Locale.US) else sem.name.uppercase(Locale.US)
                canvas.drawRect(RectF(boxLeft, curY, boxRight, curY + 16f), boxBorderPaint)
                val semW = tableSemHeaderPaint.measureText(semNameCap)
                canvas.drawText(semNameCap, boxLeft + (boxRight - boxLeft - semW) / 2f, curY + 12f, tableSemHeaderPaint)
                curY += 16f

                for (sub in summary.subjects) {
                    val subTitle = if (sub.name.length > 38) sub.name.take(36) + "…" else sub.name
                    val isGraded = sub.hasCompleteResult
                    val ngStr = if (isGraded) GpaCalculator.formatGpa(sub.calculatedGpa, decimalPlaces) else "-"
                    val crStr = "${sub.creditHours.toInt()}"
                    val gpVal = if (isGraded) sub.calculatedGpa * sub.creditHours else 0.0
                    val gpStr = if (isGraded) GpaCalculator.formatGpa(gpVal, decimalPlaces) else "-"
                    val gStr = if (isGraded) sub.gradeLetter else "-"

                    canvas.drawText(subTitle, boxLeft + 8f, curY + 10.5f, tableBodyPaint)
                    canvas.drawText(ngStr, boxRight - 150f, curY + 10.5f, tableBodyPaint)
                    canvas.drawText(crStr, boxRight - 110f, curY + 10.5f, tableBodyPaint)
                    canvas.drawText(gpStr, boxRight - 75f, curY + 10.5f, tableBodyPaint)
                    canvas.drawText(gStr, boxRight - 30f, curY + 10.5f, tableBodyBoldPaint)

                    canvas.drawLine(boxLeft, curY + 14f, boxRight, curY + 14f, lightBorderPaint)
                    curY += 14f
                }
            }
        } else {
            // Two Columns inside box
            val midX = 297.5f
            canvas.drawLine(midX, boxTopY, midX, boxTopY + contentBoxHeight, boxBorderPaint)

            fun drawTwoColHeader(c: android.graphics.Canvas, startX: Float, endX: Float) {
                c.drawRect(RectF(startX, boxTopY, endX, boxTopY + 18f), boxBorderPaint)
                c.drawText("Semester/Course Title", startX + 6f, boxTopY + 13f, tableHeaderPaint)
                c.drawText("NG", endX - 98f, boxTopY + 13f, tableHeaderPaint)
                c.drawText("Cr.", endX - 72f, boxTopY + 13f, tableHeaderPaint)
                c.drawText("GP", endX - 48f, boxTopY + 13f, tableHeaderPaint)
                c.drawText("G", endX - 22f, boxTopY + 13f, tableHeaderPaint)
            }

            drawTwoColHeader(canvas, boxLeft, midX - 2.5f)
            drawTwoColHeader(canvas, midX + 2.5f, boxRight)

            fun drawColSemesters(c: android.graphics.Canvas, semList: List<SemesterWithSubjects>, startX: Float, endX: Float) {
                var curY = boxTopY + 18f
                val ngX = endX - 100f
                val crX = endX - 74f
                val gpX = endX - 50f
                val gX = endX - 24f

                for (summary in semList) {
                    val sem = summary.semester
                    val semNameCap = sem.name.uppercase(Locale.US)
                    c.drawRect(RectF(startX, curY, endX, curY + 16f), boxBorderPaint)
                    val semW = tableSemHeaderPaint.measureText(semNameCap)
                    c.drawText(semNameCap, startX + (endX - startX - semW) / 2f, curY + 12f, tableSemHeaderPaint)
                    curY += 16f

                    for (sub in summary.subjects) {
                        val subTitle = if (sub.name.length > 22) sub.name.take(20) + "…" else sub.name
                        val isGraded = sub.hasCompleteResult
                        val ngStr = if (isGraded) GpaCalculator.formatGpa(sub.calculatedGpa, decimalPlaces) else "-"
                        val crStr = "${sub.creditHours.toInt()}"
                        val gpVal = if (isGraded) sub.calculatedGpa * sub.creditHours else 0.0
                        val gpStr = if (isGraded) GpaCalculator.formatGpa(gpVal, decimalPlaces) else "-"
                        val gStr = if (isGraded) sub.gradeLetter else "-"

                        c.drawText(subTitle, startX + 4f, curY + 10.5f, tableBodyPaint)
                        c.drawText(ngStr, ngX, curY + 10.5f, tableBodyPaint)
                        c.drawText(crStr, crX, curY + 10.5f, tableBodyPaint)
                        c.drawText(gpStr, gpX, curY + 10.5f, tableBodyPaint)
                        c.drawText(gStr, gX, curY + 10.5f, tableBodyBoldPaint)

                        c.drawLine(startX, curY + 14f, endX, curY + 14f, lightBorderPaint)
                        curY += 14f
                    }
                }
            }

            drawColSemesters(canvas, distribution.leftSemesters, boxLeft, midX - 2.5f)
            drawColSemesters(canvas, distribution.rightSemesters, midX + 2.5f, boxRight)
        }

        // D) Summary Block (Immediately below box)
        y = boxTopY + contentBoxHeight + 14f

        val countedSemesters = activeSemesters.filter { it.semester.countInCgpa }
        val excludedSemesters = activeSemesters.filterNot { it.semester.countInCgpa }

        val gradedSubjects = countedSemesters.flatMap { sem -> sem.subjects.filter { it.hasCompleteResult } }
        val totalCredits = gradedSubjects.sumOf { it.creditHours }
        val totalGps = gradedSubjects.sumOf { it.calculatedGpa * it.creditHours }
        val totalObtained = gradedSubjects.sumOf { it.totalMarks }
        val totalMax = gradedSubjects.sumOf { it.maxTotalMarks }

        // Use GpaCalculator for CGPA & Percentage
        val countedOverview = GpaCalculator.buildAcademicOverview(countedSemesters)
        val cgpaStr = GpaCalculator.formatGpa(countedOverview.currentCgpa, decimalPlaces)
        val pctStr = GpaCalculator.formatPercentage(countedOverview.overallPercentage)

        fun drawSummaryRow(c: android.graphics.Canvas, label: String, valStr: String, yPos: Float) {
            c.drawText(label, leftX, yPos, labelPaint)
            c.drawText(valStr, leftX + 145f, yPos, tableBodyBoldPaint)
        }

        drawSummaryRow(canvas, "Credit Hours:", "${totalCredits.toInt()}", y)
        y += 14f
        drawSummaryRow(canvas, "Total GPs:", GpaCalculator.formatGpa(totalGps, decimalPlaces), y)
        y += 14f
        drawSummaryRow(canvas, "Total Credit Hours:", "${totalCredits.toInt()}", y)
        y += 14f
        drawSummaryRow(canvas, "CGPA:", cgpaStr, y)
        y += 14f
        drawSummaryRow(canvas, "Marks Obtained / Total Marks:", "${totalObtained.roundToInt()} / ${totalMax.roundToInt()}", y)
        y += 14f
        drawSummaryRow(canvas, "Percentage:", pctStr, y)

        if (excludedSemesters.isNotEmpty()) {
            y += 16f
            val exclNames = excludedSemesters.joinToString(", ") { "* ${it.semester.name}" }
            canvas.drawText("$exclNames Excluded from CGPA calculation", leftX, y, italicPaint)
        }

        y += 20f
        canvas.drawText(
            "Unofficial copy generated by Smart GPA Manager. Not an official university document.",
            leftX,
            y,
            italicPaint
        )

        pdf.finishPage(page)
        pdf.writeTo(outputStream)
        pdf.close()
    }
}
