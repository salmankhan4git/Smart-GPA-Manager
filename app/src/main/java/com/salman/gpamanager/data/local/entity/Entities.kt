package com.salman.gpamanager.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.salman.gpamanager.domain.model.MarksEntryMode

@Entity(
    tableName = "users",
    indices = [
        Index(value = ["gmail"], unique = true),
        Index(value = ["firebaseUid"])
    ]
)
data class UserEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val firebaseUid: String? = null,
    val isGuest: Boolean = false,
    val fullName: String,
    val rollNumber: String,
    val gmail: String,
    val fatherName: String = "",
    val cnicNumber: String = "",
    val department: String = "",
    val session: String = "",
    val degreeName: String = "",
    val universityName: String = "",
    val location: String = "",
    val totalDegreeCredits: Int? = null,
    val passwordHash: String = "",
    val passwordSalt: String = "",
    val gpaScaleJson: String? = null,
    val scalePinHash: String? = null,
    val scalePinSalt: String? = null,
    val lastSyncedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "semesters",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["userId"])]
)
data class SemesterEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val userId: Long,
    val name: String,
    val semesterNumber: Int,
    val startDateMillis: Long? = null,
    val endDateMillis: Long? = null,
    val midtermDateMillis: Long? = null,
    val finalDateMillis: Long? = null,
    val isArchived: Boolean = false,
    val countInCgpa: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "subjects",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SemesterEntity::class,
            parentColumns = ["id"],
            childColumns = ["semesterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["userId"]), Index(value = ["semesterId"])]
)
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val userId: Long,
    val semesterId: Long,
    val name: String,
    val creditHours: Double,
    val entryMode: MarksEntryMode = MarksEntryMode.DIRECT_TOTAL,
    val sessionalMarks: Double? = null,
    val midtermMarks: Double? = null,
    val finalMarks: Double? = null,
    val directTotalMarks: Double? = null,
    val maxSessionalMarks: Double = 25.0,
    val maxMidtermMarks: Double = 25.0,
    val maxFinalMarks: Double = 50.0,
    val maxTotalMarks: Double = 100.0,
    val isResultFinalized: Boolean = true,
    val totalMarks: Double = 0.0,
    val calculatedGpa: Double = 0.0,
    val gradeLetter: String = "-",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "gpa_goals",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class GpaGoalEntity(
    @PrimaryKey
    val userId: Long,
    val targetCgpa: Double = 3.5,
    val targetNextSemesterGpa: Double = 3.6,
    val plannedUpcomingCredits: Double = 15.0,
    val goalNotificationsEnabled: Boolean = true,
    val examRemindersEnabled: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "backup_snapshots",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["userId"])]
)
data class BackupSnapshotEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val userId: Long,
    val label: String,
    val payloadJson: String,
    val createdAt: Long = System.currentTimeMillis()
)
