package com.salman.gpamanager.data.repository

import com.salman.gpamanager.data.local.SmartGpaDatabase
import com.salman.gpamanager.data.local.encodeGpaScale
import com.salman.gpamanager.data.local.entity.BackupSnapshotEntity
import com.salman.gpamanager.data.local.entity.GpaGoalEntity
import com.salman.gpamanager.data.local.entity.SemesterEntity
import com.salman.gpamanager.data.local.entity.UserEntity
import com.salman.gpamanager.data.local.parseGpaScale
import com.salman.gpamanager.data.local.toDomain
import com.salman.gpamanager.data.local.toEntity
import com.salman.gpamanager.data.preferences.UserPreferencesDataStore
import com.salman.gpamanager.data.remote.FirebaseCloudService
import com.salman.gpamanager.data.security.PasswordHasher
import com.salman.gpamanager.domain.calculator.GpaCalculator
import com.salman.gpamanager.domain.model.AcademicOverview
import com.salman.gpamanager.domain.model.AppThemeMode
import com.salman.gpamanager.domain.model.GpaGoalConfig
import com.salman.gpamanager.domain.model.GpaScaleEntry
import com.salman.gpamanager.domain.model.MarksEntryMode
import com.salman.gpamanager.domain.model.SemesterRecord
import com.salman.gpamanager.domain.model.SemesterWithSubjects
import com.salman.gpamanager.domain.model.SubjectRecord
import com.salman.gpamanager.domain.model.UserPreferencesState
import com.salman.gpamanager.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class AcademicBackupPayload(
    val formatVersion: Int = 2,
    val exportedAt: Long = System.currentTimeMillis(),
    val userProfile: UserProfile,
    val gpaScale: List<GpaScaleEntry>? = null,
    val semesters: List<SemesterBackupEntry>,
    val goalConfig: GpaGoalConfig? = null
)

@Serializable
data class SemesterBackupEntry(
    val semester: SemesterRecord,
    val subjects: List<SubjectRecord>
)

