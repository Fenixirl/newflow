package com.aiworkflowstudio.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aiworkflowstudio.core.model.EdgeDefDto
import com.aiworkflowstudio.core.model.NodeCatalogItemDto
import com.aiworkflowstudio.core.model.NodeDefDto
import com.aiworkflowstudio.core.model.ValidationIssueDto
import kotlinx.coroutines.delay

@Composable
fun NodeInspectorPanel(
    state: EditorUiState,
    onUpdateWorkflowMeta: (String, String) -> Unit,
    onUpdateNodeLabel: (String, String) -> Unit,
    onUpdateNodeDisabled: (String, Boolean) -> Unit,
    onSetNodeConfigEntry: (String, String, String) -> Unit,
    onRemoveNodeConfigEntry: (String, String) -> Unit,
    onCopySelection: () -> Unit,
    onPasteClipboard: () -> Unit,
    onClearSelection: () -> Unit,
    onRequestDeleteSelection: () -> Unit,
    onValidate: () -> Unit,
    onExportJson: () -> Unit,
    onSelectIssueTarget: (ValidationIssueDto) -> Unit,
    modifier: Modifier = Modifier,
) {
    val catalogByType = remember(state.catalog) { state.catalog.associateBy { it.type } }
    val nodesById = remember(state.nodes) { state.nodes.associateBy { it.id } }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when {
            state.selectedNodeIds.size == 1 -> {
                val nodeId = state.selectedNodeIds.first()
                val node = nodesById[nodeId]
                if (node != null) {
                    SingleNodeInspector(
                        node = node,
                        catalogItem = catalogByType[node.type],
                        issues = state.validationResult?.issues?.filter { it.nodeId == node.id }.orEmpty(),
                        onUpdateLabel = { onUpdateNodeLabel(node.id, it) },
                        onUpdateDisabled = { onUpdateNodeDisabled(node.id, it) },
                        onSetConfig = { k, v -> onSetNodeConfigEntry(node.id, k, v) },
                        onRemoveConfig = { k -> onRemoveNodeConfigEntry(node.id, k) },
                        onCopy = onCopySelection,
                        onDelete = onRequestDeleteSelection,
                    )
                }
            }

            state.selectedNodeIds.size > 1 -> {
                MultiNodeInspector(
                    selectedCount = state.selectedNodeIds.size,
                    hasClipboard = state.hasClipboard,
                    onCopy = onCopySelection,
                    onPaste = onPasteClipboard,
                    onClearSelection = onClearSelection,
                    onDelete = onRequestDeleteSelection,
                )
            }

            state.selectedEdgeId != null -> {
                val edge = state.edges.firstOrNull { it.id == state.selectedEdgeId }
                if (edge != null) {
                    EdgeInspector(
                        edge = edge,
                        sourceNode = nodesById[edge.sourceNodeId],
                        targetNode = nodesById[edge.targetNodeId],
                        issues = state.validationResult?.issues?.filter { it.edgeId == edge.id }.orEmpty(),
                        onDelete = onRequestDeleteSelection,
                    )
                }
            }

            else -> {
                WorkflowSummaryInspector(
                    state = state,
                    onUpdateMeta = onUpdateWorkflowMeta,
                    onValidate = onValidate,
                    onExportJson = onExportJson,
                    onSelectIssueTarget = onSelectIssueTarget,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SingleNodeInspector(
    node: NodeDefDto,
    catalogItem: NodeCatalogItemDto?,
    issues: List<ValidationIssueDto>,
    onUpdateLabel: (String) -> Unit,
    onUpdateDisabled: (Boolean) -> Unit,
    onSetConfig: (String, String) -> Unit,
    onRemoveConfig: (String) -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
) {
    val accent = categoryColor(node.category)
    val hairline = hairlineBorderColor()
    val negative = negativeInkColor()
    var labelDraft by remember(node.id, node.label) { mutableStateOf(node.label) }
    var newKey by remember(node.id) { mutableStateOf("") }
    var newValue by remember(node.id) { mutableStateOf("") }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = categoryIcon(node.category),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Node inspector",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            )
            Text(
                text = "${categoryDisplayName(node.category)} · ${node.id}",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        QuietTag(label = node.type, dotColor = accent, monospace = true)
        if (catalogItem != null) {
            NodePhaseBadge(
                status = catalogItem.implementationStatus,
                targetPhase = catalogItem.targetPhase,
            )
        }
    }

    catalogItem?.description?.let { desc ->
        Text(
            text = desc,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    OutlinedTextField(
        value = labelDraft,
        onValueChange = {
            labelDraft = it
            onUpdateLabel(it)
        },
        label = { Text("Node label") },
        singleLine = true,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth(),
    )

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, hairline),
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Disabled",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                )
                Text(
                    text = "Skip this node during execution",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = node.disabled,
                onCheckedChange = onUpdateDisabled,
            )
        }
    }

    if (issues.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Validation issues",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            issues.forEach { issue ->
                IssueItemCard(issue = issue, onClick = null)
            }
        }
    }

    // Ports overview.
    val inputs = EditorGeometry.inputPortsFor(
        node = node,
        catalogByType = if (catalogItem != null) mapOf(node.type to catalogItem) else emptyMap(),
    )
    val outputs = EditorGeometry.outputPortsFor(
        node = node,
        catalogByType = if (catalogItem != null) mapOf(node.type to catalogItem) else emptyMap(),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Ports",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            inputs.forEach { p ->
                QuietTag(label = "in: $p", dotColor = MaterialTheme.colorScheme.primary, monospace = true)
            }
            outputs.forEach { p ->
                QuietTag(label = "out: $p", dotColor = accent, monospace = true)
            }
            if (inputs.isEmpty() && outputs.isEmpty()) {
                Text(
                    text = "No ports declared",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    HorizontalDivider(color = hairline)

    // Config key-value editor.
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Configuration",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, hairline),
            shape = RoundedCornerShape(8.dp),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Reference upstream output with {{nodes.<node_id>.<field>}}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (node.config.isEmpty()) {
            Text(
                text = "No configuration keys set yet",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            node.config.entries.forEach { (key, element) ->
                val rawValue = formatConfigValue(element)
                var valueDraft by remember(node.id, key, rawValue) { mutableStateOf(rawValue) }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, hairline),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { onRemoveConfig(key) },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Remove $key",
                                    tint = negative,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        OutlinedTextField(
                            value = valueDraft,
                            onValueChange = {
                                valueDraft = it
                                onSetConfig(key, it)
                            },
                            placeholder = { Text("Value or {{nodes.id.field}}") },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // Add new config entry form.
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, hairline),
            shape = RoundedCornerShape(12.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Add config entry",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = newKey,
                    onValueChange = { newKey = it },
                    label = { Text("Key (e.g. prompt, url)") },
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = newValue,
                    onValueChange = { newValue = it },
                    label = { Text("Value") },
                    placeholder = { Text("{{nodes.trigger_1.payload}}") },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        val trimmed = newKey.trim()
                        if (trimmed.isNotEmpty()) {
                            onSetConfig(trimmed, newValue)
                            newKey = ""
                            newValue = ""
                        }
                    },
                    enabled = newKey.trim().isNotEmpty(),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add entry")
                }
            }
        }
    }

    HorizontalDivider(color = hairline)

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = onCopy,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, hairline),
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Copy")
        }
        OutlinedButton(
            onClick = onDelete,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = negative),
            border = BorderStroke(1.dp, negative.copy(alpha = 0.35f)),
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Delete")
        }
    }
}

