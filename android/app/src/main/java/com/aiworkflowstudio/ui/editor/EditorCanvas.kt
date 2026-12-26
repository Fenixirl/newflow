package com.aiworkflowstudio.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Http
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Transform
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aiworkflowstudio.core.designsystem.CatAi
import com.aiworkflowstudio.core.designsystem.CatApi
import com.aiworkflowstudio.core.designsystem.CatCode
import com.aiworkflowstudio.core.designsystem.CatCommunication
import com.aiworkflowstudio.core.designsystem.CatData
import com.aiworkflowstudio.core.designsystem.CatDatabase
import com.aiworkflowstudio.core.designsystem.CatLogic
import com.aiworkflowstudio.core.designsystem.CatTriggers
import com.aiworkflowstudio.core.model.EdgeDefDto
import com.aiworkflowstudio.core.model.NodeCatalogItemDto
import com.aiworkflowstudio.core.model.NodeDefDto
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

internal val NODE_CATEGORY_ORDER = listOf(
    "triggers",
    "ai",
    "logic",
    "data",
    "api",
    "code",
    "database",
    "communication",
)

// Contrast-safe editor tokens aligned to the graphite ramp (WCAG >= 4.5:1 on dark & light).
internal val NegativeFillColor = Color(0xFFDC2626)

@Composable
internal fun isDarkCanvasTheme(): Boolean =
    MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable
internal fun hairlineBorderColor(): Color =
    MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDarkCanvasTheme()) 0.08f else 0.10f)

@Composable
internal fun positiveInkColor(): Color =
    if (isDarkCanvasTheme()) Color(0xFF4CC38A) else Color(0xFF15803D)

@Composable
internal fun warningInkColor(): Color =
    if (isDarkCanvasTheme()) Color(0xFFF59E0B) else Color(0xFFB45309)

@Composable
internal fun negativeInkColor(): Color =
    if (isDarkCanvasTheme()) Color(0xFFF06064) else Color(0xFFDC2626)

internal fun categoryColor(category: String): Color = when (category.lowercase()) {
    "triggers" -> CatTriggers
    "ai" -> CatAi
    "logic" -> CatLogic
    "data" -> CatData
    "api" -> CatApi
    "code" -> CatCode
    "database" -> CatDatabase
    "communication" -> CatCommunication
    else -> Color(0xFF85858B)
}

internal fun categoryDisplayName(category: String): String = when (category.lowercase()) {
    "triggers" -> "Triggers"
    "ai" -> "AI nodes"
    "logic" -> "Logic"
    "data" -> "Data"
    "api" -> "API & web"
    "code" -> "Code"
    "database" -> "Database"
    "communication" -> "Communication"
    else -> category.replaceFirstChar { it.uppercase() }
}

internal fun categoryLetter(category: String): String = when (category.lowercase()) {
    "triggers" -> "A"
    "ai" -> "B"
    "logic" -> "C"
    "data" -> "D"
    "api" -> "E"
    "code" -> "F"
    "database" -> "G"
    "communication" -> "H"
    else -> "·"
}

internal fun categoryShortBadge(category: String): String = when (category.lowercase()) {
    "triggers" -> "Trigger"
    "ai" -> "AI"
    "logic" -> "Logic"
    "data" -> "Data"
    "api" -> "API"
    "code" -> "Code"
    "database" -> "Database"
    "communication" -> "Comm"
    else -> category.replaceFirstChar { it.uppercase() }.take(8)
}

internal fun categoryIcon(category: String): ImageVector = when (category.lowercase()) {
    "triggers" -> Icons.Outlined.Bolt
    "ai" -> Icons.Outlined.Memory
    "logic" -> Icons.Outlined.AccountTree
    "data" -> Icons.Outlined.Transform
    "api" -> Icons.Outlined.Http
    "code" -> Icons.Outlined.Code
    "database" -> Icons.Outlined.Storage
    "communication" -> Icons.Outlined.Forum
    else -> Icons.Outlined.Extension
}

internal fun formatConfigValue(element: JsonElement): String = when (element) {
    is JsonPrimitive -> element.content
    else -> element.toString()
}

private enum class GestureTarget {
    NONE,
    OUTPUT_PORT,
    NODE,
    EDGE,
    EMPTY,
}

private enum class ActiveGestureMode {
    PENDING,
    MULTI_TOUCH,
    PAN,
    NODE_DRAG,
    CONNECTION,
}

