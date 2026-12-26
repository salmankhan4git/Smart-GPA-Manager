package com.salman.gpamanager.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.rounded.Add
import androidx.compose.foundation.background
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.salman.gpamanager.data.local.entity.BackupSnapshotEntity
import com.salman.gpamanager.domain.calculator.GpaCalculator
import com.salman.gpamanager.domain.model.AppThemeMode
import com.salman.gpamanager.domain.model.GpaScaleEntry
import com.salman.gpamanager.domain.model.UserPreferencesState
import com.salman.gpamanager.domain.model.UserProfile
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileSettingsScreen(
    contentPadding: PaddingValues,
    user: UserProfile,
    preferences: UserPreferencesState,
    backups: List<BackupSnapshotEntity>,
    isSyncingCloud: Boolean,
    onUpdateProfile: (fullName: String, rollNumber: String, gmail: String) -> Unit,
    onUpdatePassword: (currentPassword: String, newPassword: String) -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onDynamicColorsChange: (Boolean) -> Unit,
    onGpaDecimalsChange: (Int) -> Unit,
    onSyncCloudNow: () -> Unit,
    onRestoreCloudNow: () -> Unit,
    onSaveGpaScale: (List<GpaScaleEntry>?) -> Unit,
    onResetGpaScale: () -> Unit,
    onCreateSnapshot: (label: String) -> Unit,
    onRestoreSnapshot: (BackupSnapshotEntity) -> Unit,
    onDeleteSnapshot: (BackupSnapshotEntity) -> Unit,
    onExportJsonBackup: () -> Unit,
    onImportJsonBackup: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSendFeedback: (message: String, onResult: (String?) -> Unit) -> Unit,
    onInviteFriends: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onLogout: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }
    val scope = rememberCoroutineScope()

    var showEditProfileDialog by remember(user.id) { mutableStateOf(false) }
    var showChangePasswordDialog by remember(user.id) { mutableStateOf(false) }

    var showGpaScaleEditor by remember(user.id) { mutableStateOf(false) }
    var showResetScaleConfirmDialog by remember(user.id) { mutableStateOf(false) }

    var showFeedbackDialog by remember(user.id) { mutableStateOf(false) }
    var feedbackComment by remember(user.id) { mutableStateOf("") }
    var isSendingFeedback by remember(user.id) { mutableStateOf(false) }
    var feedbackError by remember(user.id) { mutableStateOf<String?>(null) }

    // Phase 7: Collapsed Advanced Section
    var showAdvancedSection by remember(user.id) { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 10.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Profile Header Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Icon(
                                    Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(10.dp).size(28.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = user.fullName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Roll: ${user.rollNumber}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = user.gmail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { showEditProfileDialog = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit Profile")
                        }
                    }

                    if (user.isGuest) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "Guest Mode (Offline Only)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Cloud Backup Row (Phase 7)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Cloud Backup",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val lastSyncStr = user.lastSyncedAt?.let { dateFormat.format(Date(it)) } ?: "Never synced"
                    Text(
                        text = if (user.isGuest) "Guest mode is local only. Log in to sync to cloud." else "Last Synced: $lastSyncStr",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!user.isGuest) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onSyncCloudNow,
                                enabled = !isSyncingCloud,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isSyncingCloud) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Sync Now")
                                }
                            }
                            OutlinedButton(
                                onClick = onRestoreCloudNow,
                                enabled = !isSyncingCloud,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Restore")
                            }
                        }
                    }
                }
            }
        }

        // Appearance & Preferences
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Theme & Display",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AppThemeMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = preferences.themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                shape = SegmentedButtonDefaults.itemShape(idx, AppThemeMode.entries.size)
                            ) {
                                Text(mode.label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = preferences.gpaDecimalPlaces == 2,
                            onClick = { onGpaDecimalsChange(2) },
                            shape = SegmentedButtonDefaults.itemShape(0, 2)
                        ) {
                            Text("2 Decimals", style = MaterialTheme.typography.labelSmall)
                        }
                        SegmentedButton(
                            selected = preferences.gpaDecimalPlaces == 3,
                            onClick = { onGpaDecimalsChange(3) },
                            shape = SegmentedButtonDefaults.itemShape(1, 2)
                        ) {
                            Text("3 Decimals", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        // Security / Account Actions
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!user.isGuest) {
                        OutlinedButton(
                            onClick = { showChangePasswordDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Change Account Password")
                        }
                    }

                    Button(
                        onClick = onLogout,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (user.isGuest) "Exit Guest Mode" else "Log Out")
                    }
                }
            }
        }

        // Collapsed "Advanced" Section (Phase 7 & Phase 4 hidden scale editor)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAdvancedSection = !showAdvancedSection },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Advanced Options",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = if (showAdvancedSection) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Toggle Advanced"
                        )
                    }

                    AnimatedVisibility(visible = showAdvancedSection) {
                        Column(
                            modifier = Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider()

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onExportJsonBackup,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Export JSON")
                                }
                                OutlinedButton(
                                    onClick = onImportJsonBackup,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Restore File")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (user.gpaScale != null) "Custom Scale active" else "Default GPA scale",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (user.gpaScale != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold
                                )
                                TextButton(
                                    onClick = { showGpaScaleEditor = true }
                                ) {
                                    Text("GPA Scale", style = MaterialTheme.typography.labelSmall)
                                }
                            }

                            if (user.gpaScale != null) {
                                OutlinedButton(
                                    onClick = { showResetScaleConfirmDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Reset to default scale", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Task 3: Grouped Profile Actions Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ProfileActionCard(
                    title = "Check for updates",
                    subtitle = "Version 3.1.1 - You're up to date",
                    icon = Icons.Outlined.SystemUpdate,
                    iconBgColor = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.primary,
                    showDotBadge = true,
                    onClick = onCheckForUpdates
                )

                ProfileActionCard(
                    title = "Invite friends",
                    subtitle = "Share the app with classmates",
                    icon = Icons.Outlined.GroupAdd,
                    iconBgColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    showDotBadge = false,
                    onClick = onInviteFriends
                )

                if (!user.isGuest) {
                    ProfileActionCard(
                        title = "Feedback",
                        subtitle = "Tell us what to improve",
                        icon = Icons.Outlined.Feedback,
                        iconBgColor = MaterialTheme.colorScheme.tertiaryContainer,
                        iconTint = MaterialTheme.colorScheme.tertiary,
                        showDotBadge = false,
                        onClick = { showFeedbackDialog = true }
                    )
                }
            }
        }

            if (showFeedbackDialog && !user.isGuest) {
                AlertDialog(
                    onDismissRequest = { if (!isSendingFeedback) showFeedbackDialog = false },
                    title = { Text("Send Feedback") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Write your comment or suggestions:", style = MaterialTheme.typography.bodySmall)
                            OutlinedTextField(
                                value = feedbackComment,
                                onValueChange = { text ->
                                    if (text.length <= 1000) {
                                        feedbackComment = text
                                        feedbackError = null
                                    }
                                },
                                placeholder = { Text("Type here...") },
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Text(
                                    text = "${feedbackComment.length}/1000",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (feedbackComment.length > 1000) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (feedbackError != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = feedbackError!!,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val clean = feedbackComment.trim()
                                if (clean.isBlank()) {
                                    feedbackError = "Feedback message cannot be empty."
                                    return@Button
                                }
                                isSendingFeedback = true
                                feedbackError = null
                                onSendFeedback(clean) { err ->
                                    isSendingFeedback = false
                                    if (err == null) {
                                        feedbackComment = ""
                                        showFeedbackDialog = false
                                    } else {
                                        feedbackError = err
                                    }
                                }
                            },
                            enabled = !isSendingFeedback && feedbackComment.isNotBlank() && feedbackComment.length <= 1000
                        ) {
                            if (isSendingFeedback) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(Modifier.width(6.dp))
                                Text("Sending...")
                            } else {
                                Text(if (feedbackError != null) "Retry" else "Send")
                            }
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { showFeedbackDialog = false },
                            enabled = !isSendingFeedback
                        ) { Text("Cancel") }
                    }
                )
            }
        }
    }

    if (showEditProfileDialog) {
        var name by remember { mutableStateOf(user.fullName) }
        var roll by remember { mutableStateOf(user.rollNumber) }
        var mail by remember { mutableStateOf(user.gmail) }
        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = { Text("Edit Student Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = roll,
                        onValueChange = { roll = it },
                        label = { Text("Roll Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = mail,
                        onValueChange = { mail = it },
                        label = { Text("Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank() && roll.isNotBlank()) {
                            onUpdateProfile(name.trim(), roll.trim(), mail.trim())
                            showEditProfileDialog = false
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showChangePasswordDialog) {
        var currentPw by remember { mutableStateOf("") }
        var newPw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showChangePasswordDialog = false },
            title = { Text("Change Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = currentPw,
                        onValueChange = { currentPw = it },
                        label = { Text("Current Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPw,
                        onValueChange = { newPw = it },
                        label = { Text("New Password (min 6 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (currentPw.isNotBlank() && newPw.length >= 6) {
                            onUpdatePassword(currentPw, newPw)
                            showChangePasswordDialog = false
                        }
                    }
                ) {
                    Text("Update Password")
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangePasswordDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showResetScaleConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetScaleConfirmDialog = false },
            title = { Text("Reset GPA Scale?") },
            text = { Text("Reset to official default GPA formula? All subject GPAs will be recalculated.") },
            confirmButton = {
                Button(
                    onClick = {
                        onResetGpaScale()
                        showResetScaleConfirmDialog = false
                    }
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetScaleConfirmDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showGpaScaleEditor) {
        GpaScaleEditorSheet(
            currentScale = user.gpaScale ?: GpaCalculator.defaultGpaScale(),
            onDismiss = { showGpaScaleEditor = false },
            onSaveScale = { scale ->
                onSaveGpaScale(scale)
                showGpaScaleEditor = false
            },
            onResetDefault = {
                onResetGpaScale()
                showGpaScaleEditor = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GpaScaleEditorSheet(
    currentScale: List<GpaScaleEntry>,
    onDismiss: () -> Unit,
    onSaveScale: (List<GpaScaleEntry>) -> Unit,
    onResetDefault: () -> Unit
) {
    var entries by remember { mutableStateOf(currentScale.sortedByDescending { it.minMarks }) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "GPA Scale Editor", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TextButton(onClick = { showResetConfirmDialog = true }) {
                    Text("Reset Default")
                }
            }

            Text(
                text = "Edit grading scale thresholds, GPA values, and letter grades. Recalculates all grades automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (validationError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = validationError!!,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(entries) { index, entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = entry.minMarks.toString(),
                            onValueChange = { str ->
                                val v = (str.toIntOrNull() ?: 0).coerceIn(0, 100)
                                val updated = entries.toMutableList()
                                updated[index] = entry.copy(minMarks = v)
                                entries = updated
                                validationError = null
                            },
                            label = { Text("Min %") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )

                        OutlinedTextField(
                            value = entry.gpa.toString(),
                            onValueChange = { str ->
                                val v = (str.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                                val updated = entries.toMutableList()
                                updated[index] = entry.copy(gpa = v)
                                entries = updated
                                validationError = null
                            },
                            label = { Text("GPA") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )

                        OutlinedTextField(
                            value = entry.gradeLetter,
                            onValueChange = { str ->
                                val updated = entries.toMutableList()
                                updated[index] = entry.copy(gradeLetter = str.trim().uppercase())
                                entries = updated
                                validationError = null
                            },
                            label = { Text("Grade") },
                            singleLine = true,
                            modifier = Modifier.weight(0.9f)
                        )

                        IconButton(
                            onClick = {
                                if (entries.size > 1) {
                                    val updated = entries.toMutableList()
                                    updated.removeAt(index)
                                    entries = updated
                                } else {
                                    validationError = "Scale must contain at least one row."
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete Row", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    val lowestMin = ((entries.minOfOrNull { it.minMarks } ?: 50) - 5).coerceAtLeast(0)
                    entries = entries + GpaScaleEntry(minMarks = lowestMin, gpa = 1.0, gradeLetter = "D")
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Scale Row")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }

                Button(
                    onClick = {
                        val minMarksList = entries.map { it.minMarks }
                        if (minMarksList.distinct().size != minMarksList.size) {
                            validationError = "Duplicate minimum marks threshold found."
                            return@Button
                        }
                        if (entries.any { it.minMarks < 0 || it.minMarks > 100 }) {
                            validationError = "Marks threshold must be between 0 and 100."
                            return@Button
                        }
                        if (entries.any { it.gpa < 0.0 }) {
                            validationError = "GPA cannot be negative."
                            return@Button
                        }
                        if (entries.any { it.gradeLetter.isBlank() }) {
                            validationError = "Grade letter required for all rows."
                            return@Button
                        }
                        val sorted = entries.sortedByDescending { it.minMarks }
                        onSaveScale(sorted)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save Scale")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            title = { Text("Reset GPA Scale?") },
            text = { Text("Reset to default formula? All subject GPAs will be recalculated.") },
            confirmButton = {
                Button(
                    onClick = {
                        onResetDefault()
                        showResetConfirmDialog = false
                    }
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ProfileActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBgColor: androidx.compose.ui.graphics.Color,
    iconTint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    showDotBadge: Boolean = false,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(iconBgColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (showDotBadge) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.NavigateNext,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
