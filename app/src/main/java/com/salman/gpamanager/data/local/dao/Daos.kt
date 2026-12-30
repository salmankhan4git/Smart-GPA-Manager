package com.salman.gpamanager.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.salman.gpamanager.data.local.entity.BackupSnapshotEntity
import com.salman.gpamanager.data.local.entity.GpaGoalEntity
import com.salman.gpamanager.data.local.entity.SemesterEntity
import com.salman.gpamanager.data.local.entity.SubjectEntity
import com.salman.gpamanager.data.local.entity.UserEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserEntity): Long

    @Query("SELECT * FROM users WHERE firebaseUid = :firebaseUid LIMIT 1")
    suspend fun getUserByFirebaseUid(firebaseUid: String): UserEntity?

    @Query("SELECT * FROM users WHERE isGuest = 1 LIMIT 1")
    suspend fun getGuestUser(): UserEntity?

    @Query("SELECT * FROM users WHERE LOWER(gmail) = LOWER(:gmail) LIMIT 1")
    suspend fun getUserByGmail(gmail: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun getUserById(userId: Long): UserEntity?

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    fun observeUserById(userId: Long): Flow<UserEntity?>

    @Query("UPDATE users SET fullName = :fullName, rollNumber = :rollNumber, gmail = :gmail WHERE id = :userId")
    suspend fun updateProfile(userId: Long, fullName: String, rollNumber: String, gmail: String)

    @Query("UPDATE users SET fullName = :fullName, rollNumber = :rollNumber, gmail = :gmail, fatherName = :fatherName, cnicNumber = :cnicNumber, department = :department, session = :session, degreeName = :degreeName, universityName = :universityName, location = :location, totalDegreeCredits = :totalDegreeCredits WHERE id = :userId")
    suspend fun updateExtendedProfile(
        userId: Long,
        fullName: String,
        rollNumber: String,
        gmail: String,
        fatherName: String,
        cnicNumber: String,
        department: String,
        session: String,
        degreeName: String,
        universityName: String,
        location: String,
        totalDegreeCredits: Int?
    )

    @Query("UPDATE users SET totalDegreeCredits = :totalCredits WHERE id = :userId")
    suspend fun updateTotalDegreeCredits(userId: Long, totalCredits: Int?)

    @Query("UPDATE users SET gpaScaleJson = :gpaScaleJson WHERE id = :userId")
    suspend fun updateGpaScale(userId: Long, gpaScaleJson: String?)

    @Query("UPDATE users SET scalePinHash = :pinHash, scalePinSalt = :pinSalt WHERE id = :userId")
    suspend fun updateScalePin(userId: Long, pinHash: String, pinSalt: String)

    @Query("UPDATE users SET lastSyncedAt = :syncedAt WHERE id = :userId")
    suspend fun updateLastSyncedAt(userId: Long, syncedAt: Long?)

    @Query("DELETE FROM users WHERE id = :userId")
    suspend fun deleteUserById(userId: Long)
}

@Dao
interface AcademicDao {
    @Query(
        """
        SELECT * FROM semesters 
        WHERE userId = :userId 
        ORDER BY semesterNumber ASC, COALESCE(startDateMillis, 9223372036854775807) ASC, createdAt ASC
        """
    )
    fun observeSemesters(userId: Long): Flow<List<SemesterEntity>>

    @Query(
        """
        SELECT * FROM semesters 
        WHERE userId = :userId 
        ORDER BY semesterNumber ASC, COALESCE(startDateMillis, 9223372036854775807) ASC, createdAt ASC
        """
    )
    suspend fun getSemestersOnce(userId: Long): List<SemesterEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSemester(semester: SemesterEntity): Long

    @Update
    suspend fun updateSemester(semester: SemesterEntity)

    @Query("UPDATE semesters SET isArchived = :archived WHERE id = :semesterId AND userId = :userId")
    suspend fun setSemesterArchived(userId: Long, semesterId: Long, archived: Boolean)

    @Query("DELETE FROM semesters WHERE id = :semesterId AND userId = :userId")
    suspend fun deleteSemester(userId: Long, semesterId: Long)

    @Query("SELECT * FROM subjects WHERE userId = :userId ORDER BY id ASC")
    fun observeSubjects(userId: Long): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects WHERE userId = :userId ORDER BY id ASC")
    suspend fun getSubjectsOnce(userId: Long): List<SubjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubject(subject: SubjectEntity): Long

    @Update
    suspend fun updateSubject(subject: SubjectEntity)

    @Query("DELETE FROM subjects WHERE id = :subjectId AND userId = :userId")
    suspend fun deleteSubject(userId: Long, subjectId: Long)

    @Query("SELECT * FROM gpa_goals WHERE userId = :userId LIMIT 1")
    fun observeGoalConfig(userId: Long): Flow<GpaGoalEntity?>

    @Query("SELECT * FROM gpa_goals WHERE userId = :userId LIMIT 1")
    suspend fun getGoalConfigOnce(userId: Long): GpaGoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoalConfig(goal: GpaGoalEntity)

    @Query("SELECT * FROM backup_snapshots WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeBackups(userId: Long): Flow<List<BackupSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBackup(backup: BackupSnapshotEntity): Long

    @Query("DELETE FROM backup_snapshots WHERE id = :backupId AND userId = :userId")
    suspend fun deleteBackup(userId: Long, backupId: Long)

    @Query("DELETE FROM subjects WHERE userId = :userId")
    suspend fun deleteAllSubjectsForUser(userId: Long)

    @Query("DELETE FROM semesters WHERE userId = :userId")
    suspend fun deleteAllSemestersForUser(userId: Long)

    @Transaction
    suspend fun replaceUserAcademicData(
        userId: Long,
        semestersWithSubjects: List<Pair<SemesterEntity, List<SubjectEntity>>>,
        goal: GpaGoalEntity?
    ) {
        deleteAllSubjectsForUser(userId)
        deleteAllSemestersForUser(userId)
        for ((semester, subjects) in semestersWithSubjects) {
            val newSemesterId = insertSemester(semester.copy(id = 0L, userId = userId))
            for (subject in subjects) {
                insertSubject(subject.copy(id = 0L, userId = userId, semesterId = newSemesterId))
            }
        }
        if (goal != null) {
            upsertGoalConfig(goal.copy(userId = userId))
        }
    }

    @Transaction
    suspend fun updateSubjectsBatch(subjects: List<SubjectEntity>) {
        subjects.forEach { updateSubject(it) }
    }
}