@Composable
fun EditorCanvas(
    state: EditorUiState,
    multiSelectMode: Boolean,
    onCanvasSizeChanged: (Float, Float) -> Unit,
    onPanBy: (Float, Float) -> Unit,
    onZoomBy: (Float, Float, Float) -> Unit,
    onSelectNode: (String, Boolean) -> Unit,
    onSelectEdge: (String?) -> Unit,
    onClearSelection: () -> Unit,
    onBeginDragSelected: () -> Unit,
    onDragSelectedBy: (Float, Float) -> Unit,
    onStartConnection: (String, String, Float, Float) -> Unit,
    onUpdateConnectionDraft: (Float, Float) -> Unit,
    onFinishConnection: (String, String) -> Unit,
    onCancelConnection: () -> Unit,
    onFitToScreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val catalogByType = remember(state.catalog) { state.catalog.associateBy { it.type } }
    val nodesById = remember(state.nodes) { state.nodes.associateBy { it.id } }

    val nodeErrorIds = remember(state.validationResult) {
        state.validationResult?.issues
            ?.filter { it.severity == "error" && it.nodeId != null }
            ?.mapNotNull { it.nodeId }
            ?.toSet()
            ?: emptySet()
    }
    val nodeWarningIds = remember(state.validationResult) {
        state.validationResult?.issues
            ?.filter { it.severity == "warning" && it.nodeId != null }
            ?.mapNotNull { it.nodeId }
            ?.toSet()
            ?: emptySet()
    }
    val edgeErrorIds = remember(state.validationResult) {
        state.validationResult?.issues
            ?.filter { it.severity == "error" && it.edgeId != null }
            ?.mapNotNull { it.edgeId }
            ?.toSet()
            ?: emptySet()
    }
    val edgeWarningIds = remember(state.validationResult) {
        state.validationResult?.issues
            ?.filter { it.severity == "warning" && it.edgeId != null }
            ?.mapNotNull { it.edgeId }
            ?.toSet()
            ?: emptySet()
    }

    val connectedOutputs = remember(state.edges) {
        state.edges.map { "${it.sourceNodeId}:${it.sourcePort}" }.toSet()
    }
    val connectedInputs = remember(state.edges) {
        state.edges.map { "${it.targetNodeId}:${it.targetPort}" }.toSet()
    }

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var hoveredInputTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    // Keep pointerInput lambda stable while reading fresh state & callbacks.
    val latestState by rememberUpdatedState(state)
    val latestCatalog by rememberUpdatedState(catalogByType)
    val latestNodesById by rememberUpdatedState(nodesById)
    val latestMultiSelect by rememberUpdatedState(multiSelectMode)
    val latestOnPanBy by rememberUpdatedState(onPanBy)
    val latestOnZoomBy by rememberUpdatedState(onZoomBy)
    val latestOnSelectNode by rememberUpdatedState(onSelectNode)
    val latestOnSelectEdge by rememberUpdatedState(onSelectEdge)
    val latestOnClearSelection by rememberUpdatedState(onClearSelection)
    val latestOnBeginDrag by rememberUpdatedState(onBeginDragSelected)
    val latestOnDragBy by rememberUpdatedState(onDragSelectedBy)
    val latestOnStartConn by rememberUpdatedState(onStartConnection)
    val latestOnUpdateConn by rememberUpdatedState(onUpdateConnectionDraft)
    val latestOnFinishConn by rememberUpdatedState(onFinishConnection)
    val latestOnCancelConn by rememberUpdatedState(onCancelConnection)

    val density = LocalDensity.current.density
    val textMeasurer = rememberTextMeasurer()

    val iconPainters = mapOf(
        "triggers" to rememberVectorPainter(categoryIcon("triggers")),
        "ai" to rememberVectorPainter(categoryIcon("ai")),
        "logic" to rememberVectorPainter(categoryIcon("logic")),
        "data" to rememberVectorPainter(categoryIcon("data")),
        "api" to rememberVectorPainter(categoryIcon("api")),
        "code" to rememberVectorPainter(categoryIcon("code")),
        "database" to rememberVectorPainter(categoryIcon("database")),
        "communication" to rememberVectorPainter(categoryIcon("communication")),
        "default" to rememberVectorPainter(categoryIcon("default")),
    )

    val colorScheme = MaterialTheme.colorScheme
    val isDark = isDarkCanvasTheme()
    val canvasBg = colorScheme.background
    val nodeBg = colorScheme.surface
    val hairline = hairlineBorderColor()
    val selectionColor = colorScheme.primary
    val positiveColor = positiveInkColor()
    val warningColor = warningInkColor()
    val negativeColor = negativeInkColor()
    val textPrimary = colorScheme.onSurface
    val textSecondary = colorScheme.onSurfaceVariant

    // True graphite neutrals (no blue slate tint).
    val minorDotColor = if (isDark) Color(0xFF242427) else Color(0xFFE2E2E6)
    val majorDotColor = if (isDark) Color(0xFF343439) else Color(0xFFC8C8CE)
    val defaultEdgeColor = if (isDark) Color(0xFF5E5E66) else Color(0xFF8E8E96)
    val cardShadowColor = if (isDark) Color.Transparent else Color(0x14000000)

    val canvasDescription =
        "Workflow canvas with ${state.nodes.size} nodes and ${state.edges.size} edges"

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(canvasBg)
            .semantics { contentDescription = canvasDescription }
            .onSizeChanged { size ->
                canvasSize = size
                onCanvasSizeChanged(size.width.toFloat(), size.height.toFloat())
            },
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startState = latestState
                        val startScale = startState.viewport.scale.coerceAtLeast(CanvasViewport.MIN_SCALE)
                        val downWorld = startState.viewport.screenToWorld(down.position.x, down.position.y)
                        val portRadiusWorld = max(
                            EditorGeometry.PORT_HIT_RADIUS,
                            (18f * density / startScale).coerceAtMost(42f),
                        )
                        val edgeToleranceWorld = max(
                            18f,
                            (14f * density / startScale).coerceAtMost(36f),
                        )

                        val hitOutPort = EditorGeometry.hitTestOutputPort(
                            nodes = startState.nodes,
                            catalogByType = latestCatalog,
                            worldX = downWorld.first,
                            worldY = downWorld.second,
                            radius = portRadiusWorld,
                        )
                        val hitNode = if (hitOutPort == null) {
                            EditorGeometry.hitTestNode(startState.nodes, downWorld.first, downWorld.second)
                        } else {
                            null
                        }
                        val hitEdge = if (hitOutPort == null && hitNode == null) {
                            EditorGeometry.hitTestEdge(
                                edges = startState.edges,
                                nodesById = latestNodesById,
                                catalogByType = latestCatalog,
                                worldX = downWorld.first,
                                worldY = downWorld.second,
                                tolerance = edgeToleranceWorld,
                            )
                        } else {
                            null
                        }

                        val target = when {
                            hitOutPort != null -> GestureTarget.OUTPUT_PORT
                            hitNode != null -> GestureTarget.NODE
                            hitEdge != null -> GestureTarget.EDGE
                            else -> GestureTarget.EMPTY
                        }

                        var mode = ActiveGestureMode.PENDING
                        var dragStarted = false
                        var connectionSource: Pair<NodeDefDto, String>? = null
                        var connectionResolved = false
                        var lastSinglePos = down.position
                        var accumDist = 0f

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressedChanges = event.changes.filter { it.pressed }
                                if (pressedChanges.isEmpty()) {
                                    if (mode == ActiveGestureMode.CONNECTION && connectionSource != null) {
                                        val releasePos = event.changes.firstOrNull()?.position ?: lastSinglePos
                                        val curState = latestState
                                        val curScale = curState.viewport.scale.coerceAtLeast(CanvasViewport.MIN_SCALE)
                                        val releaseWorld = curState.viewport.screenToWorld(releasePos.x, releasePos.y)
                                        val snapRadius = max(
                                            EditorGeometry.PORT_HIT_RADIUS * 1.2f,
                                            (24f * density / curScale).coerceAtMost(48f),
                                        )
                                        val targetPort = EditorGeometry.hitTestInputPort(
                                            nodes = curState.nodes.filter { it.id != connectionSource!!.first.id },
                                            catalogByType = latestCatalog,
                                            worldX = releaseWorld.first,
                                            worldY = releaseWorld.second,
                                            radius = snapRadius,
                                        )
                                        connectionResolved = true
                                        if (targetPort != null) {
                                            latestOnFinishConn(targetPort.first.id, targetPort.second)
                                        } else {
                                            latestOnCancelConn()
                                        }
                                        hoveredInputTarget = null
                                    } else if (mode == ActiveGestureMode.PENDING) {
                                        when (target) {
                                            GestureTarget.OUTPUT_PORT -> hitOutPort?.let {
                                                latestOnSelectNode(it.first.id, latestMultiSelect)
                                            }
                                            GestureTarget.NODE -> hitNode?.let {
                                                latestOnSelectNode(it.id, latestMultiSelect)
                                            }
                                            GestureTarget.EDGE -> hitEdge?.let {
                                                latestOnSelectEdge(it.id)
                                            }
                                            GestureTarget.EMPTY -> latestOnClearSelection()
                                            GestureTarget.NONE -> Unit
                                        }
                                    }
                                    break
                                }

                                if (pressedChanges.size >= 2) {
                                    if (mode != ActiveGestureMode.MULTI_TOUCH) {
                                        if (mode == ActiveGestureMode.CONNECTION) {
                                            connectionResolved = true
                                            latestOnCancelConn()
                                            connectionSource = null
                                            hoveredInputTarget = null
                                        }
                                        mode = ActiveGestureMode.MULTI_TOUCH
                                    }
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = true)
                                    if (zoom != 1f && centroid != Offset.Unspecified) {
                                        latestOnZoomBy(zoom, centroid.x, centroid.y)
                                    }
                                    if (pan != Offset.Zero) {
                                        latestOnPanBy(pan.x, pan.y)
                                    }
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                    continue
                                }

                                val change = pressedChanges.first()
                                if (mode == ActiveGestureMode.MULTI_TOUCH) {
                                    lastSinglePos = change.position
                                    continue
                                }

                                val delta = change.position - lastSinglePos
                                lastSinglePos = change.position

                                if (mode == ActiveGestureMode.PENDING) {
                                    accumDist += hypot(delta.x, delta.y)
                                    if (accumDist > touchSlop) {
                                        when (target) {
                                            GestureTarget.OUTPUT_PORT -> {
                                                val src = hitOutPort!!
                                                connectionSource = src
                                                connectionResolved = false
                                                mode = ActiveGestureMode.CONNECTION
                                                val world = latestState.viewport.screenToWorld(
                                                    change.position.x,
                                                    change.position.y,
                                                )
                                                latestOnStartConn(
                                                    src.first.id,
                                                    src.second,
                                                    world.first,
                                                    world.second,
                                                )
                                                change.consume()
                                            }
                                            GestureTarget.NODE -> {
                                                val node = hitNode!!
                                                if (node.id !in latestState.selectedNodeIds) {
                                                    latestOnSelectNode(node.id, latestMultiSelect)
                                                }
                                                mode = ActiveGestureMode.NODE_DRAG
                                                if (!dragStarted) {
                                                    latestOnBeginDrag()
                                                    dragStarted = true
                                                }
                                                val scale = latestState.viewport.scale
                                                    .coerceAtLeast(CanvasViewport.MIN_SCALE)
                                                latestOnDragBy(delta.x / scale, delta.y / scale)
                                                change.consume()
                                            }
                                            GestureTarget.EDGE,
                                            GestureTarget.EMPTY,
                                            GestureTarget.NONE,
                                            -> {
                                                mode = ActiveGestureMode.PAN
                                                latestOnPanBy(delta.x, delta.y)
                                                change.consume()
                                            }
                                        }
                                    }
                                } else {
                                    when (mode) {
                                        ActiveGestureMode.CONNECTION -> {
                                            val curState = latestState
                                            val curScale = curState.viewport.scale
                                                .coerceAtLeast(CanvasViewport.MIN_SCALE)
                                            val world = curState.viewport.screenToWorld(
                                                change.position.x,
                                                change.position.y,
                                            )
                                            latestOnUpdateConn(world.first, world.second)
                                            val snapRadius = max(
                                                EditorGeometry.PORT_HIT_RADIUS * 1.2f,
                                                (24f * density / curScale).coerceAtMost(48f),
                                            )
                                            val hovered = connectionSource?.let { src ->
                                                EditorGeometry.hitTestInputPort(
                                                    nodes = curState.nodes.filter { it.id != src.first.id },
                                                    catalogByType = latestCatalog,
                                                    worldX = world.first,
                                                    worldY = world.second,
                                                    radius = snapRadius,
                                                )
                                            }
                                            hoveredInputTarget = hovered?.let { it.first.id to it.second }
                                            change.consume()
                                        }
                                        ActiveGestureMode.NODE_DRAG -> {
                                            val scale = latestState.viewport.scale
                                                .coerceAtLeast(CanvasViewport.MIN_SCALE)
                                            latestOnDragBy(delta.x / scale, delta.y / scale)
                                            change.consume()
                                        }
                                        ActiveGestureMode.PAN -> {
                                            latestOnPanBy(delta.x, delta.y)
                                            change.consume()
                                        }
                                        ActiveGestureMode.MULTI_TOUCH,
                                        ActiveGestureMode.PENDING,
                                        -> Unit
                                    }
                                }
                            }
                        } finally {
                            if (mode == ActiveGestureMode.CONNECTION && !connectionResolved) {
                                latestOnCancelConn()
                                hoveredInputTarget = null
                            }
                        }
                    }
                },
        ) {
            val viewport = state.viewport
            val scale = viewport.scale

            drawDotGrid(
                viewport = viewport,
                minorColor = minorDotColor,
                majorColor = majorDotColor,
            )

            // Draw unselected edges first, then selected edge above them.
            val selectedEdge = state.edges.firstOrNull { it.id == state.selectedEdgeId }
            state.edges.forEach { edge ->
                if (edge.id != state.selectedEdgeId) {
                    drawWorkflowEdge(
                        edge = edge,
                        nodesById = nodesById,
                        catalogByType = catalogByType,
                        viewport = viewport,
                        isSelected = false,
                        hasError = edge.id in edgeErrorIds,
                        hasWarning = edge.id in edgeWarningIds,
                        defaultColor = defaultEdgeColor,
                        selectionColor = selectionColor,
                        errorColor = negativeColor,
                        warningColor = warningColor,
                        pillBg = nodeBg,
                        pillText = textSecondary,
                        textMeasurer = textMeasurer,
                    )
                }
            }
            if (selectedEdge != null) {
                drawWorkflowEdge(
                    edge = selectedEdge,
                    nodesById = nodesById,
                    catalogByType = catalogByType,
                    viewport = viewport,
                    isSelected = true,
                    hasError = selectedEdge.id in edgeErrorIds,
                    hasWarning = selectedEdge.id in edgeWarningIds,
                    defaultColor = defaultEdgeColor,
                    selectionColor = selectionColor,
                    errorColor = negativeColor,
                    warningColor = warningColor,
                    pillBg = nodeBg,
                    pillText = textPrimary,
                    textMeasurer = textMeasurer,
                )
            }

            // Draw live dashed preview curve while dragging from an output port.
            state.connectionDraft?.let { draft ->
                val srcNode = nodesById[draft.sourceNodeId]
                if (srcNode != null) {
                    val outPorts = EditorGeometry.outputPortsFor(srcNode, catalogByType)
                    val portIdx = outPorts.indexOf(draft.sourcePort).coerceAtLeast(0)
                    val srcWorld = EditorGeometry.outputPortWorld(srcNode, portIdx, outPorts.size.coerceAtLeast(1))
                    val endWorld = draft.currentWorldX to draft.currentWorldY
                    val accent = if (hoveredInputTarget != null) positiveColor else categoryColor(srcNode.category)
                    drawBezierEdgePath(
                        startWorld = srcWorld,
                        endWorld = endWorld,
                        viewport = viewport,
                        color = accent,
                        strokeWidth = max(2f, 2.4f * scale),
                        dashed = true,
                        drawArrow = true,
                    )
                }
            }

            // Draw node cards in order so selected nodes render cleanly on top.
            val unselectedNodes = state.nodes.filterNot { it.id in state.selectedNodeIds }
            val selectedNodes = state.nodes.filter { it.id in state.selectedNodeIds }
            (unselectedNodes + selectedNodes).forEach { node ->
                drawNodeCard(
                    node = node,
                    catalogByType = catalogByType,
                    viewport = viewport,
                    isSelected = node.id in state.selectedNodeIds,
                    hasError = node.id in nodeErrorIds,
                    hasWarning = node.id in nodeWarningIds,
                    connectedInputs = connectedInputs,
                    connectedOutputs = connectedOutputs,
                    connectionDraft = state.connectionDraft,
                    hoveredInputTarget = hoveredInputTarget,
                    cardBg = nodeBg,
                    hairline = hairline,
                    shadowColor = cardShadowColor,
                    selectionColor = selectionColor,
                    positiveColor = positiveColor,
                    warningColor = warningColor,
                    negativeColor = negativeColor,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    iconPainter = iconPainters[node.category.lowercase()] ?: iconPainters.getValue("default"),
                    textMeasurer = textMeasurer,
                )
            }
        }

        // Empty canvas helper prompt (quiet hairline card, muted icon, no trailing period).
        if (state.nodes.isEmpty() && !state.isLoading) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, hairline),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddCircleOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = "Workflow canvas is empty",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Tap + Node to add triggers, AI steps, logic, or API calls",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Contextual mode banner at top-center (8dp tag radius + hairline, no glowing pill).
        val bannerMessage = when {
            state.connectionDraft != null -> "Release over an input port to connect"
            multiSelectMode -> "Multi-select on — tap nodes to toggle"
            else -> null
        }
        if (bannerMessage != null) {
            val dotColor = if (state.connectionDraft != null) positiveColor else selectionColor
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, hairline),
                shape = RoundedCornerShape(8.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                    Text(
                        text = bannerMessage,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Compact bottom-left minimap + zoom indicator when nodes exist.
        if (state.nodes.isNotEmpty() && canvasSize.width > 0 && canvasSize.height > 0) {
            CanvasMinimap(
                nodes = state.nodes,
                edges = state.edges,
                selectedNodeIds = state.selectedNodeIds,
                catalogByType = catalogByType,
                viewport = state.viewport,
                canvasWidthPx = canvasSize.width.toFloat(),
                canvasHeightPx = canvasSize.height.toFloat(),
                selectionColor = selectionColor,
                hairline = hairline,
                onTapFit = onFitToScreen,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(12.dp),
            )
        }
    }
}

