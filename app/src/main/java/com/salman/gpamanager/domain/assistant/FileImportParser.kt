package com.salman.gpamanager.domain.assistant

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipInputStream

data class ParsedImportRow(
    val rowNumber: Int,
    val semesterNameOrNum: String?,
    val subjectName: String,
    val creditHours: Double?,
    val marks: Double?,
    val rawText: String
)

data class ImportResult(
    val rows: List<ParsedImportRow>,
    val totalRowsRead: Int,
    val validRowsCount: Int,
    val problemCount: Int,
    val warnings: List<String> = emptyList(),
    val error: String? = null
)

object FileImportParser {

    suspend fun parseUri(context: Context, uri: Uri, fileName: String?): ImportResult = withContext(Dispatchers.IO) {
        runCatching {
            val contentResolver = context.contentResolver
            val size = contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L
            if (size > 2 * 1024 * 1024) {
                return@withContext ImportResult(
                    rows = emptyList(),
                    totalRowsRead = 0,
                    validRowsCount = 0,
                    problemCount = 0,
                    error = "File size exceeds 2 MB limit."
                )
            }

            val isXlsx = (fileName?.endsWith(".xlsx", ignoreCase = true) == true) || uri.toString().lowercase(Locale.US).contains(".xlsx")
            val stream = contentResolver.openInputStream(uri) ?: return@withContext ImportResult(emptyList(), 0, 0, 0, error = "Cannot open file.")
            stream.use { input ->
                if (isXlsx) {
                    parseXlsx(input)
                } else {
                    val text = input.bufferedReader().use { it.readText() }
                    parseCsvOrText(text)
                }
            }
        }.getOrElse { e ->
            ImportResult(emptyList(), 0, 0, 0, error = "Failed to parse file: ${e.message}")
        }
    }

    fun parseCsvOrText(text: String): ImportResult {
        var clean = text.trim()
        if (clean.startsWith("\uFEFF")) {
            clean = clean.substring(1)
        }
        val lines = clean.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) {
            return ImportResult(emptyList(), 0, 0, 0, error = "File is empty.")
        }
        if (lines.size > 500) {
            return ImportResult(emptyList(), 0, 0, 0, error = "File exceeds 500 rows limit (found ${lines.size} rows).")
        }

        val delimiter = detectDelimiter(lines.first())
        val parsedRows = mutableListOf<ParsedImportRow>()
        val warnings = mutableListOf<String>()

        val firstCells = parseCsvLine(lines.first(), delimiter)
        val hasHeader = isHeaderLine(firstCells)
        val headerMap = if (hasHeader) detectHeaderColumns(firstCells) else null

        val dataLines = if (hasHeader) lines.drop(1) else lines
        var rowNum = if (hasHeader) 2 else 1
        var validCount = 0
        var problemCount = 0

        for (line in dataLines) {
            val cells = parseCsvLine(line, delimiter)
            if (cells.isEmpty() || cells.all { it.isBlank() }) continue

            var semStr: String? = null
            var subName = ""
            var chVal: Double? = null
            var marksVal: Double? = null

            if (hasHeader && headerMap != null) {
                semStr = headerMap[ColumnType.SEMESTER]?.let { idx -> cells.getOrNull(idx) }
                subName = headerMap[ColumnType.SUBJECT]?.let { idx -> cells.getOrNull(idx) } ?: ""
                chVal = headerMap[ColumnType.CREDIT_HOURS]?.let { idx -> cells.getOrNull(idx)?.toDoubleOrNull() }
                marksVal = headerMap[ColumnType.MARKS]?.let { idx -> cells.getOrNull(idx)?.toDoubleOrNull() }
            } else {
                if (cells.size >= 4) {
                    semStr = cells[0]
                    subName = cells[1]
                    chVal = cells[2].toDoubleOrNull()
                    marksVal = cells[3].toDoubleOrNull()
                } else if (cells.size == 3) {
                    subName = cells[0]
                    chVal = cells[1].toDoubleOrNull()
                    marksVal = cells[2].toDoubleOrNull()
                } else if (cells.size == 2) {
                    subName = cells[0]
                    marksVal = cells[1].toDoubleOrNull()
                } else if (cells.size == 1) {
                    subName = cells[0]
                }
            }

            subName = subName.trim()
            if (subName.isNotBlank()) {
                validCount++
                parsedRows.add(
                    ParsedImportRow(
                        rowNumber = rowNum,
                        semesterNameOrNum = semStr?.trim()?.ifBlank { null },
                        subjectName = subName,
                        creditHours = chVal,
                        marks = marksVal,
                        rawText = line
                    )
                )
            } else {
                problemCount++
                warnings.add("Row $rowNum skipped: subject name missing.")
            }
            rowNum++
        }