@Composable
private fun MultiNodeInspector(
    selectedCount: Int,
    hasClipboard: Boolean,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onClearSelection: () -> Unit,
    onDelete: () -> Unit,
) {
    val hairline = hairlineBorderColor()
    val negative = negativeInkColor()

    Text(
        text = "$selectedCount nodes selected",
        style = MaterialTheme.typography.titleLarge.copy(
            fontWeight = FontWeight.Medium,
            fontFeatureSettings = "tnum",
        ),
    )
    Text(
        text = "Drag any selected node to move the group together, copy and paste to duplicate internal edges, or delete them",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = onCopy,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, hairline),
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Copy")
        }
        OutlinedButton(
            onClick = onPaste,
            enabled = hasClipboard,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, hairline),
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Paste")
        }
    }
    OutlinedButton(
        onClick = onDelete,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = negative),
        border = BorderStroke(1.dp, negative.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Delete $selectedCount nodes")
    }
    TextButton(
        onClick = onClearSelection,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Clear selection")
    }
}

@Composable
private fun EdgeInspector(
    edge: EdgeDefDto,
    sourceNode: NodeDefDto?,
    targetNode: NodeDefDto?,
    issues: List<ValidationIssueDto>,
    onDelete: () -> Unit,
) {
    val hairline = hairlineBorderColor()
    val negative = negativeInkColor()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Link,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Column {
            Text(
                text = "Connection inspector",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            )
            Text(
                text = edge.id,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, hairline),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "From",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "${sourceNode?.label ?: edge.sourceNodeId} · ${edge.sourcePort}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            )
            HorizontalDivider(color = hairline)
            Text(
                text = "To",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "${targetNode?.label ?: edge.targetNodeId} · ${edge.targetPort}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            )
            if (!edge.condition.isNullOrBlank()) {
                HorizontalDivider(color = hairline)
                Text(
                    text = "Condition",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = edge.condition,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                )
            }
        }
    }

    if (issues.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Validation issues",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            )
            issues.forEach { IssueItemCard(issue = it, onClick = null) }
        }
    }

    OutlinedButton(
        onClick = onDelete,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = negative),
        border = BorderStroke(1.dp, negative.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Delete connection")
    }
}

