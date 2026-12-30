package com.salman.gpamanager.data.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.ContextCompat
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
import kotlin.math.roundToInt

data class SemesterBlock(val semester: SemesterWithSubjects)

data class Band(
    val left: SemesterBlock?,
    val right: SemesterBlock?
)

object PdfExporter {

    private const val PAGE_WIDTH = 595 // A4 width pt
    private const val PAGE_HEIGHT = 842 // A4 height pt
    private const val MARGIN = 36f

    fun splitSemesters(semesters: List<SemesterWithSubjects>): List<Band> {
        val n = semesters.size
        if (n == 0) return emptyList()
        val leftCount = ceil(n / 2.0).toInt()
        val bands = mutableListOf<Band>()
        for (i in 0 until leftCount) {
            val leftSem = semesters.getOrNull(i)?.let { SemesterBlock(it) }
            val rightSem = semesters.getOrNull(i + leftCount)?.let { SemesterBlock(it) }
            bands.add(Band(left = leftSem, right = rightSem))
        }
        return bands
    }

    fun buildBands(semesters: List<SemesterWithSubjects>): List<Band> = splitSemesters(semesters)
    fun distributeSemesters(semesters: List<SemesterWithSubjects>): List<Band> = splitSemesters(semesters)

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
        val safeRoll = if (user.rollNumber.isNotBlank()) user.rollNumber else "Student"
        val file = File(dir, "SmartGPA_${safeRoll}_${suffix}.pdf")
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
        val dateFormat = SimpleDateFormat("dd-MM-yyyy", Locale.US)

        val activeSemesters = (targetSemesters ?: allSemesters).sortedBy { it.semester.semesterNumber }

        // Drawables
        val crestDrawable = if (context != null) {
            runCatching { ContextCompat.getDrawable(context, R.drawable.ic_university_crest) }.getOrNull()
        } else null

        val sigLeftDrawable = if (context != null) {
            runCatching { ContextCompat.getDrawable(context, R.drawable.ic_signature_left) }.getOrNull()
        } else null

        val sigRightDrawable = if (context != null) {
            runCatching { ContextCompat.getDrawable(context, R.drawable.ic_signature_right) }.getOrNull()
        } else null

        // Fonts
        val blackletterTypeface = if (context != null) {
            runCatching { ResourcesCompat.getFont(context, R.font.unifrakturcook_bold) }.getOrNull()
                ?: runCatching { Typeface.create(Typeface.SERIF, Typeface.BOLD) }.getOrNull()
                ?: Typeface.DEFAULT
        } else {
            runCatching { Typeface.create(Typeface.SERIF, Typeface.BOLD) }.getOrNull() ?: Typeface.DEFAULT
        }

