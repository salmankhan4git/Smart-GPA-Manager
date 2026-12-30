package com.salman.gpamanager.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.salman.gpamanager.SmartGpaApplication
import com.salman.gpamanager.data.export.DocxExporter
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
import android.util.Log
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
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
            repository.activeUserIdFlow.collect { uid ->
                if (uid != currentSessionUserId) {
                    clearAllPerUserSessionData(uid)
                }
            }
        }
        viewModelScope.launch {
            repository.restoreSessionOnStartup()
        }
    }

    private val sessionAssistantMessages = mutableMapOf<Long, MutableList<com.salman.gpamanager.ui.screens.AssistantChatMessage>>()
    private var currentSessionUserId: Long? = null

    private fun createInitialGreetingMessages(): List<com.salman.gpamanager.ui.screens.AssistantChatMessage> {
        return listOf(
            com.salman.gpamanager.ui.screens.AssistantChatMessage(
                isUser = false,
                text = "Hello! I am your Academic Assistant. Ask me anything about your marks, GPA, or subjects in English or Roman Urdu."
            )
        )
    }

    private val assistantExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e("Assistant", "Uncaught exception in assistant coroutine scope", throwable)
        viewModelScope.launch {
            postAssistantReply("An unexpected error occurred. Please try again.")
        }
    }

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private var assistantJob: Job? = null

    private val _assistantMessages = MutableStateFlow<List<com.salman.gpamanager.ui.screens.AssistantChatMessage>>(
        createInitialGreetingMessages()
    )
    val assistantMessages = _assistantMessages.asStateFlow()

    fun clearAllPerUserSessionData(newUserId: Long? = null) {
        currentSessionUserId = newUserId
        sessionAssistantMessages.clear()
        com.salman.gpamanager.domain.assistant.AssistantEngine.clearState()
        com.salman.gpamanager.domain.assistant.UndoManager.clear()
        _assistantMessages.value = if (newUserId != null) {
            sessionAssistantMessages.getOrPut(newUserId) { createInitialGreetingMessages().toMutableList() }
        } else {
            createInitialGreetingMessages()
        }
        localUiState.update { ctrl ->
            ctrl.copy(
                searchQuery = "",
                selectedSemesterFilterId = null,
                collapsedSemesterIds = emptySet(),
                whatIfA = listOf(
                    HypotheticalSubject(id = "a1", name = "Projected Course 1", creditHours = 3.0, estimatedMarks = 82.0),
                    HypotheticalSubject(id = "a2", name = "Projected Course 2", creditHours = 3.0, estimatedMarks = 78.0),
                    HypotheticalSubject(id = "a3", name = "Projected Course 3", creditHours = 4.0, estimatedMarks = 86.0)
                ),
                whatIfB = listOf(
                    HypotheticalSubject(id = "b1", name = "Stretch Course 1", creditHours = 3.0, estimatedMarks = 88.0),
                    HypotheticalSubject(id = "b2", name = "Stretch Course 2", creditHours = 3.0, estimatedMarks = 85.0),
                    HypotheticalSubject(id = "b3", name = "Stretch Course 3", creditHours = 4.0, estimatedMarks = 90.0)
                ),
                authError = null,
                authBusy = false,
                statusMessage = null,
                pendingShareIntent = null
            )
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
                    clearAllPerUserSessionData(res.user.id)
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
                    clearAllPerUserSessionData(res.user.id)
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
            clearAllPerUserSessionData(guest.id)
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

    fun setAssistantFabYRatio(ratio: Float) {
        viewModelScope.launch {
            repository.setAssistantFabYRatio(ratio)
        }
    }

    fun logout() {
        viewModelScope.launch {
            repository.logout()
            clearAllPerUserSessionData(null)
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

    fun updateExtendedProfile(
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
    ) {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            val res = repository.updateExtendedProfile(
                uid, fullName, rollNumber, gmail, fatherName, cnicNumber, department, session, degreeName, universityName, location, totalDegreeCredits ?: uiState.value.activeUser?.totalDegreeCredits
            )
            localUiState.update {
                it.copy(
                    statusMessage = res.fold(
                        onSuccess = { "Profile updated." },
                        onFailure = { e -> e.message ?: "Failed to update profile." }
                    )
                )
            }
        }
    }

    fun updateTotalDegreeCredits(totalCredits: Int?) {
        val uid = uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            val res = repository.updateTotalDegreeCredits(uid, totalCredits)
            triggerDebouncedCloudSync()
            localUiState.update {
                it.copy(
                    statusMessage = res.fold(
                        onSuccess = { "Total degree credits saved." },
                        onFailure = { e -> e.message ?: "Failed to update credits." }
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
        val user = uiState.value.activeUser ?: return
        viewModelScope.launch {
            val semId = repository.createDefaultSemester(user.id)
            triggerDebouncedCloudSync()
            val isGuest = user.isGuest
            val existingCount = uiState.value.semesters.size + 1
            val msg = if (isGuest) {
                "Semester $existingCount added with 6 subjects."
            } else {
                "Semester $existingCount added."
            }
            localUiState.update { it.copy(statusMessage = msg) }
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

    // AI Assistant & Action Engine
    val hasSeenAssistantGuide = repository.hasSeenAssistantGuide.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = false
    )

    fun setHasSeenAssistantGuide(seen: Boolean) = viewModelScope.launch {
        repository.setHasSeenAssistantGuide(seen)
    }

    fun sendAssistantQuery(query: String) {
        val clean = query.trim()
        if (clean.isBlank() || _isThinking.value) return

        Log.d("Assistant", "Message received: '$clean'")

        val uid = currentSessionUserId ?: uiState.value.activeUser?.id ?: -1L
        val userMsg = com.salman.gpamanager.ui.screens.AssistantChatMessage(isUser = true, text = clean)
        val thinkingMsg = com.salman.gpamanager.ui.screens.AssistantChatMessage(
            id = "thinking_indicator",
            isUser = false,
            text = "",
            isThinking = true
        )

        val chatList = sessionAssistantMessages.getOrPut(uid) { createInitialGreetingMessages().toMutableList() }
        chatList.add(userMsg)
        chatList.add(thinkingMsg)
        _assistantMessages.value = chatList.toList()
        _isThinking.value = true

        assistantJob?.cancel()
        assistantJob = viewModelScope.launch(Dispatchers.Default + assistantExceptionHandler) {
            try {
                withTimeout(20_000L) {
                    processAssistantQueryPipeline(clean, uid)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("Assistant", "Assistant watchdog timed out (20s)", e)
                postAssistantReply("Sorry, that took too long. Please try again.")
            } catch (e: Exception) {
                Log.e("Assistant", "Error in assistant pipeline", e)
                postAssistantReply("An error occurred while processing your request. Please try again.")
            } finally {
                withContext(Dispatchers.Main) {
                    val currentList = sessionAssistantMessages.getOrPut(uid) { createInitialGreetingMessages().toMutableList() }
                    currentList.removeAll { it.isThinking || it.id == "thinking_indicator" }
                    _assistantMessages.value = currentList.toList()
                    _isThinking.value = false
                }
            }
        }
    }

    private suspend fun processAssistantQueryPipeline(clean: String, uid: Long) {
        val currentState = uiState.value

        // Check if answering Yes/No to a pending semester creation prompt
        val lastMsg = _assistantMessages.value.lastOrNull { !it.isUser && !it.isThinking }
        val pendingCmd = lastMsg?.actionPlan?.pendingCreateAndAddCommand
        val lowerClean = clean.lowercase(java.util.Locale.US).trim()

        if (pendingCmd is com.salman.gpamanager.domain.assistant.AssistantCommand.AddSubject && (lowerClean == "yes" || lowerClean == "haan" || lowerClean == "create it" || lowerClean == "yep" || lowerClean == "sure")) {
            val semNum = pendingCmd.targetSemesterNumber ?: (currentState.semesters.maxOfOrNull { it.semester.semesterNumber } ?: 0) + 1
            val semName = "Semester $semNum"
            val newSem = com.salman.gpamanager.domain.model.SemesterRecord(
                userId = uid,
                name = semName,
                semesterNumber = semNum
            )
            val semOp = com.salman.gpamanager.domain.assistant.ActionOp(
                type = com.salman.gpamanager.domain.assistant.ActionOpType.ADD,
                description = "Add $semName (Semester $semNum)",
                targetType = com.salman.gpamanager.domain.assistant.ActionOp.TargetType.SEMESTER,
                semesterToInsert = newSem
            )

            val chVal = pendingCmd.creditHours ?: 3.0
            val subName = com.salman.gpamanager.domain.assistant.CommandParser.capitalizeSubjectName(pendingCmd.subjectName)
            val newSub = com.salman.gpamanager.domain.model.SubjectRecord(
                userId = uid,
                semesterId = newSem.id,
                name = subName,
                creditHours = chVal,
                entryMode = com.salman.gpamanager.domain.model.MarksEntryMode.DIRECT_TOTAL,
                directTotalMarks = pendingCmd.directTotalMarks,
                maxTotalMarks = 100.0,
                isResultFinalized = true
            )
            val evaluated = GpaCalculator.evaluateSubject(newSub)
            val chNote = if (pendingCmd.creditHours == null) " (CH 3 assumed)" else ""
            val subOp = com.salman.gpamanager.domain.assistant.ActionOp(
                type = com.salman.gpamanager.domain.assistant.ActionOpType.ADD,
                description = "Add $subName to $semName$chNote",
                targetType = com.salman.gpamanager.domain.assistant.ActionOp.TargetType.SUBJECT,
                subjectToInsert = evaluated
            )

            val combinedPlan = com.salman.gpamanager.domain.assistant.ActionPlan(
                title = "Create $semName and Add $subName",
                ops = listOf(semOp, subOp)
            )
            postAssistantReply("Review proposed actions:", actionPlan = combinedPlan)
            return
        }

        if (pendingCmd != null && (lowerClean == "no" || lowerClean == "nahi" || lowerClean == "cancel")) {
            postAssistantReply("Cancelled creation.")
            return
        }

        // Step 1: Command Parsing
        var actionCommands: List<com.salman.gpamanager.domain.assistant.AssistantCommand> = emptyList()
        try {
            actionCommands = com.salman.gpamanager.domain.assistant.CommandParser.parse(clean)
            Log.d("Assistant", "Parsed commands: $actionCommands")
        } catch (e: Exception) {
            Log.e("Assistant", "Error during CommandParser.parse", e)
        }

        // Step 2: Command Planning
        if (actionCommands.isNotEmpty()) {
            try {
                val plan = com.salman.gpamanager.domain.assistant.CommandPlanner.plan(
                    commands = actionCommands,
                    semesters = currentState.semesters,
                    userId = uid
                )
                Log.d("Assistant", "Planner result: $plan")

                if (plan.ops.isNotEmpty() || plan.skippedLines.isNotEmpty() || plan.ambiguityCandidates.isNotEmpty() || plan.ambiguityQuestion != null) {
                    val previewText = when {
                        plan.ops.isNotEmpty() -> "Review proposed actions:"
                        plan.ambiguityQuestion != null -> plan.ambiguityQuestion
                        else -> "Could not process request."
                    }
                    val suggestions = if (plan.ambiguityQuestion != null) listOf("Yes", "No") else emptyList()
                    postAssistantReply(previewText, actionPlan = plan, suggestions = suggestions)
                    return
                }
            } catch (e: Exception) {
                Log.e("Assistant", "Error during CommandPlanner.plan", e)
            }
        }

        // Step 3: Local Engine Q&A
        var response: com.salman.gpamanager.domain.assistant.AssistantResponse? = null
        try {
            response = com.salman.gpamanager.domain.assistant.AssistantEngine.processQuery(
                rawQuery = clean,
                semesters = currentState.semesters,
                overview = currentState.overview,
                goalConfig = currentState.goalConfig,
                decimalPlaces = currentState.preferences.gpaDecimalPlaces
            )
            Log.d("Assistant", "Local Engine result: ${response.text}")
        } catch (e: Exception) {
            Log.e("Assistant", "Error inside AssistantEngine.processQuery", e)
        }

        val res = response ?: com.salman.gpamanager.domain.assistant.AssistantResponse(
            text = "I couldn't understand that. Tap the (i) icon for examples."
        )

        postAssistantReply(
            text = res.text,
            subjectItems = res.subjectItems,
            suggestions = res.suggestions
        )
    }

    private suspend fun postAssistantReply(
        text: String,
        actionPlan: com.salman.gpamanager.domain.assistant.ActionPlan? = null,
        subjectItems: List<com.salman.gpamanager.domain.model.SubjectWithSemesterInfo>? = null,
        suggestions: List<String> = emptyList()
    ) {
        val uid = uiState.value.activeUser?.id ?: currentSessionUserId ?: -1L
        val assistantMsg = com.salman.gpamanager.ui.screens.AssistantChatMessage(
            isUser = false,
            text = text,
            subjectItems = subjectItems ?: emptyList(),
            suggestions = suggestions,
            actionPlan = actionPlan
        )
        Log.d("Assistant", "Reply posted: '$text'")
        withContext(Dispatchers.Main) {
            val chatList = sessionAssistantMessages.getOrPut(uid) { createInitialGreetingMessages().toMutableList() }
            chatList.removeAll { it.isThinking || it.id == "thinking_indicator" }
            chatList.add(assistantMsg)
            _assistantMessages.value = ArrayList(chatList)
        }
    }

    fun applyActionPlan(plan: com.salman.gpamanager.domain.assistant.ActionPlan) {
        val uid = currentSessionUserId ?: uiState.value.activeUser?.id ?: -1L
        Log.d("Assistant", "Applying action plan: ${plan.title}")
        viewModelScope.launch(Dispatchers.IO + assistantExceptionHandler) {
            try {
                val undoToken = com.salman.gpamanager.domain.assistant.CommandExecutor.executePlan(
                    database = app.database,
                    userId = uid,
                    plan = plan
                )
                com.salman.gpamanager.domain.assistant.UndoManager.pushToken(undoToken)

                triggerDebouncedCloudSync()
                val msgText = "${plan.ops.size} action(s) applied."
                Log.d("Assistant", "Executor result: $msgText")
                localUiState.update { it.copy(statusMessage = msgText) }

                postAssistantReply("Applied ${plan.ops.size} action(s).")
            } catch (e: Exception) {
                Log.e("Assistant", "Error executing action plan", e)
                postAssistantReply("Failed to apply action plan: ${e.message}")
            }
        }
    }

    fun undoLastAction() {
        val uid = currentSessionUserId ?: uiState.value.activeUser?.id ?: -1L
        val token = com.salman.gpamanager.domain.assistant.UndoManager.popToken(uid)
        if (token == null) {
            localUiState.update { it.copy(statusMessage = "Nothing to undo.") }
            return
        }
        viewModelScope.launch(Dispatchers.IO + assistantExceptionHandler) {
            try {
                com.salman.gpamanager.domain.assistant.CommandExecutor.undo(app.database, token)
                triggerDebouncedCloudSync()
                Log.d("Assistant", "Undone action: ${token.description}")
                localUiState.update { it.copy(statusMessage = "Restored previous state.") }
                postAssistantReply("Undone: ${token.description}. Previous state restored.")
            } catch (e: Exception) {
                Log.e("Assistant", "Error undoing last action", e)
                postAssistantReply("Failed to undo last action: ${e.message}")
            }
        }
    }

    fun clearAssistantChat() {
        Log.d("Assistant", "Chat cleared by user")
        assistantJob?.cancel()
        _isThinking.value = false
        val uid = currentSessionUserId ?: uiState.value.activeUser?.id ?: -1L
        sessionAssistantMessages[uid] = createInitialGreetingMessages().toMutableList()
        _assistantMessages.value = createInitialGreetingMessages()
    }

    fun leaveAssistantScreen() {
        Log.d("Assistant", "Leaving Assistant screen, clearing assistant state")
        assistantJob?.cancel()
        _isThinking.value = false
        val uid = currentSessionUserId ?: uiState.value.activeUser?.id ?: -1L
        sessionAssistantMessages.remove(uid)
        com.salman.gpamanager.domain.assistant.UndoManager.clear()
        com.salman.gpamanager.domain.assistant.AssistantEngine.clearState()
        _assistantMessages.value = createInitialGreetingMessages()
    }

    fun parseAndPlanFileImport(uri: Uri, fileName: String?) {
        val uid = currentSessionUserId ?: uiState.value.activeUser?.id ?: return
        viewModelScope.launch {
            val parseRes = com.salman.gpamanager.domain.assistant.FileImportParser.parseUri(app, uri, fileName)
            if (parseRes.error != null) {
                localUiState.update { it.copy(statusMessage = parseRes.error) }
                return@launch
            }

            val items = parseRes.rows.map { row ->
                com.salman.gpamanager.domain.assistant.AssistantCommand.BulkAdd.AddSubjectItem(
                    subjectName = row.subjectName,
                    creditHours = row.creditHours,
                    marks = row.marks,
                    semesterName = row.semesterNameOrNum
                )
            }
            val bulkCmd = com.salman.gpamanager.domain.assistant.AssistantCommand.BulkAdd(items = items)
            val currentState = uiState.value
            val plan = com.salman.gpamanager.domain.assistant.CommandPlanner.plan(
                commands = listOf(bulkCmd),
                semesters = currentState.semesters,
                userId = uid
            )

            val summaryText = "${parseRes.totalRowsRead} row(s) read, ${parseRes.validRowsCount} valid, ${parseRes.problemCount} problem(s)."
            val chatList = sessionAssistantMessages.getOrPut(uid) { createInitialGreetingMessages().toMutableList() }
            chatList.add(
                com.salman.gpamanager.ui.screens.AssistantChatMessage(
                    isUser = false,
                    text = "File import preview: $summaryText",
                    actionPlan = plan.copy(title = "File Import Preview ($summaryText)")
                )
            )
            _assistantMessages.value = chatList.toList()
        }
    }

    // GPA Scale (Task 6)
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
    fun sharePdfReport(targetSemesters: List<SemesterWithSubjects>? = null) {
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
                    targetSemesters = targetSemesters
                )
            }
            launchShareIntent(file, "application/pdf", "Share Academic PDF Report")
        }
    }

    fun savePdfToUri(uri: Uri, targetSemesters: List<SemesterWithSubjects>? = null) {
        val state = uiState.value
        val user = state.activeUser ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    app.contentResolver.openOutputStream(uri)?.use { out ->
                        PdfExporter.writeTranscriptPdf(
                            context = app,
                            outputStream = out,
                            user = user,
                            allSemesters = state.semesters,
                            overview = state.overview,
                            decimalPlaces = state.preferences.gpaDecimalPlaces,
                            targetSemesters = targetSemesters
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

    fun shareDocxReport(targetSemesters: List<SemesterWithSubjects>? = null) {
        val state = uiState.value
        val user = state.activeUser ?: return
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                DocxExporter.exportDocxToCache(
                    context = app,
                    user = user,
                    semesters = state.semesters,
                    overview = state.overview,
                    decimalPlaces = state.preferences.gpaDecimalPlaces,
                    targetSemesters = targetSemesters
                )
            }
            launchShareIntent(file, "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "Share Academic Word Report")
        }
    }

    fun saveDocxToUri(uri: Uri, targetSemesters: List<SemesterWithSubjects>? = null) {
        val state = uiState.value
        val user = state.activeUser ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    app.contentResolver.openOutputStream(uri)?.use { out ->
                        DocxExporter.writeDocx(
                            outputStream = out,
                            user = user,
                            allSemesters = state.semesters,
                            overview = state.overview,
                            decimalPlaces = state.preferences.gpaDecimalPlaces,
                            targetSemesters = targetSemesters
                        )
                    } ?: error("Unable to open destination file.")
                }
            }
            localUiState.update {
                it.copy(
                    statusMessage = result.fold(
                        onSuccess = { "Saved: Word (.docx) report saved successfully." },
                        onFailure = { e -> "Word export failed: ${e.message}" }
                    )
                )
            }
        }
    }

    fun shareXlsxWorkbook(targetSemesters: List<SemesterWithSubjects>? = null) {
        val state = uiState.value
        val user = state.activeUser ?: return
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                XlsxExporter.exportWorkbookToCache(
                    context = app,
                    user = user,
                    semesters = state.semesters,
                    overview = state.overview,
                    targetSemesters = targetSemesters
                )
            }
            launchShareIntent(
                file,
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "Share Excel (.xlsx) Academic Records"
            )
        }
    }

    fun saveXlsxToUri(uri: Uri, targetSemesters: List<SemesterWithSubjects>? = null) {
        val state = uiState.value
        val user = state.activeUser ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    app.contentResolver.openOutputStream(uri)?.use { out ->
                        XlsxExporter.writeWorkbook(
                            outputStream = out,
                            user = user,
                            allSemesters = state.semesters,
                            overview = state.overview,
                            targetSemesters = targetSemesters
                        )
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
