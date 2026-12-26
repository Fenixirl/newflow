package com.aiworkflowstudio.ui.editor

import com.aiworkflowstudio.core.model.EdgeDefDto
import com.aiworkflowstudio.core.model.NodeCatalogItemDto
import com.aiworkflowstudio.core.model.NodeDefDto
import com.aiworkflowstudio.core.model.NodePositionDto
import com.aiworkflowstudio.core.model.ValidationIssueDto
import com.aiworkflowstudio.core.model.ValidationResultDto
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

data class CanvasViewport(
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f,
) {
    fun worldToScreen(worldX: Float, worldY: Float): Pair<Float, Float> =
        (worldX * scale + offsetX) to (worldY * scale + offsetY)

    fun screenToWorld(screenX: Float, screenY: Float): Pair<Float, Float> {
        val safeScale = if (scale > 0f) scale else 1f
        return ((screenX - offsetX) / safeScale) to ((screenY - offsetY) / safeScale)
    }

    fun zoomAround(factor: Float, focusScreenX: Float, focusScreenY: Float): CanvasViewport {
        if (factor <= 0f || !factor.isFinite()) return this
        val nextScale = (scale * factor).coerceIn(MIN_SCALE, MAX_SCALE)
        val (worldX, worldY) = screenToWorld(focusScreenX, focusScreenY)
        return CanvasViewport(
            offsetX = focusScreenX - worldX * nextScale,
            offsetY = focusScreenY - worldY * nextScale,
            scale = nextScale,
        )
    }

    companion object {
        const val MIN_SCALE = 0.35f
        const val MAX_SCALE = 2.5f
    }
}

data class ConnectionDraft(
    val sourceNodeId: String,
    val sourcePort: String,
    val currentWorldX: Float,
    val currentWorldY: Float,
)

data class EditorSnapshot(
    val nodes: List<NodeDefDto>,
    val edges: List<EdgeDefDto>,
    val workflowName: String,
    val workflowDescription: String,
)

data class EditorUiState(
    val workflowId: String? = null,
    val workflowName: String = "",
    val workflowDescription: String = "",
    val schemaVersion: String = "1.0",
    val isDirty: Boolean = false,
    val isSaving: Boolean = false,
    val isLoading: Boolean = false,
    val nodes: List<NodeDefDto> = emptyList(),
    val edges: List<EdgeDefDto> = emptyList(),
    val selectedNodeIds: Set<String> = emptySet(),
    val selectedEdgeId: String? = null,
    val viewport: CanvasViewport = CanvasViewport(),
    val connectionDraft: ConnectionDraft? = null,
    val catalog: List<NodeCatalogItemDto> = emptyList(),
    val validationResult: ValidationResultDto? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val hasClipboard: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val exportedJson: String? = null,
)

object EditorGeometry {
    const val NODE_WIDTH = 220f
    const val NODE_HEIGHT = 96f
    const val PORT_HIT_RADIUS = 28f

    private val SUPPORTED_SCHEMA_VERSIONS = setOf("1.0")
    private val EXPRESSION_PATTERN = Regex("\\{\\{\\s*([a-zA-Z0-9_.\\-]+)\\s*\\}\\}")
    private val VALID_EXPRESSION_ROOTS = listOf("nodes.", "trigger.", "env.", "loop.")
    private const val EDGE_CURVE_SAMPLES = 24

    fun inputPortsFor(
        node: NodeDefDto,
        catalogByType: Map<String, NodeCatalogItemDto>,
    ): List<String> =
        catalogByType[node.type]?.inputs
            ?: if (node.category == "triggers") emptyList() else listOf("main")

    fun outputPortsFor(
        node: NodeDefDto,
        catalogByType: Map<String, NodeCatalogItemDto>,
    ): List<String> =
        catalogByType[node.type]?.outputs ?: listOf("main")

    fun inputPortWorld(
        node: NodeDefDto,
        portIndex: Int = 0,
        portCount: Int = 1,
    ): Pair<Float, Float> {
        val count = portCount.coerceAtLeast(1)
        val idx = portIndex.coerceIn(0, count - 1)
        val y = node.position.y + NODE_HEIGHT * ((idx + 1f) / (count + 1f))
        return node.position.x to y
    }

    fun outputPortWorld(
        node: NodeDefDto,
        portIndex: Int = 0,
        portCount: Int = 1,
    ): Pair<Float, Float> {
        val count = portCount.coerceAtLeast(1)
        val idx = portIndex.coerceIn(0, count - 1)
        val y = node.position.y + NODE_HEIGHT * ((idx + 1f) / (count + 1f))
        return (node.position.x + NODE_WIDTH) to y
    }

