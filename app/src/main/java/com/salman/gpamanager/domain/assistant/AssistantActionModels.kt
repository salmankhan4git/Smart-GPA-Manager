package com.salman.gpamanager.domain.assistant

import com.salman.gpamanager.domain.model.SemesterRecord
import com.salman.gpamanager.domain.model.SubjectRecord

sealed interface AssistantCommand {
    data class AddSemester(
        val semesterName: String? = null,
        val semesterNumber: Int? = null
    ) : AssistantCommand

    data class RenameSemester(
        val targetSemesterName: String? = null,
        val targetSemesterNumber: Int? = null,
        val newName: String
    ) : AssistantCommand

    data class DeleteSemester(
        val targetSemesterName: String? = null,
        val targetSemesterNumber: Int? = null
    ) : AssistantCommand

    data class SetSemesterArchive(
        val targetSemesterName: String? = null,
        val targetSemesterNumber: Int? = null,
        val archive: Boolean
    ) : AssistantCommand

    data class SetSemesterCountInCgpa(
        val targetSemesterName: String? = null,
        val targetSemesterNumber: Int? = null,
        val countInCgpa: Boolean
    ) : AssistantCommand

    data class DeleteAllSubjectsInSemester(
        val targetSemesterName: String? = null,
        val targetSemesterNumber: Int? = null
    ) : AssistantCommand

    data class AddSubject(
        val targetSemesterName: String? = null,
        val targetSemesterNumber: Int? = null,
        val subjectName: String,
        val creditHours: Double? = null,
        val directTotalMarks: Double? = null
    ) : AssistantCommand

    data class RenameSubject(
        val subjectName: String,
        val newSubjectName: String,
        val targetSemesterName: String? = null,
        val targetSemesterNumber: Int? = null
    ) : AssistantCommand

    data class UpdateSubjectCreditHours(
        val subjectName: String,
        val creditHours: Double,
        val targetSemesterName: String? = null,
        val targetSemesterNumber: Int? = null
    ) : AssistantCommand

    data class SetSubjectMarks(
        val subjectName: String,
        val totalMarks: Double? = null,
        val componentType: ComponentType? = null,
        val componentMarks: Double? = null,
        val targetSemesterName: String? = null,
        val targetSemesterNumber: Int? = null
    ) : AssistantCommand {
        enum class ComponentType { SESSIONAL, MIDTERM, FINAL }
    }

    data class ClearSubjectMarks(
        val subjectName: String,
        val targetSemesterName: String? = null,
        val targetSemesterNumber: Int? = null
    ) : AssistantCommand

    data class DeleteSubject(
        val subjectName: String,
        val targetSemesterName: String? = null,
        val targetSemesterNumber: Int? = null
    ) : AssistantCommand

    data class MoveSubject(
        val subjectName: String,
        val fromSemesterName: String? = null,
        val fromSemesterNumber: Int? = null,
        val toSemesterName: String? = null,
        val toSemesterNumber: Int? = null
    ) : AssistantCommand

    data class BulkAdd(
        val targetSemesterName: String? = null,
        val targetSemesterNumber: Int? = null,
        val items: List<AddSubjectItem>
    ) : AssistantCommand {
        data class AddSubjectItem(
            val subjectName: String,
            val creditHours: Double? = null,
            val marks: Double? = null,
            val semesterName: String? = null,
            val semesterNumber: Int? = null
        )
    }
}

enum class ActionOpType {
    ADD, UPDATE, DELETE
}

data class ActionOp(
    val type: ActionOpType,
    val description: String,
    val diffText: String? = null,
    val warnings: List<String> = emptyList(),
    val targetType: TargetType,
    val semesterToInsert: SemesterRecord? = null,
    val semesterToUpdate: SemesterRecord? = null,
    val semesterToDelete: SemesterRecord? = null,
    val subjectToInsert: SubjectRecord? = null,
    val subjectToUpdate: SubjectRecord? = null,
    val subjectToDelete: SubjectRecord? = null
) {
    enum class TargetType { SEMESTER, SUBJECT }
}

data class AmbiguityCandidate(
    val id: Long,
    val title: String,
    val subtitle: String,
    val subjectName: String,
    val semesterId: Long
)

data class ActionPlan(
    val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val ops: List<ActionOp>,
    val warnings: List<String> = emptyList(),
    val skippedLines: List<String> = emptyList(),
    val ambiguityQuestion: String? = null,
    val ambiguityCandidates: List<AmbiguityCandidate> = emptyList(),
    val isBulkDelete: Boolean = false,
    val totalItemsAffected: Int = ops.size,
    val requiresExtraConfirmation: Boolean = false,
    val pendingCreateAndAddCommand: AssistantCommand? = null
)

data class UndoToken(
    val id: String = java.util.UUID.randomUUID().toString(),
    val description: String,
    val userId: Long,
    val originalSemesters: List<SemesterRecord>,
    val originalSubjects: List<SubjectRecord>
)
