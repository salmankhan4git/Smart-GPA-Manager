package com.salman.gpamanager

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.salman.gpamanager.domain.model.SemesterWithSubjects
import com.salman.gpamanager.ui.MainViewModel
import com.salman.gpamanager.ui.screens.AuthScreen
import com.salman.gpamanager.ui.screens.DashboardScreen
import com.salman.gpamanager.ui.screens.GuestScreen
import com.salman.gpamanager.ui.screens.GpaGoalsScreen
import com.salman.gpamanager.ui.screens.ProfileSettingsScreen
import com.salman.gpamanager.ui.screens.ReportsScreen
import com.salman.gpamanager.ui.screens.SemestersScreen
import com.salman.gpamanager.ui.theme.GPAManagerTheme

private enum class MainTab(val label: String, val icon: ImageVector) {
    DASHBOARD("Dashboard", Icons.Rounded.Dashboard),
    SEMESTERS("Semesters", Icons.Rounded.School),
    GOALS("Goals", Icons.Rounded.Flag),
    REPORTS("Reports", Icons.Rounded.Assessment),
    PROFILE("Profile", Icons.Rounded.Person)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            val viewModel: MainViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            GPAManagerTheme(
                themeMode = state.preferences.themeMode,
                dynamicColor = state.preferences.useDynamicColors
            ) {
                SmartGpaRoot(viewModel = viewModel, state = state)
            }
        }
    }
}

