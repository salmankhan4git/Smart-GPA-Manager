package com.salman.gpamanager.domain.assistant

import com.salman.gpamanager.domain.calculator.GpaCalculator
import com.salman.gpamanager.domain.model.MarksEntryMode
import com.salman.gpamanager.domain.model.SemesterRecord
import com.salman.gpamanager.domain.model.SemesterWithSubjects
import com.salman.gpamanager.domain.model.SubjectRecord
import java.util.Locale

object CommandPlanner {

    fun plan(
        commands: List<AssistantCommand>,
        semesters: List<SemesterWithSubjects>,
        userId: Long
    ): ActionPlan {
        if (commands.isEmpty()) {
            return ActionPlan(
                title = "No operations planned",
                ops = emptyList()
            )
        }

        val ops = mutableListOf<ActionOp>()
        val warnings = mutableListOf<String>()
        val skippedLines = mutableListOf<String>()
        var ambiguityQuestion: String? = null
        val ambiguityCandidates = mutableListOf<AmbiguityCandidate>()
        var isBulkDelete = false
        var requiresExtraConfirmation = false

        val existingSemesters = semesters.map { it.semester }
        val allSubjects = semesters.flatMap { summary ->
            summary.subjects.map { sub -> Pair(summary.semester, sub) }
        }

        for (cmd in commands) {
            when (cmd) {
                is AssistantCommand.AddSemester -> {
                    if (existingSemesters.size >= 20) {
                        warnings.add("Maximum limit of 20 semesters reached.")
                        continue
                    }
                    val nextNum = (existingSemesters.maxOfOrNull { it.semesterNumber } ?: 0) + 1
                    val rawName = cmd.semesterName?.trim()
                    val semName = if (rawName.isNullOrBlank()) "Semester $nextNum" else rawName
                    if (semName.length > 60) {
                        skippedLines.add("Semester name '$semName' exceeds 60 characters limit.")
                        continue
                    }
                    val newSem = SemesterRecord(
                        userId = userId,
                        name = semName,
                        semesterNumber = cmd.semesterNumber ?: nextNum
                    )
                    ops.add(
                        ActionOp(
                            type = ActionOpType.ADD,
                            description = "Add ${newSem.name} (Semester ${newSem.semesterNumber})",
                            targetType = ActionOp.TargetType.SEMESTER,
                            semesterToInsert = newSem
                        )
                    )
                }

                is AssistantCommand.RenameSemester -> {
                    val targetSem = findSemester(cmd.targetSemesterName, cmd.targetSemesterNumber, existingSemesters)
                    if (targetSem == null) {
                        skippedLines.add("Target semester not found for rename.")
                        continue
                    }
                    val newName = cmd.newName.trim()
                    if (newName.isBlank() || newName.length > 60) {
                        skippedLines.add("Invalid new semester name '$newName'.")
                        continue
                    }
                    val updatedSem = targetSem.copy(name = newName)
                    ops.add(
                        ActionOp(
                            type = ActionOpType.UPDATE,
                            description = "Rename ${targetSem.name} to $newName",
                            diffText = "${targetSem.name} ➔ $newName",
                            targetType = ActionOp.TargetType.SEMESTER,
                            semesterToUpdate = updatedSem
                        )
                    )
                }

                is AssistantCommand.DeleteSemester -> {
                    val targetSem = findSemester(cmd.targetSemesterName, cmd.targetSemesterNumber, existingSemesters)
                    if (targetSem == null) {
                        skippedLines.add("Semester not found for deletion.")
                        continue
                    }
                    val subCount = (semesters.find { it.semester.id == targetSem.id }?.subjects ?: emptyList()).size
                    val desc = "Delete ${targetSem.name} (contains $subCount subject(s))"
                    isBulkDelete = true
                    requiresExtraConfirmation = true
                    ops.add(
                        ActionOp(
                            type = ActionOpType.DELETE,
                            description = desc,
                            targetType = ActionOp.TargetType.SEMESTER,
                            semesterToDelete = targetSem
                        )
                    )
                }

                is AssistantCommand.SetSemesterArchive -> {
                    val targetSem = findSemester(cmd.targetSemesterName, cmd.targetSemesterNumber, existingSemesters)
                    if (targetSem == null) {
                        skippedLines.add("Semester not found.")
                        continue
                    }
                    val actionLabel = if (cmd.archive) "Archive" else "Unarchive"
                    ops.add(
                        ActionOp(
                            type = ActionOpType.UPDATE,
                            description = "$actionLabel ${targetSem.name}",
                            diffText = "Archived: ${targetSem.isArchived} ➔ ${cmd.archive}",
                            targetType = ActionOp.TargetType.SEMESTER,
                            semesterToUpdate = targetSem.copy(isArchived = cmd.archive)
                        )
                    )
                }

                is AssistantCommand.SetSemesterCountInCgpa -> {
                    val targetSem = findSemester(cmd.targetSemesterName, cmd.targetSemesterNumber, existingSemesters)
                    if (targetSem == null) {
                        skippedLines.add("Semester not found.")
                        continue
                    }
                    val actionLabel = if (cmd.countInCgpa) "Include in CGPA" else "Exclude from CGPA"
                    ops.add(
                        ActionOp(
                            type = ActionOpType.UPDATE,
                            description = "$actionLabel for ${targetSem.name}",
                            diffText = "Count in CGPA: ${targetSem.countInCgpa} ➔ ${cmd.countInCgpa}",
                            targetType = ActionOp.TargetType.SEMESTER,
                            semesterToUpdate = targetSem.copy(countInCgpa = cmd.countInCgpa)
                        )
                    )
                }

                is AssistantCommand.DeleteAllSubjectsInSemester -> {
                    val targetSem = findSemester(cmd.targetSemesterName, cmd.targetSemesterNumber, existingSemesters)
                    if (targetSem == null) {
                        skippedLines.add("Semester not found.")
                        continue
                    }
                    val semSubjects = (semesters.find { it.semester.id == targetSem.id }?.subjects ?: emptyList())
                    if (semSubjects.isEmpty()) {
                        skippedLines.add("${targetSem.name} has no subjects to delete.")
                        continue
                    }
                    isBulkDelete = true
                    requiresExtraConfirmation = true
                    for (sub in semSubjects) {
                        ops.add(
                            ActionOp(
                                type = ActionOpType.DELETE,
                                description = "Delete ${sub.name} from ${targetSem.name}",
                                targetType = ActionOp.TargetType.SUBJECT,
                                subjectToDelete = sub
                            )
                        )
                    }
                }

                is AssistantCommand.AddSubject -> {
                    val sem = findSemester(cmd.targetSemesterName, cmd.targetSemesterNumber, existingSemesters)
                    if (sem == null) {
                        val semNum = cmd.targetSemesterNumber ?: 1
                        val chVal = (cmd.creditHours ?: 3.0).toInt()
                        val subName = CommandParser.capitalizeSubjectName(cmd.subjectName)
                        val marksNote = if (cmd.directTotalMarks != null) "${cmd.directTotalMarks.toInt()} marks, " else ""
                        val question = "Semester $semNum does not exist. Create it and add $subName (${marksNote}CH $chVal)?"

                        return ActionPlan(
                            title = "Semester $semNum non-existent",
                            ops = emptyList(),
                            ambiguityQuestion = question,
                            pendingCreateAndAddCommand = cmd
                        )
                    }
                    val targetSem = sem
                    val semSubjects = (semesters.find { it.semester.id == targetSem.id }?.subjects ?: emptyList())
                    if (semSubjects.size >= 20) {
                        warnings.add("Maximum limit of 20 subjects in ${targetSem.name} reached.")
                        continue
                    }

                    val cleanName = CommandParser.capitalizeSubjectName(cmd.subjectName)
                    if (cleanName.isBlank() || cleanName.length > 60) {
                        skippedLines.add("Invalid subject name '$cleanName'. Must be 1 to 60 characters.")
                        continue
                    }

                    if (semSubjects.any { it.name.equals(cleanName, ignoreCase = true) }) {
                        skippedLines.add("Skipped duplicate subject '$cleanName' in ${targetSem.name}.")
                        continue
                    }

                    val ch = validateCreditHours(cmd.creditHours ?: 3.0)
                    if (ch == null) {
                        skippedLines.add("Invalid credit hours for '$cleanName'. Must be between 1 and 6.")
                        continue
                    }

                    val marks = validateMarks(cmd.directTotalMarks)
                    if (cmd.directTotalMarks != null && marks == null) {
                        skippedLines.add("Invalid marks for '$cleanName'. Must be between 0 and 100.")
                        continue
                    }

                    val newSub = SubjectRecord(
                        userId = userId,
                        semesterId = targetSem.id,
                        name = cleanName,
                        creditHours = ch,
                        entryMode = MarksEntryMode.DIRECT_TOTAL,
                        directTotalMarks = marks,
                        maxTotalMarks = 100.0,
                        isResultFinalized = true
                    )
                    val evaluated = GpaCalculator.evaluateSubject(newSub)
                    val chNote = if (cmd.creditHours == null) " (CH 3 assumed)" else ""
                    ops.add(
                        ActionOp(
                            type = ActionOpType.ADD,
                            description = "Add $cleanName to ${targetSem.name}$chNote",
                            targetType = ActionOp.TargetType.SUBJECT,
                            subjectToInsert = evaluated
                        )
                    )
                }

                is AssistantCommand.RenameSubject -> {
                    val resolved = resolveSubject(cmd.subjectName, cmd.targetSemesterName, cmd.targetSemesterNumber, allSubjects, existingSemesters)
                    if (resolved.candidates.size > 1) {
                        ambiguityQuestion = "Multiple subjects match '${cmd.subjectName}'. Select one:"
                        ambiguityCandidates.addAll(resolved.candidates)
                        continue
                    }
                    val targetPair = resolved.selected
                    if (targetPair == null) {
                        skippedLines.add("Subject '${cmd.subjectName}' not found.")
                        continue
                    }
                    val (sem, oldSub) = targetPair
                    val newName = cmd.newSubjectName.trim()
                    if (newName.isBlank() || newName.length > 60) {
                        skippedLines.add("Invalid new subject name '$newName'.")
                        continue
                    }
                    val updatedSub = GpaCalculator.evaluateSubject(oldSub.copy(name = newName))
                    ops.add(
                        ActionOp(
                            type = ActionOpType.UPDATE,
                            description = "Rename '${oldSub.name}' in ${sem.name} to '$newName'",
                            diffText = "${oldSub.name} ➔ $newName",
                            targetType = ActionOp.TargetType.SUBJECT,
                            subjectToUpdate = updatedSub
                        )
                    )
                }

                is AssistantCommand.UpdateSubjectCreditHours -> {
                    val resolved = resolveSubject(cmd.subjectName, cmd.targetSemesterName, cmd.targetSemesterNumber, allSubjects, existingSemesters)
                    if (resolved.candidates.size > 1) {
                        ambiguityQuestion = "Multiple subjects match '${cmd.subjectName}'. Select one:"
                        ambiguityCandidates.addAll(resolved.candidates)
                        continue
                    }
                    val targetPair = resolved.selected
                    if (targetPair == null) {
                        skippedLines.add("Subject '${cmd.subjectName}' not found.")
                        continue
                    }
                    val (sem, oldSub) = targetPair
                    val ch = validateCreditHours(cmd.creditHours)
                    if (ch == null) {
                        skippedLines.add("Invalid credit hours ${cmd.creditHours}. Must be between 1 and 6.")
                        continue
                    }
                    val updatedSub = GpaCalculator.evaluateSubject(oldSub.copy(creditHours = ch))
                    ops.add(
                        ActionOp(
                            type = ActionOpType.UPDATE,
                            description = "Change CH for '${oldSub.name}' in ${sem.name}",
                            diffText = "CH: ${oldSub.creditHours.toInt()} ➔ ${ch.toInt()}",
                            targetType = ActionOp.TargetType.SUBJECT,
                            subjectToUpdate = updatedSub
                        )
                    )
                }

                is AssistantCommand.SetSubjectMarks -> {
                    val resolved = resolveSubject(cmd.subjectName, cmd.targetSemesterName, cmd.targetSemesterNumber, allSubjects, existingSemesters)
                    if (resolved.candidates.size > 1) {
                        ambiguityQuestion = "Multiple subjects match '${cmd.subjectName}'. Select one:"
                        ambiguityCandidates.addAll(resolved.candidates)
                        continue
                    }
                    val targetPair = resolved.selected
                    if (targetPair == null) {
                        skippedLines.add("Subject '${cmd.subjectName}' not found.")
                        continue
                    }
                    val (sem, oldSub) = targetPair
                    val opWarnings = mutableListOf<String>()

                    var updatedSub = oldSub
                    if (cmd.totalMarks != null) {
                        val m = validateMarks(cmd.totalMarks)
                        if (m == null) {
                            skippedLines.add("Invalid marks ${cmd.totalMarks}. Must be 0 to 100.")
                            continue
                        }
                        if (oldSub.entryMode == MarksEntryMode.COMPONENT_BASED) {
                            opWarnings.add("Subject '${oldSub.name}' will be switched to Direct Total entry mode.")
                        }
                        updatedSub = oldSub.copy(
                            entryMode = MarksEntryMode.DIRECT_TOTAL,
                            directTotalMarks = m
                        )
                    } else if (cmd.componentType != null && cmd.componentMarks != null) {
                        val cm = validateMarks(cmd.componentMarks)
                        if (cm == null) {
                            skippedLines.add("Invalid component marks ${cmd.componentMarks}. Must be 0 to 100.")
                            continue
                        }
                        updatedSub = when (cmd.componentType) {
                            AssistantCommand.SetSubjectMarks.ComponentType.SESSIONAL -> oldSub.copy(entryMode = MarksEntryMode.COMPONENT_BASED, sessionalMarks = cm)
                            AssistantCommand.SetSubjectMarks.ComponentType.MIDTERM -> oldSub.copy(entryMode = MarksEntryMode.COMPONENT_BASED, midtermMarks = cm)
                            AssistantCommand.SetSubjectMarks.ComponentType.FINAL -> oldSub.copy(entryMode = MarksEntryMode.COMPONENT_BASED, finalMarks = cm)
                        }
                    }

                    val evaluated = GpaCalculator.evaluateSubject(updatedSub)
                    val oldMarksStr = if (oldSub.hasCompleteResult) GpaCalculator.formatMarks(oldSub.totalMarks) else "None"
                    val newMarksStr = if (evaluated.hasCompleteResult) GpaCalculator.formatMarks(evaluated.totalMarks) else "None"

                    ops.add(
                        ActionOp(
                            type = ActionOpType.UPDATE,
                            description = "Set marks for '${oldSub.name}' in ${sem.name}",
                            diffText = "Marks: $oldMarksStr ➔ $newMarksStr",
                            warnings = opWarnings,
                            targetType = ActionOp.TargetType.SUBJECT,
                            subjectToUpdate = evaluated
                        )
                    )
                }

                is AssistantCommand.ClearSubjectMarks -> {
                    val resolved = resolveSubject(cmd.subjectName, cmd.targetSemesterName, cmd.targetSemesterNumber, allSubjects, existingSemesters)
                    if (resolved.candidates.size > 1) {
                        ambiguityQuestion = "Multiple subjects match '${cmd.subjectName}'. Select one:"
                        ambiguityCandidates.addAll(resolved.candidates)
                        continue
                    }
                    val targetPair = resolved.selected
                    if (targetPair == null) {
                        skippedLines.add("Subject '${cmd.subjectName}' not found.")
                        continue
                    }
                    val (sem, oldSub) = targetPair
                    val updatedSub = GpaCalculator.evaluateSubject(
                        oldSub.copy(
                            sessionalMarks = null,
                            midtermMarks = null,
                            finalMarks = null,
                            directTotalMarks = null
                        )
                    )
                    ops.add(
                        ActionOp(
                            type = ActionOpType.UPDATE,
                            description = "Clear marks of '${oldSub.name}' in ${sem.name}",
                            diffText = "Marks cleared (previously ${GpaCalculator.formatMarks(oldSub.totalMarks)})",
                            targetType = ActionOp.TargetType.SUBJECT,
                            subjectToUpdate = updatedSub
                        )
                    )
                }

                is AssistantCommand.DeleteSubject -> {
                    val resolved = resolveSubject(cmd.subjectName, cmd.targetSemesterName, cmd.targetSemesterNumber, allSubjects, existingSemesters)
                    if (resolved.candidates.size > 1) {
                        ambiguityQuestion = "Multiple subjects match '${cmd.subjectName}'. Select one:"
                        ambiguityCandidates.addAll(resolved.candidates)
                        continue
                    }
                    val targetPair = resolved.selected
                    if (targetPair == null) {
                        skippedLines.add("Subject '${cmd.subjectName}' not found.")
                        continue
                    }
                    val (sem, oldSub) = targetPair
                    ops.add(
                        ActionOp(
                            type = ActionOpType.DELETE,
                            description = "Delete '${oldSub.name}' from ${sem.name}",
                            targetType = ActionOp.TargetType.SUBJECT,
                            subjectToDelete = oldSub
                        )
                    )
                }

                is AssistantCommand.MoveSubject -> {
                    val resolved = resolveSubject(cmd.subjectName, cmd.fromSemesterName, cmd.fromSemesterNumber, allSubjects, existingSemesters)
                    if (resolved.candidates.size > 1) {
                        ambiguityQuestion = "Multiple subjects match '${cmd.subjectName}'. Select one:"
                        ambiguityCandidates.addAll(resolved.candidates)
                        continue
                    }
                    val targetPair = resolved.selected
                    if (targetPair == null) {
                        skippedLines.add("Subject '${cmd.subjectName}' not found.")
                        continue
                    }
                    val (fromSem, oldSub) = targetPair
                    val toSem = findSemester(cmd.toSemesterName, cmd.toSemesterNumber, existingSemesters)
                    if (toSem == null) {
                        skippedLines.add("Destination semester not found.")
                        continue
                    }
                    val updatedSub = GpaCalculator.evaluateSubject(oldSub.copy(semesterId = toSem.id))
                    ops.add(
                        ActionOp(
                            type = ActionOpType.UPDATE,
                            description = "Move '${oldSub.name}' from ${fromSem.name} to ${toSem.name}",
                            diffText = "${fromSem.name} ➔ ${toSem.name}",
                            targetType = ActionOp.TargetType.SUBJECT,
                            subjectToUpdate = updatedSub
                        )
                    )
                }

                is AssistantCommand.BulkAdd -> {
                    val targetSem = findSemester(cmd.targetSemesterName, cmd.targetSemesterNumber, existingSemesters)
                        ?: existingSemesters.firstOrNull()
                    if (targetSem == null) {
                        warnings.add("No target semester found. Create a semester first.")
                        continue
                    }
                    var semSubjectsCount = (semesters.find { it.semester.id == targetSem.id }?.subjects ?: emptyList()).size
                    val currentSemSubjects = (semesters.find { it.semester.id == targetSem.id }?.subjects ?: emptyList()).toMutableList()

                    for (item in cmd.items) {
                        if (semSubjectsCount >= 20) {
                            warnings.add("Maximum limit of 20 subjects in ${targetSem.name} reached.")
                            break
                        }
                        val cleanName = item.subjectName.trim()
                        if (cleanName.isBlank() || cleanName.length > 60) {
                            skippedLines.add("Skipped invalid name '$cleanName'.")
                            continue
                        }
                        if (currentSemSubjects.any { it.name.equals(cleanName, ignoreCase = true) }) {
                            skippedLines.add("Skipped duplicate '$cleanName' in ${targetSem.name}.")
                            continue
                        }
                        val ch = validateCreditHours(item.creditHours ?: 3.0) ?: 3.0
                        val marks = validateMarks(item.marks)

                        val newSub = SubjectRecord(
                            userId = userId,
                            semesterId = targetSem.id,
                            name = cleanName,
                            creditHours = ch,
                            entryMode = MarksEntryMode.DIRECT_TOTAL,
                            directTotalMarks = marks,
                            maxTotalMarks = 100.0,
                            isResultFinalized = true
                        )
                        val evaluated = GpaCalculator.evaluateSubject(newSub)
                        currentSemSubjects.add(evaluated)
                        semSubjectsCount++

                        ops.add(
                            ActionOp(
                                type = ActionOpType.ADD,
                                description = "Add '$cleanName' to ${targetSem.name} (${ch.toInt()} CH, ${marks?.let { GpaCalculator.formatMarks(it) } ?: "No marks"})",
                                targetType = ActionOp.TargetType.SUBJECT,
                                subjectToInsert = evaluated
                            )
                        )
                    }
                }
            }
        }

        return ActionPlan(
            title = if (ops.isNotEmpty()) "Proposed Changes (${ops.size} operation(s))" else "Action Plan Preview",
            ops = ops,
            warnings = warnings,
            skippedLines = skippedLines,
            ambiguityQuestion = ambiguityQuestion,
            ambiguityCandidates = ambiguityCandidates,
            isBulkDelete = isBulkDelete,
            requiresExtraConfirmation = requiresExtraConfirmation
        )
    }

