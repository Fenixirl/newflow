package com.aiworkflowstudio.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aiworkflowstudio.core.data.StudioRepository
import com.aiworkflowstudio.core.model.ValidationIssueDto
import com.aiworkflowstudio.ui.components.FeedbackBanner

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkflowEditorScreen(
    workflowId: String,
    repository: StudioRepository,
    onNavigateBack: () -> Unit,
) {
    val editorViewModel: EditorViewModel = viewModel(
        key = "workflow-editor-$workflowId",
        factory = EditorViewModel.factory(repository, workflowId),
    )
    val state by editorViewModel.uiState.collectAsStateWithLifecycle()

    var showNodeLibrary by remember { mutableStateOf(false) }
    var showInspectorSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showMetaDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var validationExpanded by remember { mutableStateOf(false) }
    var multiSelectMode by remember { mutableStateOf(false) }

    var canvasWidthPx by remember { mutableFloatStateOf(1080f) }
    var canvasHeightPx by remember { mutableFloatStateOf(1200f) }

    val handleBack = {
        if (state.isDirty) {
            showDiscardDialog = true
        } else {
            onNavigateBack()
        }
    }
    BackHandler(enabled = state.isDirty) {
        showDiscardDialog = true
    }

    val hairline = hairlineBorderColor()
    val positive = positiveInkColor()
    val warning = warningInkColor()
    val negative = negativeInkColor()
    val hasSelection = state.selectedNodeIds.isNotEmpty() || state.selectedEdgeId != null

    val focusIssueTarget: (ValidationIssueDto, Boolean) -> Unit = { issue, isPhone ->
        when {
            issue.nodeId != null -> editorViewModel.selectNode(issue.nodeId, additive = false)
            issue.edgeId != null -> editorViewModel.selectEdge(issue.edgeId)
        }
        if (isPhone) {
            showInspectorSheet = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val isTablet = maxWidth >= 840.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Primary compact top bar (quiet graphite surface + hairline divider).
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = handleBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showMetaDialog = true }
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = state.workflowName.ifBlank { "Untitled workflow" },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (state.isDirty) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(warning),
                                    )
                                }
                            }
                            Text(
                                text = buildString {
                                    append("${state.nodes.size} nodes · ${state.edges.size} edges")
                                    if (state.isDirty) append(" · unsaved")
                                },
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        IconButton(
                            onClick = editorViewModel::undo,
                            enabled = state.canUndo,
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo")
                        }
                        IconButton(
                            onClick = editorViewModel::redo,
                            enabled = state.canRedo,
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo")
                        }

                        if (isTablet) {
                            OutlinedButton(
                                onClick = editorViewModel::validate,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, hairline),
                                modifier = Modifier.padding(end = 8.dp),
                            ) {
                                Icon(Icons.Outlined.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Validate")
                            }
                            OutlinedButton(
                                onClick = editorViewModel::exportJson,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, hairline),
                                modifier = Modifier.padding(end = 8.dp),
                            ) {
                                Icon(Icons.Outlined.DataObject, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Export")
                            }
                            // Honestly disabled until Phase 3 execution engine ships.
                            OutlinedButton(
                                onClick = {},
                                enabled = false,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, hairline),
                                modifier = Modifier.padding(end = 8.dp),
                            ) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Run (Ph 3)")
                            }
                            Button(
                                onClick = editorViewModel::save,
                                enabled = !state.isSaving && !state.isLoading,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier.padding(end = 8.dp),
                            ) {
                                if (state.isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                } else {
                                    Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (state.isSaving) "Saving" else "Save")
                            }
                        } else {
                            Button(
                                onClick = editorViewModel::save,
                                enabled = !state.isSaving && !state.isLoading,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier.padding(start = 4.dp),
                            ) {
                                if (state.isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                } else {
                                    Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Save")
                            }

                            Box {
                                IconButton(onClick = { showOverflowMenu = true }) {
                                    Icon(Icons.Outlined.MoreVert, contentDescription = "More actions")
                                }
                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Validate") },
                                        leadingIcon = { Icon(Icons.Outlined.Verified, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            editorViewModel.validate()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Export JSON") },
                                        leadingIcon = { Icon(Icons.Outlined.DataObject, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            editorViewModel.exportJson()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Workflow details") },
                                        leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            showMetaDialog = true
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Run (Ph 3 — not yet enabled)") },
                                        leadingIcon = { Icon(Icons.Outlined.PlayArrow, contentDescription = null) },
                                        enabled = false,
                                        onClick = {},
                                    )
                                }
                            }
                        }
                    }

                    // Secondary scrollable canvas toolbar with quiet 8dp hairline controls.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ToolbarAction(
                            icon = Icons.Outlined.SelectAll,
                            label = if (multiSelectMode) "Multi-select on" else "Multi-select",
                            active = multiSelectMode,
                            onClick = { multiSelectMode = !multiSelectMode },
                        )
                        ToolbarAction(
                            icon = Icons.Outlined.ContentCopy,
                            label = "Copy",
                            enabled = state.selectedNodeIds.isNotEmpty(),
                            onClick = editorViewModel::copySelection,
                        )
                        ToolbarAction(
                            icon = Icons.Outlined.ContentPaste,
                            label = "Paste",
                            enabled = state.hasClipboard,
                            onClick = editorViewModel::pasteClipboard,
                        )
                        ToolbarAction(
                            icon = Icons.Outlined.DeleteOutline,
                            label = "Delete",
                            enabled = hasSelection,
                            tint = if (hasSelection) negative else MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = { if (hasSelection) showDeleteConfirm = true },
                        )
                        ToolbarAction(
                            icon = Icons.Outlined.FitScreen,
                            label = "Fit",
                            onClick = { editorViewModel.fitToScreen(canvasWidthPx, canvasHeightPx) },
                        )
                        ToolbarAction(
                            icon = Icons.Outlined.ZoomOut,
                            label = "−",
                            onClick = { editorViewModel.zoomBy(0.82f, canvasWidthPx / 2f, canvasHeightPx / 2f) },
                        )
                        ToolbarAction(
                            icon = Icons.Outlined.ZoomIn,
                            label = "+",
                            onClick = { editorViewModel.zoomBy(1.22f, canvasWidthPx / 2f, canvasHeightPx / 2f) },
                        )
                        ToolbarAction(
                            icon = Icons.Outlined.CenterFocusWeak,
                            label = "Reset",
                            onClick = editorViewModel::resetViewport,
                        )
                        if (!isTablet) {
                            ToolbarAction(
                                icon = Icons.Outlined.PlayArrow,
                                label = "Run (Ph 3)",
                                enabled = false,
                                onClick = {},
                            )
                        }
                    }

                    if (state.isLoading || state.isSaving) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    HorizontalDivider(color = hairline)
                }
            }

            // Status / error banners.
            state.errorMessage?.let { msg ->
                FeedbackBanner(
                    message = msg,
                    isError = true,
                    onDismiss = editorViewModel::clearFeedback,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            state.statusMessage?.let { msg ->
                FeedbackBanner(
                    message = msg,
                    isError = false,
                    onDismiss = editorViewModel::clearFeedback,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }

            // Validation banner + expandable issue list.
            state.validationResult?.let { result ->
                val errorCount = result.issues.count { it.severity == "error" }
                val warningCount = result.issues.count { it.severity == "warning" }
                val tint = when {
                    errorCount > 0 -> negative
                    warningCount > 0 -> warning
                    else -> positive
                }
                val icon = when {
                    errorCount > 0 -> Icons.Outlined.ErrorOutline
                    warningCount > 0 -> Icons.Outlined.WarningAmber
                    else -> Icons.Outlined.CheckCircle
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    color = if (isDarkCanvasTheme()) tint.copy(alpha = 0.09f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, tint.copy(alpha = 0.28f)),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = result.issues.isNotEmpty()) {
                                    validationExpanded = !validationExpanded
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                            Text(
                                text = when {
                                    result.issues.isEmpty() ->
                                        "Valid DAG · ${result.nodeCount} nodes, ${result.edgeCount} edges (${result.executionOrder.size} steps)"
                                    else ->
                                        "$errorCount errors · $warningCount warnings · tap to ${if (validationExpanded) "collapse" else "inspect"}"
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            if (result.issues.isNotEmpty()) {
                                Icon(
                                    imageVector = if (validationExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = if (validationExpanded) "Collapse issues" else "Expand issues",
                                    tint = tint,
                                )
                            }
                        }

                        AnimatedVisibility(visible = validationExpanded && result.issues.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 180.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                result.issues.forEach { issue ->
                                    IssueItemCard(
                                        issue = issue,
                                        onClick = if (issue.nodeId != null || issue.edgeId != null) {
                                            { focusIssueTarget(issue, !isTablet) }
                                        } else {
                                            null
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Adaptive workspace body.
            if (isTablet) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        EditorCanvas(
                            state = state,
                            multiSelectMode = multiSelectMode,
                            onCanvasSizeChanged = { w, h ->
                                canvasWidthPx = w
                                canvasHeightPx = h
                            },
                            onPanBy = editorViewModel::panBy,
                            onZoomBy = editorViewModel::zoomBy,
                            onSelectNode = editorViewModel::selectNode,
                            onSelectEdge = editorViewModel::selectEdge,
                            onClearSelection = editorViewModel::clearSelection,
                            onBeginDragSelected = editorViewModel::beginDragSelected,
                            onDragSelectedBy = editorViewModel::dragSelectedBy,
                            onStartConnection = editorViewModel::startConnection,
                            onUpdateConnectionDraft = editorViewModel::updateConnectionDraft,
                            onFinishConnection = editorViewModel::finishConnection,
                            onCancelConnection = editorViewModel::cancelConnection,
                            onFitToScreen = { editorViewModel.fitToScreen(canvasWidthPx, canvasHeightPx) },
                        )
                        ExtendedFloatingActionButton(
                            onClick = { showNodeLibrary = true },
                            icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                            text = { Text("Node") },
                            shape = RoundedCornerShape(12.dp),
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .navigationBarsPadding()
                                .padding(16.dp),
                        )
                    }

                    VerticalDivider(color = hairline)

                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .width(320.dp)
                            .fillMaxHeight(),
                    ) {
                        NodeInspectorPanel(
                            state = state,
                            onUpdateWorkflowMeta = editorViewModel::updateWorkflowMeta,
                            onUpdateNodeLabel = editorViewModel::updateNodeLabel,
                            onUpdateNodeDisabled = editorViewModel::updateNodeDisabled,
                            onSetNodeConfigEntry = editorViewModel::setNodeConfigEntry,
                            onRemoveNodeConfigEntry = editorViewModel::removeNodeConfigEntry,
                            onCopySelection = editorViewModel::copySelection,
                            onPasteClipboard = editorViewModel::pasteClipboard,
                            onClearSelection = editorViewModel::clearSelection,
                            onRequestDeleteSelection = { if (hasSelection) showDeleteConfirm = true },
                            onValidate = editorViewModel::validate,
                            onExportJson = editorViewModel::exportJson,
                            onSelectIssueTarget = { focusIssueTarget(it, false) },
                            modifier = Modifier
                                .fillMaxSize()
                                .navigationBarsPadding(),
                        )
                    }
                }
            } else {
                // Phone: full-screen canvas + floating + Node FAB & quiet Inspect button.
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    EditorCanvas(
                        state = state,
                        multiSelectMode = multiSelectMode,
                        onCanvasSizeChanged = { w, h ->
                            canvasWidthPx = w
                            canvasHeightPx = h
                        },
                        onPanBy = editorViewModel::panBy,
                        onZoomBy = editorViewModel::zoomBy,
                        onSelectNode = editorViewModel::selectNode,
                        onSelectEdge = editorViewModel::selectEdge,
                        onClearSelection = editorViewModel::clearSelection,
                        onBeginDragSelected = editorViewModel::beginDragSelected,
                        onDragSelectedBy = editorViewModel::dragSelectedBy,
                        onStartConnection = editorViewModel::startConnection,
                        onUpdateConnectionDraft = editorViewModel::updateConnectionDraft,
                        onFinishConnection = editorViewModel::finishConnection,
                        onCancelConnection = editorViewModel::cancelConnection,
                        onFitToScreen = { editorViewModel.fitToScreen(canvasWidthPx, canvasHeightPx) },
                    )

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .navigationBarsPadding()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SmallFloatingActionButton(
                            onClick = { showInspectorSheet = true },
                            shape = RoundedCornerShape(10.dp),
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = if (hasSelection) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Outlined.Tune, contentDescription = "Inspect", modifier = Modifier.size(16.dp))
                                Text(
                                    text = if (hasSelection) "Inspect" else "Details",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                )
                            }
                        }

                        ExtendedFloatingActionButton(
                            onClick = { showNodeLibrary = true },
                            icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                            text = { Text("Node") },
                            shape = RoundedCornerShape(12.dp),
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }
    }

    if (showNodeLibrary) {
        NodeLibrarySheet(
            catalog = state.catalog,
            onAddNode = { item ->
                val center = state.viewport.screenToWorld(canvasWidthPx / 2f, canvasHeightPx / 2f)
                editorViewModel.addNodeFromCatalog(
                    item = item,
                    worldX = center.first - EditorGeometry.NODE_WIDTH / 2f,
                    worldY = center.second - EditorGeometry.NODE_HEIGHT / 2f,
                )
            },
            onDismiss = { showNodeLibrary = false },
        )
    }

    if (showInspectorSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showInspectorSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            NodeInspectorPanel(
                state = state,
                onUpdateWorkflowMeta = editorViewModel::updateWorkflowMeta,
                onUpdateNodeLabel = editorViewModel::updateNodeLabel,
                onUpdateNodeDisabled = editorViewModel::updateNodeDisabled,
                onSetNodeConfigEntry = editorViewModel::setNodeConfigEntry,
                onRemoveNodeConfigEntry = editorViewModel::removeNodeConfigEntry,
                onCopySelection = editorViewModel::copySelection,
                onPasteClipboard = editorViewModel::pasteClipboard,
                onClearSelection = editorViewModel::clearSelection,
                onRequestDeleteSelection = { if (hasSelection) showDeleteConfirm = true },
                onValidate = editorViewModel::validate,
                onExportJson = editorViewModel::exportJson,
                onSelectIssueTarget = { focusIssueTarget(it, true) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 280.dp, max = 640.dp),
            )
        }
    }

    if (showDeleteConfirm) {
        val nodeCount = state.selectedNodeIds.size
        val message = when {
            nodeCount > 1 -> "Delete $nodeCount selected nodes and any connections attached to them?"
            nodeCount == 1 -> {
                val label = state.nodes.firstOrNull { it.id == state.selectedNodeIds.first() }?.label ?: "this node"
                "Delete '$label' and any connections attached to it?"
            }
            else -> "Delete the selected connection?"
        }
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = {
                Text(
                    text = "Confirm deletion",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
                )
            },
            text = { Text(message) },
            confirmButton = {
                Button(
                    onClick = {
                        editorViewModel.deleteSelection()
                        showDeleteConfirm = false
                    },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NegativeFillColor,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false },
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showMetaDialog) {
        var name by remember(state.workflowName) { mutableStateOf(state.workflowName) }
        var desc by remember(state.workflowDescription) { mutableStateOf(state.workflowDescription) }
        AlertDialog(
            onDismissRequest = { showMetaDialog = false },
            title = {
                Text(
                    text = "Edit workflow metadata",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Workflow name") },
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Description") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        editorViewModel.updateWorkflowMeta(name.trim().ifBlank { "Untitled workflow" }, desc)
                        showMetaDialog = false
                    },
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showMetaDialog = false },
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = {
                Text(
                    text = "Unsaved changes",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
                )
            },
            text = { Text("You have unsaved edits on this workflow canvas. Leave without saving?") },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardDialog = false
                        onNavigateBack()
                    },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NegativeFillColor,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Discard")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDiscardDialog = false },
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text("Keep editing")
                }
            },
        )
    }

    state.exportedJson?.let { json ->
        ExportJsonDialog(
            json = json,
            onDismiss = editorViewModel::dismissExportedJson,
        )
    }
}

@Composable
private fun ToolbarAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    active: Boolean = false,
    tint: Color? = null,
) {
    val hairline = hairlineBorderColor()
    val effectiveTint = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        tint != null -> tint
        active -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val container = when {
        active -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.surface
    }
    val border = when {
        active -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        else -> hairline
    }

    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick),
        color = container,
        border = BorderStroke(1.dp, border),
        shape = RoundedCornerShape(8.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = effectiveTint,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = effectiveTint,
                maxLines = 1,
            )
        }
    }
}