    fun edgeControlPoints(
        start: Pair<Float, Float>,
        end: Pair<Float, Float>,
    ): Pair<Pair<Float, Float>, Pair<Float, Float>> {
        val dx = abs(end.first - start.first)
        val handle = max(60f, dx * 0.5f)
        return (start.first + handle to start.second) to (end.first - handle to end.second)
    }

    fun cubicBezierPoint(
        p0: Pair<Float, Float>,
        p1: Pair<Float, Float>,
        p2: Pair<Float, Float>,
        p3: Pair<Float, Float>,
        t: Float,
    ): Pair<Float, Float> {
        val u = 1f - t
        val uu = u * u
        val uuu = uu * u
        val tt = t * t
        val ttt = tt * t
        val x = uuu * p0.first + 3f * uu * t * p1.first + 3f * u * tt * p2.first + ttt * p3.first
        val y = uuu * p0.second + 3f * uu * t * p1.second + 3f * u * tt * p2.second + ttt * p3.second
        return x to y
    }

    fun hitTestNode(
        nodes: List<NodeDefDto>,
        worldX: Float,
        worldY: Float,
    ): NodeDefDto? =
        nodes.asReversed().firstOrNull { node ->
            worldX >= node.position.x &&
                worldX <= node.position.x + NODE_WIDTH &&
                worldY >= node.position.y &&
                worldY <= node.position.y + NODE_HEIGHT
        }

    fun hitTestOutputPort(
        nodes: List<NodeDefDto>,
        catalogByType: Map<String, NodeCatalogItemDto>,
        worldX: Float,
        worldY: Float,
        radius: Float = PORT_HIT_RADIUS,
    ): Pair<NodeDefDto, String>? {
        val maxDistSq = radius * radius
        var bestDistSq = Float.MAX_VALUE
        var bestHit: Pair<NodeDefDto, String>? = null
        for (node in nodes.asReversed()) {
            val ports = outputPortsFor(node, catalogByType)
            if (ports.isEmpty()) continue
            ports.forEachIndexed { idx, portName ->
                val (px, py) = outputPortWorld(node, idx, ports.size)
                val dx = worldX - px
                val dy = worldY - py
                val distSq = dx * dx + dy * dy
                if (distSq <= maxDistSq && distSq < bestDistSq) {
                    bestDistSq = distSq
                    bestHit = node to portName
                }
            }
        }
        return bestHit
    }

    fun hitTestInputPort(
        nodes: List<NodeDefDto>,
        catalogByType: Map<String, NodeCatalogItemDto>,
        worldX: Float,
        worldY: Float,
        radius: Float = PORT_HIT_RADIUS,
    ): Pair<NodeDefDto, String>? {
        val maxDistSq = radius * radius
        var bestDistSq = Float.MAX_VALUE
        var bestHit: Pair<NodeDefDto, String>? = null
        for (node in nodes.asReversed()) {
            val ports = inputPortsFor(node, catalogByType)
            if (ports.isEmpty()) continue
            ports.forEachIndexed { idx, portName ->
                val (px, py) = inputPortWorld(node, idx, ports.size)
                val dx = worldX - px
                val dy = worldY - py
                val distSq = dx * dx + dy * dy
                if (distSq <= maxDistSq && distSq < bestDistSq) {
                    bestDistSq = distSq
                    bestHit = node to portName
                }
            }
        }
        return bestHit
    }

    fun hitTestEdge(
        edges: List<EdgeDefDto>,
        nodesById: Map<String, NodeDefDto>,
        catalogByType: Map<String, NodeCatalogItemDto>,
        worldX: Float,
        worldY: Float,
        tolerance: Float = 18f,
    ): EdgeDefDto? {
        var bestDist = Float.MAX_VALUE
        var bestEdge: EdgeDefDto? = null
        for (edge in edges.asReversed()) {
            val sourceNode = nodesById[edge.sourceNodeId] ?: continue
            val targetNode = nodesById[edge.targetNodeId] ?: continue

            val sourcePorts = outputPortsFor(sourceNode, catalogByType)
            val sourceIdx = sourcePorts.indexOf(edge.sourcePort).let { if (it >= 0) it else 0 }
            val start = outputPortWorld(sourceNode, sourceIdx, sourcePorts.size.coerceAtLeast(1))

            val targetPorts = inputPortsFor(targetNode, catalogByType)
            val targetIdx = targetPorts.indexOf(edge.targetPort).let { if (it >= 0) it else 0 }
            val end = inputPortWorld(targetNode, targetIdx, targetPorts.size.coerceAtLeast(1))

            val (c1, c2) = edgeControlPoints(start, end)
            val dist = distanceToCubicBezier(worldX, worldY, start, c1, c2, end)
            if (dist <= tolerance && dist < bestDist) {
                bestDist = dist
                bestEdge = edge
            }
        }
        return bestEdge
    }

