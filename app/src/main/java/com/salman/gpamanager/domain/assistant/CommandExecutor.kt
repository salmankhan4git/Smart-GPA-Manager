package com.salman.gpamanager.domain.assistant

import androidx.room.withTransaction
import com.salman.gpamanager.data.local.SmartGpaDatabase
import com.salman.gpamanager.data.local.toDomain
import com.salman.gpamanager.data.local.toEntity

object CommandExecutor {

    suspend fun executePlan(
        database: SmartGpaDatabase,
        userId: Long,
        plan: ActionPlan
    ): UndoToken {
        val academicDao = database.academicDao()

        return database.withTransaction {
            val origSemesters = academicDao.getSemestersOnce(userId).map { it.toDomain() }
            val origSubjects = academicDao.getSubjectsOnce(userId).map { it.toDomain() }

            for (op in plan.ops) {
                when (op.type) {
                    ActionOpType.ADD -> {
                        op.semesterToInsert?.let { sem ->
                            academicDao.insertSemester(sem.copy(userId = userId).toEntity())
                        }
                        op.subjectToInsert?.let { sub ->
                            academicDao.insertSubject(sub.copy(userId = userId).toEntity())
                        }
                    }
                    ActionOpType.UPDATE -> {
                        op.semesterToUpdate?.let { sem ->
                            academicDao.updateSemester(sem.copy(userId = userId).toEntity())
                        }
                        op.subjectToUpdate?.let { sub ->
                            academicDao.updateSubject(sub.copy(userId = userId).toEntity())
                        }
                    }
                    ActionOpType.DELETE -> {
                        op.semesterToDelete?.let { sem ->
                            academicDao.deleteSemester(userId, sem.id)
                        }
                        op.subjectToDelete?.let { sub ->
                            academicDao.deleteSubject(userId, sub.id)
                        }
                    }
                }
            }

            UndoToken(
                description = plan.title,
                userId = userId,
                originalSemesters = origSemesters,
                originalSubjects = origSubjects
            )
        }
    }

    suspend fun undo(
        database: SmartGpaDatabase,
        token: UndoToken
    ) {
        val academicDao = database.academicDao()
        val userId = token.userId

        database.withTransaction {
            academicDao.deleteAllSubjectsForUser(userId)
            academicDao.deleteAllSemestersForUser(userId)

            for (sem in token.originalSemesters) {
                academicDao.insertSemester(sem.copy(userId = userId).toEntity())
            }
            for (sub in token.originalSubjects) {
                academicDao.insertSubject(sub.copy(userId = userId).toEntity())
            }
        }
    }
}
