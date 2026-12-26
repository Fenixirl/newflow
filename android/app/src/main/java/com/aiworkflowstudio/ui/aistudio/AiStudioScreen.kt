package com.aiworkflowstudio.ui.aistudio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.aiworkflowstudio.core.designsystem.TabularMonoStyle
import com.aiworkflowstudio.core.designsystem.semanticMuted
import com.aiworkflowstudio.core.model.AIProviderDto
import com.aiworkflowstudio.ui.StudioUiState
import com.aiworkflowstudio.ui.components.EmptyStateCard
import com.aiworkflowstudio.ui.components.StatusPill

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiStudioScreen(
    state: StudioUiState,
    onAddProvider: (name: String, kind: String, baseUrl: String, apiKey: String, defaultModel: String, isPrimary: Boolean) -> Unit,
    onTestProvider: (String) -> Unit,
    onRefreshModels: (String) -> Unit,
    onDeleteProvider: (String) -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val mutedColor = semanticMuted(isDark)
    var showAddDialog by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<AIProviderDto?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(onClick = { showAddDialog = true }) { Text("Add provider") }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.providers.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No AI providers configured",
                        description = "Add FreeLLMAPI or any OpenAI-compatible endpoint. API keys are encrypted on the backend and never stored in this APK.",
                        action = {
                            Button(onClick = { showAddDialog = true }) { Text("Connect FreeLLMAPI") }
                        },
                    )
                }
            } else {
                items(state.providers, key = { it.id }) { provider ->
                    val models = state.discoveredModels[provider.id].orEmpty()
                    Card(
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
                                    Text(
                                        text = if (provider.isPrimary) "${provider.name} (Primary)" else provider.name,
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                    Text(
                                        text = "${provider.providerKind} · ${provider.baseUrl}",
                                        style = TabularMonoStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "Key ${provider.apiKeyPreview} · Default ${provider.defaultModel ?: "auto"}",
                                        style = TabularMonoStyle,
                                        color = mutedColor,
                                    )
                                }
                                StatusPill(provider.lastStatus)
                            }
                            provider.lastError?.let { err ->
                                Text(
                                    err,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(onClick = { onTestProvider(provider.id) }) {
                                    Text("Test", maxLines = 1)
                                }
                                OutlinedButton(onClick = { onRefreshModels(provider.id) }) {
                                    Text("Discover models", maxLines = 1)
                                }
                                TextButton(onClick = { deleteCandidate = provider }) {
                                    Text(
                                        "Remove",
                                        color = MaterialTheme.colorScheme.error,
                                        maxLines = 1,
                                    )
                                }
                            }
                            if (models.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text(
                                    "Live models (${models.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    models.take(12).forEach { model ->
                                        val caps = buildList {
                                            if (model.supportsTools == true) add("tools")
                                            if (model.supportsVision == true) add("vision")
                                            if (model.supportsStreaming == true) add("stream")
                                            model.contextWindow?.let { add("${it / 1000}k ctx") }
                                        }.joinToString(" · ").ifBlank { "capabilities unreported" }
                                        Column {
                                            Text(
                                                model.id,
                                                style = TabularMonoStyle,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                caps,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = mutedColor,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("FreeLLMAPI") }
        var kind by remember { mutableStateOf("freellmapi") }
        var baseUrl by remember { mutableStateOf("") }
        var apiKey by remember { mutableStateOf("") }
        var defaultModel by remember { mutableStateOf("auto") }
        var isPrimary by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add OpenAI-compatible provider") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Name") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = kind,
                        onValueChange = { kind = it },
                        label = { Text("Kind (freellmapi, openrouter, openai, groq)") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("Base URL (e.g. https://host/v1)") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text("API key (encrypted on backend)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = defaultModel,
                        onValueChange = { defaultModel = it },
                        label = { Text("Default model") },
                        singleLine = true,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isPrimary, onCheckedChange = { isPrimary = it })
                        Text("Set as primary AI provider")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddProvider(
                        name,
                        kind.ifBlank { "custom_openai" },
                        baseUrl,
                        apiKey,
                        defaultModel,
                        isPrimary,
                    )
                    showAddDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            },
        )
    }

    deleteCandidate?.let { p ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Remove AI provider?") },
            text = { Text("Remove '${p.name}' and its encrypted API key from the backend?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProvider(p.id)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") }
            },
        )
    }
}