        val serifBold = runCatching { Typeface.create(Typeface.SERIF, Typeface.BOLD) }.getOrNull() ?: Typeface.DEFAULT
        val sansBold = runCatching { Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }.getOrNull() ?: Typeface.DEFAULT
        val sansNormal = runCatching { Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL) }.getOrNull() ?: Typeface.DEFAULT

        val bgPaint = Paint().apply {
            color = 0xFFFAF9F5.toInt() // Off-white #FAF9F5
        }

        val univNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1A1A1A.toInt()
            textSize = 26f
            typeface = blackletterTypeface
        }

        val locationPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1A1A1A.toInt()
            textSize = 13f
            typeface = serifBold
        }

        val transcriptTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1A1A1A.toInt()
            textSize = 15f
            typeface = sansBold
        }

        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF444444.toInt()
            textSize = 10f
            typeface = sansBold
        }

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF333333.toInt()
            textSize = 9.5f
            typeface = sansBold
        }

        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1A1A1A.toInt()
            textSize = 9.5f
            typeface = sansNormal
        }

        val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1A1A1A.toInt()
            textSize = 9.5f
            typeface = sansBold
        }

        val tableSemHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1A1A1A.toInt()
            textSize = 10f
            typeface = sansBold
        }

        val tableBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF222222.toInt()
            textSize = 9f
            typeface = sansNormal
        }

        val tableBodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1A1A1A.toInt()
            textSize = 9f
            typeface = sansBold
        }

        val boxBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1A1A1A.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }

        val lightBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFD0D0D0.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
        }

        val italicPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF555555.toInt()
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
        }

        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgPaint)

        var y = 36f

        // 1. Header Left: Crest Logo
        if (crestDrawable != null) {
            crestDrawable.setBounds((MARGIN).toInt(), 26, (MARGIN + 40f).toInt(), 66)
            crestDrawable.draw(canvas)
        }

        // Header Center: University Name
        if (user.universityName.isNotBlank()) {
            val uName = user.universityName
            val uWidth = univNamePaint.measureText(uName)
            canvas.drawText(uName, (PAGE_WIDTH - uWidth) / 2f, y + 10f, univNamePaint)
            y += 18f

            val countryName = "Pakistan"
            val countryWidth = locationPaint.measureText(countryName)
            canvas.drawText(countryName, (PAGE_WIDTH - countryWidth) / 2f, y + 10f, locationPaint)
            y += 16f
        } else {
            y += 22f
        }

        // Double Horizontal Rule
        y += 4f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, boxBorderPaint)
        canvas.drawLine(MARGIN, y + 2f, PAGE_WIDTH - MARGIN, y + 2f, boxBorderPaint)
        y += 16f

        // 2. Document Title Block
        val tTitle = "TRANSCRIPT"
        canvas.drawText(tTitle, (PAGE_WIDTH - transcriptTitlePaint.measureText(tTitle)) / 2f, y, transcriptTitlePaint)

        y += 12f
        val officialSub = "OFFICIAL TRANSCRIPT OF RECORD"
        canvas.drawText(officialSub, (PAGE_WIDTH - subHeaderPaint.measureText(officialSub)) / 2f, y, subHeaderPaint)

        // 3. Student Metadata (2-Column Grid)
        y += 20f
        val leftX = MARGIN + 4f
        val rightX = 310f

        fun drawField(c: android.graphics.Canvas, label: String, value: String, x: Float, yPos: Float) {
            c.drawText(label, x, yPos, labelPaint)
            if (value.isNotBlank()) {
                val labelW = labelPaint.measureText(label)
                c.drawText(value, x + labelW + 4f, yPos, valPaint)
            }
        }

        drawField(canvas, "Name:", user.fullName, leftX, y)
        drawField(canvas, "Father's Name:", user.fatherName, rightX, y)

        y += 14f
        drawField(canvas, "Registration No:", user.rollNumber, leftX, y)
        drawField(canvas, "Roll No:", user.rollNumber, rightX, y)

        y += 14f
        drawField(canvas, "Program:", user.degreeName, leftX, y)
        drawField(canvas, "Department:", user.department, rightX, y)

        y += 14f
        drawField(canvas, "Session:", user.session, leftX, y)
        drawField(canvas, "Status:", "Completed", rightX, y)

        y += 14f
        drawField(canvas, "Date of Issue:", dateFormat.format(Date()), leftX, y)

        y += 18f

        // 4. Semester Table Layout (Row-Aligned Band Pairs)
        val bands = splitSemesters(activeSemesters)
        val isTwoColumn = activeSemesters.size >= 4
        val boxLeft = MARGIN
        val boxRight = PAGE_WIDTH - MARGIN
        val boxTopY = y

        fun calculateSemesterHeight(summary: SemesterWithSubjects?): Float {
            if (summary == null) return 0f
            return 16f + summary.subjects.size * 14f + 8f
        }

        fun calculateBandHeight(band: Band): Float {
            val leftH = calculateSemesterHeight(band.left?.semester)
            val rightH = calculateSemesterHeight(band.right?.semester)
            return maxOf(leftH, rightH)
        }

        val contentBoxHeight = 18f + bands.sumOf { calculateBandHeight(it).toDouble() }.toFloat()

        canvas.drawRect(RectF(boxLeft, boxTopY, boxRight, boxTopY + contentBoxHeight), boxBorderPaint)

        if (!isTwoColumn) {
            // Single Column Table inside box
            canvas.drawRect(RectF(boxLeft, boxTopY, boxRight, boxTopY + 18f), boxBorderPaint)
            canvas.drawText("Semester/Course Title", boxLeft + 8f, boxTopY + 13f, tableHeaderPaint)
            canvas.drawText("NG", boxRight - 150f, boxTopY + 13f, tableHeaderPaint)
            canvas.drawText("Cr.", boxRight - 110f, boxTopY + 13f, tableHeaderPaint)
            canvas.drawText("GP", boxRight - 75f, boxTopY + 13f, tableHeaderPaint)
            canvas.drawText("G", boxRight - 30f, boxTopY + 13f, tableHeaderPaint)

            var curY = boxTopY + 18f
            for (band in bands) {
                val summary = band.left?.semester ?: continue
                val sem = summary.semester
                val semHeader = "SEMESTER ${sem.semesterNumber}"
                canvas.drawRect(RectF(boxLeft, curY, boxRight, curY + 16f), boxBorderPaint)
                val semW = tableSemHeaderPaint.measureText(semHeader)
                canvas.drawText(semHeader, boxLeft + (boxRight - boxLeft - semW) / 2f, curY + 12f, tableSemHeaderPaint)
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
                curY += 8f
            }
        } else {
            // Two Columns Row-Aligned Band Layout inside box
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

            var curY = boxTopY + 18f
            for (band in bands) {
                val bandHeight = calculateBandHeight(band)
                val leftSem = band.left?.semester
                val rightSem = band.right?.semester

                fun drawSemesterContent(c: android.graphics.Canvas, summary: SemesterWithSubjects?, startX: Float, endX: Float, startY: Float) {
                    if (summary == null) return
                    val sem = summary.semester
                    val semHeader = "SEMESTER ${sem.semesterNumber}"
                    c.drawRect(RectF(startX, startY, endX, startY + 16f), boxBorderPaint)
                    val semW = tableSemHeaderPaint.measureText(semHeader)
                    c.drawText(semHeader, startX + (endX - startX - semW) / 2f, startY + 12f, tableSemHeaderPaint)

                    var rY = startY + 16f
                    val ngX = endX - 100f
                    val crX = endX - 74f
                    val gpX = endX - 50f
                    val gX = endX - 24f

                    for (sub in summary.subjects) {
                        val subTitle = if (sub.name.length > 22) sub.name.take(20) + "…" else sub.name
                        val isGraded = sub.hasCompleteResult
                        val ngStr = if (isGraded) GpaCalculator.formatGpa(sub.calculatedGpa, decimalPlaces) else "-"
                        val crStr = "${sub.creditHours.toInt()}"
                        val gpVal = if (isGraded) sub.calculatedGpa * sub.creditHours else 0.0
                        val gpStr = if (isGraded) GpaCalculator.formatGpa(gpVal, decimalPlaces) else "-"
                        val gStr = if (isGraded) sub.gradeLetter else "-"

                        c.drawText(subTitle, startX + 4f, rY + 10.5f, tableBodyPaint)
                        c.drawText(ngStr, ngX, rY + 10.5f, tableBodyPaint)
                        c.drawText(crStr, crX, rY + 10.5f, tableBodyPaint)
                        c.drawText(gpStr, gpX, rY + 10.5f, tableBodyPaint)
                        c.drawText(gStr, gX, rY + 10.5f, tableBodyBoldPaint)

                        c.drawLine(startX, rY + 14f, endX, rY + 14f, lightBorderPaint)
                        rY += 14f
                    }
                }

                drawSemesterContent(canvas, leftSem, boxLeft, midX - 2.5f, curY)
                drawSemesterContent(canvas, rightSem, midX + 2.5f, boxRight, curY)

                curY += bandHeight
            }
        }

        // 5. Summary Block (~26pt below box)
        y = boxTopY + contentBoxHeight + 26f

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

        fun drawSummaryRow(c: android.graphics.Canvas, label: String, valStr: String, yPos: Float) {
            c.drawText(label, leftX, yPos, labelPaint)
            c.drawText(valStr, leftX + 145f, yPos, tableBodyBoldPaint)
        }

        drawSummaryRow(canvas, "Credit Hours:", "${totalCredits.toInt()}", y)
        y += 18f
        drawSummaryRow(canvas, "Total GPs:", GpaCalculator.formatGpa(totalGps, decimalPlaces), y)
        y += 18f
        drawSummaryRow(canvas, "Total Credit Hours:", "${totalCredits.toInt()}", y)
        y += 18f
        drawSummaryRow(canvas, "CGPA:", cgpaStr, y)
        y += 18f
        drawSummaryRow(canvas, "Marks Obtained / Total Marks:", "${totalObtained.roundToInt()} / ${totalMax.roundToInt()}", y)
        y += 18f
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

        // 6. Signatures (Bottom Right & Left)
        val sigY = PAGE_HEIGHT - 55f
        if (sigLeftDrawable != null) {
            sigLeftDrawable.setBounds((leftX).toInt(), (sigY - 25f).toInt(), (leftX + 90f).toInt(), (sigY - 2f).toInt())
            sigLeftDrawable.draw(canvas)
        }
        canvas.drawLine(leftX, sigY, leftX + 110f, sigY, boxBorderPaint)

        val rightSigX = PAGE_WIDTH - MARGIN - 140f
        if (sigRightDrawable != null) {
            sigRightDrawable.setBounds((rightSigX + 10f).toInt(), (sigY - 25f).toInt(), (rightSigX + 120f).toInt(), (sigY - 2f).toInt())
            sigRightDrawable.draw(canvas)
        }
        canvas.drawLine(rightSigX, sigY, rightSigX + 140f, sigY, boxBorderPaint)
        canvas.drawText("Controller of Examinations", rightSigX + 10f, sigY + 12f, labelPaint)

        pdf.finishPage(page)
        pdf.writeTo(outputStream)
        pdf.close()
    }
}