    private data class ResolveResult(
        val selected: Pair<SemesterRecord, SubjectRecord>? = null,
        val candidates: List<AmbiguityCandidate> = emptyList()
    )

    private fun resolveSubject(
        queryName: String,
        targetSemName: String?,
        targetSemNumber: Int?,
        allSubjects: List<Pair<SemesterRecord, SubjectRecord>>,
        existingSemesters: List<SemesterRecord>
    ): ResolveResult {
        val cleanQuery = queryName.trim().lowercase(Locale.US)

        var filtered = allSubjects
        if (targetSemNumber != null || !targetSemName.isNullOrBlank()) {
            val sem = findSemester(targetSemName, targetSemNumber, existingSemesters)
            if (sem != null) {
                filtered = filtered.filter { it.first.id == sem.id }
            }
        }

        val exactMatches = filtered.filter { it.second.name.equals(cleanQuery, ignoreCase = true) }
        if (exactMatches.size == 1) return ResolveResult(selected = exactMatches.first())
        if (exactMatches.size > 1) {
            val candidates = exactMatches.map { (sem, sub) ->
                AmbiguityCandidate(
                    id = sub.id,
                    title = sub.name,
                    subtitle = "${sem.name} • ${GpaCalculator.formatMarks(sub.totalMarks)} marks",
                    subjectName = sub.name,
                    semesterId = sem.id
                )
            }
            return ResolveResult(candidates = candidates)
        }

        val partialMatches = filtered.filter {
            it.second.name.lowercase(Locale.US).contains(cleanQuery) ||
                    (cleanQuery.length >= 3 && it.second.name.lowercase(Locale.US).startsWith(cleanQuery.take(3)))
        }

        if (partialMatches.size == 1) return ResolveResult(selected = partialMatches.first())
        if (partialMatches.size > 1) {
            val candidates = partialMatches.map { (sem, sub) ->
                AmbiguityCandidate(
                    id = sub.id,
                    title = sub.name,
                    subtitle = "${sem.name} • ${GpaCalculator.formatMarks(sub.totalMarks)} marks",
                    subjectName = sub.name,
                    semesterId = sem.id
                )
            }
            return ResolveResult(candidates = candidates)
        }

        return ResolveResult()
    }

    private fun findSemester(
        name: String?,
        number: Int?,
        semesters: List<SemesterRecord>
    ): SemesterRecord? {
        if (number != null) {
            val byNum = semesters.find { it.semesterNumber == number }
            if (byNum != null) return byNum
        }
        if (!name.isNullOrBlank()) {
            val cleanName = name.trim().lowercase(Locale.US)
            val exact = semesters.find { it.name.lowercase(Locale.US) == cleanName }
            if (exact != null) return exact

            val numMatch = Regex("\\d+").find(cleanName)?.value?.toIntOrNull()
            if (numMatch != null) {
                val byNum = semesters.find { it.semesterNumber == numMatch }
                if (byNum != null) return byNum
            }

            val partial = semesters.find { it.name.lowercase(Locale.US).contains(cleanName) }
            if (partial != null) return partial
        }
        return null
    }

    private fun validateCreditHours(ch: Double?): Double? {
        if (ch == null) return null
        if (ch in 1.0..6.0 && (ch % 0.5 == 0.0)) return ch
        return null
    }

    private fun validateMarks(marks: Double?): Double? {
        if (marks == null) return null
        if (marks in 0.0..100.0) return marks
        return null
    }
}