    private fun distanceToCubicBezier(
        px: Float,
        py: Float,
        p0: Pair<Float, Float>,
        p1: Pair<Float, Float>,
        p2: Pair<Float, Float>,
        p3: Pair<Float, Float>,
    ): Float {
        var minDist = Float.MAX_VALUE
        var prev = p0
        for (i in 1..EDGE_CURVE_SAMPLES) {
            val curr = cubicBezierPoint(p0, p1, p2, p3, i.toFloat() / EDGE_CURVE_SAMPLES)
            val d = pointToSegmentDistance(px, py, prev.first, prev.second, curr.first, curr.second)
            if (d < minDist) minDist = d
            prev = curr
        }
        return minDist
    }

    private fun pointToSegmentDistance(
        px: Float,
        py: Float,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float,
    ): Float {
        val abx = bx - ax
        val aby = by - ay
        val lenSq = abx * abx + aby * aby
        val t = if (lenSq <= 1e-6f) 0f else (((px - ax) * abx + (py - ay) * aby) / lenSq).coerceIn(0f, 1f)
        val cx = ax + t * abx
        val cy = ay + t * aby
        val dx = px - cx
        val dy = py - cy
        return sqrt(dx * dx + dy * dy)
    }

    /**
     * Local mirror of backend `app.engine.validator.validate_workflow_document`.
     * Covers schema version, duplicate IDs, dangling edges, self-loops, `{{nodes.*}}` expressions,
     * and Kahn's topological sort cycle detection.
     */
    fun validateGraphLocally(
        nodes: List<NodeDefDto>,
        edges: List<EdgeDefDto>,
        schemaVersion: String = "1.0",
    ): ValidationResultDto {
        val issues = mutableListOf<ValidationIssueDto>()

        if (schemaVersion !in SUPPORTED_SCHEMA_VERSIONS) {
            issues.add(
                ValidationIssueDto(
                    severity = "error",
                    code = "schema.unsupported_version",
                    message = "Unsupported schema_version '$schemaVersion'. Supported: ${SUPPORTED_SCHEMA_VERSIONS.joinToString(", ")}.",
                )
            )
        }

        val nodeIds = mutableSetOf<String>()
        var triggerCount = 0
        for (node in nodes) {
            if (!nodeIds.add(node.id)) {
                issues.add(
                    ValidationIssueDto(
                        severity = "error",
                        code = "node.duplicate_id",
                        message = "Duplicate node id '${node.id}'.",
                        nodeId = node.id,
                    )
                )
            }
            if (node.category == "triggers") {
                triggerCount += 1
            }
        }

        if (nodes.isEmpty()) {
            issues.add(
                ValidationIssueDto(
                    severity = "warning",
                    code = "workflow.empty",
                    message = "Workflow has no nodes yet.",
                )
            )
        } else if (triggerCount == 0) {
            issues.add(
                ValidationIssueDto(
                    severity = "warning",
                    code = "workflow.no_trigger",
                    message = "Workflow has no trigger node; add a Trigger node before scheduling or running it.",
                )
            )
        }

        val edgeIds = mutableSetOf<String>()
        val adjacency = nodeIds.associateWith { mutableListOf<String>() }
        val inDegree = nodeIds.associateWith { 0 }.toMutableMap()

        for (edge in edges) {
            if (!edgeIds.add(edge.id)) {
                issues.add(
                    ValidationIssueDto(
                        severity = "error",
                        code = "edge.duplicate_id",
                        message = "Duplicate edge id '${edge.id}'.",
                        edgeId = edge.id,
                    )
                )
            }
            if (edge.sourceNodeId !in nodeIds) {
                issues.add(
                    ValidationIssueDto(
                        severity = "error",
                        code = "edge.missing_source",
                        message = "Edge '${edge.id}' references missing source node '${edge.sourceNodeId}'.",
                        edgeId = edge.id,
                    )
                )
                continue
            }
            if (edge.targetNodeId !in nodeIds) {
                issues.add(
                    ValidationIssueDto(
                        severity = "error",
                        code = "edge.missing_target",
                        message = "Edge '${edge.id}' references missing target node '${edge.targetNodeId}'.",
                        edgeId = edge.id,
                    )
                )
                continue
            }
            if (edge.sourceNodeId == edge.targetNodeId) {
                issues.add(
                    ValidationIssueDto(
                        severity = "error",
                        code = "edge.self_loop",
                        message = "Edge '${edge.id}' creates a self-loop on node '${edge.sourceNodeId}'.",
                        nodeId = edge.sourceNodeId,
                        edgeId = edge.id,
                    )
                )
                continue
            }
            adjacency[edge.sourceNodeId]?.add(edge.targetNodeId)
            inDegree[edge.targetNodeId] = (inDegree[edge.targetNodeId] ?: 0) + 1
        }

        for (node in nodes) {
            validateExpressions(node.config, node.id, nodeIds, issues)
        }

        val queue = ArrayDeque(inDegree.filterValues { it == 0 }.keys.sorted())
        var order = mutableListOf<String>()
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            order.add(current)
            for (neighbor in adjacency[current].orEmpty()) {
                val nextDeg = (inDegree[neighbor] ?: 0) - 1
                inDegree[neighbor] = nextDeg
                if (nextDeg == 0) {
                    queue.addLast(neighbor)
                }
            }
        }

