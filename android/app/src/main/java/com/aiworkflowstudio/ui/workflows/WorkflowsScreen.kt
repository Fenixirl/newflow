package com.aiworkflowstudio.ui.workflows

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.aiworkflowstudio.core.designsystem.TabularMonoStyle
import com.aiworkflowstudio.core.designsystem.semanticMuted
import com.aiworkflowstudio.core.model.WorkflowSummaryDto
import com.aiworkflowstudio.ui.StudioUiState
import com.aiworkflowstudio.ui.components.EmptyStateCard
import com.aiworkflowstudio.ui.components.StatusPill

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkflowsScreen(
    state: StudioUiState,
    onRefresh: () -> Unit,
    onCreate: (String, String) -> Unit,
    onOpenEditor: (String) -> Unit,
    onToggleActive: (String, Boolean) -> Unit,
    onDuplicate: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val mutedColor = semanticMuted(isDark)
    var showCreateDialog by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<WorkflowSummaryDto?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(onClick = { showCreateDialog = true }) { Text("New workflow") }
            OutlinedButton(onClick = onRefresh) { Text("Sync") }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.workflows.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No saved workflows",
                        description = "Create a workflow draft or clone a template, then tap Edit canvas to open the visual editor",
                        action = {
                            Button(onClick = { showCreateDialog = true }) { Text("Create workflow") }
                        },
                    )
                }
            } else {
                items(state.workflows, key = { it.id }) { wf ->
                    Card(
                        onClick = { onOpenEditor(wf.id) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(wf.name, style = MaterialTheme.typography.titleLarge)
                                    if (wf.description.isNotBlank()) {
                                        Text(
                                            wf.description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Switch(
                                    checked = wf.isActive,
                                    onCheckedChange = { onToggleActive(wf.id, it) },
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusPill(if (wf.isActive) "active" else "inactive")
                                Text(
                                    "v${wf.version} · ${wf.nodeCount} nodes · ${wf.edgeCount} edges · schema ${wf.schemaVersion}",
                                    style = TabularMonoStyle,
                                    color = mutedColor,
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(onClick = { onOpenEditor(wf.id) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Edit canvas", maxLines = 1)
                                }
                                OutlinedButton(onClick = { onDuplicate(wf.id) }) {
                                    Text("Duplicate", maxLines = 1)
                                }
                                TextButton(onClick = { deleteCandidate = wf }) {
                                    Text(
                                        "Delete",
                                        color = MaterialTheme.colorScheme.error,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create workflow draft") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Workflow name") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description") },
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCreate(name, description)
                    showCreateDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }

    deleteCandidate?.let { wf ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete workflow?") },
            text = { Text("Delete '${wf.name}' permanently from the backend and local cache?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(wf.id)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") }
            },
        )
    }
}
