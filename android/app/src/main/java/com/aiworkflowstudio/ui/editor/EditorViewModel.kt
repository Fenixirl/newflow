package com.aiworkflowstudio.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aiworkflowstudio.core.data.StudioRepository
import com.aiworkflowstudio.core.model.EdgeDefDto
import com.aiworkflowstudio.core.model.NodeCatalogItemDto
import com.aiworkflowstudio.core.model.NodeDefDto
import com.aiworkflowstudio.core.model.NodePositionDto
import com.aiworkflowstudio.core.model.ValidationResultDto
import com.aiworkflowstudio.core.model.WorkflowDocumentV1
import com.aiworkflowstudio.core.model.WorkflowSettingsDto
import com.aiworkflowstudio.core.network.NetworkClientFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import retrofit2.HttpException
import kotlin.math.min

class EditorViewModel(
    private val repository: StudioRepository,
    private val workflowId: String,
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditorUiState(workflowId = workflowId))
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private val history = EditorHistory(maxSize = 50)
    private val prettyJson = Json {
        prettyPrint = true
        encodeDefaults = true
        explicitNulls = false
    }

    private var workflowSettings: WorkflowSettingsDto = WorkflowSettingsDto()
    private var pendingDragSnapshot: EditorSnapshot? = null
    private var dragMutated: Boolean = false
    private var clipboard: EditorClipboard? = null
    private var pasteCount: Int = 1

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            pendingDragSnapshot = null
            dragMutated = false
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }

            val catalogResult = repository.fetchNodeCatalog()
            val catalog = catalogResult.getOrElse { repository.fallbackNodeCatalog() }
            val usedFallbackCatalog = catalogResult.isFailure

            repository.getWorkflowDetail(workflowId)
                .onSuccess { detail ->
                    val doc = runCatching {
                        NetworkClientFactory.json.decodeFromJsonElement<WorkflowDocumentV1>(detail.definition)
                    }.getOrElse {
                        WorkflowDocumentV1(
                            schemaVersion = detail.schemaVersion,
                            name = detail.name,
                            description = detail.description,
                        )
                    }
                    workflowSettings = doc.settings
                    history.clear()
                    val localValidation = EditorGeometry.validateGraphLocally(
                        nodes = doc.nodes,
                        edges = doc.edges,
                        schemaVersion = doc.schemaVersion,
                    )
                    val initialValidation =
                        if (localValidation.issues.any { it.severity == "error" }) localValidation else null

                    _uiState.update {
                        it.copy(
                            workflowId = detail.id,
                            workflowName = detail.name,
                            workflowDescription = detail.description,
                            schemaVersion = doc.schemaVersion,
                            isDirty = false,
                            isSaving = false,
                            isLoading = false,
                            nodes = doc.nodes,
                            edges = doc.edges,
                            selectedNodeIds = emptySet(),
                            selectedEdgeId = null,
                            connectionDraft = null,
                            catalog = catalog,
                            validationResult = initialValidation,
                            canUndo = false,
                            canRedo = false,
                            statusMessage = if (usedFallbackCatalog) {
                                "Loaded offline node catalog schema."
                            } else {
                                null
                            },
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            catalog = catalog,
                            errorMessage = formatError(err, "Failed to load workflow."),
                        )
                    }
                }
        }
    }

    fun save() {
        val state = _uiState.value
        if (state.isSaving) return
        val trimmedName = state.workflowName.trim()
        if (trimmedName.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Workflow name cannot be empty.") }
            return
        }
        val blankLabelNode = state.nodes.firstOrNull { it.label.isBlank() }
        if (blankLabelNode != null) {
            _uiState.update {
                it.copy(errorMessage = "Node '${blankLabelNode.id}' must have a non-empty label.")
            }
            return
        }

        val doc = buildDocument(state.copy(workflowName = trimmedName))
        val localValidation = EditorGeometry.validateGraphLocally(
            nodes = doc.nodes,
            edges = doc.edges,
            schemaVersion = doc.schemaVersion,
        )
        if (!localValidation.valid) {
            _uiState.update {
                it.copy(
                    validationResult = localValidation,
                    errorMessage = "Fix validation errors before saving.",
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
            repository.updateWorkflowDefinition(
                id = workflowId,
                name = trimmedName,
                description = state.workflowDescription.trim(),
                doc = doc,
            ).onSuccess { detail ->
                _uiState.update {
                    it.copy(
                        workflowName = detail.name,
                        workflowDescription = detail.description,
                        schemaVersion = detail.schemaVersion,
                        isSaving = false,
                        isDirty = false,
                        statusMessage = "Workflow saved (v${detail.version}).",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = formatError(err, "Failed to save workflow."),
                    )
                }
            }
        }
    }

    fun validate() {
        val state = _uiState.value
        val doc = buildDocument(state)
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
            repository.validateWorkflow(doc)
                .onSuccess { result ->
                    val errorCount = result.issues.count { it.severity == "error" }
                    _uiState.update {
                        it.copy(
                            validationResult = result,
                            statusMessage = if (result.valid) {
                                "Workflow is valid (${result.nodeCount} nodes, ${result.edgeCount} edges)."
                            } else {
                                null
                            },
                            errorMessage = if (!result.valid) {
                                "Validation found $errorCount error(s)."
                            } else {
                                null
                            },
                        )
                    }
                }
                .onFailure {
                    val local = EditorGeometry.validateGraphLocally(
                        nodes = state.nodes,
                        edges = state.edges,
                        schemaVersion = state.schemaVersion,
                    )
                    val errorCount = local.issues.count { it.severity == "error" }
                    _uiState.update {
                        it.copy(
                            validationResult = local,
                            statusMessage = "Offline: validated locally against schema v${state.schemaVersion}.",
                            errorMessage = if (!local.valid) {
                                "Local validation found $errorCount error(s)."
                            } else {
                                null
                            },
                        )
                    }
                }
        }
    }

    fun exportJson() {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
            if (state.isDirty) {
                val json = prettyJson.encodeToString(buildDocument(state))
                _uiState.update {
                    it.copy(
                        exportedJson = json,
                        statusMessage = "Exported current unsaved draft JSON.",
                    )
                }
                return@launch
            }
            repository.exportWorkflow(workflowId)
                .onSuccess { doc ->
                    val json = prettyJson.encodeToString(doc)
                    _uiState.update { it.copy(exportedJson = json) }
                }
                .onFailure {
                    val json = prettyJson.encodeToString(buildDocument(state))
                    _uiState.update {
                        it.copy(
                            exportedJson = json,
                            statusMessage = "Offline: exported local JSON draft.",
                        )
                    }
                }
        }
    }

    fun dismissExportedJson() {
        _uiState.update { it.copy(exportedJson = null) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    fun updateWorkflowMeta(name: String, description: String) {
        val boundedName = name.take(160)
        val boundedDescription = description.take(4000)
        val current = _uiState.value
        if (current.workflowName == boundedName && current.workflowDescription == boundedDescription) return
        clearPendingDrag()
        history.push(snapshotOf(current))
        _uiState.update {
            it.copy(
                workflowName = boundedName,
                workflowDescription = boundedDescription,
                isDirty = true,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
            )
        }
    }

    fun panBy(deltaScreenX: Float, deltaScreenY: Float) {
        if (!deltaScreenX.isFinite() || !deltaScreenY.isFinite()) return
        _uiState.update {
            it.copy(
                viewport = it.viewport.copy(
                    offsetX = it.viewport.offsetX + deltaScreenX,
                    offsetY = it.viewport.offsetY + deltaScreenY,
                )
            )
        }
    }

    fun zoomBy(factor: Float, focusScreenX: Float, focusScreenY: Float) {
        if (factor <= 0f || !factor.isFinite()) return
        if (!focusScreenX.isFinite() || !focusScreenY.isFinite()) return
        _uiState.update {
            it.copy(viewport = it.viewport.zoomAround(factor, focusScreenX, focusScreenY))
        }
    }

    fun resetViewport() {
        _uiState.update { it.copy(viewport = CanvasViewport()) }
    }

    fun fitToScreen(canvasWidthPx: Float, canvasHeightPx: Float) {
        if (canvasWidthPx <= 0f || canvasHeightPx <= 0f) return
        val nodes = _uiState.value.nodes
        if (nodes.isEmpty()) {
            resetViewport()
            return
        }
        val minX = nodes.minOf { it.position.x }
        val minY = nodes.minOf { it.position.y }
        val maxX = nodes.maxOf { it.position.x + EditorGeometry.NODE_WIDTH }
        val maxY = nodes.maxOf { it.position.y + EditorGeometry.NODE_HEIGHT }
        val contentWidth = (maxX - minX).coerceAtLeast(1f)
        val contentHeight = (maxY - minY).coerceAtLeast(1f)
        val padding = 64f
        val availWidth = (canvasWidthPx - padding * 2f).coerceAtLeast(1f)
        val availHeight = (canvasHeightPx - padding * 2f).coerceAtLeast(1f)
        val scale = min(availWidth / contentWidth, availHeight / contentHeight)
            .coerceIn(CanvasViewport.MIN_SCALE, CanvasViewport.MAX_SCALE)
        val centerWorldX = (minX + maxX) / 2f
        val centerWorldY = (minY + maxY) / 2f
        val offsetX = canvasWidthPx / 2f - centerWorldX * scale
        val offsetY = canvasHeightPx / 2f - centerWorldY * scale
        _uiState.update {
            it.copy(viewport = CanvasViewport(offsetX = offsetX, offsetY = offsetY, scale = scale))
        }
    }

    /**
     * Adds a node from the catalog. When [worldX]/[worldY] are supplied, they specify the node's
     * top-left world coordinate; when omitted, the node is placed near the visible origin with cascade.
     */
    fun addNodeFromCatalog(
        item: NodeCatalogItemDto,
        worldX: Float? = null,
        worldY: Float? = null,
    ) {
        clearPendingDrag()
        val current = _uiState.value
        history.push(snapshotOf(current))
        val takenIds = current.nodes.map { it.id }.toSet()
        val prefix = item.type.substringAfterLast('.').ifBlank { "node" }
        val newId = EditorClipboardOps.generateUniqueId(prefix, takenIds)
        val posX = worldX ?: (120f + (current.nodes.size % 6) * 32f)
        val posY = worldY ?: (120f + (current.nodes.size % 6) * 32f)
        val newNode = NodeDefDto(
            id = newId,
            type = item.type,
            category = item.category,
            label = item.name.take(160),
            position = NodePositionDto(x = posX, y = posY),
        )
        val nextNodes = current.nodes + newNode
        _uiState.update {
            it.copy(
                nodes = nextNodes,
                selectedNodeIds = setOf(newId),
                selectedEdgeId = null,
                isDirty = true,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                validationResult = maybeRevalidate(it.validationResult, nextNodes, it.edges, it.schemaVersion),
                statusMessage = "Added ${item.name}.",
            )
        }
    }

    fun selectNode(nodeId: String, additive: Boolean = false) {
        clearPendingDrag()
        _uiState.update { state ->
            if (state.nodes.none { it.id == nodeId }) return@update state
            val nextSelection = if (additive) {
                if (nodeId in state.selectedNodeIds) state.selectedNodeIds - nodeId
                else state.selectedNodeIds + nodeId
            } else {
                setOf(nodeId)
            }
            state.copy(selectedNodeIds = nextSelection, selectedEdgeId = null)
        }
    }

    fun selectEdge(edgeId: String?) {
        clearPendingDrag()
        _uiState.update { state ->
            val validEdgeId = edgeId?.takeIf { id -> state.edges.any { it.id == id } }
            state.copy(
                selectedEdgeId = validEdgeId,
                selectedNodeIds = if (validEdgeId != null) emptySet() else state.selectedNodeIds,
            )
        }
    }

    fun clearSelection() {
        clearPendingDrag()
        _uiState.update { it.copy(selectedNodeIds = emptySet(), selectedEdgeId = null) }
    }

    fun beginDragSelected() {
        val state = _uiState.value
        if (state.selectedNodeIds.isEmpty()) {
            clearPendingDrag()
            return
        }
        pendingDragSnapshot = snapshotOf(state)
        dragMutated = false
    }

    fun dragSelectedBy(deltaWorldX: Float, deltaWorldY: Float) {
        if (deltaWorldX == 0f && deltaWorldY == 0f) return
        if (!deltaWorldX.isFinite() || !deltaWorldY.isFinite()) return
        val current = _uiState.value
        if (current.selectedNodeIds.isEmpty()) return

        // Push exactly one undo snapshot per drag gesture on the first non-zero frame.
        val snapshot = pendingDragSnapshot
        if (snapshot != null && !dragMutated) {
            history.push(snapshot)
            dragMutated = true
        }

        val movedNodes = current.nodes.map { node ->
            if (node.id in current.selectedNodeIds) {
                node.copy(
                    position = NodePositionDto(
                        x = node.position.x + deltaWorldX,
                        y = node.position.y + deltaWorldY,
                    )
                )
            } else {
                node
            }
        }
        _uiState.update {
            it.copy(
                nodes = movedNodes,
                isDirty = true,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
            )
        }
    }

    fun startConnection(sourceNodeId: String, sourcePort: String, worldX: Float, worldY: Float) {
        clearPendingDrag()
        val state = _uiState.value
        if (state.nodes.none { it.id == sourceNodeId }) return
        _uiState.update {
            it.copy(
                connectionDraft = ConnectionDraft(
                    sourceNodeId = sourceNodeId,
                    sourcePort = sourcePort,
                    currentWorldX = worldX,
                    currentWorldY = worldY,
                )
            )
        }
    }

    fun updateConnectionDraft(worldX: Float, worldY: Float) {
        if (!worldX.isFinite() || !worldY.isFinite()) return
        _uiState.update { state ->
            val draft = state.connectionDraft ?: return@update state
            state.copy(
                connectionDraft = draft.copy(
                    currentWorldX = worldX,
                    currentWorldY = worldY,
                )
            )
        }
    }

    fun finishConnection(targetNodeId: String, targetPort: String) {
        val current = _uiState.value
        val draft = current.connectionDraft ?: return
        if (current.nodes.none { it.id == draft.sourceNodeId } ||
            current.nodes.none { it.id == targetNodeId }
        ) {
            _uiState.update { it.copy(connectionDraft = null) }
            return
        }
        if (draft.sourceNodeId == targetNodeId) {
            _uiState.update {
                it.copy(
                    connectionDraft = null,
                    errorMessage = "Cannot connect a node to itself.",
                )
            }
            return
        }
        val duplicate = current.edges.any {
            it.sourceNodeId == draft.sourceNodeId &&
                it.sourcePort == draft.sourcePort &&
                it.targetNodeId == targetNodeId &&
                it.targetPort == targetPort
        }
        if (duplicate) {
            _uiState.update {
                it.copy(
                    connectionDraft = null,
                    statusMessage = "Connection already exists.",
                )
            }
            return
        }

        clearPendingDrag()
        history.push(snapshotOf(current))
        val newEdgeId = EditorClipboardOps.generateUniqueId(
            prefix = "edge",
            taken = current.edges.map { it.id }.toSet(),
        )
        val newEdge = EdgeDefDto(
            id = newEdgeId,
            sourceNodeId = draft.sourceNodeId,
            sourcePort = draft.sourcePort,
            targetNodeId = targetNodeId,
            targetPort = targetPort,
        )
        val nextEdges = current.edges + newEdge
        _uiState.update {
            it.copy(
                connectionDraft = null,
                edges = nextEdges,
                selectedNodeIds = emptySet(),
                selectedEdgeId = newEdgeId,
                isDirty = true,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                validationResult = maybeRevalidate(it.validationResult, it.nodes, nextEdges, it.schemaVersion),
            )
        }
    }

    fun cancelConnection() {
        _uiState.update { it.copy(connectionDraft = null) }
    }

    fun deleteSelection() {
        val current = _uiState.value
        if (current.selectedNodeIds.isEmpty() && current.selectedEdgeId == null) return
        clearPendingDrag()
        history.push(snapshotOf(current))
        val nextNodes = if (current.selectedNodeIds.isNotEmpty()) {
            current.nodes.filterNot { it.id in current.selectedNodeIds }
        } else {
            current.nodes
        }
        val nextEdges = current.edges.filterNot { edge ->
            edge.id == current.selectedEdgeId ||
                edge.sourceNodeId in current.selectedNodeIds ||
                edge.targetNodeId in current.selectedNodeIds
        }
        _uiState.update {
            it.copy(
                nodes = nextNodes,
                edges = nextEdges,
                selectedNodeIds = emptySet(),
                selectedEdgeId = null,
                connectionDraft = null,
                isDirty = true,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                validationResult = maybeRevalidate(it.validationResult, nextNodes, nextEdges, it.schemaVersion),
            )
        }
    }

    fun copySelection() {
        val current = _uiState.value
        val copied = EditorClipboardOps.copy(current.nodes, current.edges, current.selectedNodeIds) ?: return
        clipboard = copied
        pasteCount = 1
        _uiState.update {
            it.copy(
                hasClipboard = true,
                statusMessage = "Copied ${copied.nodes.size} node(s).",
            )
        }
    }

    fun pasteClipboard() {
        val clip = clipboard ?: return
        val current = _uiState.value
        clearPendingDrag()
        history.push(snapshotOf(current))
        val offset = 40f * pasteCount
        val pasted = EditorClipboardOps.paste(
            clipboard = clip,
            existingNodes = current.nodes,
            existingEdges = current.edges,
            offsetX = offset,
            offsetY = offset,
        )
        pasteCount += 1
        _uiState.update {
            it.copy(
                nodes = pasted.nodes,
                edges = pasted.edges,
                selectedNodeIds = pasted.pastedNodeIds,
                selectedEdgeId = null,
                isDirty = true,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                validationResult = maybeRevalidate(it.validationResult, pasted.nodes, pasted.edges, it.schemaVersion),
                statusMessage = "Pasted ${pasted.pastedNodeIds.size} node(s).",
            )
        }
    }

    fun undo() {
        clearPendingDrag()
        val current = _uiState.value
        val previous = history.undo(snapshotOf(current)) ?: return
        applySnapshot(previous)
    }

    fun redo() {
        clearPendingDrag()
        val current = _uiState.value
        val next = history.redo(snapshotOf(current)) ?: return
        applySnapshot(next)
    }

    fun updateNodeLabel(nodeId: String, label: String) {
        val bounded = label.take(160)
        mutateNode(nodeId) { node ->
            if (node.label == bounded) null else node.copy(label = bounded)
        }
    }

    fun updateNodeDisabled(nodeId: String, disabled: Boolean) {
        mutateNode(nodeId) { node ->
            if (node.disabled == disabled) null else node.copy(disabled = disabled)
        }
    }

    fun setNodeConfigEntry(nodeId: String, key: String, value: String) {
        val trimmedKey = key.trim()
        if (trimmedKey.isEmpty()) return
        mutateNode(nodeId) { node ->
            val nextConfig: JsonObject = buildJsonObject {
                node.config.forEach { (existingKey, existingValue) ->
                    if (existingKey != trimmedKey) put(existingKey, existingValue)
                }
                put(trimmedKey, JsonPrimitive(value))
            }
            if (nextConfig == node.config) null else node.copy(config = nextConfig)
        }
    }

    fun removeNodeConfigEntry(nodeId: String, key: String) {
        mutateNode(nodeId) { node ->
            if (key !in node.config) return@mutateNode null
            val nextConfig: JsonObject = buildJsonObject {
                node.config.forEach { (existingKey, existingValue) ->
                    if (existingKey != key) put(existingKey, existingValue)
                }
            }
            node.copy(config = nextConfig)
        }
    }

    private fun mutateNode(nodeId: String, transform: (NodeDefDto) -> NodeDefDto?) {
        val current = _uiState.value
        val targetIndex = current.nodes.indexOfFirst { it.id == nodeId }
        if (targetIndex < 0) return
        val updatedNode = transform(current.nodes[targetIndex]) ?: return
        clearPendingDrag()
        history.push(snapshotOf(current))
        val nextNodes = current.nodes.toMutableList().apply { set(targetIndex, updatedNode) }
        _uiState.update {
            it.copy(
                nodes = nextNodes,
                isDirty = true,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                validationResult = maybeRevalidate(it.validationResult, nextNodes, it.edges, it.schemaVersion),
            )
        }
    }

    private fun applySnapshot(snapshot: EditorSnapshot) {
        val nodeIds = snapshot.nodes.map { it.id }.toSet()
        val edgeIds = snapshot.edges.map { it.id }.toSet()
        _uiState.update { state ->
            state.copy(
                nodes = snapshot.nodes,
                edges = snapshot.edges,
                workflowName = snapshot.workflowName,
                workflowDescription = snapshot.workflowDescription,
                selectedNodeIds = state.selectedNodeIds.intersect(nodeIds),
                selectedEdgeId = state.selectedEdgeId?.takeIf { it in edgeIds },
                connectionDraft = null,
                isDirty = true,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                validationResult = maybeRevalidate(
                    state.validationResult,
                    snapshot.nodes,
                    snapshot.edges,
                    state.schemaVersion,
                ),
            )
        }
    }

    private fun maybeRevalidate(
        existing: ValidationResultDto?,
        nodes: List<NodeDefDto>,
        edges: List<EdgeDefDto>,
        schemaVersion: String,
    ): ValidationResultDto? =
        if (existing != null) EditorGeometry.validateGraphLocally(nodes, edges, schemaVersion) else null

    private fun snapshotOf(state: EditorUiState): EditorSnapshot = EditorSnapshot(
        nodes = state.nodes,
        edges = state.edges,
        workflowName = state.workflowName,
        workflowDescription = state.workflowDescription,
    )

    private fun buildDocument(state: EditorUiState): WorkflowDocumentV1 = WorkflowDocumentV1(
        schemaVersion = state.schemaVersion,
        name = state.workflowName.ifBlank { "Untitled Workflow" },
        description = state.workflowDescription,
        nodes = state.nodes,
        edges = state.edges,
        settings = workflowSettings,
    )

    private fun clearPendingDrag() {
        pendingDragSnapshot = null
        dragMutated = false
    }

    private fun formatError(err: Throwable, fallback: String): String =
        when (err) {
            is HttpException -> "$fallback (HTTP ${err.code()})"
            else -> err.message?.takeIf { it.isNotBlank() } ?: fallback
        }

    companion object {
        fun factory(repository: StudioRepository, workflowId: String): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(EditorViewModel::class.java)) {
                        return EditorViewModel(repository, workflowId) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
    }
}
