package com.salman.gpamanager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.salman.gpamanager.domain.calculator.GpaCalculator
import com.salman.gpamanager.domain.model.SemesterProgressPoint
import com.salman.gpamanager.domain.model.SubjectWithSemesterInfo
import kotlin.math.abs

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween

enum class DashboardChartType(val label: String) {
    SEMESTER_GPA("Sem GPA"),
    CGPA_GROWTH("CGPA Growth"),
    SUBJECT_GPA("Subjects"),
    COMPARISON("Sem vs CGPA"),
    GRADE_DIST("Grades")
}

fun getCgpaRingColor(gpa: Double?): Color {
    if (gpa == null || gpa.isNaN()) return Color(0xFF9E9E9E)
    return when {
        gpa < 2.0 -> Color(0xFFFF0000)
        gpa < 2.5 -> Color(0xFFF57C00)
        gpa < 3.0 -> Color(0xFFFBC02D)
        gpa < 3.5 -> Color(0xFF7CB342)
        else -> Color(0xFF00FF00)
    }
}

@Composable
fun CircularGpaGauge(
    gpa: Double?,
    maxGpa: Double = 4.0,
    decimalPlaces: Int = 2,
    percentage: Double? = null,
    modifier: Modifier = Modifier
) {
    val targetProgress = ((gpa ?: 0.0) / maxGpa).toFloat().coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 700),
        label = "cgpaProgress"
    )

    val targetColor = getCgpaRingColor(gpa)
    val animatedColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 700),
        label = "cgpaColor"
    )

    val track = MaterialTheme.colorScheme.surfaceContainerHigh

    Box(
        modifier = modifier.size(144.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(144.dp)) {
            val strokeWidth = 12.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            drawArc(
                color = track,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                color = animatedColor,
                startAngle = 135f,
                sweepAngle = 270f * animatedProgress,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = GpaCalculator.formatGpa(gpa, decimalPlaces),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = animatedColor
            )
            Text(
                text = "CGPA",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (percentage != null) {
                Text(
                    text = GpaCalculator.formatPercentage(percentage),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun GpaLineChart(
    points: List<SemesterProgressPoint>,
    showCumulative: Boolean,
    targetGpa: Double?,
    decimalPlaces: Int,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) {
        EmptyChartPlaceholder("Complete at least one semester to visualize GPA progression.")
        return
    }
    var selectedIdx by remember(points.size, showCumulative) { mutableIntStateOf(points.lastIndex) }
    val safeIdx = selectedIdx.coerceIn(0, points.lastIndex)
    val selected = points[safeIdx]
    val lineColor = if (showCumulative) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val targetColor = MaterialTheme.colorScheme.tertiary

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selected.semesterName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                val valToShow = if (showCumulative) selected.cumulativeCgpa else selected.semesterGpa
                val label = if (showCumulative) "CGPA" else "Sem GPA"
                Text(
                    text = "$label: ${GpaCalculator.formatGpa(valToShow, decimalPlaces)} • ${GpaCalculator.formatMarks(selected.creditHours)} cr",
                    style = MaterialTheme.typography.labelMedium,
                    color = lineColor,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        val xCoords = remember(points, showCumulative) { mutableListOf<Float>() }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(185.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (xCoords.isNotEmpty()) {
                            var nearest = 0
                            var bestDist = Float.MAX_VALUE
                            xCoords.forEachIndexed { idx, x ->
                                val d = abs(offset.x - x)
                                if (d < bestDist) {
                                    bestDist = d
                                    nearest = idx
                                }
                            }
                            selectedIdx = nearest
                        }
                    }
                }
        ) {
            val padLeft = 28f
            val padRight = 24f
            val padTop = 16f
            val padBottom = 20f
            val chartW = (size.width - padLeft - padRight).coerceAtLeast(1f)
            val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)

            // Horizontal reference grid lines for 1.0, 2.0, 3.0, 4.0
            for (g in 1..4) {
                val y = padTop + chartH * (1f - g / 4f)
                drawLine(
                    color = gridColor,
                    start = Offset(padLeft, y),
                    end = Offset(size.width - padRight, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            if (targetGpa != null && targetGpa in 0.1..4.0) {
                val targetY = padTop + chartH * (1f - (targetGpa / 4.0).toFloat())
                drawLine(
                    color = targetColor,
                    start = Offset(padLeft, targetY),
                    end = Offset(size.width - padRight, targetY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                )
            }

            xCoords.clear()
            val plotted = points.mapIndexed { idx, pt ->
                val x = if (points.size == 1) {
                    padLeft + chartW / 2f
                } else {
                    padLeft + chartW * idx / (points.size - 1).toFloat()
                }
                xCoords.add(x)
                val gpaVal = if (showCumulative) pt.cumulativeCgpa else pt.semesterGpa
                val y = padTop + chartH * (1f - (gpaVal / 4.0).toFloat().coerceIn(0f, 1f))
                Offset(x, y)
            }

            if (plotted.size >= 2) {
                val linePath = Path().apply {
                    moveTo(plotted.first().x, plotted.first().y)
                    for (i in 1 until plotted.size) {
                        val prev = plotted[i - 1]
                        val curr = plotted[i]
                        val cx = (prev.x + curr.x) / 2f
                        cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(plotted.last().x, padTop + chartH)
                    lineTo(plotted.first().x, padTop + chartH)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent),
                        startY = padTop,
                        endY = padTop + chartH
                    )
                )
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            plotted.forEachIndexed { idx, pt ->
                val isSelected = idx == safeIdx
                drawCircle(
                    color = Color.White,
                    radius = if (isSelected) 7.dp.toPx() else 5.dp.toPx(),
                    center = pt
                )
                drawCircle(
                    color = lineColor,
                    radius = if (isSelected) 5.dp.toPx() else 3.5.dp.toPx(),
                    center = pt
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEachIndexed { idx, pt ->
                Text(
                    text = "S${pt.semesterNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (idx == safeIdx) FontWeight.Bold else FontWeight.Normal,
                    color = if (idx == safeIdx) lineColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable { selectedIdx = idx }
                )
            }
        }
    }
}

@Composable
fun SubjectComparisonBarChart(
    subjects: List<SubjectWithSemesterInfo>,
    decimalPlaces: Int,
    modifier: Modifier = Modifier
) {
    val graded = subjects.filter { it.subject.hasCompleteResult }
    if (graded.isEmpty()) {
        EmptyChartPlaceholder("Add subjects with marks to compare subject GPAs.")
        return
    }
    var selectedIdx by remember(graded.size) { mutableIntStateOf(0) }
    val safeIdx = selectedIdx.coerceIn(0, graded.lastIndex)
    val selected = graded[safeIdx]
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${selected.subject.name} (${selected.semesterName})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "GPA ${GpaCalculator.formatGpa(selected.subject.calculatedGpa, decimalPlaces)} • ${GpaCalculator.formatMarks(selected.subject.totalMarks)} marks",
                    style = MaterialTheme.typography.labelMedium,
                    color = primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            graded.forEachIndexed { idx, item ->
                val gpa = item.subject.calculatedGpa
                val ratio = (gpa / 4.0).toFloat().coerceIn(0.04f, 1f)
                val barColor = when {
                    gpa >= 3.5 -> secondary
                    gpa >= 2.5 -> primary
                    else -> tertiary
                }
                val isSelected = idx == safeIdx
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { selectedIdx = idx }
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        text = GpaCalculator.formatGpa(gpa, decimalPlaces),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) barColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .height(130.dp)
                            .width(28.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((130f * ratio).dp)
                                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                .background(if (isSelected) barColor else barColor.copy(alpha = 0.65f))
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = item.subject.name,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
fun SemesterPerformanceComparisonChart(
    points: List<SemesterProgressPoint>,
    decimalPlaces: Int,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) {
        EmptyChartPlaceholder("Complete semesters to compare Semester GPA vs Cumulative CGPA.")
        return
    }
    val semColor = MaterialTheme.colorScheme.primary
    val cgpaColor = MaterialTheme.colorScheme.secondary

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendDot(color = semColor, label = "Semester GPA")
            LegendDot(color = cgpaColor, label = "Cumulative CGPA")
        }
        points.forEach { pt ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = pt.semesterName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Sem ${GpaCalculator.formatGpa(pt.semesterGpa, decimalPlaces)} | CGPA ${GpaCalculator.formatGpa(pt.cumulativeCgpa, decimalPlaces)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((pt.semesterGpa / 4.0).toFloat().coerceIn(0f, 1f))
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(semColor)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((pt.cumulativeCgpa / 4.0).toFloat().coerceIn(0f, 1f))
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(cgpaColor)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GradeDistributionChart(
    distribution: Map<String, Int>,
    modifier: Modifier = Modifier
) {
    val nonZero = distribution.filterValues { it > 0 }
    val total = nonZero.values.sum()
    if (total == 0) {
        EmptyChartPlaceholder("Graded subjects will populate your grade distribution chart.")
        return
    }
    val palette = listOf(
        Color(0xFF16A34A),
        Color(0xFF0D9488),
        Color(0xFF2563EB),
        Color(0xFF4F46E5),
        Color(0xFF7C3AED),
        Color(0xFFD97706),
        Color(0xFFEA580C),
        Color(0xFFDC2626),
        Color(0xFF991B1B)
    )
    val orderedKeys = distribution.keys.toList()

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Box(
            modifier = Modifier.size(132.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(132.dp)) {
                val stroke = 22.dp.toPx()
                val inset = stroke / 2f
                val arcSize = Size(size.width - stroke, size.height - stroke)
                var startAngle = -90f
                orderedKeys.forEachIndexed { idx, grade ->
                    val count = distribution[grade] ?: 0
                    if (count > 0) {
                        val sweep = 360f * (count.toFloat() / total.toFloat())
                        drawArc(
                            color = palette[idx % palette.size],
                            startAngle = startAngle,
                            sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Butt)
                        )
                        startAngle += sweep
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$total",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Graded",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            orderedKeys.forEachIndexed { idx, grade ->
                val count = distribution[grade] ?: 0
                if (count > 0) {
                    val pct = (count * 100) / total
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(palette[idx % palette.size])
                        )
                        Text(
                            text = "$grade: $count ($pct%)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyChartPlaceholder(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp)
        )
    }
}