sealed interface AuthResult {
    data class Success(val user: UserProfile, val restoredFromCloud: Boolean = false) : AuthResult
    data class Error(val message: String) : AuthResult
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AcademicRepository(
    private val database: SmartGpaDatabase,
    private val preferences: UserPreferencesDataStore,
    private val firebaseService: FirebaseCloudService
) {
    private val userDao = database.userDao()
    private val academicDao = database.academicDao()

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val activeUserIdFlow: Flow<Long?> = preferences.activeUserId
    val preferencesFlow: Flow<UserPreferencesState> = preferences.userPreferences
    val hasSeenAssistantGuide: Flow<Boolean> = preferences.hasSeenAssistantGuide

    suspend fun setHasSeenAssistantGuide(seen: Boolean) = preferences.setHasSeenAssistantGuide(seen)

    val activeUserFlow: Flow<UserProfile?> = activeUserIdFlow.flatMapLatest { userId ->
        if (userId == null) flowOf(null)
        else userDao.observeUserById(userId).map { it?.toDomain() }
    }

    fun observeSemesterSummaries(userId: Long): Flow<List<SemesterWithSubjects>> {
        return combine(
            userDao.observeUserById(userId),
            academicDao.observeSemesters(userId),
            academicDao.observeSubjects(userId)
        ) { userEntity, semesters, subjects ->
            val customScale = parseGpaScale(userEntity?.gpaScaleJson)
            val subjectsBySemester = subjects.groupBy { it.semesterId }
            semesters.map { semesterEntity ->
                val domainSem = semesterEntity.toDomain()
                val domainSubjects = (subjectsBySemester[semesterEntity.id] ?: emptyList()).map { it.toDomain() }
                GpaCalculator.summarizeSemester(domainSem, domainSubjects, customScale)
            }
        }
    }

    fun observeAcademicOverview(userId: Long): Flow<AcademicOverview> {
        return observeSemesterSummaries(userId).map { summaries ->
            GpaCalculator.buildAcademicOverview(summaries)
        }
    }

    fun observeGoalConfig(userId: Long): Flow<GpaGoalConfig> {
        return academicDao.observeGoalConfig(userId).map { entity ->
            entity?.toDomain() ?: GpaGoalConfig(userId = userId)
        }
    }

    fun observeBackups(userId: Long): Flow<List<BackupSnapshotEntity>> {
        return academicDao.observeBackups(userId)
    }

    /**
     * Checks FirebaseAuth.currentUser on startup. If signed in, ensures local Room user is active
     * and auto-restores from Firestore if local semesters are empty (new phone or reinstall).
     * Otherwise keeps a Guest session active if saved, or returns null (show Login).
     */
    suspend fun restoreSessionOnStartup(): Boolean {
        val fbUser = firebaseService.currentUser()
        if (fbUser != null) {
            var localUser = userDao.getUserByFirebaseUid(fbUser.uid)
            if (localUser == null) {
                val cloud = firebaseService.downloadBackup(fbUser.uid).getOrNull()
                val email = cloud?.email?.takeIf { it.isNotBlank() }
                    ?: fbUser.email.orEmpty().ifBlank { "${fbUser.uid}@firebase.local" }
                val fullName = cloud?.fullName?.takeIf { it.isNotBlank() }
                    ?: fbUser.displayName.orEmpty().ifBlank { email.substringBefore("@") }
                val roll = cloud?.rollNumber?.takeIf { it.isNotBlank() } ?: "N/A"
                val newId = upsertLocalFirebaseUser(fbUser.uid, fullName, roll, email)
                localUser = userDao.getUserById(newId)
            }
            if (localUser != null) {
                preferences.setActiveUserId(localUser.id)
                val existingSemesters = academicDao.getSemestersOnce(localUser.id)
                if (existingSemesters.isEmpty()) {
                    val restored = restoreBackupFromCloud(localUser.id).getOrDefault(0)
                    return restored > 0
                }
            }
            return false
        }

        val savedId = preferences.activeUserId.first()
        if (savedId != null) {
            val savedUser = userDao.getUserById(savedId)
            if (savedUser == null || !savedUser.isGuest) {
                preferences.setActiveUserId(null)
            }
        }
        return false
    }

    val rememberedAccountsFlow: Flow<List<com.salman.gpamanager.domain.model.RememberedAccount>> = preferences.rememberedAccounts

    suspend fun removeRememberedAccount(email: String) {
        preferences.removeRememberedAccount(email)
    }

    suspend fun loginWithFirebase(email: String, password: String): AuthResult {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || password.isBlank()) {
            return AuthResult.Error("Email and password are required.")
        }
        val signInRes = firebaseService.signIn(cleanEmail, password)
        val fbInfo = signInRes.getOrElse { err ->
            return AuthResult.Error(err.message ?: "Invalid email or password.")
        }

        val userId = upsertLocalFirebaseUser(
            firebaseUid = fbInfo.uid,
            fullName = fbInfo.fullName,
            rollNumber = fbInfo.rollNumber,
            email = fbInfo.email
        )
        preferences.setActiveUserId(userId)
        preferences.saveRememberedAccount(cleanEmail, fbInfo.fullName)

        var restored = false
        if (academicDao.getSemestersOnce(userId).isEmpty()) {
            val count = restoreBackupFromCloud(userId).getOrDefault(0)
            restored = count > 0
        }
        val saved = userDao.getUserById(userId)?.toDomain()
            ?: return AuthResult.Error("Unable to open local profile.")
        return AuthResult.Success(saved, restoredFromCloud = restored)
    }