private fun DrawScope.drawDotGrid(
    viewport: CanvasViewport,
    minorColor: Color,
    majorColor: Color,
) {
    val scale = viewport.scale.coerceAtLeast(CanvasViewport.MIN_SCALE)
    var minorStep = 32f
    while (minorStep * scale < 16f) {
        minorStep *= 2f
    }
    val majorStep = minorStep * 5f

    val topLeft = viewport.screenToWorld(0f, 0f)
    val bottomRight = viewport.screenToWorld(size.width, size.height)

    val startX = floor(topLeft.first / minorStep) * minorStep
    val endX = ceil(bottomRight.first / minorStep) * minorStep
    val startY = floor(topLeft.second / minorStep) * minorStep
    val endY = ceil(bottomRight.second / minorStep) * minorStep

    val minorPoints = ArrayList<Offset>(256)
    val majorPoints = ArrayList<Offset>(64)

    var x = startX
    var xCount = 0
    while (x <= endX && xCount < 160) {
        val sx = viewport.worldToScreen(x, 0f).first
        val isMajorX = abs((x / majorStep) - (x / majorStep).roundToInt()) < 0.01f
        var y = startY
        var yCount = 0
        while (y <= endY && yCount < 160) {
            val sy = viewport.worldToScreen(0f, y).second
            val isMajorY = abs((y / majorStep) - (y / majorStep).roundToInt()) < 0.01f
            if (isMajorX && isMajorY) {
                majorPoints.add(Offset(sx, sy))
            } else {
                minorPoints.add(Offset(sx, sy))
            }
            y += minorStep
            yCount++
        }
        x += minorStep
        xCount++
    }

    if (minorPoints.isNotEmpty()) {
        drawPoints(
            points = minorPoints,
            pointMode = PointMode.Points,
            color = minorColor,
            strokeWidth = max(2f, 2.2f * scale).coerceAtMost(4f),
            cap = StrokeCap.Round,
        )
    }
    if (majorPoints.isNotEmpty()) {
        drawPoints(
            points = majorPoints,
            pointMode = PointMode.Points,
            color = majorColor,
            strokeWidth = max(3f, 3.4f * scale).coerceAtMost(6f),
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawWorkflowEdge(
    edge: EdgeDefDto,
    nodesById: Map<String, NodeDefDto>,
    catalogByType: Map<String, NodeCatalogItemDto>,
    viewport: CanvasViewport,
    isSelected: Boolean,
    hasError: Boolean,
    hasWarning: Boolean,
    defaultColor: Color,
    selectionColor: Color,
    errorColor: Color,
    warningColor: Color,
    pillBg: Color,
    pillText: Color,
    textMeasurer: TextMeasurer,
) {
    val srcNode = nodesById[edge.sourceNodeId] ?: return
    val tgtNode = nodesById[edge.targetNodeId] ?: return
    val outPorts = EditorGeometry.outputPortsFor(srcNode, catalogByType)
    val inPorts = EditorGeometry.inputPortsFor(tgtNode, catalogByType)
    val srcIdx = outPorts.indexOf(edge.sourcePort).coerceAtLeast(0)
    val tgtIdx = inPorts.indexOf(edge.targetPort).coerceAtLeast(0)
    val srcWorld = EditorGeometry.outputPortWorld(srcNode, srcIdx, outPorts.size.coerceAtLeast(1))
    val tgtWorld = EditorGeometry.inputPortWorld(tgtNode, tgtIdx, inPorts.size.coerceAtLeast(1))

    val strokeColor = when {
        isSelected -> selectionColor
        hasError -> errorColor
        hasWarning -> warningColor
        else -> defaultColor
    }
    val scale = viewport.scale

    // Crisp solid stroke for selected edges (no outer glow halo).
    drawBezierEdgePath(
        startWorld = srcWorld,
        endWorld = tgtWorld,
        viewport = viewport,
        color = strokeColor,
        strokeWidth = if (isSelected) max(2.2f, 2.6f * scale) else max(1.5f, 2f * scale),
        dashed = false,
        drawArrow = true,
    )

    val badgeLabel = edge.condition?.takeIf { it.isNotBlank() }
        ?: edge.sourcePort.takeIf { it != "main" }
    if (badgeLabel != null && scale >= 0.55f) {
        val (c1World, c2World) = EditorGeometry.edgeControlPoints(srcWorld, tgtWorld)
        val midWorld = EditorGeometry.cubicBezierPoint(srcWorld, c1World, c2World, tgtWorld, 0.5f)
        val midScreen = viewport.worldToScreen(midWorld.first, midWorld.second)
        val mid = Offset(midScreen.first, midScreen.second)
        val fontSizeSp = (11f * scale).coerceAtLeast(8f).toSp()
        val layout = textMeasurer.measure(
            text = badgeLabel,
            style = TextStyle(
                color = if (isSelected) selectionColor else pillText,
                fontSize = fontSizeSp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
        val padH = 6f * scale.coerceAtLeast(0.75f)
        val padV = 3f * scale.coerceAtLeast(0.75f)
        val bw = layout.size.width + padH * 2f
        val bh = layout.size.height + padV * 2f
        val r = (5f * scale).coerceAtLeast(3f)
        drawRoundRect(
            color = pillBg,
            topLeft = Offset(mid.x - bw / 2f, mid.y - bh / 2f),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(r, r),
        )
        drawRoundRect(
            color = strokeColor.copy(alpha = if (isSelected) 0.7f else 0.28f),
            topLeft = Offset(mid.x - bw / 2f, mid.y - bh / 2f),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(r, r),
            style = Stroke(width = 1f),
        )
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(mid.x - layout.size.width / 2f, mid.y - layout.size.height / 2f),
        )
    }
}

private fun DrawScope.drawBezierEdgePath(
    startWorld: Pair<Float, Float>,
    endWorld: Pair<Float, Float>,
    viewport: CanvasViewport,
    color: Color,
    strokeWidth: Float,
    dashed: Boolean,
    drawArrow: Boolean,
) {
    val scale = viewport.scale
    val (c1World, c2World) = EditorGeometry.edgeControlPoints(startWorld, endWorld)
    val startPair = viewport.worldToScreen(startWorld.first, startWorld.second)
    val c1Pair = viewport.worldToScreen(c1World.first, c1World.second)
    val c2Pair = viewport.worldToScreen(c2World.first, c2World.second)
    val endPair = viewport.worldToScreen(endWorld.first, endWorld.second)

    val start = Offset(startPair.first, startPair.second)
    val c1 = Offset(c1Pair.first, c1Pair.second)
    val c2 = Offset(c2Pair.first, c2Pair.second)
    val end = Offset(endPair.first, endPair.second)

    val path = Path().apply {
        moveTo(start.x, start.y)
        cubicTo(c1.x, c1.y, c2.x, c2.y, end.x, end.y)
    }
    val effect = if (dashed) {
        PathEffect.dashPathEffect(floatArrayOf(10f * scale.coerceAtLeast(0.6f), 7f * scale.coerceAtLeast(0.6f)), 0f)
    } else {
        null
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, pathEffect = effect),
    )

    if (drawArrow) {
        val prevWorld = EditorGeometry.cubicBezierPoint(startWorld, c1World, c2World, endWorld, 0.96f)
        val prevPair = viewport.worldToScreen(prevWorld.first, prevWorld.second)
        val angle = atan2(end.y - prevPair.second, end.x - prevPair.first)
        val arrowLen = max(7f, 8.5f * scale).coerceAtMost(15f)
        val wingAngle = Math.toRadians(28.0).toFloat()
        val p1 = Offset(
            end.x - arrowLen * cos(angle - wingAngle),
            end.y - arrowLen * sin(angle - wingAngle),
        )
        val p2 = Offset(
            end.x - arrowLen * cos(angle + wingAngle),
            end.y - arrowLen * sin(angle + wingAngle),
        )
        val arrowPath = Path().apply {
            moveTo(end.x, end.y)
            lineTo(p1.x, p1.y)
            lineTo(p2.x, p2.y)
            close()
        }
        drawPath(path = arrowPath, color = color)
    }
}

private fun DrawScope.drawNodeCard(
    node: NodeDefDto,
    catalogByType: Map<String, NodeCatalogItemDto>,
    viewport: CanvasViewport,
    isSelected: Boolean,
    hasError: Boolean,
    hasWarning: Boolean,
    connectedInputs: Set<String>,
    connectedOutputs: Set<String>,
    connectionDraft: ConnectionDraft?,
    hoveredInputTarget: Pair<String, String>?,
    cardBg: Color,
    hairline: Color,
    shadowColor: Color,
    selectionColor: Color,
    positiveColor: Color,
    warningColor: Color,
    negativeColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    iconPainter: VectorPainter,
    textMeasurer: TextMeasurer,
) {
    val scale = viewport.scale
    val topLeftPair = viewport.worldToScreen(node.position.x, node.position.y)
    val left = topLeftPair.first
    val top = topLeftPair.second
    val width = EditorGeometry.NODE_WIDTH * scale
    val height = EditorGeometry.NODE_HEIGHT * scale

    // Cull nodes completely outside the visible canvas bounds.
    val cullMargin = 48f * scale.coerceAtLeast(1f)
    if (left + width < -cullMargin || left > size.width + cullMargin ||
        top + height < -cullMargin || top > size.height + cullMargin
    ) {
        return
    }

    val corner = 12f * scale
    val cornerRadius = CornerRadius(corner, corner)
    val catColor = categoryColor(node.category)
    val contentAlpha = if (node.disabled) 0.52f else 1f

    // Subtle neutral shadow on light theme only (dark uses surface steps + hairlines).
    if (shadowColor.alpha > 0f) {
        drawRoundRect(
            color = shadowColor,
            topLeft = Offset(left, top + 2f * scale),
            size = Size(width, height),
            cornerRadius = cornerRadius,
        )
    }

    // Card surface.
    drawRoundRect(
        color = cardBg,
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = cornerRadius,
    )

    // Signature detail: crisp 4px left category stripe only (no top tinted band).
    val cardClipPath = Path().apply {
        addRoundRect(RoundRect(Rect(left, top, left + width, top + height), cornerRadius))
    }
    clipPath(cardClipPath) {
        drawRect(
            color = catColor.copy(alpha = contentAlpha),
            topLeft = Offset(left, top),
            size = Size(4f * scale, height),
        )
    }

    // Crisp solid stroke for selection / validation, hairline otherwise (no glow halos).
    val borderColor = when {
        isSelected -> selectionColor
        hasError -> negativeColor
        hasWarning -> warningColor
        else -> hairline
    }
    val borderWidth = when {
        isSelected -> max(1.8f, 2f * scale)
        hasError || hasWarning -> max(1.5f, 1.8f * scale)
        else -> 1f
    }
    drawRoundRect(
        color = borderColor,
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = cornerRadius,
        style = Stroke(width = borderWidth),
    )

    // Icon badge (nested radius inside card).
    val badgeSize = 32f * scale
    val badgeLeft = left + 12f * scale
    val badgeTop = top + 12f * scale
    drawRoundRect(
        color = catColor.copy(alpha = 0.12f * contentAlpha),
        topLeft = Offset(badgeLeft, badgeTop),
        size = Size(badgeSize, badgeSize),
        cornerRadius = CornerRadius(6f * scale, 6f * scale),
    )
    if (scale >= 0.4f) {
        val iconSizePx = 18f * scale
        translate(
            left = badgeLeft + (badgeSize - iconSizePx) / 2f,
            top = badgeTop + (badgeSize - iconSizePx) / 2f,
        ) {
            with(iconPainter) {
                draw(
                    size = Size(iconSizePx, iconSizePx),
                    colorFilter = ColorFilter.tint(catColor.copy(alpha = contentAlpha)),
                )
            }
        }
    }

    // Node title & monospace type subtitle.
    if (scale >= 0.42f) {
        val textLeft = badgeLeft + badgeSize + 10f * scale
        val maxTextWidth = (left + width - 12f * scale - textLeft).toInt().coerceAtLeast(1)

        val titleResult = textMeasurer.measure(
            text = node.label,
            style = TextStyle(
                color = textPrimary.copy(alpha = contentAlpha),
                fontSize = (13.5f * scale).coerceAtLeast(7f).toSp(),
                fontWeight = FontWeight.Medium,
            ),
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            constraints = Constraints(maxWidth = maxTextWidth),
        )
        drawText(
            textLayoutResult = titleResult,
            topLeft = Offset(textLeft, top + 11f * scale),
        )

        val subtitleResult = textMeasurer.measure(
            text = node.type,
            style = TextStyle(
                color = textSecondary.copy(alpha = contentAlpha),
                fontSize = (10f * scale).coerceAtLeast(6f).toSp(),
                fontFamily = FontFamily.Monospace,
            ),
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            constraints = Constraints(maxWidth = maxTextWidth),
        )
        drawText(
            textLayoutResult = subtitleResult,
            topLeft = Offset(textLeft, top + 30f * scale),
        )

        // Quiet bottom tags: sentence case, 4-5px radius, Medium weight, neutral bg in light mode.
        val pillTop = top + height - 28f * scale
        val maxRightX = left + width - 12f * scale
        var cursorX = left + 12f * scale
        val useLightTagSurface = cardBg.luminance() >= 0.5f
        cursorX += drawCardTag(
            text = categoryShortBadge(node.category),
            dotColor = catColor.copy(alpha = contentAlpha),
            inkColor = if (useLightTagSurface) textPrimary.copy(alpha = contentAlpha) else catColor.copy(alpha = contentAlpha),
            bgColor = if (useLightTagSurface) cardBg else catColor.copy(alpha = 0.12f * contentAlpha),
            borderColor = if (useLightTagSurface) hairline else null,
            left = cursorX,
            top = pillTop,
            maxRight = maxRightX,
            scale = scale,
            textMeasurer = textMeasurer,
        ) + 6f * scale

        if (node.disabled && cursorX < maxRightX - 24f * scale) {
            cursorX += drawCardTag(
                text = "Disabled",
                dotColor = warningColor,
                inkColor = warningColor,
                bgColor = if (useLightTagSurface) cardBg else warningColor.copy(alpha = 0.12f),
                borderColor = if (useLightTagSurface) hairline else null,
                left = cursorX,
                top = pillTop,
                maxRight = maxRightX,
                scale = scale,
                textMeasurer = textMeasurer,
            ) + 6f * scale
        }

        if (hasError && cursorX < maxRightX - 24f * scale) {
            drawCardTag(
                text = "Error",
                dotColor = negativeColor,
                inkColor = negativeColor,
                bgColor = if (useLightTagSurface) cardBg else negativeColor.copy(alpha = 0.12f),
                borderColor = if (useLightTagSurface) hairline else null,
                left = cursorX,
                top = pillTop,
                maxRight = maxRightX,
                scale = scale,
                textMeasurer = textMeasurer,
            )
        } else if (hasWarning && cursorX < maxRightX - 24f * scale) {
            drawCardTag(
                text = "Warn",
                dotColor = warningColor,
                inkColor = warningColor,
                bgColor = if (useLightTagSurface) cardBg else warningColor.copy(alpha = 0.12f),
                borderColor = if (useLightTagSurface) hairline else null,
                left = cursorX,
                top = pillTop,
                maxRight = maxRightX,
                scale = scale,
                textMeasurer = textMeasurer,
            )
        }
    }

    // Input ports on left edge.
    val inputs = EditorGeometry.inputPortsFor(node, catalogByType)
    inputs.forEachIndexed { idx, portName ->
        val pWorld = EditorGeometry.inputPortWorld(node, idx, inputs.size)
        val pScreen = viewport.worldToScreen(pWorld.first, pWorld.second)
        val center = Offset(pScreen.first, pScreen.second)
        val isHovered = hoveredInputTarget?.first == node.id && hoveredInputTarget.second == portName
        val isDraftTarget = connectionDraft != null && connectionDraft.sourceNodeId != node.id
        val isConnected = "${node.id}:$portName" in connectedInputs
        val radius = when {
            isHovered -> max(8f, 9.5f * scale)
            isDraftTarget -> max(6.5f, 8f * scale)
            else -> max(5f, 6.5f * scale)
        }
        val accent = when {
            isHovered -> positiveColor
            isDraftTarget -> selectionColor
            else -> catColor
        }
        if (isHovered) {
            drawCircle(
                color = accent,
                radius = radius + 4f * scale.coerceAtLeast(0.7f),
                center = center,
                style = Stroke(width = 1.6f),
            )
        }
        drawCircle(
            color = if (isConnected || isHovered) accent else cardBg,
            radius = radius,
            center = center,
        )
        drawCircle(
            color = accent,
            radius = radius,
            center = center,
            style = Stroke(width = max(1.6f, 1.8f * scale)),
        )
        if (inputs.size > 1 && scale >= 0.65f) {
            val portLayout = textMeasurer.measure(
                text = portName,
                style = TextStyle(
                    color = textSecondary,
                    fontSize = (9f * scale).coerceAtLeast(6.5f).toSp(),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Normal,
                ),
                maxLines = 1,
            )
            drawText(
                textLayoutResult = portLayout,
                topLeft = Offset(center.x + radius + 4f * scale, center.y - portLayout.size.height / 2f),
            )
        }
    }

    // Output ports on right edge.
    val outputs = EditorGeometry.outputPortsFor(node, catalogByType)
    outputs.forEachIndexed { idx, portName ->
        val pWorld = EditorGeometry.outputPortWorld(node, idx, outputs.size)
        val pScreen = viewport.worldToScreen(pWorld.first, pWorld.second)
        val center = Offset(pScreen.first, pScreen.second)
        val isDraftSource = connectionDraft?.sourceNodeId == node.id && connectionDraft.sourcePort == portName
        val isConnected = "${node.id}:$portName" in connectedOutputs
        val radius = if (isDraftSource) max(7f, 8.5f * scale) else max(5f, 6.5f * scale)
        if (isDraftSource) {
            drawCircle(
                color = catColor,
                radius = radius + 4f * scale.coerceAtLeast(0.7f),
                center = center,
                style = Stroke(width = 1.5f),
            )
        }
        drawCircle(
            color = if (isConnected || isDraftSource) catColor else cardBg,
            radius = radius,
            center = center,
        )
        drawCircle(
            color = catColor,
            radius = radius,
            center = center,
            style = Stroke(width = max(1.6f, 1.8f * scale)),
        )
        if (outputs.size > 1 && scale >= 0.65f) {
            val portLayout = textMeasurer.measure(
                text = portName,
                style = TextStyle(
                    color = textSecondary,
                    fontSize = (9f * scale).coerceAtLeast(6.5f).toSp(),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Normal,
                ),
                maxLines = 1,
            )
            drawText(
                textLayoutResult = portLayout,
                topLeft = Offset(
                    center.x - radius - portLayout.size.width - 4f * scale,
                    center.y - portLayout.size.height / 2f,
                ),
            )
        }
    }
}

private fun DrawScope.drawCardTag(
    text: String,
    dotColor: Color,
    inkColor: Color,
    bgColor: Color,
    borderColor: Color?,
    left: Float,
    top: Float,
    maxRight: Float,
    scale: Float,
    textMeasurer: TextMeasurer,
): Float {
    val dotDiameter = 4.5f * scale
    val dotGap = 4f * scale
    val padH = 5.5f * scale
    val padV = 2.5f * scale
    val maxTextW = (maxRight - left - padH * 2f - dotDiameter - dotGap).toInt()
    if (maxTextW <= 0) return 0f
    val layout = textMeasurer.measure(
        text = text,
        style = TextStyle(
            color = inkColor,
            fontSize = (9.5f * scale).coerceAtLeast(6f).toSp(),
            fontWeight = FontWeight.Medium,
        ),
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
        constraints = Constraints(maxWidth = maxTextW),
    )
    val tagW = layout.size.width + padH * 2f + dotDiameter + dotGap
    val tagH = layout.size.height + padV * 2f
    val r = (4f * scale).coerceAtLeast(2.5f)
    drawRoundRect(
        color = bgColor,
        topLeft = Offset(left, top),
        size = Size(tagW, tagH),
        cornerRadius = CornerRadius(r, r),
    )
    if (borderColor != null) {
        drawRoundRect(
            color = borderColor,
            topLeft = Offset(left, top),
            size = Size(tagW, tagH),
            cornerRadius = CornerRadius(r, r),
            style = Stroke(width = 1f),
        )
    }
    drawCircle(
        color = dotColor,
        radius = dotDiameter / 2f,
        center = Offset(left + padH + dotDiameter / 2f, top + tagH / 2f),
    )
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(left + padH + dotDiameter + dotGap, top + padV),
    )
    return tagW
}

@Composable
private fun CanvasMinimap(
    nodes: List<NodeDefDto>,
    edges: List<EdgeDefDto>,
    selectedNodeIds: Set<String>,
    catalogByType: Map<String, NodeCatalogItemDto>,
    viewport: CanvasViewport,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    selectionColor: Color,
    hairline: Color,
    onTapFit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val surfaceColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
    val edgeColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    val nodesById = remember(nodes) { nodes.associateBy { it.id } }

    Surface(
        modifier = modifier
            .size(width = 132.dp, height = 84.dp)
            .clickable(onClick = onTapFit),
        color = surfaceColor,
        border = BorderStroke(1.dp, hairline),
        shape = RoundedCornerShape(12.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
            ) {
                val viewTopLeft = viewport.screenToWorld(0f, 0f)
                val viewBottomRight = viewport.screenToWorld(canvasWidthPx, canvasHeightPx)

                var minX = viewTopLeft.first
                var maxX = viewBottomRight.first
                var minY = viewTopLeft.second
                var maxY = viewBottomRight.second

                nodes.forEach { n ->
                    minX = min(minX, n.position.x)
                    maxX = max(maxX, n.position.x + EditorGeometry.NODE_WIDTH)
                    minY = min(minY, n.position.y)
                    maxY = max(maxY, n.position.y + EditorGeometry.NODE_HEIGHT)
                }

                val pad = 80f
                minX -= pad
                minY -= pad
                maxX += pad
                maxY += pad

                val worldW = (maxX - minX).coerceAtLeast(1f)
                val worldH = (maxY - minY).coerceAtLeast(1f)
                val fitScale = min(size.width / worldW, size.height / worldH)
                val offsetX = (size.width - worldW * fitScale) / 2f - minX * fitScale
                val offsetY = (size.height - worldH * fitScale) / 2f - minY * fitScale

                edges.forEach { edge ->
                    val s = nodesById[edge.sourceNodeId] ?: return@forEach
                    val t = nodesById[edge.targetNodeId] ?: return@forEach
                    val outPorts = EditorGeometry.outputPortsFor(s, catalogByType)
                    val inPorts = EditorGeometry.inputPortsFor(t, catalogByType)
                    val sp = EditorGeometry.outputPortWorld(s, 0, outPorts.size.coerceAtLeast(1))
                    val tp = EditorGeometry.inputPortWorld(t, 0, inPorts.size.coerceAtLeast(1))
                    drawLine(
                        color = edgeColor,
                        start = Offset(sp.first * fitScale + offsetX, sp.second * fitScale + offsetY),
                        end = Offset(tp.first * fitScale + offsetX, tp.second * fitScale + offsetY),
                        strokeWidth = 1.2f,
                    )
                }

                nodes.forEach { n ->
                    val nx = n.position.x * fitScale + offsetX
                    val ny = n.position.y * fitScale + offsetY
                    val nw = (EditorGeometry.NODE_WIDTH * fitScale).coerceAtLeast(4f)
                    val nh = (EditorGeometry.NODE_HEIGHT * fitScale).coerceAtLeast(3f)
                    val selected = n.id in selectedNodeIds
                    drawRoundRect(
                        color = if (selected) selectionColor else categoryColor(n.category),
                        topLeft = Offset(nx, ny),
                        size = Size(nw, nh),
                        cornerRadius = CornerRadius(2f, 2f),
                    )
                }

                val vx = viewTopLeft.first * fitScale + offsetX
                val vy = viewTopLeft.second * fitScale + offsetY
                val vw = (viewBottomRight.first - viewTopLeft.first) * fitScale
                val vh = (viewBottomRight.second - viewTopLeft.second) * fitScale
                drawRect(
                    color = selectionColor.copy(alpha = 0.08f),
                    topLeft = Offset(vx, vy),
                    size = Size(vw, vh),
                )
                drawRect(
                    color = selectionColor.copy(alpha = 0.72f),
                    topLeft = Offset(vx, vy),
                    size = Size(vw, vh),
                    style = Stroke(width = 1.2f),
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "${(viewport.scale * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
