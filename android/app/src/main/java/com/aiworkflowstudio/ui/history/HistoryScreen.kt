package com.aiworkflowstudio.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aiworkflowstudio.ui.StudioUiState
import com.aiworkflowstudio.ui.components.EmptyStateCard
import com.aiworkflowstudio.ui.components.StatusPill

@Composable
fun HistoryScreen(
    state: StudioUiState,
    onRefresh: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            OutlinedButton(onClick = onRefresh) { Text("Refresh History") }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.executions.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No execution records",
                        description = "Run history from the persistent PostgreSQL engine will appear here once Phase 3 execution is enabled.",
                    )
                }
            } else {
                items(state.executions, key = { it.id }) { exec ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(exec.workflowName, style = MaterialTheme.typography.titleMedium)
                                StatusPill(exec.status)
                            }
                            Text(
                                "ID: ${exec.id} · ${exec.triggerType}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "Started: ${exec.startedAt} · Finished: ${exec.finishedAt ?: "—"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            exec.totalPromptTokens?.let { p ->
                                Text(
                                    "Tokens: prompt=$p completion=${exec.totalCompletionTokens ?: 0}",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                            exec.errorMessage?.let { err ->
                                Text(err, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}