    suspend fun registerWithFirebase(
        fullName: String,
        rollNumber: String,
        email: String,
        password: String,
        migrateFromGuestUserId: Long? = null
    ): AuthResult {
        val cleanName = fullName.trim()
        val cleanRoll = rollNumber.trim()
        val cleanEmail = email.trim()

        if (cleanName.isBlank()) return AuthResult.Error("Full name is required.")
        if (cleanRoll.isBlank()) return AuthResult.Error("Roll number is required.")
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return AuthResult.Error("Enter a valid email address.")
        }
        if (password.length < 6) {
            return AuthResult.Error("Password must be at least 6 characters.")
        }

        val regRes = firebaseService.register(cleanName, cleanRoll, cleanEmail, password)
        val fbInfo = regRes.getOrElse { err ->
            return AuthResult.Error(err.message ?: "Registration failed.")
        }

        val newUserId = upsertLocalFirebaseUser(
            firebaseUid = fbInfo.uid,
            fullName = fbInfo.fullName,
            rollNumber = fbInfo.rollNumber,
            email = fbInfo.email
        )

        if (migrateFromGuestUserId != null && migrateFromGuestUserId != newUserId) {
            migrateGuestData(guestUserId = migrateFromGuestUserId, targetUserId = newUserId)
        }

        preferences.setActiveUserId(newUserId)
        preferences.saveRememberedAccount(cleanEmail, cleanName)
        syncBackupToCloud(newUserId)

