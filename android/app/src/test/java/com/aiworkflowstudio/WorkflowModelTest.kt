package com.aiworkflowstudio

import com.aiworkflowstudio.core.model.EdgeDefDto
import com.aiworkflowstudio.core.model.NodeDefDto
import com.aiworkflowstudio.core.model.NodePositionDto
import com.aiworkflowstudio.core.model.WorkflowDocumentV1
import com.aiworkflowstudio.core.network.NetworkClientFactory
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkflowModelTest {
    @Test
    fun workflowDocumentRoundTripsWithBackendSnakeCaseFields() {
        val doc = WorkflowDocumentV1(
            name = "Round Trip Flow",
            description = "Tests JSON v1 compatibility",
            nodes = listOf(
                NodeDefDto("t1", "trigger.manual", "triggers", "Manual", NodePositionDto(10f, 20f)),
                NodeDefDto("ai1", "ai.chat_completion", "ai", "Chat", NodePositionDto(240f, 20f)),
            ),
            edges = listOf(
                EdgeDefDto("e1", sourceNodeId = "t1", targetNodeId = "ai1"),
            ),
        )
        val encoded = NetworkClientFactory.json.encodeToString(doc)
        assertTrue(encoded.contains("\"schema_version\":\"1.0\""))
        assertTrue(encoded.contains("\"source_node_id\":\"t1\""))
        assertTrue(encoded.contains("\"target_node_id\":\"ai1\""))

        val decoded = NetworkClientFactory.json.decodeFromString<WorkflowDocumentV1>(encoded)
        assertEquals(doc, decoded)
    }
}
