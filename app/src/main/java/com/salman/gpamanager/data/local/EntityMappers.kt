package com.salman.gpamanager.data.local

import com.salman.gpamanager.data.local.entity.GpaGoalEntity
import com.salman.gpamanager.data.local.entity.SemesterEntity
import com.salman.gpamanager.data.local.entity.SubjectEntity
import com.salman.gpamanager.data.local.entity.UserEntity
import com.salman.gpamanager.domain.calculator.GpaCalculator
import com.salman.gpamanager.domain.model.GpaGoalConfig
import com.salman.gpamanager.domain.model.GpaScaleEntry
import com.salman.gpamanager.domain.model.SemesterRecord
import com.salman.gpamanager.domain.model.SubjectRecord
import com.salman.gpamanager.domain.model.UserProfile
import kotlinx.serialization.json.Json

private val mapperJson = Json { ignoreUnknownKeys = true }

fun parseGpaScale(rawJson: String?): List<GpaScaleEntry>? {
    if (rawJson.isNullOrBlank()) return null
    return runCatching { mapperJson.decodeFromString<List<GpaScaleEntry>>(rawJson) }
        .getOrNull()
        ?.takeIf { it.isNotEmpty() }
}

fun encodeGpaScale(scale: List<GpaScaleEntry>?): String? {
    if (scale.isNullOrEmpty()) return null
    return mapperJson.encodeToString(scale)
}

fun UserEntity.toDomain(): UserProfile = UserProfile(
    id = id,
    firebaseUid = firebaseUid,
    isGuest = isGuest,
    fullName = fullName,
    rollNumber = rollNumber,
    gmail = gmail,
    fatherName = fatherName,
    cnicNumber = cnicNumber,
    department = department,
    session = session,
    degreeName = degreeName,
    universityName = universityName,
    location = location,
    totalDegreeCredits = totalDegreeCredits,
    gpaScale = parseGpaScale(gpaScaleJson),
    lastSyncedAt = lastSyncedAt,
    createdAt = createdAt
)

fun SemesterEntity.toDomain(): SemesterRecord = SemesterRecord(
    id = id,
    userId = userId,
    name = name,
    semesterNumber = semesterNumber,
    startDateMillis = startDateMillis,
    endDateMillis = endDateMillis,
    midtermDateMillis = midtermDateMillis,
    finalDateMillis = finalDateMillis,
    isArchived = isArchived,
    countInCgpa = countInCgpa,
    createdAt = createdAt
)

fun SemesterRecord.toEntity(): SemesterEntity = SemesterEntity(
    id = id,
    userId = userId,
    name = name,
    semesterNumber = semesterNumber,
    startDateMillis = startDateMillis,
    endDateMillis = endDateMillis,
    midtermDateMillis = midtermDateMillis,
    finalDateMillis = finalDateMillis,
    isArchived = isArchived,
    countInCgpa = countInCgpa,
    createdAt = createdAt
)

fun SubjectEntity.toDomain(): SubjectRecord = SubjectRecord(
    id = id,
    userId = userId,
    semesterId = semesterId,
    name = name,
    creditHours = creditHours,
    entryMode = entryMode,
    sessionalMarks = sessionalMarks,
    midtermMarks = midtermMarks,
    finalMarks = finalMarks,
    directTotalMarks = directTotalMarks,
    maxSessionalMarks = maxSessionalMarks,
    maxMidtermMarks = maxMidtermMarks,
    maxFinalMarks = maxFinalMarks,
    maxTotalMarks = maxTotalMarks,
    isResultFinalized = isResultFinalized,
    totalMarks = totalMarks,
    percentage = GpaCalculator.calculatePercentage(totalMarks, maxTotalMarks),
    calculatedGpa = calculatedGpa,
    gradeLetter = gradeLetter,
    updatedAt = updatedAt
)

fun SubjectRecord.toEntity(): SubjectEntity = SubjectEntity(
    id = id,
    userId = userId,
    semesterId = semesterId,
    name = name,
    creditHours = creditHours,
    entryMode = entryMode,
    sessionalMarks = sessionalMarks,
    midtermMarks = midtermMarks,
    finalMarks = finalMarks,
    directTotalMarks = directTotalMarks,
    maxSessionalMarks = maxSessionalMarks,
    maxMidtermMarks = maxMidtermMarks,
    maxFinalMarks = maxFinalMarks,
    maxTotalMarks = maxTotalMarks,
    isResultFinalized = isResultFinalized,
    totalMarks = totalMarks,
    calculatedGpa = calculatedGpa,
    gradeLetter = gradeLetter,
    updatedAt = updatedAt
)

fun GpaGoalEntity.toDomain(): GpaGoalConfig = GpaGoalConfig(
    userId = userId,
    targetCgpa = targetCgpa,
    targetNextSemesterGpa = targetNextSemesterGpa,
    plannedUpcomingCredits = plannedUpcomingCredits,
    goalNotificationsEnabled = goalNotificationsEnabled,
    examRemindersEnabled = examRemindersEnabled,
    updatedAt = updatedAt
)

fun GpaGoalConfig.toEntity(): GpaGoalEntity = GpaGoalEntity(
    userId = userId,
    targetCgpa = targetCgpa,
    targetNextSemesterGpa = targetNextSemesterGpa,
    plannedUpcomingCredits = plannedUpcomingCredits,
    goalNotificationsEnabled = goalNotificationsEnabled,
    examRemindersEnabled = examRemindersEnabled,
    updatedAt = updatedAt
)
