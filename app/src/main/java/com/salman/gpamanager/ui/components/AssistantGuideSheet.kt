package com.salman.gpamanager.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantGuideSheet(
    onDismiss: () -> Unit,
    onSelectExample: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val expandedSectionMap = remember {
        mutableStateMapOf(
            "Ask" to true,
            "Add" to true,
            "Update" to false,
            "Delete" to false,
            "Import" to false,
            "Safety & Offline" to false
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Assistant Guide & Example Sentences", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            Text(
                "Tap any example sentence to copy it into your input box. Nothing is changed until you tap Apply.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Section 1: Ask
                item {
                    GuideSection(
                        title = "1. Ask Questions",
                        subtitle = "Queries, stats, performance, and trends",
                        isExpanded = expandedSectionMap["Ask"] ?: false,
                        onToggle = { expandedSectionMap["Ask"] = !(expandedSectionMap["Ask"] ?: false) }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            GuideExampleRow("Failed papers", onSelectExample)
                            GuideExampleRow("Best papers", onSelectExample)
                            GuideExampleRow("Lowest marks", onSelectExample)
                            GuideExampleRow("What is my CGPA?", onSelectExample)
                            GuideExampleRow("Compare semester 1 and 2", onSelectExample)
                        }
                    }
                }

                // Section 2: Add
                item {
                    GuideSection(
                        title = "2. Add Semesters & Subjects",
                        subtitle = "Single, bulk, or Roman Urdu add commands",
                        isExpanded = expandedSectionMap["Add"] ?: false,
                        onToggle = { expandedSectionMap["Add"] = !(expandedSectionMap["Add"] ?: false) }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            GuideExampleRow("add semester 3", onSelectExample)
                            GuideExampleRow("Semester 2 mein Math add karo CH 3 marks 85", onSelectExample)
                            GuideExampleRow("Semester 1: Math 3 CH 85, Physics 3 CH 70", onSelectExample)
                            GuideExampleRow("naya semester banao", onSelectExample)
                        }
                    }
                }

                // Section 3: Update
                item {
                    GuideSection(
                        title = "3. Update & Edit",
                        subtitle = "Modify marks, CH, component scores, or names",
                        isExpanded = expandedSectionMap["Update"] ?: false,
                        onToggle = { expandedSectionMap["Update"] = !(expandedSectionMap["Update"] ?: false) }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            GuideExampleRow("update Math marks to 90", onSelectExample)
                            GuideExampleRow("Physics ka CH 4 karo", onSelectExample)
                            GuideExampleRow("rename Physics to Applied Physics", onSelectExample)
                            GuideExampleRow("clear marks of Math", onSelectExample)
                        }
                    }
                }

                // Section 4: Delete
                item {
                    GuideSection(
                        title = "4. Delete Actions",
                        subtitle = "Remove subjects or semesters (with preview & confirmation)",
                        isExpanded = expandedSectionMap["Delete"] ?: false,
                        onToggle = { expandedSectionMap["Delete"] = !(expandedSectionMap["Delete"] ?: false) }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            GuideExampleRow("delete Chemistry", onSelectExample)
                            GuideExampleRow("semester 3 delete karo", onSelectExample)
                            GuideExampleRow("delete all subjects of semester 2", onSelectExample)
                        }
                    }
                }

                // Section 5: Import
                item {
                    GuideSection(
                        title = "5. Import from File or Text",
                        subtitle = ".csv, .txt, .xlsx files or pasted tables",
                        isExpanded = expandedSectionMap["Import"] ?: false,
                        onToggle = { expandedSectionMap["Import"] = !(expandedSectionMap["Import"] ?: false) }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Supported Formats: .csv, .txt, .xlsx (max 2 MB, 500 rows). Column headers (Semester, Subject, CH, Marks) detected automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            GuideExampleRow("Semester, Subject, CH, Marks", onSelectExample)
                            GuideExampleRow("Semester 1, Programming, 3, 85", onSelectExample)
                        }
                    }
                }

                // Section 6: Safety & Offline
                item {
                    GuideSection(
                        title = "6. Safety & 100% Offline",
                        subtitle = "Full local control & multi-step Undo",
                        isExpanded = expandedSectionMap["Safety & Offline"] ?: false,
                        onToggle = { expandedSectionMap["Safety & Offline"] = !(expandedSectionMap["Safety & Offline"] ?: false) }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("• Safety: Nothing changes until you review the Action Preview card and tap Apply.", style = MaterialTheme.typography.bodySmall)
                            Text("• Undo: Last 10 operations can be undone instantly.", style = MaterialTheme.typography.bodySmall)
                            Text("• Offline: All AI actions & imports run 100% locally on your device.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideSection(
    title: String,
    subtitle: String,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun GuideExampleRow(
    text: String,
    onSelectExample: (String) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelectExample(text) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.Rounded.ContentCopy,
                contentDescription = "Copy Example",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp)
            )
        }
    }
}