        if (order.size < nodeIds.size) {
            val cyclicNodes = inDegree.filterValues { it > 0 }.keys.sorted()
            issues.add(
                ValidationIssueDto(
                    severity = "error",
                    code = "graph.cycle_detected",
                    message = "Circular dependency detected involving nodes: ${cyclicNodes.joinToString(", ")}.",
                )
            )
            order = mutableListOf()
        }

        val hasErrors = issues.any { it.severity == "error" }
        return ValidationResultDto(
            valid = !hasErrors,
            schemaVersion = schemaVersion,
            nodeCount = nodes.size,
            edgeCount = edges.size,
            executionOrder = order,
            issues = issues,
        )
    }

    private fun validateExpressions(
        element: JsonElement,
        nodeId: String,
        nodeIds: Set<String>,
        issues: MutableList<ValidationIssueDto>,
    ) {
        when (element) {
            is JsonPrimitive -> {
                if (!element.isString) return
                for (match in EXPRESSION_PATTERN.findAll(element.content)) {
                    val expr = match.groupValues[1]
                    if (VALID_EXPRESSION_ROOTS.none { expr.startsWith(it) }) {
                        issues.add(
                            ValidationIssueDto(
                                severity = "warning",
                                code = "expression.unknown_root",
                                message = "Expression '{{$expr}}' uses an unrecognized root namespace.",
                                nodeId = nodeId,
                            )
                        )
                    } else if (expr.startsWith("nodes.")) {
                        val parts = expr.split(".")
                        val refId = if (parts.size >= 2) parts[1] else ""
                        if (parts.size < 2 || refId !in nodeIds) {
                            issues.add(
                                ValidationIssueDto(
                                    severity = "error",
                                    code = "expression.missing_node",
                                    message = "Expression '{{$expr}}' references unknown node '$refId'.",
                                    nodeId = nodeId,
                                )
                            )
                        }
                    }
                }
            }
            is JsonObject -> element.values.forEach { validateExpressions(it, nodeId, nodeIds, issues) }
            is JsonArray -> element.forEach { validateExpressions(it, nodeId, nodeIds, issues) }
        }
    }
}

class EditorHistory(private val maxSize: Int = 50) {
    private val undoStack = ArrayDeque<EditorSnapshot>()
    private val redoStack = ArrayDeque<EditorSnapshot>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val undoSize: Int get() = undoStack.size
    val redoSize: Int get() = redoStack.size

    fun push(snapshot: EditorSnapshot) {
        if (maxSize <= 0) return
        if (undoStack.lastOrNull() == snapshot) return
        while (undoStack.size >= maxSize) {
            undoStack.removeFirst()
        }
        undoStack.addLast(snapshot)
        redoStack.clear()
    }

    fun undo(current: EditorSnapshot): EditorSnapshot? {
        if (undoStack.isEmpty()) return null
        val previous = undoStack.removeLast()
        if (maxSize > 0) {
            while (redoStack.size >= maxSize) {
                redoStack.removeFirst()
            }
            redoStack.addLast(current)
        }
        return previous
    }

