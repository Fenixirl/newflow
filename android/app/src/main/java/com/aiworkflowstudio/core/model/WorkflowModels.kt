package com.aiworkflowstudio.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject

@Serializable
data class UserDto(
    val id: String,
    val email: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("is_active") val isActive: Boolean,
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
)

@Serializable
data class RegisterRequest(
    val email: String,
    @SerialName("display_name") val displayName: String,
    val password: String,
)

@Serializable
data class AuthResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("token_type") val tokenType: String = "bearer",
    @SerialName("expires_in") val expiresIn: Int,
    val user: UserDto,
)

@Serializable
data class HealthResponse(
    val status: String,
    val service: String,
    val version: String,
    val environment: String,
    val database: String,
    val redis: String,
)

@Serializable
data class NodePositionDto(
    val x: Float = 0f,
    val y: Float = 0f,
)

@Serializable
data class NodeDefDto(
    val id: String,
    val type: String,
    val category: String,
    val label: String,
    val position: NodePositionDto = NodePositionDto(),
    val config: JsonObject = buildJsonObject {},
    val disabled: Boolean = false,
)

@Serializable
data class EdgeDefDto(
    val id: String,
    @SerialName("source_node_id") val sourceNodeId: String,
    @SerialName("source_port") val sourcePort: String = "main",
    @SerialName("target_node_id") val targetNodeId: String,
    @SerialName("target_port") val targetPort: String = "main",
    val condition: String? = null,
)

@Serializable
data class WorkflowSettingsDto(
    @SerialName("timeout_seconds") val timeoutSeconds: Int = 300,
    @SerialName("max_retries") val maxRetries: Int = 2,
    @SerialName("error_policy") val errorPolicy: String = "stop",
    val timezone: String = "UTC",
)

@Serializable
data class WorkflowDocumentV1(
    @SerialName("schema_version") val schemaVersion: String = "1.0",
    val name: String,
    val description: String = "",
    val nodes: List<NodeDefDto> = emptyList(),
    val edges: List<EdgeDefDto> = emptyList(),
    val settings: WorkflowSettingsDto = WorkflowSettingsDto(),
)

@Serializable
data class WorkflowCreateRequest(
    val name: String,
    val description: String = "",
    @SerialName("is_active") val isActive: Boolean = false,
    val tags: List<String> = emptyList(),
    val definition: WorkflowDocumentV1,
)

@Serializable
data class WorkflowUpdateRequest(
    val name: String? = null,
    val description: String? = null,
    @SerialName("is_active") val isActive: Boolean? = null,
    val tags: List<String>? = null,
    val definition: WorkflowDocumentV1? = null,
)

@Serializable
data class WorkflowSummaryDto(
    val id: String,
    val name: String,
    val description: String,
    @SerialName("schema_version") val schemaVersion: String,
    @SerialName("is_active") val isActive: Boolean,
    val tags: List<String> = emptyList(),
    val version: Int = 1,
    @SerialName("node_count") val nodeCount: Int = 0,
    @SerialName("edge_count") val edgeCount: Int = 0,
    @SerialName("updated_at") val updatedAt: String,
)

@Serializable
data class WorkflowDetailDto(
    val id: String,
    @SerialName("owner_id") val ownerId: String,
    val name: String,
    val description: String,
    @SerialName("schema_version") val schemaVersion: String,
    @SerialName("is_active") val isActive: Boolean,
    val tags: List<String> = emptyList(),
    val version: Int = 1,
    @SerialName("node_count") val nodeCount: Int = 0,
    @SerialName("edge_count") val edgeCount: Int = 0,
    val definition: JsonElement,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
)

@Serializable
data class ExecutionSummaryDto(
    val id: String,
    @SerialName("workflow_id") val workflowId: String,
    @SerialName("workflow_name") val workflowName: String,
    val status: String,
    @SerialName("trigger_type") val triggerType: String,
    @SerialName("error_message") val errorMessage: String? = null,
    @SerialName("total_prompt_tokens") val totalPromptTokens: Int? = null,
    @SerialName("total_completion_tokens") val totalCompletionTokens: Int? = null,
    @SerialName("started_at") val startedAt: String,
    @SerialName("finished_at") val finishedAt: String? = null,
)