@Composable
private fun SmartGpaRoot(
    viewModel: MainViewModel,
    state: com.salman.gpamanager.ui.MainUiState
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by remember { mutableStateOf(MainTab.DASHBOARD) }
    var pendingPdfSemesters by remember { mutableStateOf<List<SemesterWithSubjects>?>(null) }
    var pendingXlsxSemesters by remember { mutableStateOf<List<SemesterWithSubjects>?>(null) }
    var pendingDocxSemesters by remember { mutableStateOf<List<SemesterWithSubjects>?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            viewModel.savePdfToUri(uri, pendingPdfSemesters)
        }
        pendingPdfSemesters = null
    }

    val saveXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null) {
            viewModel.saveXlsxToUri(uri, pendingXlsxSemesters)
        }
        pendingXlsxSemesters = null
    }

    val saveDocxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
    ) { uri ->
        if (uri != null) {
            viewModel.saveDocxToUri(uri, pendingDocxSemesters)
        }
        pendingDocxSemesters = null
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackupJsonToUri(uri)
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.restoreBackupJsonFromUri(uri)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    LaunchedEffect(state.pendingShareIntent) {
        val intent = state.pendingShareIntent
        if (intent != null) {
            context.startActivity(intent)
            viewModel.clearPendingShareIntent()
        }
    }

    if (state.isLoadingSession) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val coroutineScope = rememberCoroutineScope()

    val user = state.activeUser
    if (user == null) {
        AuthScreen(
            authBusy = state.authBusy,
            authError = state.authError,
            rememberedAccounts = state.rememberedAccounts,
            onLogin = viewModel::login,
            onRegister = viewModel::register,
            onGuestMode = viewModel::enterGuestMode,
            onForgotPassword = { email, onResult ->
                viewModel.sendPasswordReset(email) { err ->
                    onResult(err)
                }
            },
            onRemoveRememberedAccount = viewModel::removeRememberedAccount,
            onClearError = viewModel::clearAuthError
        )
        return
    }

    var showAssistantScreen by remember { mutableStateOf(false) }
    val assistantMessages by viewModel.assistantMessages.collectAsState()
    val hasSeenGuide by viewModel.hasSeenAssistantGuide.collectAsState()

    if (showAssistantScreen) {
        com.salman.gpamanager.ui.screens.AssistantScreen(
            messages = assistantMessages,
            decimalPlaces = state.preferences.gpaDecimalPlaces,
            hasSeenGuide = hasSeenGuide,
            onSendMessage = viewModel::sendAssistantQuery,
            onApplyPlan = viewModel::applyActionPlan,
            onUndoLastAction = viewModel::undoLastAction,
            onImportFile = viewModel::parseAndPlanFileImport,
            onSetHasSeenGuide = viewModel::setHasSeenAssistantGuide,
            onClearChat = viewModel::clearAssistantChat,
            onLeaveAssistantScreen = viewModel::leaveAssistantScreen,
            onBack = { showAssistantScreen = false }
        )
        return
    }

    if (user.isGuest) {
        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { paddingValues ->
            Box(modifier = Modifier.padding(paddingValues)) {
                GuestScreen(
                    overview = state.overview,
                    semesters = state.semesters,
                    decimalPlaces = state.preferences.gpaDecimalPlaces,
                    onAddSemester = viewModel::addOneTapSemester,
                    onAddSubject = viewModel::addOneTapSubject,
                    onSaveSemester = viewModel::saveSemester,
                    onDeleteSemester = viewModel::deleteSemester,
                    onSaveSubject = viewModel::saveSubject,
                    onDeleteSubject = viewModel::deleteSubject,
                    onExitGuestMode = viewModel::logout
                )
            }
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                NavigationBar {
                    MainTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = {
                                Text(
                                    text = tab.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
        ) { innerPadding ->
            when (currentTab) {
                MainTab.DASHBOARD -> DashboardScreen(
                    contentPadding = innerPadding,
                    user = user,
                    overview = state.overview,
                    semesters = state.semesters,
                    goalConfig = state.goalConfig,
                    preferences = state.preferences,
                    onNavigateToSemesters = { currentTab = MainTab.SEMESTERS },
                    onUpdateTotalDegreeCredits = viewModel::updateTotalDegreeCredits,
                    onGuestRegisterClick = { viewModel::logout }
                )
            MainTab.SEMESTERS -> SemestersScreen(
                contentPadding = innerPadding,
                userId = user.id,
                semesters = state.semesters,
                searchQuery = state.searchQuery,
                sortOption = state.sortOption,
                showArchived = state.showArchivedSemesters,
                collapsedSemesterIds = state.collapsedSemesterIds,
                decimalPlaces = state.preferences.gpaDecimalPlaces,
                onSearchQueryChange = viewModel::setSearchQuery,
                onSortOptionChange = viewModel::setSortOption,
                onShowArchivedChange = viewModel::setShowArchivedSemesters,
                onToggleSemesterExpanded = viewModel::toggleSemesterExpanded,
                onAddOneTapSemester = viewModel::addOneTapSemester,
                onAddOneTapSubject = viewModel::addOneTapSubject,
                onSaveSemester = viewModel::saveSemester,
                onToggleArchiveSemester = viewModel::toggleArchiveSemester,
                onDeleteSemester = viewModel::deleteSemester,
                onSaveSubject = viewModel::saveSubject,
                onDeleteSubject = viewModel::deleteSubject
            )
            MainTab.GOALS -> GpaGoalsScreen(
                contentPadding = innerPadding,
                overview = state.overview,
                goalConfig = state.goalConfig,
                whatIfA = state.whatIfSubjectsA,
                whatIfB = state.whatIfSubjectsB,
                decimalPlaces = state.preferences.gpaDecimalPlaces,
                onSaveGoalConfig = viewModel::saveGoalConfig,
                onAddHypothetical = viewModel::addHypotheticalSubject,
                onUpdateHypothetical = viewModel::updateHypotheticalSubject,
                onRemoveHypothetical = viewModel::removeHypotheticalSubject
            )
            MainTab.REPORTS -> ReportsScreen(
                contentPadding = innerPadding,
                user = user,
                overview = state.overview,
                semesters = state.semesters,
                searchQuery = state.searchQuery,
                sortOption = state.sortOption,
                decimalPlaces = state.preferences.gpaDecimalPlaces,
                onSearchQueryChange = viewModel::setSearchQuery,
                onSortOptionChange = viewModel::setSortOption,
                onSharePdf = viewModel::sharePdfReport,
                onSavePdf = { selectedList ->
                    pendingPdfSemesters = selectedList
                    val safeRoll = if (user.rollNumber.isNotBlank()) user.rollNumber else "Student"
                    val suffix = if (selectedList.size == 1) selectedList.first().semester.name.replace(Regex("[^A-Za-z0-9_-]"), "_") else "Transcript"
                    savePdfLauncher.launch("SmartGPA_${safeRoll}_$suffix.pdf")
                },
                onShareDocx = viewModel::shareDocxReport,
                onSaveDocx = { selectedList ->
                    pendingDocxSemesters = selectedList
                    val safeRoll = if (user.rollNumber.isNotBlank()) user.rollNumber else "Student"
                    val suffix = if (selectedList.size == 1) selectedList.first().semester.name.replace(Regex("[^A-Za-z0-9_-]"), "_") else "Transcript"
                    saveDocxLauncher.launch("SmartGPA_${safeRoll}_$suffix.docx")
                },
                onShareXlsx = viewModel::shareXlsxWorkbook,
                onSaveXlsx = { selectedList ->
                    pendingXlsxSemesters = selectedList
                    val safeRoll = if (user.rollNumber.isNotBlank()) user.rollNumber else "Student"
                    saveXlsxLauncher.launch("SmartGPA_${safeRoll}_Records.xlsx")
                },
                onUpdateExtendedProfile = viewModel::updateExtendedProfile,
                onCheckForUpdates = {
                    val url = com.salman.gpamanager.config.AppConfig.LATEST_RELEASE_URL
                    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                    try {
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        android.widget.Toast.makeText(context, "Could not open browser", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            )
            MainTab.PROFILE -> ProfileSettingsScreen(
                contentPadding = innerPadding,
                user = user,
                preferences = state.preferences,
                backups = state.backups,
                isSyncingCloud = state.isSyncingCloud,
                onUpdateProfile = viewModel::updateProfile,
                onUpdatePassword = viewModel::updatePassword,
                onThemeModeChange = viewModel::setThemeMode,
                onDynamicColorsChange = viewModel::setUseDynamicColors,
                onGpaDecimalsChange = viewModel::setGpaDecimalPlaces,
                onSyncCloudNow = viewModel::syncCloudNow,
                onRestoreCloudNow = viewModel::restoreFromCloudNow,
                onSaveGpaScale = viewModel::saveGpaScale,
                onResetGpaScale = viewModel::resetGpaScaleToDefault,
                onCreateSnapshot = viewModel::createLocalBackupSnapshot,
                onRestoreSnapshot = viewModel::restoreFromSnapshot,
                onDeleteSnapshot = viewModel::deleteBackupSnapshot,
                onExportJsonBackup = {
                    exportBackupLauncher.launch("SmartGPA_${user.rollNumber}_Backup.json")
                },
                onImportJsonBackup = {
                    restoreBackupLauncher.launch(arrayOf("application/json", "*/*"))
                },
                onRequestNotificationPermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onSendFeedback = { msg, onResult ->
                    viewModel.sendFeedback(msg, onResult)
                },
                onInviteFriends = {
                    val link = com.salman.gpamanager.config.AppConfig.INVITE_LINK
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    val clip = android.content.ClipData.newPlainText("Smart GPA Manager Invite Link", link)
                    clipboard.setPrimaryClip(clip)
                    android.widget.Toast.makeText(context, "Invite link copied to clipboard", android.widget.Toast.LENGTH_SHORT).show()

                    val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(android.content.Intent.EXTRA_TEXT, "Try Smart GPA Manager, a simple GPA and CGPA tracker: $link")
                    }
                    context.startActivity(android.content.Intent.createChooser(shareIntent, "Invite friends via"))
                },
                onCheckForUpdates = {
                    val url = com.salman.gpamanager.config.AppConfig.LATEST_RELEASE_URL
                    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                    try {
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        android.widget.Toast.makeText(context, "Could not open browser", android.widget.Toast.LENGTH_SHORT).show()
                    }
                },
                onLogout = viewModel::logout
            )
        }
    }
    if (currentTab != MainTab.PROFILE) {
        com.salman.gpamanager.ui.components.DraggableAssistantFab(
            yRatio = state.preferences.assistantFabYRatio,
            onDragYRatioChanged = viewModel::setAssistantFabYRatio,
            onClick = { showAssistantScreen = true }
        )
    }
}
}
