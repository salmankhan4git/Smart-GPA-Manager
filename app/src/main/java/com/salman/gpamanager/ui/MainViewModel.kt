package com.salman.gpamanager.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.salman.gpamanager.SmartGpaApplication
import com.salman.gpamanager.data.export.PdfExporter
import com.salman.gpamanager.data.export.XlsxExporter
import com.salman.gpamanager.data.local.entity.BackupSnapshotEntity
import com.salman.gpamanager.data.repository.AuthResult
import com.salman.gpamanager.domain.calculator.GpaCalculator
import com.salman.gpamanager.domain.model.AcademicOverview
import com.salman.gpamanager.domain.model.AppThemeMode
import com.salman.gpamanager.domain.model.GpaGoalConfig
import com.salman.gpamanager.domain.model.GpaScaleEntry
import com.salman.gpamanager.domain.model.HypotheticalSubject
import com.salman.gpamanager.domain.model.SemesterRecord
import com.salman.gpamanager.domain.model.SemesterWithSubjects
import com.salman.gpamanager.domain.model.SubjectRecord
import com.salman.gpamanager.domain.model.SubjectSortOption
import com.salman.gpamanager.domain.model.UserPreferencesState
import com.salman.gpamanager.domain.model.UserProfile
import com.salman.gpamanager.worker.AcademicReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class MainUiState(
    val isLoadingSession: Boolean = true,
    val activeUser: UserProfile? = null,
    val rememberedAccounts: List<com.salman.gpamanager.domain.model.RememberedAccount> = emptyList(),
    val preferences: UserPreferencesState = UserPreferencesState(),
    val semesters: List<SemesterWithSubjects> = emptyList(),
    val overview: AcademicOverview = GpaCalculator.buildAcademicOverview(emptyList()),
    val goalConfig: GpaGoalConfig = GpaGoalConfig(userId = 0L),
    val backups: List<BackupSnapshotEntity> = emptyList(),
    val whatIfSubjectsA: List<HypotheticalSubject> = listOf(
        HypotheticalSubject(id = "a1", name = "Projected Course 1", creditHours = 3.0, estimatedMarks = 82.0),
        HypotheticalSubject(id = "a2", name = "Projected Course 2", creditHours = 3.0, estimatedMarks = 78.0),
        HypotheticalSubject(id = "a3", name = "Projected Course 3", creditHours = 4.0, estimatedMarks = 86.0)
    ),
    val whatIfSubjectsB: List<HypotheticalSubject> = listOf(
        HypotheticalSubject(id = "b1", name = "Stretch Course 1", creditHours = 3.0, estimatedMarks = 88.0),
        HypotheticalSubject(id = "b2", name = "Stretch Course 2", creditHours = 3.0, estimatedMarks = 85.0),
        HypotheticalSubject(id = "b3", name = "Stretch Course 3", creditHours = 4.0, estimatedMarks = 90.0)
    ),
    val searchQuery: String = "",
    val selectedSemesterFilterId: Long? = null,
    val sortOption: SubjectSortOption = SubjectSortOption.GPA_DESC,
    val showArchivedSemesters: Boolean = true,
    val collapsedSemesterIds: Set<Long> = emptySet(),
    val authError: String? = null,
    val authBusy: Boolean = false,
    val statusMessage: String? = null,
    val isSyncingCloud: Boolean = false,
    val pendingShareIntent: Intent? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SmartGpaApplication
    private val repository = app.repository

    private val localUiState = MutableStateFlow(LocalUiControls())
    private var autoSyncJob: Job? = null

    private data class LocalUiControls(
        val whatIfA: List<HypotheticalSubject> = listOf(
            HypotheticalSubject(id = "a1", name = "Projected Course 1", creditHours = 3.0, estimatedMarks = 82.0),
            HypotheticalSubject(id = "a2", name = "Projected Course 2", creditHours = 3.0, estimatedMarks = 78.0),
            HypotheticalSubject(id = "a3", name = "Projected Course 3", creditHours = 4.0, estimatedMarks = 86.0)
        ),
        val whatIfB: List<HypotheticalSubject> = listOf(
            HypotheticalSubject(id = "b1", name = "Stretch Course 1", creditHours = 3.0, estimatedMarks = 88.0),
            HypotheticalSubject(id = "b2", name = "Stretch Course 2", creditHours = 3.0, estimatedMarks = 85.0),
            HypotheticalSubject(id = "b3", name = "Stretch Course 3", creditHours = 4.0, estimatedMarks = 90.0)
        ),
        val searchQuery: String = "",
        val selectedSemesterFilterId: Long? = null,
        val sortOption: SubjectSortOption = SubjectSortOption.GPA_DESC,
        val showArchivedSemesters: Boolean = true,
        val collapsedSemesterIds: Set<Long> = emptySet(),
        val authError: String? = null,
        val authBusy: Boolean = false,
        val statusMessage: String? = null,
        val isSyncingCloud: Boolean = false,
        val pendingShareIntent: Intent? = null
    )

    init {
        viewModelScope.launch {
            repository.restoreSessionOnStartup()
        }
    }

    private val userSemestersFlow = repository.activeUserIdFlow.flatMapLatest { uid ->
        if (uid == null) flowOf(emptyList()) else repository.observeSemesterSummaries(uid)
    }

    private val userOverviewFlow = repository.activeUserIdFlow.flatMapLatest { uid ->
        if (uid == null) flowOf(GpaCalculator.buildAcademicOverview(emptyList()))
        else repository.observeAcademicOverview(uid)
    }

    private val userGoalFlow = repository.activeUserIdFlow.flatMapLatest { uid ->
        if (uid == null) flowOf(GpaGoalConfig(userId = 0L)) else repository.observeGoalConfig(uid)
    }

    private val userBackupsFlow = repository.activeUserIdFlow.flatMapLatest { uid ->
        if (uid == null) flowOf(emptyList()) else repository.observeBackups(uid)
    }

    val uiState: StateFlow<MainUiState> = combine(
        repository.activeUserFlow,
        repository.rememberedAccountsFlow,
        repository.preferencesFlow,
        userSemestersFlow,
        userOverviewFlow,
        userGoalFlow,
        userBackupsFlow,
        localUiState
    ) { values ->
        val activeUser = values[0] as UserProfile?
        @Suppress("UNCHECKED_CAST")
        val remAccounts = values[1] as List<com.salman.gpamanager.domain.model.RememberedAccount>
        val prefs = values[2] as UserPreferencesState
        @Suppress("UNCHECKED_CAST")
        val semesters = values[3] as List<SemesterWithSubjects>
        val overview = values[4] as AcademicOverview
        val goal = values[5] as GpaGoalConfig
        @Suppress("UNCHECKED_CAST")
        val backups = values[6] as List<BackupSnapshotEntity>
        val ctrl = values[7] as LocalUiControls

        MainUiState(
            isLoadingSession = false,
            activeUser = activeUser,
            rememberedAccounts = remAccounts,
            preferences = prefs,
            semesters = semesters,
            overview = overview,
            goalConfig = goal,
            backups = backups,
            whatIfSubjectsA = ctrl.whatIfA,
            whatIfSubjectsB = ctrl.whatIfB,
            searchQuery = ctrl.searchQuery,
            selectedSemesterFilterId = ctrl.selectedSemesterFilterId,
            sortOption = ctrl.sortOption,
            showArchivedSemesters = ctrl.showArchivedSemesters,
            collapsedSemesterIds = ctrl.collapsedSemesterIds,
            authError = ctrl.authError,
            authBusy = ctrl.authBusy,
            statusMessage = ctrl.statusMessage,
            isSyncingCloud = ctrl.isSyncingCloud,
            pendingShareIntent = ctrl.pendingShareIntent
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState()
    )

    fun toggleSemesterExpanded(semesterId: Long) {
        localUiState.update { ctrl ->
            val next = ctrl.collapsedSemesterIds.toMutableSet()
            if (next.contains(semesterId)) next.remove(semesterId) else next.add(semesterId)
            ctrl.copy(collapsedSemesterIds = next)
        }
    }

    fun removeRememberedAccount(email: String) {
        viewModelScope.launch {
            repository.removeRememberedAccount(email)
        }
    }

    fun clearAuthError() = localUiState.update { it.copy(authError = null) }
    fun clearStatusMessage() = localUiState.update { it.copy(statusMessage = null) }
    fun clearPendingShareIntent() = localUiState.update { it.copy(pendingShareIntent = null) }

    private fun triggerDebouncedCloudSync() {
        autoSyncJob?.cancel()
        autoSyncJob = viewModelScope.launch {
            delay(3000)
            val user = uiState.value.activeUser
            if (user != null && !user.isGuest && !user.firebaseUid.isNullOrBlank()) {
                repository.syncBackupToCloud(user.id)
            }
        }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            localUiState.update { it.copy(authBusy = true, authError = null) }
            when (val res = repository.loginWithFirebase(email, password)) {
                is AuthResult.Success -> {
                    localUiState.update {
                        it.copy(
                            authBusy = false,
                            authError = null,
                            selectedSemesterFilterId = null,
                            searchQuery = "",
                            statusMessage = if (res.restoredFromCloud) {
                                "Welcome back, ${res.user.fullName}! Data restored from Cloud Backup."
                            } else {
                                "Welcome back, ${res.user.fullName}!"
                            }
                        )
                    }
                }
                is AuthResult.Error -> {
                    localUiState.update { it.copy(authBusy = false, authError = res.message) }
                }
            }
        }
    }

    fun register(fullName: String, rollNumber: String, email: String, password: String) {
        val currentGuestId = uiState.value.activeUser?.takeIf { it.isGuest }?.id
        viewModelScope.launch {
            localUiState.update { it.copy(authBusy = true, authError = null) }
            when (val res = repository.registerWithFirebase(fullName, rollNumber, email, password, currentGuestId)) {
                is AuthResult.Success -> {
                    localUiState.update {
                        it.copy(
                            authBusy = false,
                            authError = null,
                            selectedSemesterFilterId = null,
                            searchQuery = "",
                            statusMessage = "Account created for ${res.user.fullName}!"
                        )
                    }
                }
                is AuthResult.Error -> {
                    localUiState.update { it.copy(authBusy = false, authError = res.message) }
                }
            }
        }
    }

    fun enterGuestMode() {
        viewModelScope.launch {
            localUiState.update { it.copy(authBusy = true, authError = null) }
            val guest = repository.enterGuestMode()
            localUiState.update {
                it.copy(
                    authBusy = false,
                    statusMessage = "Continuing in Guest Mode (Offline)"
                )
            }
        }
    }

    fun sendPasswordReset(email: String, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            val res = repository.sendPasswordReset(email)
            res.fold(
                onSuccess = { onDone(null) },
                onFailure = { err -> onDone(err.message ?: "Failed to send reset email.") }
            )
        }
    }

    fun logout() {
        viewModelScope.launch {
            repository.logout()
            localUiState.update {
                it.copy(
                    selectedSemesterFilterId = null,
                    searchQuery = "",
                    statusMessage = "Logged out."
                )
            }
        }
    }

    fun updateProfile(fullName: String, rollNumber: String, gmail: String) {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            val res = repository.updateUserProfile(uid, fullName, rollNumber, gmail)
            localUiState.update {
                it.copy(
                    statusMessage = res.fold(
                        onSuccess = {
                            triggerDebouncedCloudSync()
                            "Profile updated successfully."
                        },
                        onFailure = { e -> e.message ?: "Failed to update profile." }
                    )
                )
            }
        }
    }

    fun updatePassword(currentPassword: String, newPassword: String) {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            val res = repository.updatePassword(uid, currentPassword, newPassword)
            localUiState.update {
                it.copy(
                    statusMessage = res.fold(
                        onSuccess = { "Password changed successfully." },
                        onFailure = { e -> e.message ?: "Failed to change password." }
                    )
                )
            }
        }
    }

    fun addOneTapSemester() {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            val semId = repository.createDefaultSemester(uid)
            triggerDebouncedCloudSync()
            localUiState.update { it.copy(statusMessage = "New Semester added with 6 subjects!") }
        }
    }

    fun addOneTapSubject(semesterId: Long) {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            repository.createDefaultSubject(uid, semesterId)
            triggerDebouncedCloudSync()
            localUiState.update { it.copy(statusMessage = "Subject added.") }
        }
    }

    fun saveSemester(semester: SemesterRecord) {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            val savedId = repository.saveSemester(semester.copy(userId = uid))
            val saved = semester.copy(id = savedId, userId = uid)
            AcademicReminderScheduler.scheduleSemesterReminders(
                context = app,
                semester = saved,
                enabled = uiState.value.goalConfig.examRemindersEnabled
            )
            triggerDebouncedCloudSync()
            localUiState.update { it.copy(statusMessage = "${saved.name} saved.") }
        }
    }

    fun toggleArchiveSemester(semester: SemesterRecord) {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            val next = !semester.isArchived
            repository.setSemesterArchived(uid, semester.id, next)
            triggerDebouncedCloudSync()
            localUiState.update {
                it.copy(
                    statusMessage = if (next) "${semester.name} archived." else "${semester.name} restored from archive."
                )
            }
        }
    }

    fun deleteSemester(semester: SemesterRecord) {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            repository.deleteSemester(uid, semester.id)
            AcademicReminderScheduler.scheduleSemesterReminders(app, semester, enabled = false)
            triggerDebouncedCloudSync()
            localUiState.update { it.copy(statusMessage = "${semester.name} deleted.") }
        }
    }

    fun saveSubject(subject: SubjectRecord) {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            repository.saveSubject(subject.copy(userId = uid))
            checkGoalMilestoneNotification()
            triggerDebouncedCloudSync()
            localUiState.update { it.copy(statusMessage = "${subject.name} saved.") }
        }
    }

    fun deleteSubject(subject: SubjectRecord) {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            repository.deleteSubject(uid, subject.id)
            triggerDebouncedCloudSync()
            localUiState.update { it.copy(statusMessage = "${subject.name} removed.") }
        }
    }

    private fun checkGoalMilestoneNotification() {
        val state = uiState.value
        val cgpa = state.overview.currentCgpa ?: return
        if (state.goalConfig.goalNotificationsEnabled && cgpa >= state.goalConfig.targetCgpa) {
            AcademicReminderScheduler.sendGoalMilestoneNotification(
                context = app,
                title = "Target CGPA Reached!",
                message = "Your current CGPA (${GpaCalculator.formatGpa(cgpa, state.preferences.gpaDecimalPlaces)}) meets your goal of ${GpaCalculator.formatGpa(state.goalConfig.targetCgpa, state.preferences.gpaDecimalPlaces)}."
            )
        }
    }

    fun saveGoalConfig(config: GpaGoalConfig) {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            val updated = config.copy(userId = uid)
            repository.saveGoalConfig(updated)
            uiState.value.semesters.forEach { sem ->
                AcademicReminderScheduler.scheduleSemesterReminders(
                    context = app,
                    semester = sem.semester,
                    enabled = updated.examRemindersEnabled
                )
            }
            triggerDebouncedCloudSync()
            localUiState.update { it.copy(statusMessage = "GPA goals & reminder preferences saved.") }
        }
    }

    private var lastFeedbackSentMillis = 0L

    fun sendFeedback(message: String, onDone: (String?) -> Unit) {
        val uid = uiState.value.activeUser?.id ?: return onDone("User not signed in.")
        val now = System.currentTimeMillis()
        if (now - lastFeedbackSentMillis < 30_000) {
            val remainSec = 30 - ((now - lastFeedbackSentMillis) / 1000)
            return onDone("Please wait ${remainSec}s before sending feedback again.")
        }

        viewModelScope.launch {
            val res = repository.sendFeedback(uid, message)
            res.fold(
                onSuccess = {
                    lastFeedbackSentMillis = System.currentTimeMillis()
                    localUiState.update { it.copy(statusMessage = "Thanks, feedback sent") }
                    onDone(null)
                },
                onFailure = { e ->
                    onDone(e.message ?: "Failed to send feedback.")
                }
            )
        }
    }

    // Hidden GPA Scale & PIN
    suspend fun verifyScalePin(pin: String): Boolean {
        val uid = uiState.value.activeUser?.id ?: return false
        return repository.verifyScalePin(uid, pin)
    }

    fun updateScalePin(newPin: String, onDone: (String?) -> Unit) {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            val res = repository.updateScalePin(uid, newPin)
            res.fold(
                onSuccess = { onDone(null) },
                onFailure = { e -> onDone(e.message ?: "Failed to update PIN.") }
            )
        }
    }

    fun saveGpaScale(entries: List<GpaScaleEntry>?) {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            repository.saveGpaScale(uid, entries)
            triggerDebouncedCloudSync()
            localUiState.update { it.copy(statusMessage = "Custom GPA scale saved and applied.") }
        }
    }

    fun resetGpaScaleToDefault() {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            repository.saveGpaScale(uid, null)
            triggerDebouncedCloudSync()
            localUiState.update { it.copy(statusMessage = "GPA Scale reset to default formula.") }
        }
    }

    // What-if simulator controls
    fun addHypotheticalSubject(isScenarioB: Boolean, name: String, credits: Double, marks: Double) {
        val item = HypotheticalSubject(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifBlank { "Hypothetical Course" },
            creditHours = credits.coerceIn(0.5, 12.0),
            estimatedMarks = marks.coerceIn(0.0, 100.0)
        )
        localUiState.update { ctrl ->
            if (isScenarioB) ctrl.copy(whatIfB = ctrl.whatIfB + item)
            else ctrl.copy(whatIfA = ctrl.whatIfA + item)
        }
    }

    fun updateHypotheticalSubject(isScenarioB: Boolean, updated: HypotheticalSubject) {
        localUiState.update { ctrl ->
            if (isScenarioB) {
                ctrl.copy(whatIfB = ctrl.whatIfB.map { if (it.id == updated.id) updated else it })
            } else {
                ctrl.copy(whatIfA = ctrl.whatIfA.map { if (it.id == updated.id) updated else it })
            }
        }
    }

    fun removeHypotheticalSubject(isScenarioB: Boolean, id: String) {
        localUiState.update { ctrl ->
            if (isScenarioB) ctrl.copy(whatIfB = ctrl.whatIfB.filterNot { it.id == id })
            else ctrl.copy(whatIfA = ctrl.whatIfA.filterNot { it.id == id })
        }
    }

    // Search & filtering controls
    fun setSearchQuery(query: String) = localUiState.update { it.copy(searchQuery = query) }
    fun setSemesterFilter(semesterId: Long?) = localUiState.update { it.copy(selectedSemesterFilterId = semesterId) }
    fun setSortOption(option: SubjectSortOption) = localUiState.update { it.copy(sortOption = option) }
    fun setShowArchivedSemesters(show: Boolean) = localUiState.update { it.copy(showArchivedSemesters = show) }

    // Theme & preferences
    fun setThemeMode(mode: AppThemeMode) = viewModelScope.launch { repository.setThemeMode(mode) }
    fun setUseDynamicColors(enabled: Boolean) = viewModelScope.launch { repository.setUseDynamicColors(enabled) }
    fun setGpaDecimalPlaces(places: Int) = viewModelScope.launch { repository.setGpaDecimalPlaces(places) }
    fun setCompactDashboard(compact: Boolean) = viewModelScope.launch { repository.setCompactDashboard(compact) }

    // Exports
    fun sharePdfReport(singleSemester: SemesterWithSubjects? = null) {
        val state = uiState.value
        val user = state.activeUser ?: return
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                PdfExporter.exportTranscriptToCache(
                    context = app,
                    user = user,
                    semesters = state.semesters,
                    overview = state.overview,
                    decimalPlaces = state.preferences.gpaDecimalPlaces,
                    singleSemester = singleSemester
                )
            }
            launchShareIntent(file, "application/pdf", "Share Academic PDF Report")
        }
    }

    fun savePdfToUri(uri: Uri, singleSemester: SemesterWithSubjects? = null) {
        val state = uiState.value
        val user = state.activeUser ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    app.contentResolver.openOutputStream(uri)?.use { out ->
                        PdfExporter.writeTranscriptPdf(
                            outputStream = out,
                            user = user,
                            semesters = state.semesters,
                            overview = state.overview,
                            decimalPlaces = state.preferences.gpaDecimalPlaces,
                            singleSemester = singleSemester
                        )
                    } ?: error("Unable to open destination file.")
                }
            }
            localUiState.update {
                it.copy(
                    statusMessage = result.fold(
                        onSuccess = { "PDF report saved successfully." },
                        onFailure = { e -> "PDF export failed: ${e.message}" }
                    )
                )
            }
        }
    }

    fun shareXlsxWorkbook() {
        val state = uiState.value
        val user = state.activeUser ?: return
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                XlsxExporter.exportWorkbookToCache(
                    context = app,
                    user = user,
                    semesters = state.semesters,
                    overview = state.overview
                )
            }
            launchShareIntent(
                file,
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "Share Excel (.xlsx) Academic Records"
            )
        }
    }

    fun saveXlsxToUri(uri: Uri) {
        val state = uiState.value
        val user = state.activeUser ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    app.contentResolver.openOutputStream(uri)?.use { out ->
                        XlsxExporter.writeWorkbook(out, user, state.semesters, state.overview)
                    } ?: error("Unable to open destination file.")
                }
            }
            localUiState.update {
                it.copy(
                    statusMessage = result.fold(
                        onSuccess = { "Excel (.xlsx) workbook saved successfully." },
                        onFailure = { e -> "Excel export failed: ${e.message}" }
                    )
                )
            }
        }
    }

    private fun launchShareIntent(file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle)
        localUiState.update { it.copy(pendingShareIntent = chooser) }
    }

    // Cloud Backup & Snapshot controls
    fun syncCloudNow() {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            localUiState.update { it.copy(isSyncingCloud = true) }
            val res = repository.syncBackupToCloud(uid)
            localUiState.update {
                it.copy(
                    isSyncingCloud = false,
                    statusMessage = res.fold(
                        onSuccess = { "Cloud backup updated." },
                        onFailure = { e -> "Cloud sync failed: ${e.message}" }
                    )
                )
            }
        }
    }

    fun restoreFromCloudNow() {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            localUiState.update { it.copy(isSyncingCloud = true) }
            val res = repository.restoreBackupFromCloud(uid)
            localUiState.update {
                it.copy(
                    isSyncingCloud = false,
                    statusMessage = res.fold(
                        onSuccess = { count -> "Restored $count semester(s) from cloud." },
                        onFailure = { e -> "Cloud restore failed: ${e.message}" }
                    )
                )
            }
        }
    }

    fun createLocalBackupSnapshot(label: String) {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            val res = repository.saveLocalBackupSnapshot(uid, label)
            localUiState.update {
                it.copy(
                    statusMessage = res.fold(
                        onSuccess = { "Backup snapshot saved." },
                        onFailure = { e -> "Backup failed: ${e.message}" }
                    )
                )
            }
        }
    }

    fun restoreFromSnapshot(snapshot: BackupSnapshotEntity) {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            val res = repository.restoreFromBackupJson(uid, snapshot.payloadJson)
            localUiState.update {
                it.copy(
                    statusMessage = res.fold(
                        onSuccess = { count -> "Restored $count semester(s) from '${snapshot.label}'." },
                        onFailure = { e -> "Restore failed: ${e.message}" }
                    )
                )
            }
        }
    }

    fun deleteBackupSnapshot(snapshot: BackupSnapshotEntity) {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            repository.deleteBackupSnapshot(uid, snapshot.id)
            localUiState.update { it.copy(statusMessage = "Backup deleted.") }
        }
    }

    fun exportBackupJsonToUri(uri: Uri) {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val jsonText = repository.exportBackupJson(uid).getOrThrow()
                    app.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(jsonText.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot write to selected file.")
                }
            }
            localUiState.update {
                it.copy(
                    statusMessage = res.fold(
                        onSuccess = { "Backup JSON exported." },
                        onFailure = { e -> "Backup export failed: ${e.message}" }
                    )
                )
            }
        }
    }

    fun restoreBackupJsonFromUri(uri: Uri) {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = app.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                        it.readText()
                    } ?: error("Cannot read selected backup file.")
                    repository.restoreFromBackupJson(uid, raw).getOrThrow()
                }
            }
            localUiState.update {
                it.copy(
                    statusMessage = res.fold(
                        onSuccess = { count -> "Restored $count semester(s) from backup file." },
                        onFailure = { e -> "Invalid backup file: ${e.message}" }
                    )
                )
            }
        }
    }
}