@Serializable
data class DashboardSummaryDto(
    @SerialName("total_workflows") val totalWorkflows: Int = 0,
    @SerialName("active_workflows") val activeWorkflows: Int = 0,
    @SerialName("total_executions") val totalExecutions: Int = 0,
    @SerialName("successful_executions") val successfulExecutions: Int = 0,
    @SerialName("failed_executions") val failedExecutions: Int = 0,
    @SerialName("connected_providers") val connectedProviders: Int = 0,
    @SerialName("recent_executions") val recentExecutions: List<ExecutionSummaryDto> = emptyList(),
)

@Serializable
data class AIProviderCreateRequest(
    val name: String,
    @SerialName("provider_kind") val providerKind: String = "freellmapi",
    @SerialName("base_url") val baseUrl: String,
    @SerialName("api_key") val apiKey: String? = null,
    @SerialName("default_model") val defaultModel: String? = null,
    @SerialName("fallback_enabled") val fallbackEnabled: Boolean = true,
    @SerialName("timeout_seconds") val timeoutSeconds: Int = 60,
    @SerialName("max_retries") val maxRetries: Int = 2,
    @SerialName("is_primary") val isPrimary: Boolean = false,
)

@Serializable
data class AIProviderDto(
    val id: String,
    val name: String,
    @SerialName("provider_kind") val providerKind: String,
    @SerialName("base_url") val baseUrl: String,
    @SerialName("api_key_configured") val apiKeyConfigured: Boolean,
    @SerialName("api_key_preview") val apiKeyPreview: String,
    @SerialName("default_model") val defaultModel: String? = null,
    @SerialName("fallback_enabled") val fallbackEnabled: Boolean = true,
    @SerialName("timeout_seconds") val timeoutSeconds: Int = 60,
    @SerialName("max_retries") val maxRetries: Int = 2,
    @SerialName("is_primary") val isPrimary: Boolean = false,
    @SerialName("last_status") val lastStatus: String = "untested",
    @SerialName("last_error") val lastError: String? = null,
    @SerialName("last_checked_at") val lastCheckedAt: String? = null,
)

@Serializable
data class ProviderTestDto(
    @SerialName("provider_id") val providerId: String,
    val status: String,
    @SerialName("latency_ms") val latencyMs: Int? = null,
    @SerialName("model_count") val modelCount: Int? = null,
    val error: String? = null,
    @SerialName("checked_at") val checkedAt: String,
)

@Serializable
data class DiscoveredModelDto(
    val id: String,
    val name: String,
    val provider: String? = null,
    @SerialName("context_window") val contextWindow: Int? = null,
    @SerialName("supports_tools") val supportsTools: Boolean? = null,
    @SerialName("supports_vision") val supportsVision: Boolean? = null,
    @SerialName("supports_streaming") val supportsStreaming: Boolean? = null,
    @SerialName("supports_structured_output") val supportsStructuredOutput: Boolean? = null,
    val available: Boolean? = null,
)

@Serializable
data class ProviderModelsDto(
    @SerialName("provider_id") val providerId: String,
    @SerialName("provider_name") val providerName: String,
    val models: List<DiscoveredModelDto> = emptyList(),
    @SerialName("source_url") val sourceUrl: String,
)

@Serializable
data class NodeCatalogItemDto(
    val type: String,
    val name: String,
    val category: String,
    val description: String,
    val inputs: List<String> = emptyList(),
    val outputs: List<String> = emptyList(),
    @SerialName("implementation_status") val implementationStatus: String,
    @SerialName("target_phase") val targetPhase: Int,
)

@Serializable
data class ValidationIssueDto(
    val severity: String,
    val code: String,
    val message: String,
    @SerialName("node_id") val nodeId: String? = null,
    @SerialName("edge_id") val edgeId: String? = null,
)

@Serializable
data class ValidationResultDto(
    val valid: Boolean,
    @SerialName("schema_version") val schemaVersion: String,
    @SerialName("node_count") val nodeCount: Int,
    @SerialName("edge_count") val edgeCount: Int,
    @SerialName("execution_order") val executionOrder: List<String> = emptyList(),
    val issues: List<ValidationIssueDto> = emptyList(),
)

data class StarterTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val categoryLabel: String,
    val document: WorkflowDocumentV1,
)
