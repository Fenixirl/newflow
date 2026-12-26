package com.aiworkflowstudio

import com.aiworkflowstudio.core.model.EdgeDefDto
import com.aiworkflowstudio.core.model.NodeCatalogItemDto
import com.aiworkflowstudio.core.model.NodeDefDto
import com.aiworkflowstudio.core.model.NodePositionDto
import com.aiworkflowstudio.core.model.ValidationIssueDto
import com.aiworkflowstudio.core.model.ValidationResultDto
import com.aiworkflowstudio.core.network.NetworkClientFactory
import com.aiworkflowstudio.ui.editor.CanvasViewport
import com.aiworkflowstudio.ui.editor.EditorClipboardOps
import com.aiworkflowstudio.ui.editor.EditorGeometry
import com.aiworkflowstudio.ui.editor.EditorHistory
import com.aiworkflowstudio.ui.editor.EditorSnapshot
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorStateTest {

    private val catalog = listOf(
        NodeCatalogItemDto(
            type = "trigger.manual",
            name = "Manual Trigger",
            category = "triggers",
            description = "Start manually",
            inputs = emptyList(),
            outputs = listOf("main"),
            implementationStatus = "planned",
            targetPhase = 3,
        ),
        NodeCatalogItemDto(
            type = "logic.if",
            name = "IF",
            category = "logic",
            description = "Branch",
            inputs = listOf("main"),
            outputs = listOf("true", "false"),
            implementationStatus = "planned",
            targetPhase = 3,
        ),
        NodeCatalogItemDto(
            type = "logic.merge",
            name = "Merge",
            category = "logic",
            description = "Combine branches",
            inputs = listOf("input_1", "input_2"),
            outputs = listOf("main"),
            implementationStatus = "planned",
            targetPhase = 3,
        ),
        NodeCatalogItemDto(
            type = "logic.stop",
            name = "Stop Workflow",
            category = "logic",
            description = "End",
            inputs = listOf("main"),
            outputs = emptyList(),
            implementationStatus = "planned",
            targetPhase = 3,
        ),
    )
    private val catalogByType = catalog.associateBy { it.type }

    @Test
    fun validationResultRoundTripsBackendSnakeCaseFields() {
        val result = ValidationResultDto(
            valid = false,
            schemaVersion = "1.0",
            nodeCount = 2,
            edgeCount = 1,
            executionOrder = emptyList(),
            issues = listOf(
                ValidationIssueDto(
                    severity = "error",
                    code = "expression.missing_node",
                    message = "Missing ref",
                    nodeId = "n2",
                    edgeId = null,
                ),
                ValidationIssueDto(
                    severity = "warning",
                    code = "workflow.no_trigger",
                    message = "No trigger",
                    edgeId = "e1",
                ),
            ),
        )
        val encoded = NetworkClientFactory.json.encodeToString(result)
        assertTrue(encoded.contains("\"schema_version\":\"1.0\""))
        assertTrue(encoded.contains("\"node_count\":2"))
        assertTrue(encoded.contains("\"edge_count\":1"))
        assertTrue(encoded.contains("\"execution_order\":[]"))
        assertTrue(encoded.contains("\"node_id\":\"n2\""))
        assertTrue(encoded.contains("\"edge_id\":\"e1\""))

        val decoded = NetworkClientFactory.json.decodeFromString<ValidationResultDto>(encoded)
        assertEquals(result, decoded)
    }

    @Test
    fun viewportTransformsRoundTripAndZoomKeepsFocusPinned() {
        val viewport = CanvasViewport(offsetX = 120f, offsetY = -45f, scale = 1.5f)
        val (sx, sy) = viewport.worldToScreen(200f, 80f)
        assertEquals(420f, sx, 0.001f)
        assertEquals(75f, sy, 0.001f)

        val (wx, wy) = viewport.screenToWorld(sx, sy)
        assertEquals(200f, wx, 0.001f)
        assertEquals(80f, wy, 0.001f)

        val focusX = 360f
        val focusY = 240f
        val (beforeWorldX, beforeWorldY) = viewport.screenToWorld(focusX, focusY)
        val zoomed = viewport.zoomAround(factor = 1.4f, focusScreenX = focusX, focusScreenY = focusY)
        val (afterWorldX, afterWorldY) = zoomed.screenToWorld(focusX, focusY)
        assertEquals(beforeWorldX, afterWorldX, 0.01f)
        assertEquals(beforeWorldY, afterWorldY, 0.01f)

        assertEquals(
            CanvasViewport.MAX_SCALE,
            viewport.zoomAround(10f, 0f, 0f).scale,
            0.001f,
        )
        assertEquals(
            CanvasViewport.MIN_SCALE,
            viewport.zoomAround(0.01f, 0f, 0f).scale,
            0.001f,
        )
    }

    @Test
    fun hitTestNodeRespectsTopmostDrawOrder() {
        val bottom = NodeDefDto("n1", "trigger.manual", "triggers", "Bottom", NodePositionDto(0f, 0f))
        val top = NodeDefDto("n2", "logic.if", "logic", "Top", NodePositionDto(100f, 40f))
        val nodes = listOf(bottom, top)

        assertEquals("n2", EditorGeometry.hitTestNode(nodes, 120f, 60f)?.id)
        assertEquals("n1", EditorGeometry.hitTestNode(nodes, 20f, 20f)?.id)
        assertNull(EditorGeometry.hitTestNode(nodes, 500f, 500f))
    }

    @Test
    fun hitTestPortsHandlesMultiPortAndEmptyPortNodes() {
        val trigger = NodeDefDto("t1", "trigger.manual", "triggers", "Start", NodePositionDto(0f, 0f))
        val branch = NodeDefDto("if1", "logic.if", "logic", "IF", NodePositionDto(300f, 0f))
        val merge = NodeDefDto("m1", "logic.merge", "logic", "Merge", NodePositionDto(600f, 0f))
        val stop = NodeDefDto("s1", "logic.stop", "logic", "Stop", NodePositionDto(900f, 0f))
        val nodes = listOf(trigger, branch, merge, stop)

        // Trigger has no input ports.
        assertNull(EditorGeometry.hitTestInputPort(nodes, catalogByType, 0f, 48f))
        // Stop has no output ports.
        assertNull(EditorGeometry.hitTestOutputPort(nodes, catalogByType, 900f + EditorGeometry.NODE_WIDTH, 48f))

        // IF has 2 outputs ("true", "false") at y=32 and y=64.
        val (outTrueX, outTrueY) = EditorGeometry.outputPortWorld(branch, portIndex = 0, portCount = 2)
        val (outFalseX, outFalseY) = EditorGeometry.outputPortWorld(branch, portIndex = 1, portCount = 2)
        assertEquals("true", EditorGeometry.hitTestOutputPort(nodes, catalogByType, outTrueX + 5f, outTrueY)?.second)
        assertEquals("false", EditorGeometry.hitTestOutputPort(nodes, catalogByType, outFalseX, outFalseY - 4f)?.second)

        // Merge has 2 inputs ("input_1", "input_2").
        val (in1X, in1Y) = EditorGeometry.inputPortWorld(merge, portIndex = 0, portCount = 2)
        val (in2X, in2Y) = EditorGeometry.inputPortWorld(merge, portIndex = 1, portCount = 2)
        assertEquals("input_1", EditorGeometry.hitTestInputPort(nodes, catalogByType, in1X, in1Y)?.second)
        assertEquals("input_2", EditorGeometry.hitTestInputPort(nodes, catalogByType, in2X, in2Y)?.second)
    }

    @Test
    fun hitTestEdgeDetectsPointOnCubicBezierAndMissesFarPoint() {
        val trigger = NodeDefDto("t1", "trigger.manual", "triggers", "Start", NodePositionDto(0f, 0f))
        val branch = NodeDefDto("if1", "logic.if", "logic", "IF", NodePositionDto(400f, 160f))
        val edge = EdgeDefDto("e1", sourceNodeId = "t1", sourcePort = "main", targetNodeId = "if1", targetPort = "main")
        val nodesById = listOf(trigger, branch).associateBy { it.id }

        val start = EditorGeometry.outputPortWorld(trigger, 0, 1)
        val end = EditorGeometry.inputPortWorld(branch, 0, 1)
        val (c1, c2) = EditorGeometry.edgeControlPoints(start, end)
        val mid = EditorGeometry.cubicBezierPoint(start, c1, c2, end, 0.5f)

        val hit = EditorGeometry.hitTestEdge(listOf(edge), nodesById, catalogByType, mid.first, mid.second)
        assertEquals("e1", hit?.id)

        val miss = EditorGeometry.hitTestEdge(listOf(edge), nodesById, catalogByType, mid.first, mid.second + 120f)
        assertNull(miss)
    }

    @Test
    fun validateGraphLocallyAcceptsValidDagAndComputesOrder() {
        val nodes = listOf(
            NodeDefDto("t1", "trigger.manual", "triggers", "Start"),
            NodeDefDto(
                "if1",
                "logic.if",
                "logic",
                "Check",
                config = buildJsonObject { put("expr", JsonPrimitive("{{nodes.t1.ok}}")) },
            ),
            NodeDefDto("s1", "logic.stop", "logic", "Stop"),
        )
        val edges = listOf(
            EdgeDefDto("e1", "t1", "main", "if1", "main"),
            EdgeDefDto("e2", "if1", "true", "s1", "main"),
        )
        val result = EditorGeometry.validateGraphLocally(nodes, edges)
        assertTrue(result.valid)
        assertEquals(listOf("t1", "if1", "s1"), result.executionOrder)
        assertTrue(result.issues.isEmpty())
    }

    @Test
    fun validateGraphLocallyDetectsCycle() {
        val nodes = listOf(
            NodeDefDto("t1", "trigger.manual", "triggers", "Start"),
            NodeDefDto("a", "logic.and", "logic", "A"),
            NodeDefDto("b", "logic.or", "logic", "B"),
        )
        val edges = listOf(
            EdgeDefDto("e1", "t1", "main", "a", "main"),
            EdgeDefDto("e2", "a", "main", "b", "main"),
            EdgeDefDto("e3", "b", "main", "a", "main"),
        )
        val result = EditorGeometry.validateGraphLocally(nodes, edges)
        assertFalse(result.valid)
        assertTrue(result.executionOrder.isEmpty())
        assertTrue(result.issues.any { it.code == "graph.cycle_detected" && it.severity == "error" })
    }

    @Test
    fun validateGraphLocallyDetectsSelfLoop() {
        val nodes = listOf(NodeDefDto("n1", "trigger.manual", "triggers", "Start"))
        val edges = listOf(EdgeDefDto("e1", "n1", "main", "n1", "main"))
        val result = EditorGeometry.validateGraphLocally(nodes, edges)
        assertFalse(result.valid)
        assertTrue(result.issues.any { it.code == "edge.self_loop" && it.edgeId == "e1" && it.nodeId == "n1" })
    }

    @Test
    fun validateGraphLocallyDetectsDanglingEdges() {
        val nodes = listOf(NodeDefDto("t1", "trigger.manual", "triggers", "Start"))
        val edges = listOf(
            EdgeDefDto("e1", "ghost", "main", "t1", "main"),
            EdgeDefDto("e2", "t1", "main", "missing", "main"),
        )
        val result = EditorGeometry.validateGraphLocally(nodes, edges)
        assertFalse(result.valid)
        assertTrue(result.issues.any { it.code == "edge.missing_source" && it.edgeId == "e1" })
        assertTrue(result.issues.any { it.code == "edge.missing_target" && it.edgeId == "e2" })
    }

    @Test
    fun validateGraphLocallyDetectsBadNodeReferencesAndUnknownRoots() {
        val nodes = listOf(
            NodeDefDto("t1", "trigger.manual", "triggers", "Start"),
            NodeDefDto(
                "n2",
                "ai.chat_completion",
                "ai",
                "Chat",
                config = buildJsonObject {
                    put("prompt", JsonPrimitive("Use {{nodes.missing_id.text}} and {{custom.value}}"))
                },
            ),
        )
        val result = EditorGeometry.validateGraphLocally(nodes, emptyList())
        assertFalse(result.valid)
        assertTrue(result.issues.any { it.code == "expression.missing_node" && it.nodeId == "n2" && it.severity == "error" })
        assertTrue(result.issues.any { it.code == "expression.unknown_root" && it.nodeId == "n2" && it.severity == "warning" })
    }

    @Test
    fun editorHistoryRespectsBoundsAndClearsRedoOnPush() {
        val history = EditorHistory(maxSize = 3)
        fun snap(name: String) = EditorSnapshot(emptyList(), emptyList(), name, "")

        assertFalse(history.canUndo)
        assertFalse(history.canRedo)
        assertNull(history.undo(snap("current")))

        history.push(snap("s1"))
        history.push(snap("s2"))
        history.push(snap("s3"))
        history.push(snap("s4")) // evicts s1

        assertEquals(3, history.undoSize)
        val u1 = history.undo(snap("current"))
        assertEquals("s4", u1?.workflowName)
        assertTrue(history.canRedo)

        val u2 = history.undo(u1!!)
        assertEquals("s3", u2?.workflowName)

        val u3 = history.undo(u2!!)
        assertEquals("s2", u3?.workflowName)
        assertFalse(history.canUndo)
        assertNull(history.undo(u3!!))

        val r1 = history.redo(u3)
        assertEquals("s3", r1?.workflowName)

        // New push clears redo stack.
        history.push(snap("branch"))
        assertFalse(history.canRedo)
        assertEquals(0, history.redoSize)

        history.clear()
        assertFalse(history.canUndo)
        assertFalse(history.canRedo)
    }

    @Test
    fun copyPasteRemapsNodeAndEdgeIdsPreservesInternalEdgesAndRemapsRefs() {
        val n1 = NodeDefDto("t1", "trigger.manual", "triggers", "Start", NodePositionDto(10f, 20f))
        val n2 = NodeDefDto(
            "ai1",
            "ai.chat_completion",
            "ai",
            "Chat",
            NodePositionDto(260f, 20f),
            config = buildJsonObject {
                put("prompt", JsonPrimitive("Hello {{nodes.t1.name}} and {{nodes.ext.val}}"))
            },
        )
        val ext = NodeDefDto("ext", "logic.stop", "logic", "External", NodePositionDto(500f, 20f))
        val nodes = listOf(n1, n2, ext)
        val edges = listOf(
            EdgeDefDto("e1", "t1", "main", "ai1", "main"),
            EdgeDefDto("e2", "ai1", "main", "ext", "main"),
        )

        val clipboard = EditorClipboardOps.copy(nodes, edges, selectedNodeIds = setOf("t1", "ai1"))
        assertNotNull(clipboard)
        assertEquals(2, clipboard!!.nodes.size)
        assertEquals(1, clipboard.internalEdges.size)

        val result = EditorClipboardOps.paste(clipboard, nodes, edges, offsetX = 40f, offsetY = 50f)
        assertEquals(5, result.nodes.size)
        assertEquals(3, result.edges.size)
        assertEquals(2, result.pastedNodeIds.size)

        val pastedNodes = result.nodes.filter { it.id in result.pastedNodeIds }
        val pastedTrigger = pastedNodes.first { it.type == "trigger.manual" }
        val pastedAi = pastedNodes.first { it.type == "ai.chat_completion" }
        assertNotEquals("t1", pastedTrigger.id)
        assertNotEquals("ai1", pastedAi.id)
        assertEquals(50f, pastedTrigger.position.x, 0.001f)
        assertEquals(70f, pastedTrigger.position.y, 0.001f)

        val pastedEdge = result.edges.last()
        assertNotEquals("e1", pastedEdge.id)
        assertEquals(pastedTrigger.id, pastedEdge.sourceNodeId)
        assertEquals(pastedAi.id, pastedEdge.targetNodeId)

        val rewrittenPrompt = pastedAi.config["prompt"]?.jsonPrimitive?.content.orEmpty()
        assertTrue(rewrittenPrompt.contains("{{nodes.${pastedTrigger.id}.name}}"))
        assertTrue(rewrittenPrompt.contains("{{nodes.ext.val}}"))
    }
}
