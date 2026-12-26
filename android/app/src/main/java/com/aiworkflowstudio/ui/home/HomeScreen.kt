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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.aiworkflowstudio.core.designsystem.FigureTextStyle
import com.aiworkflowstudio.core.designsystem.TabularMonoStyle
import com.aiworkflowstudio.core.designsystem.semanticMuted
import com.aiworkflowstudio.core.designsystem.semanticNegative
import com.aiworkflowstudio.core.designsystem.semanticPositive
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
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val mutedColor = semanticMuted(isDark)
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Backend connection",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = state.backendUrl,
                            style = TabularMonoStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        state.health?.let { h ->
                            Text(
                                text = "Database ${h.database} · Redis ${h.redis} · v${h.version}",
                                style = TabularMonoStyle,
                                color = mutedColor,
                            )
                        }
                    }
                    StatusPill(state.health?.status ?: "offline")
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatCard(
                    label = "Workflows",
                    value = totalWorkflows.toString(),
                    modifier = Modifier.weight(1f),
                )
                StatCard(
                    label = "Active",
                    value = activeWorkflows.toString(),
                    dotColor = if (activeWorkflows > 0) semanticPositive(isDark) else null,
                    modifier = Modifier.weight(1f),
                )
                StatCard(
                    label = "Providers",
                    value = connectedProviders.toString(),
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(12.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Executions",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Database total",
                            style = TabularMonoStyle,
                            color = mutedColor,
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Total",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = totalExecs.toString(),
                                style = FigureTextStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Succeeded",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = successExecs.toString(),
                                style = FigureTextStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Failed",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = failedExecs.toString(),
                                style = FigureTextStyle,
                                color = if (failedExecs > 0) {
                                    semanticNegative(isDark)
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = onOpenWorkflows) { Text("Manage workflows") }
                OutlinedButton(onClick = onOpenAiStudio) { Text("AI providers") }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Recent activity", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onRefresh) {
                    Text(
                        text = "Refresh",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        val recent = dash?.recentExecutions.orEmpty()
        if (recent.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No executions yet",
                    description = "Workflow graph execution and live monitoring arrive in Phase 3. Create and edit draft workflows from Workflows.",
                )
            }
        } else {
            items(recent, key = { it.id }) { exec ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(exec.workflowName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${exec.triggerType} · ${exec.startedAt}",
                                style = TabularMonoStyle,
                                color = mutedColor,
                            )
                        }
                        StatusPill(exec.status)
                    }
                }
            }
        }
    }
}