@Composable
private fun WorkflowSummaryInspector(
    state: EditorUiState,
    onUpdateMeta: (String, String) -> Unit,
    onValidate: () -> Unit,
    onExportJson: () -> Unit,
    onSelectIssueTarget: (ValidationIssueDto) -> Unit,
) {
    val hairline = hairlineBorderColor()
    val positive = positiveInkColor()
    var nameDraft by remember(state.workflowId, state.workflowName) { mutableStateOf(state.workflowName) }
    var descDraft by remember(state.workflowId, state.workflowDescription) { mutableStateOf(state.workflowDescription) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Workflow details",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
        )
        Text(
            text = "Select a node or edge to edit properties",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    OutlinedTextField(
        value = nameDraft,
        onValueChange = {
            nameDraft = it
            onUpdateMeta(it, descDraft)
        },
        label = { Text("Workflow name") },
        singleLine = true,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = descDraft,
        onValueChange = {
            descDraft = it
            onUpdateMeta(nameDraft, it)
        },
        label = { Text("Description") },
        minLines = 2,
        maxLines = 4,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth(),
    )

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        MiniStatTile(label = "Nodes", value = state.nodes.size.toString(), modifier = Modifier.weight(1f))
        MiniStatTile(label = "Edges", value = state.edges.size.toString(), modifier = Modifier.weight(1f))
        MiniStatTile(label = "Schema", value = "v${state.schemaVersion}", modifier = Modifier.weight(1f))
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
            onClick = onValidate,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text("Validate")
        }
        OutlinedButton(
            onClick = onExportJson,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, hairline),
            modifier = Modifier.weight(1f),
        ) {
            Text("Export JSON")
        }
    }

    HorizontalDivider(color = hairline)

    val result = state.validationResult
    Text(
        text = "Validation status",
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
    )
    when {
        result == null -> {
            Text(
                text = "Run validate to check cycles, dangling edges, duplicate IDs, and {{nodes.*}} references",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        result.valid && result.issues.isEmpty() -> {
            Surface(
                color = if (isDarkCanvasTheme()) positive.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, positive.copy(alpha = 0.28f)),
                shape = RoundedCornerShape(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = null,
                        tint = positive,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Valid DAG · ${result.executionOrder.size} ordered steps",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = positive,
                    )
                }
            }
        }
        else -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                result.issues.forEach { issue ->
                    IssueItemCard(
                        issue = issue,
                        onClick = if (issue.nodeId != null || issue.edgeId != null) {
                            { onSelectIssueTarget(issue) }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, hairlineBorderColor()),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun QuietTag(
    label: String,
    dotColor: Color,
    monospace: Boolean = false,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, hairlineBorderColor()),
        shape = RoundedCornerShape(6.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
internal fun IssueItemCard(
    issue: ValidationIssueDto,
    onClick: (() -> Unit)?,
) {
    val isDark = isDarkCanvasTheme()
    val isError = issue.severity == "error"
    val tint = if (isError) negativeInkColor() else warningInkColor()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
        color = if (isDark) tint.copy(alpha = 0.09f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.28f)),
        shape = RoundedCornerShape(8.dp),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = if (isError) Icons.Outlined.ErrorOutline else Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = issue.code,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = tint,
                )
                Text(
                    text = issue.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val target = issue.nodeId ?: issue.edgeId
                if (target != null && onClick != null) {
                    Text(
                        text = "Focus $target",
                        style = MaterialTheme.typography.labelMedium,
                        color = tint,
                    )
                }
            }
        }
    }
}

@Composable
fun ExportJsonDialog(
    json: String,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Export workflow JSON (v1.0)",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
            )
        },
        text = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, hairlineBorderColor()),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 380.dp),
            ) {
                Box(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    SelectionContainer {
                        Text(
                            text = json,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    clipboard.setText(AnnotatedString(json))
                    copied = true
                },
                shape = RoundedCornerShape(8.dp),
            ) {
                Icon(
                    imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (copied) "Copied" else "Copy JSON")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text("Close")
            }
        },
    )
}
