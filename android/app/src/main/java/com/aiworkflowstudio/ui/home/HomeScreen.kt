package com.aiworkflowstudio.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aiworkflowstudio.core.designsystem.CatAi
import com.aiworkflowstudio.core.designsystem.CyanAccent
import com.aiworkflowstudio.core.designsystem.EmeraldSuccess
import com.aiworkflowstudio.core.designsystem.IndigoPrimary
import com.aiworkflowstudio.core.designsystem.RoseError
import com.aiworkflowstudio.ui.StudioUiState
import com.aiworkflowstudio.ui.components.EmptyStateCard
import com.aiworkflowstudio.ui.components.StatCard
import com.aiworkflowstudio.ui.components.StatusPill

@Composable
fun HomeScreen(
    state: StudioUiState,
    onRefresh: () -> Unit,
    onOpenWorkflows: () -> Unit,
    onOpenAiStudio: () -> Unit,
) {
    val dash = state.dashboard
    val totalWorkflows = dash?.totalWorkflows ?: state.workflows.size
    val activeWorkflows = dash?.activeWorkflows ?: state.workflows.count { it.isActive }
    val totalExecs = dash?.totalExecutions ?: 0
    val successExecs = dash?.successfulExecutions ?: 0
    val failedExecs = dash?.failedExecutions ?: 0
    val connectedProviders = dash?.connectedProviders ?: 0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Backend Connection",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = state.backendUrl,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        state.health?.let { h ->
                            Text(
                                text = "DB: ${h.database} · Redis: ${h.redis} · v${h.version}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    StatusPill(state.health?.status ?: "offline")
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Total Workflows", totalWorkflows.toString(), IndigoPrimary, Modifier.weight(1f))
                StatCard("Active", activeWorkflows.toString(), EmeraldSuccess, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Executions", totalExecs.toString(), CyanAccent, Modifier.weight(1f))
                StatCard("AI Providers", connectedProviders.toString(), CatAi, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Succeeded", successExecs.toString(), EmeraldSuccess, Modifier.weight(1f))
                StatCard("Failed", failedExecs.toString(), RoseError, Modifier.weight(1f))
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onOpenWorkflows) { Text("Manage Workflows") }
                OutlinedButton(onClick = onOpenAiStudio) { Text("AI Providers") }
                OutlinedButton(onClick = onRefresh) { Text("Refresh") }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text("Recent Activity", style = MaterialTheme.typography.titleLarge)
        }

        val recent = dash?.recentExecutions.orEmpty()
        if (recent.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No executions yet",
                    description = "Phase 1 foundation is connected. Workflow graph execution and live monitoring arrive in Phase 3.",
                )
            }
        } else {
            items(recent, key = { it.id }) { exec ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(exec.workflowName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${exec.triggerType} · ${exec.startedAt}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusPill(exec.status)
                    }
                }
            }
        }
    }
}