    fun redo(current: EditorSnapshot): EditorSnapshot? {
        if (redoStack.isEmpty()) return null
        val next = redoStack.removeLast()
        if (maxSize > 0) {
            while (undoStack.size >= maxSize) {
                undoStack.removeFirst()
            }
            undoStack.addLast(current)
        }
        return next
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}

data class EditorClipboard(
    val nodes: List<NodeDefDto>,
    val internalEdges: List<EdgeDefDto>,
)

data class PasteResult(
    val nodes: List<NodeDefDto>,
    val edges: List<EdgeDefDto>,
    val pastedNodeIds: Set<String>,
)

object EditorClipboardOps {
    private val NODE_REF_PATTERN = Regex("\\{\\{(\\s*nodes\\.)([a-zA-Z0-9_\\-]+)([^}]*)\\}\\}")

    fun copy(
        nodes: List<NodeDefDto>,
        edges: List<EdgeDefDto>,
        selectedNodeIds: Set<String>,
    ): EditorClipboard? {
        if (selectedNodeIds.isEmpty()) return null
        val copiedNodes = nodes.filter { it.id in selectedNodeIds }
        if (copiedNodes.isEmpty()) return null
        val copiedIds = copiedNodes.map { it.id }.toSet()
        val internalEdges = edges.filter { it.sourceNodeId in copiedIds && it.targetNodeId in copiedIds }
        return EditorClipboard(nodes = copiedNodes, internalEdges = internalEdges)
    }

    fun paste(
        clipboard: EditorClipboard,
        existingNodes: List<NodeDefDto>,
        existingEdges: List<EdgeDefDto>,
        offsetX: Float = 40f,
        offsetY: Float = 40f,
        idGenerator: (prefix: String, taken: Set<String>) -> String = ::generateUniqueId,
    ): PasteResult {
        val takenNodeIds = existingNodes.map { it.id }.toMutableSet()
        val idMap = mutableMapOf<String, String>()
        clipboard.nodes.forEach { node ->
            val prefix = node.type.substringAfterLast('.').ifBlank { "node" }
            val newId = idGenerator(prefix, takenNodeIds)
            takenNodeIds.add(newId)
            idMap[node.id] = newId
        }

        val pastedNodes = clipboard.nodes.map { node ->
            val newId = idMap.getValue(node.id)
            node.copy(
                id = newId,
                position = NodePositionDto(
                    x = node.position.x + offsetX,
                    y = node.position.y + offsetY,
                ),
                config = remapNodeRefs(node.config, idMap) as JsonObject,
            )
        }

        val takenEdgeIds = existingEdges.map { it.id }.toMutableSet()
        val pastedEdges = clipboard.internalEdges.mapNotNull { edge ->
            val newSource = idMap[edge.sourceNodeId] ?: return@mapNotNull null
            val newTarget = idMap[edge.targetNodeId] ?: return@mapNotNull null
            val newEdgeId = idGenerator("edge", takenEdgeIds)
            takenEdgeIds.add(newEdgeId)
            edge.copy(
                id = newEdgeId,
                sourceNodeId = newSource,
                targetNodeId = newTarget,
            )
        }

        return PasteResult(
            nodes = existingNodes + pastedNodes,
            edges = existingEdges + pastedEdges,
            pastedNodeIds = idMap.values.toSet(),
        )
    }

    fun generateUniqueId(prefix: String, taken: Set<String>): String {
        val safePrefix = prefix.replace(Regex("[^a-zA-Z0-9_]"), "_").ifBlank { "node" }
        var index = 1
        while (true) {
            val candidate = "${safePrefix}_$index"
            if (candidate !in taken) return candidate
            index += 1
        }
    }

    private fun remapNodeRefs(element: JsonElement, idMap: Map<String, String>): JsonElement =
        when (element) {
            is JsonPrimitive -> {
                if (!element.isString) {
                    element
                } else {
                    val rewritten = NODE_REF_PATTERN.replace(element.content) { match ->
                        val refId = match.groupValues[2]
                        val mapped = idMap[refId] ?: refId
                        "{{${match.groupValues[1]}$mapped${match.groupValues[3]}}}"
                    }
                    JsonPrimitive(rewritten)
                }
            }
            is JsonObject -> buildJsonObject {
                element.forEach { (k, v) -> put(k, remapNodeRefs(v, idMap)) }
            }
            is JsonArray -> buildJsonArray {
                element.forEach { add(remapNodeRefs(it, idMap)) }
            }
        }
}
