package com.salman.gpamanager.domain.assistant

import java.util.Locale

object CommandParser {

    fun parse(input: String): List<AssistantCommand> {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return emptyList()

        val commands = mutableListOf<AssistantCommand>()

        // 1. Check multi-line input first
        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.size > 1) {
            val bulkResult = parseMultiLine(lines)
            if (bulkResult.isNotEmpty()) {
                return bulkResult
            }
        }

        // 2. Check "Semester X: Sub1 3 CH 85, Sub2 3 CH 70" single-line bulk format
        val colonBulk = parseColonBulkFormat(trimmed)
        if (colonBulk != null) {
            return listOf(colonBulk)
        }

        // 3. Process single line or semicolon separated commands
        val segments = trimmed.split(";", "\n").map { it.trim() }.filter { it.isNotBlank() }
        for (segment in segments) {
            val cmd = parseSingleSegment(segment)
            if (cmd != null) {
                commands.add(cmd)
            }
        }

        return commands
    }

    private fun parseColonBulkFormat(text: String): AssistantCommand.BulkAdd? {
        val colonIdx = text.indexOf(':')
        if (colonIdx <= 0) return null
        val header = text.substring(0, colonIdx).trim()
        val body = text.substring(colonIdx + 1).trim()

        val semNum = parseSemesterNumber(header)
        val semName = if (semNum == null && header.lowercase(Locale.US).contains("semester")) header else null
        if (semNum == null && semName == null) return null

        val items = parseSubjectList(body)
        if (items.isEmpty()) return null

        return AssistantCommand.BulkAdd(
            targetSemesterName = semName,
            targetSemesterNumber = semNum,
            items = items
        )
    }

    private fun parseMultiLine(lines: List<String>): List<AssistantCommand> {
        val firstLine = lines.first()
        val semNum = parseSemesterNumber(firstLine)
        val isFirstLineSemesterHeader = semNum != null || firstLine.lowercase(Locale.US).contains("semester")

        if (isFirstLineSemesterHeader) {
            val semName = if (semNum == null) firstLine else null
            val bodyLines = lines.drop(1)
            val items = mutableListOf<AssistantCommand.BulkAdd.AddSubjectItem>()
            for (line in bodyLines) {
                val parsedItems = parseSubjectList(line)
                items.addAll(parsedItems)
            }
            if (items.isNotEmpty()) {
                return listOf(
                    AssistantCommand.BulkAdd(
                        targetSemesterName = semName,
                        targetSemesterNumber = semNum,
                        items = items
                    )
                )
            }
        } else {
            val commands = mutableListOf<AssistantCommand>()
            for (line in lines) {
                val cmd = parseSingleSegment(line)
                if (cmd != null) {
                    commands.add(cmd)
                }
            }
            if (commands.isNotEmpty()) return commands
        }
        return emptyList()
    }

    private fun parseSubjectList(body: String): List<AssistantCommand.BulkAdd.AddSubjectItem> {
        val parts = body.split(",", ";").map { it.trim() }.filter { it.isNotBlank() }
        val items = mutableListOf<AssistantCommand.BulkAdd.AddSubjectItem>()

        for (part in parts) {
            val item = parseSingleSubjectItem(part)
            if (item != null) {
                items.add(item)
            }
        }
        return items
    }

    private fun parseSingleSubjectItem(part: String): AssistantCommand.BulkAdd.AddSubjectItem? {
        val chMatch = Regex("(?i)(\\d+(?:\\.\\d+)?)\\s*(?:ch|credit|credits|credit hours)").find(part)
        val creditHours = chMatch?.groupValues?.get(1)?.toDoubleOrNull()
        val partNoCh = if (chMatch != null) part.replace(chMatch.value, "") else part

        val marksMatch = Regex("(?i)(?:marks|score)?\\s*(\\d+(?:\\.\\d+)?)\\s*(?:marks)?$").find(partNoCh.trim())
        val marks = marksMatch?.groupValues?.get(1)?.toDoubleOrNull()

        var namePart = partNoCh.trim()
        if (marksMatch != null) {
            namePart = namePart.substring(0, namePart.lastIndexOf(marksMatch.value)).trim()
        }

        var finalCh = creditHours
        var finalMarks = marks
        if (finalCh == null && finalMarks == null) {
            val nums = Regex("(\\d+(?:\\.\\d+)?)").findAll(namePart).mapNotNull { it.value.toDoubleOrNull() }.toList()
            if (nums.size >= 2) {
                finalCh = nums[0]
                finalMarks = nums[1]
                namePart = namePart.replace(nums[0].toString(), "").replace(nums[1].toString(), "").trim()
            } else if (nums.size == 1) {
                val val1 = nums[0]
                if (val1 in 1.0..6.0 && val1 % 0.5 == 0.0) {
                    finalCh = val1
                } else {
                    finalMarks = val1
                }
                namePart = namePart.replace(nums[0].toString(), "").trim()
            }
        }

        val cleanName = namePart.replace(Regex("(?i)\\b(add|karo|daalo|shamil|in|mein|subject)\\b"), "").trim()
        if (cleanName.isBlank()) return null

        return AssistantCommand.BulkAdd.AddSubjectItem(
            subjectName = cleanName,
            creditHours = finalCh,
            marks = finalMarks
        )
    }

    fun parseSingleSegment(segment: String): AssistantCommand? {
        val lower = segment.lowercase(Locale.US).trim()
        if (lower.isBlank()) return null

        if (containsAny(lower, "delete all subjects", "sab subjects hatao", "tamam subjects delete", "all subjects delete")) {
            val semNum = parseSemesterNumber(lower)
            return AssistantCommand.DeleteAllSubjectsInSemester(
                targetSemesterNumber = semNum
            )
        }

        if (containsAny(lower, "exclude", "count mat", "count na", "cgpa se nikal", "dont count", "don't count")) {
            val semNum = parseSemesterNumber(lower)
            return AssistantCommand.SetSemesterCountInCgpa(
                targetSemesterNumber = semNum,
                countInCgpa = false
            )
        }
        if (containsAny(lower, "include", "count karo", "cgpa mein shamil", "count in cgpa")) {
            val semNum = parseSemesterNumber(lower)
            return AssistantCommand.SetSemesterCountInCgpa(
                targetSemesterNumber = semNum,
                countInCgpa = true
            )
        }

        if (containsAny(lower, "unarchive")) {
            val semNum = parseSemesterNumber(lower)
            return AssistantCommand.SetSemesterArchive(targetSemesterNumber = semNum, archive = false)
        }
        if (containsAny(lower, "archive")) {
            val semNum = parseSemesterNumber(lower)
            return AssistantCommand.SetSemesterArchive(targetSemesterNumber = semNum, archive = true)
        }

        if (containsAny(lower, "delete semester", "semester delete", "remove semester", "semester hatao", "semester mita do", "semester delete karo")) {
            val semNum = parseSemesterNumber(lower)
            val nameMatch = Regex("(?i)semester\\s+([a-z0-9\\s]+)").find(lower)?.groupValues?.get(1)?.trim()
            return AssistantCommand.DeleteSemester(
                targetSemesterName = if (semNum == null) nameMatch else null,
                targetSemesterNumber = semNum
            )
        }

        if (containsAny(lower, "add semester", "naya semester", "new semester", "banao semester", "create semester", "semester add")) {
            val semNum = parseSemesterNumber(lower)
            val nameMatch = Regex("(?i)semester\\s+([a-z0-9\\s]+)").find(lower)?.groupValues?.get(1)?.trim()
            return AssistantCommand.AddSemester(
                semesterName = if (semNum == null) nameMatch else null,
                semesterNumber = semNum
            )
        }

        if (containsAny(lower, "rename semester", "semester ka naam badal")) {
            val semNum = parseSemesterNumber(lower)
            val toMatch = Regex("(?i)\\bto\\b|\\bnaam badal ke\\b|\\bko\\b").split(segment)
            if (toMatch.size >= 2) {
                val newName = toMatch.last().trim()
                return AssistantCommand.RenameSemester(
                    targetSemesterNumber = semNum,
                    newName = newName
                )
            }
        }

        if (containsAny(lower, "move", "transfer", "shift")) {
            val moveMatch = Regex("(?i)move\\s+(.+?)\\s+to\\s+(.+)").find(segment)
                ?: Regex("(?i)(.+?)\\s+ko\\s+(.+?)\\s+mein\\s+move").find(segment)
            if (moveMatch != null) {
                val subName = moveMatch.groupValues[1].trim()
                val targetSemStr = moveMatch.groupValues[2].trim()
                val targetSemNum = parseSemesterNumber(targetSemStr)
                return AssistantCommand.MoveSubject(
                    subjectName = subName,
                    toSemesterName = if (targetSemNum == null) targetSemStr else null,
                    toSemesterNumber = targetSemNum
                )
            }
        }

        if (containsAny(lower, "clear marks", "marks khali", "reset marks", "clear total")) {
            val subName = extractSubjectNameFromQuery(segment, listOf("clear marks of", "clear marks", "marks khali karo", "reset marks"))
            if (subName.isNotBlank()) {
                val semNum = parseSemesterNumber(segment)
                return AssistantCommand.ClearSubjectMarks(subjectName = subName, targetSemesterNumber = semNum)
            }
        }

        if (containsAny(lower, "sessional", "midterm", "final")) {
            val compType = when {
                lower.contains("sessional") -> AssistantCommand.SetSubjectMarks.ComponentType.SESSIONAL
                lower.contains("midterm") -> AssistantCommand.SetSubjectMarks.ComponentType.MIDTERM
                else -> AssistantCommand.SetSubjectMarks.ComponentType.FINAL
            }
            val numMatch = Regex("(\\d+(?:\\.\\d+)?)").find(segment)
            val marksVal = numMatch?.groupValues?.get(1)?.toDoubleOrNull()
            val subName = extractSubjectNameFromQuery(segment, listOf("sessional", "midterm", "final", "of", "to", "for", "marks", "set", "kar do", "karo"))
            if (marksVal != null && subName.isNotBlank()) {
                val semNum = parseSemesterNumber(segment)
                return AssistantCommand.SetSubjectMarks(
                    subjectName = subName,
                    componentType = compType,
                    componentMarks = marksVal,
                    targetSemesterNumber = semNum
                )
            }
        }

        val flexibleAdd = parseFlexibleAddSubjectCommand(segment)
        if (flexibleAdd != null) {
            return flexibleAdd
        }

        if (containsAny(lower, "ch", "credit hours", "credits") && containsAny(lower, "update", "change", "set", "karo", "badlo")) {
            val chMatch = Regex("(\\d+(?:\\.\\d+)?)").find(segment)
            val chVal = chMatch?.groupValues?.get(1)?.toDoubleOrNull()
            val subName = extractSubjectNameFromQuery(segment, listOf("update", "change", "set", "ch of", "ch for", "ch", "credit hours", "credits", "to", "karo", "badlo"))
            if (chVal != null && subName.isNotBlank()) {
                val semNum = parseSemesterNumber(segment)
                return AssistantCommand.UpdateSubjectCreditHours(
                    subjectName = subName,
                    creditHours = chVal,
                    targetSemesterNumber = semNum
                )
            }
        }

        if (containsAny(lower, "rename", "naam badal")) {
            val matchEn = Regex("(?i)rename\\s+(.+?)\\s+to\\s+(.+)").find(segment)
            if (matchEn != null) {
                return AssistantCommand.RenameSubject(
                    subjectName = matchEn.groupValues[1].trim(),
                    newSubjectName = matchEn.groupValues[2].trim()
                )
            }
            val matchUr = Regex("(?i)(.+?)\\s+ka\\s+naam\\s+badal\\s+ke\\s+(.+?)\\s+karo").find(segment)
            if (matchUr != null) {
                return AssistantCommand.RenameSubject(
                    subjectName = matchUr.groupValues[1].trim(),
                    newSubjectName = matchUr.groupValues[2].trim()
                )
            }
        }

        if (containsAny(lower, "delete", "remove", "hatao", "mita do", "nikal do") && !containsAny(lower, "semester")) {
            val subName = extractSubjectNameFromQuery(segment, listOf("delete", "remove", "hatao", "mita do", "nikal do", "subject", "karo"))
            if (subName.isNotBlank()) {
                val semNum = parseSemesterNumber(segment)
                return AssistantCommand.DeleteSubject(
                    subjectName = subName,
                    targetSemesterNumber = semNum
                )
            }
        }

        if (containsAny(lower, "marks", "score", "total")) {
            val numMatch = Regex("(\\d+(?:\\.\\d+)?)").find(segment)
            val marksVal = numMatch?.groupValues?.get(1)?.toDoubleOrNull()
            val subName = extractSubjectNameFromQuery(segment, listOf("update", "change", "set", "marks of", "marks for", "marks", "score", "to", "kar do", "karo", "badlo", "total"))
            if (marksVal != null && subName.isNotBlank()) {
                val semNum = parseSemesterNumber(segment)
                return AssistantCommand.SetSubjectMarks(
                    subjectName = subName,
                    totalMarks = marksVal,
                    targetSemesterNumber = semNum
                )
            }
        }

        return null
    }

    private fun extractSubjectNameFromQuery(text: String, keywordsToRemove: List<String>): String {
        var result = text
        val semNum = parseSemesterNumber(text)
        if (semNum != null) {
            result = result.replace(Regex("(?i)\\b(semester|sem|\\bs\\b)\\s*$semNum\\b"), " ")
                .replace(Regex("(?i)\\b${getRomanUrduWordForNumber(semNum)}\\b"), " ")
        }

        val allRemove = keywordsToRemove + listOf("ka", "ke", "ki", "ko", "mein", "in")
        for (kw in allRemove) {
            result = result.replace(Regex("(?i)\\b$kw\\b"), " ")
        }
        result = result.replace(Regex("(\\d+(?:\\.\\d+)?)"), " ")
        return result.trim().replace(Regex("\\s+"), " ")
    }

    private fun containsAny(text: String, vararg keywords: String): Boolean {
        return keywords.any { text.contains(it) }
    }

    fun parseSemesterNumber(text: String): Int? {
        val lower = text.lowercase(Locale.US)
        val match = Regex("(?i)(?:semester|sem|\\bs\\b|semester no)\\s*(\\d+)").find(lower)
        if (match != null) return match.groupValues[1].toIntOrNull()

        val numWordMatch = Regex("(?i)\\b(\\d+)(?:st|nd|rd|th)?\\s+semester\\b").find(lower)
        if (numWordMatch != null) return numWordMatch.groupValues[1].toIntOrNull()

        if (lower.contains("1st") || lower.contains("pehla") || lower.contains("pehlay")) return 1
        if (lower.contains("2nd") || lower.contains("dusra") || lower.contains("doosra")) return 2
        if (lower.contains("3rd") || lower.contains("teesra")) return 3
        if (lower.contains("4th") || lower.contains("chautha")) return 4
        if (lower.contains("5th") || lower.contains("pachwa") || lower.contains("paanchwa")) return 5
        if (lower.contains("6th") || lower.contains("chatha")) return 6
        if (lower.contains("7th") || lower.contains("satwa")) return 7
        if (lower.contains("8th") || lower.contains("athwa")) return 8

        val trailingNum = Regex("(?i)\\bsemester\\s+(\\d+)\\b").find(lower)
        if (trailingNum != null) return trailingNum.groupValues[1].toIntOrNull()

        return null
    }

    fun capitalizeSubjectName(name: String): String {
        return name.split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.lowercase(Locale.US).replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
            }
    }

    private fun parseFlexibleAddSubjectCommand(segment: String): AssistantCommand.AddSubject? {
        val lower = segment.lowercase(Locale.US).trim()
        if (!containsAny(lower, "add", "create", "new", "insert", "put", "jodo", "shamil", "daalo", "banao")) {
            return null
        }

        var working = segment

        // 1. Extract Semester Number
        val semNum = parseSemesterNumber(working)
        if (semNum != null) {
            val semClauseRegex = Regex("(?i)\\b(in|into|to|for|of|mein|me|ke andar|ko)?\\s*(semester|sem|\\bs\\b|semester no)\\s*$semNum\\b|\\b(semester|sem|\\bs\\b|semester no)\\s*$semNum\\s*(in|into|to|for|of|mein|me|ke andar|ko)?\\b|\\b$semNum(?:st|nd|rd|th)?\\s+semester\\b")
            working = semClauseRegex.replace(working, " ")
        }

        // 2. Extract Credit Hours
        val chMatch = Regex("(?i)\\b(?:ch|credit|credits|credit hours)\\s*(\\d+(?:\\.\\d+)?)\\b|\\b(\\d+(?:\\.\\d+)?)\\s*(?:ch|credit|credits|credit hours)\\b").find(working)
        val creditHours = chMatch?.groupValues?.get(1)?.toDoubleOrNull() ?: chMatch?.groupValues?.get(2)?.toDoubleOrNull()
        if (chMatch != null) {
            working = working.replace(chMatch.value, " ")
        }

        // 3. Extract Marks
        val marksMatch = Regex("(?i)\\b(?:marks|mark|number|numbers|score|obtained)\\s*(\\d+(?:\\.\\d+)?)\\b|\\b(\\d+(?:\\.\\d+)?)\\s*(?:marks|mark|number|numbers|score|obtained)\\b").find(working)
        var marksVal = marksMatch?.groupValues?.get(1)?.toDoubleOrNull() ?: marksMatch?.groupValues?.get(2)?.toDoubleOrNull()
        if (marksMatch != null) {
            working = working.replace(marksMatch.value, " ")
        } else {
            // Check for remaining bare number in working text
            val bareNumMatch = Regex("(\\d+(?:\\.\\d+)?)").find(working)
            if (bareNumMatch != null) {
                marksVal = bareNumMatch.groupValues[1].toDoubleOrNull()
                working = working.replace(bareNumMatch.value, " ")
            }
        }

        // 4. Extract Subject Name from remaining working text
        val keywordsToRemove = listOf(
            "add", "create", "new", "insert", "put", "jodo", "shamil", "daalo", "banao", "karo", "kar do",
            "subject", "course", "paper", "marks", "mark", "number", "numbers", "ch", "credit", "credits", "hours",
            "in", "into", "to", "for", "of", "mein", "me", "ke", "ko", "ke andar"
        )

        var cleanName = working
        for (kw in keywordsToRemove) {
            cleanName = cleanName.replace(Regex("(?i)\\b$kw\\b"), " ")
        }
        cleanName = cleanName.replace(Regex("[^a-zA-Z0-9\\s]"), " ").trim().replace(Regex("\\s+"), " ")

        if (cleanName.isBlank()) return null

        val capitalizedName = capitalizeSubjectName(cleanName)

        return AssistantCommand.AddSubject(
            targetSemesterNumber = semNum,
            subjectName = capitalizedName,
            creditHours = creditHours,
            directTotalMarks = marksVal
        )
    }

    private fun getRomanUrduWordForNumber(num: Int): String {
        return when (num) {
            1 -> "pehla"
            2 -> "dusra"
            3 -> "teesra"
            4 -> "chautha"
            5 -> "pachwa"
            6 -> "chatha"
            7 -> "satwa"
            8 -> "athwa"
            else -> "$num"
        }
    }
}