        val saved = userDao.getUserById(newUserId)?.toDomain()
            ?: return AuthResult.Error("Failed to create local profile.")
        return AuthResult.Success(saved)
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        val clean = email.trim()
        if (!clean.contains("@") || !clean.contains(".")) {
            return Result.failure(IllegalArgumentException("Enter a valid email address."))
        }
        return firebaseService.sendPasswordResetEmail(clean)
    }

    suspend fun enterGuestMode(): UserProfile {
        var guest = userDao.getGuestUser()
        val guestId = if (guest == null) {
            val id = userDao.insertUser(
                UserEntity(
                    firebaseUid = null,
                    isGuest = true,
                    fullName = "Guest Student",
                    rollNumber = "GUEST",
                    gmail = "guest@offline.local"
                )
            )
            academicDao.upsertGoalConfig(GpaGoalEntity(userId = id))
            guest = userDao.getUserById(id)
            id
        } else {
            guest.id
        }

        if (academicDao.getSemestersOnce(guestId).isEmpty()) {
            createDefaultSemester(guestId)
        }

        preferences.setActiveUserId(guestId)
        return userDao.getUserById(guestId)!!.toDomain()
    }

    private suspend fun migrateGuestData(guestUserId: Long, targetUserId: Long) {
        val guestUser = userDao.getUserById(guestUserId) ?: return
        val guestSemesters = academicDao.getSemestersOnce(guestUserId)
        val guestSubjects = academicDao.getSubjectsOnce(guestUserId)
        val guestGoal = academicDao.getGoalConfigOnce(guestUserId)
        val customScale = parseGpaScale(guestUser.gpaScaleJson)

        val bySem = guestSubjects.groupBy { it.semesterId }
        val pairs = guestSemesters.map { sem ->
            val subs = (bySem[sem.id] ?: emptyList()).map { sub ->
                GpaCalculator.evaluateSubject(sub.toDomain(), customScale).toEntity()
            }
            sem to subs
        }
        academicDao.replaceUserAcademicData(
            userId = targetUserId,
            semestersWithSubjects = pairs,
            goal = guestGoal
        )
        if (guestUser.gpaScaleJson != null) {
            userDao.updateGpaScale(targetUserId, guestUser.gpaScaleJson)
        }
    }

    private suspend fun upsertLocalFirebaseUser(
        firebaseUid: String,
        fullName: String,
        rollNumber: String,
        email: String
    ): Long {
        val byUid = userDao.getUserByFirebaseUid(firebaseUid)
        if (byUid != null) {
            userDao.updateProfile(byUid.id, fullName, rollNumber, email)
            return byUid.id
        }
        val byEmail = userDao.getUserByGmail(email)
        if (byEmail != null && !byEmail.isGuest) {
            userDao.deleteUserById(byEmail.id)
        }
        val id = userDao.insertUser(
            UserEntity(
                firebaseUid = firebaseUid,
                isGuest = false,
                fullName = fullName,
                rollNumber = rollNumber,
                gmail = email
            )
        )
        academicDao.upsertGoalConfig(GpaGoalEntity(userId = id))
        return id
    }

    suspend fun logout() {
        val activeId = preferences.activeUserId.first()
        val user = activeId?.let { userDao.getUserById(it) }
        if (user != null && !user.isGuest) {
            firebaseService.signOut()
            // Clear local non-guest data safely; next login restores from Firestore
            userDao.deleteUserById(user.id)
        }
        preferences.setActiveUserId(null)
    }

    suspend fun updateUserProfile(
        userId: Long,
        fullName: String,
        rollNumber: String,
        gmail: String
    ): Result<Unit> = runCatching {
        val cleanName = fullName.trim()
        val cleanRoll = rollNumber.trim()
        val cleanGmail = gmail.trim().lowercase()
        require(cleanName.isNotBlank()) { "Full name required." }
        require(cleanRoll.isNotBlank()) { "Roll number required." }
        require(cleanGmail.contains("@") && cleanGmail.contains(".")) { "Valid email required." }

        val current = userDao.getUserById(userId) ?: error("User not found.")
        userDao.updateProfile(userId, cleanName, cleanRoll, cleanGmail)
        if (!current.isGuest && !current.firebaseUid.isNullOrBlank()) {
            firebaseService.updateProfileMetadata(current.firebaseUid, cleanName, cleanRoll, cleanGmail)
        }
    }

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
        totalDegreeCredits: Int? = null
    ): Result<Unit> = runCatching {
        userDao.updateExtendedProfile(
            userId,
            fullName.trim(),
            rollNumber.trim(),
            gmail.trim(),
            fatherName.trim(),
            cnicNumber.trim(),
            department.trim(),
            session.trim(),
            degreeName.trim(),
            universityName.trim(),
            location.trim(),
            totalDegreeCredits
        )
    }

    suspend fun updateTotalDegreeCredits(userId: Long, totalCredits: Int?): Result<Unit> = runCatching {
        userDao.updateTotalDegreeCredits(userId, totalCredits)
    }

    suspend fun updatePassword(
        userId: Long,
        currentPassword: String,
        newPassword: String
    ): Result<Unit> {
        val user = userDao.getUserById(userId)
            ?: return Result.failure(IllegalStateException("User not found."))
        if (user.isGuest) {
            return Result.failure(IllegalStateException("Create an account to set a password."))
        }
        if (newPassword.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
        }
        return firebaseService.updatePassword(currentPassword, newPassword)
    }

    // One-tap Semester & Subject creation (Phase 2)
    suspend fun createDefaultSemester(userId: Long): Long {
        val user = userDao.getUserById(userId)
        val existing = academicDao.getSemestersOnce(userId)
        val nextNum = (existing.maxOfOrNull { it.semesterNumber } ?: 0) + 1
        val semId = academicDao.insertSemester(
            SemesterEntity(
                userId = userId,
                name = "Semester $nextNum",
                semesterNumber = nextNum
            )
        )
        // Guest mode keeps default 6 subjects; logged-in users start empty (Task 5)
        if (user?.isGuest == true) {
            val customScale = parseGpaScale(user.gpaScaleJson)
            for (i in 1..6) {
                val evaluated = GpaCalculator.evaluateSubject(
                    SubjectRecord(
                        userId = userId,
                        semesterId = semId,
                        name = "Subject $i",
                        creditHours = 3.0,
                        entryMode = MarksEntryMode.DIRECT_TOTAL,
                        directTotalMarks = null,
                        maxTotalMarks = 100.0,
                        isResultFinalized = true
                    ),
                    customScale
                )
                academicDao.insertSubject(evaluated.toEntity())
            }
        }
        return semId
    }

    suspend fun createDefaultSubject(userId: Long, semesterId: Long): Long {
        val existing = academicDao.getSubjectsOnce(userId).count { it.semesterId == semesterId }
        val customScale = parseGpaScale(userDao.getUserById(userId)?.gpaScaleJson)
        val evaluated = GpaCalculator.evaluateSubject(
            SubjectRecord(
                userId = userId,
                semesterId = semesterId,
                name = "Subject ${existing + 1}",
                creditHours = 3.0,
                entryMode = MarksEntryMode.DIRECT_TOTAL,
                directTotalMarks = null,
                maxTotalMarks = 100.0,
                isResultFinalized = true
            ),
            customScale
        )
        return academicDao.insertSubject(evaluated.toEntity())
    }

    suspend fun saveSemester(semester: SemesterRecord): Long {
        val clean = semester.copy(name = semester.name.trim())
        return if (clean.id == 0L) {
            academicDao.insertSemester(clean.toEntity())
        } else {
            academicDao.updateSemester(clean.toEntity())
            clean.id
        }
    }

    suspend fun setSemesterArchived(userId: Long, semesterId: Long, archived: Boolean) {
        academicDao.setSemesterArchived(userId, semesterId, archived)
    }

    suspend fun deleteSemester(userId: Long, semesterId: Long) {
        academicDao.deleteSemester(userId, semesterId)
    }

    suspend fun saveSubject(subject: SubjectRecord): Long {
        val customScale = parseGpaScale(userDao.getUserById(subject.userId)?.gpaScaleJson)
        val evaluated = GpaCalculator.evaluateSubject(
            subject.copy(
                name = subject.name.trim(),
                updatedAt = System.currentTimeMillis()
            ),
            customScale
        )
        return if (evaluated.id == 0L) {
            academicDao.insertSubject(evaluated.toEntity())
        } else {
            academicDao.updateSubject(evaluated.toEntity())
            evaluated.id
        }
    }

    suspend fun deleteSubject(userId: Long, subjectId: Long) {
        academicDao.deleteSubject(userId, subjectId)
    }

    suspend fun saveGoalConfig(goal: GpaGoalConfig) {
        academicDao.upsertGoalConfig(
            goal.copy(updatedAt = System.currentTimeMillis()).toEntity()
        )
    }

    // GPA Scale (Task 6: Direct access without PIN)
    suspend fun saveGpaScale(userId: Long, entries: List<GpaScaleEntry>?) {
        val clean = entries?.sortedByDescending { it.minMarks }
        userDao.updateGpaScale(userId, encodeGpaScale(clean))
        recalculateAllSubjectsForUser(userId, clean)
    }

    private suspend fun recalculateAllSubjectsForUser(
        userId: Long,
        customScale: List<GpaScaleEntry>?
    ) {
        val subjects = academicDao.getSubjectsOnce(userId)
        val updated = subjects.map { entity ->
            GpaCalculator.evaluateSubject(entity.toDomain(), customScale).toEntity()
        }
        academicDao.updateSubjectsBatch(updated)
    }

    suspend fun setThemeMode(mode: AppThemeMode) = preferences.setThemeMode(mode)
    suspend fun setUseDynamicColors(enabled: Boolean) = preferences.setUseDynamicColors(enabled)
    suspend fun setGpaDecimalPlaces(places: Int) = preferences.setGpaDecimalPlaces(places)
    suspend fun setCompactDashboard(compact: Boolean) = preferences.setCompactDashboard(compact)
    suspend fun setAssistantFabYRatio(ratio: Float) = preferences.setAssistantFabYRatio(ratio)

    // Backup JSON & Cloud Backup (Phase 7)
    suspend fun exportBackupJson(userId: Long): Result<String> = runCatching {
        val user = userDao.getUserById(userId)?.toDomain() ?: error("User not found.")
        val semesters = academicDao.getSemestersOnce(userId)
        val subjects = academicDao.getSubjectsOnce(userId)
        val subjectsBySem = subjects.groupBy { it.semesterId }
        val entries = semesters.map { sem ->
            SemesterBackupEntry(
                semester = sem.toDomain(),
                subjects = (subjectsBySem[sem.id] ?: emptyList()).map { it.toDomain() }
            )
        }
        val goal = academicDao.getGoalConfigOnce(userId)?.toDomain()
        val payload = AcademicBackupPayload(
            userProfile = user,
            gpaScale = user.gpaScale,
            semesters = entries,
            goalConfig = goal
        )
        json.encodeToString(payload)
    }

    suspend fun saveLocalBackupSnapshot(userId: Long, label: String): Result<Long> = runCatching {
        val payloadJson = exportBackupJson(userId).getOrThrow()
        academicDao.insertBackup(
            BackupSnapshotEntity(
                userId = userId,
                label = label.ifBlank { "Snapshot" },
                payloadJson = payloadJson
            )
        )
    }

    suspend fun restoreFromBackupJson(userId: Long, rawJson: String): Result<Int> = runCatching {
        val payload = json.decodeFromString<AcademicBackupPayload>(rawJson)
        val restoredScale = payload.gpaScale ?: payload.userProfile.gpaScale
        if (restoredScale != null) {
            userDao.updateGpaScale(userId, encodeGpaScale(restoredScale))
        }
        val mappedSemesters = payload.semesters.map { entry ->
            val semEntity = entry.semester.copy(id = 0L, userId = userId).toEntity()
            val subEntities = entry.subjects.map { sub ->
                GpaCalculator.evaluateSubject(sub.copy(id = 0L, userId = userId), restoredScale).toEntity()
            }
            semEntity to subEntities
        }
        academicDao.replaceUserAcademicData(
            userId = userId,
            semestersWithSubjects = mappedSemesters,
            goal = payload.goalConfig?.copy(userId = userId)?.toEntity()
        )
        mappedSemesters.size
    }

    suspend fun deleteBackupSnapshot(userId: Long, backupId: Long) {
        academicDao.deleteBackup(userId, backupId)
    }

    suspend fun sendFeedback(userId: Long, message: String): Result<Unit> {
        val user = userDao.getUserById(userId)
            ?: return Result.failure(IllegalStateException("User not found."))
        if (user.isGuest || user.firebaseUid.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Feedback is for registered accounts only."))
        }
        return firebaseService.sendFeedback(
            uid = user.firebaseUid,
            email = user.gmail,
            name = user.fullName,
            roll = user.rollNumber,
            message = message
        )
    }

    suspend fun syncBackupToCloud(userId: Long): Result<Long> {
        val user = userDao.getUserById(userId)
            ?: return Result.failure(IllegalStateException("User not found."))
        if (user.isGuest || user.firebaseUid.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Guest data is local only."))
        }
        val payloadJson = exportBackupJson(userId).getOrElse { return Result.failure(it) }
        val res = firebaseService.uploadBackup(
            uid = user.firebaseUid,
            fullName = user.fullName,
            rollNumber = user.rollNumber,
            email = user.gmail,
            backupJson = payloadJson
        )
        res.onSuccess { syncedAt ->
            userDao.updateLastSyncedAt(userId, syncedAt)
        }
        return res
    }

    suspend fun restoreBackupFromCloud(userId: Long): Result<Int> {
        val user = userDao.getUserById(userId)
            ?: return Result.failure(IllegalStateException("User not found."))
        if (user.isGuest || user.firebaseUid.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Guest data is local only."))
        }
        val snap = firebaseService.downloadBackup(user.firebaseUid).getOrElse {
            return Result.failure(it)
        }
        val backupJson = snap.backupJson
        if (backupJson.isNullOrBlank()) {
            return Result.success(0)
        }
        val count = restoreFromBackupJson(userId, backupJson).getOrElse {
            return Result.failure(it)
        }
        userDao.updateLastSyncedAt(userId, snap.updatedAtMillis ?: System.currentTimeMillis())
        return Result.success(count)
    }
}