        return ImportResult(
            rows = parsedRows,
            totalRowsRead = dataLines.size,
            validRowsCount = validCount,
            problemCount = problemCount,
            warnings = warnings
        )
    }

    private fun parseXlsx(inputStream: InputStream): ImportResult {
        val sharedStrings = mutableListOf<String>()
        val sheetRows = mutableListOf<List<String>>()

        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val entryName = entry.name.lowercase(Locale.US)
                if (entryName == "xl/sharedstrings.xml") {
                    parseSharedStringsXml(zip, sharedStrings)
                } else if (entryName.startsWith("xl/worksheets/sheet") && entryName.endsWith(".xml")) {
                    if (sheetRows.isEmpty()) {
                        parseSheetXml(zip, sheetRows)
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        if (sheetRows.isEmpty()) {
            return ImportResult(emptyList(), 0, 0, 0, error = "No readable worksheet found in XLSX.")
        }
        if (sheetRows.size > 500) {
            return ImportResult(emptyList(), 0, 0, 0, error = "File exceeds 500 rows limit (found ${sheetRows.size} rows).")
        }

        val textLines = sheetRows.map { rowCells ->
            rowCells.joinToString(",")
        }
        return parseCsvOrText(textLines.joinToString("\n"))
    }

    private fun parseSharedStringsXml(input: InputStream, outStrings: MutableList<String>) {
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(input, "UTF-8")

        var eventType = parser.eventType
        var currentText = StringBuilder()
        var insideT = false

        while (eventType != XmlPullParser.END_DOCUMENT) {
            val tagName = parser.name
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    if (tagName.equals("t", ignoreCase = true)) {
                        insideT = true
                        currentText.clear()
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideT) {
                        currentText.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (tagName.equals("t", ignoreCase = true)) {
                        insideT = false
                        outStrings.add(currentText.toString())
                    }
                }
            }
            eventType = parser.next()
        }
    }

    private fun parseSheetXml(input: InputStream, outRows: MutableList<List<String>>) {
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(input, "UTF-8")

        var eventType = parser.eventType
        var currentRow = mutableListOf<String>()
        var currentCellText = StringBuilder()
        var insideValue = false

        while (eventType != XmlPullParser.END_DOCUMENT) {
            val tagName = parser.name
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    if (tagName.equals("row", ignoreCase = true)) {
                        currentRow = mutableListOf()
                    } else if (tagName.equals("v", ignoreCase = true) || tagName.equals("t", ignoreCase = true)) {
                        insideValue = true
                        currentCellText.clear()
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideValue) {
                        currentCellText.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (tagName.equals("v", ignoreCase = true) || tagName.equals("t", ignoreCase = true)) {
                        insideValue = false
                        currentRow.add(currentCellText.toString().trim())
                    } else if (tagName.equals("row", ignoreCase = true)) {
                        if (currentRow.isNotEmpty()) {
                            outRows.add(currentRow)
                        }
                    }
                }
            }
            eventType = parser.next()
        }
    }

    private fun detectDelimiter(line: String): Char {
        return when {
            line.contains("\t") -> '\t'
            line.contains(";") -> ';'
            else -> ','
        }
    }

    private fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        var cur = StringBuilder()
        var inQuotes = false

        for (ch in line) {
            if (ch == '"') {
                inQuotes = !inQuotes
            } else if (ch == delimiter && !inQuotes) {
                result.add(cur.toString().trim())
                cur.clear()
            } else {
                cur.append(ch)
            }
        }
        result.add(cur.toString().trim())
        return result
    }

    private enum class ColumnType { SEMESTER, SUBJECT, CREDIT_HOURS, MARKS }

    private fun isHeaderLine(cells: List<String>): Boolean {
        val hasSubjectHeader = cells.any { containsSubjectSynonym(it.lowercase(Locale.US).trim()) }
        val hasMarksOrChHeader = cells.any { containsCreditHoursSynonym(it.lowercase(Locale.US).trim()) || containsMarksSynonym(it.lowercase(Locale.US).trim()) }
        val numberCellsCount = cells.count { it.trim().toDoubleOrNull() != null }
        return (hasSubjectHeader || hasMarksOrChHeader) && numberCellsCount == 0
    }

    private fun detectHeaderColumns(cells: List<String>): Map<ColumnType, Int> {
        val map = mutableMapOf<ColumnType, Int>()
        for ((idx, cell) in cells.withIndex()) {
            val lower = cell.lowercase(Locale.US).trim()
            if (containsSemesterSynonym(lower)) map[ColumnType.SEMESTER] = idx
            else if (containsSubjectSynonym(lower)) map[ColumnType.SUBJECT] = idx
            else if (containsCreditHoursSynonym(lower)) map[ColumnType.CREDIT_HOURS] = idx
            else if (containsMarksSynonym(lower)) map[ColumnType.MARKS] = idx
        }
        return map
    }

    private fun containsAnyHeaderSynonym(lower: String): Boolean {
        return containsSemesterSynonym(lower) || containsSubjectSynonym(lower) || containsCreditHoursSynonym(lower) || containsMarksSynonym(lower)
    }

    private fun containsSemesterSynonym(lower: String): Boolean {
        return lower.contains("semester") || lower.contains("sem") || lower.contains("term")
    }

    private fun containsSubjectSynonym(lower: String): Boolean {
        return lower.contains("subject") || lower.contains("course") || lower.contains("paper") || lower.contains("name") || lower.contains("mazmoon")
    }

    private fun containsCreditHoursSynonym(lower: String): Boolean {
        return lower == "ch" || lower.contains("credit") || lower.contains("credits") || lower.contains("hours") || Regex("\\bch\\b").containsMatchIn(lower)
    }

    private fun containsMarksSynonym(lower: String): Boolean {
        return lower.contains("mark") || lower.contains("marks") || lower.contains("score") || lower.contains("total") || lower.contains("obtained")
    }
}
