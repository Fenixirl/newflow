package com.aiworkflowstudio.core.data

import com.aiworkflowstudio.core.local.AppPreferences
import com.aiworkflowstudio.core.local.WorkflowDao
import com.aiworkflowstudio.core.local.WorkflowEntity
import com.aiworkflowstudio.core.model.AIProviderCreateRequest
import com.aiworkflowstudio.core.model.AIProviderDto
import com.aiworkflowstudio.core.model.AuthResponse
import com.aiworkflowstudio.core.model.DashboardSummaryDto
import com.aiworkflowstudio.core.model.EdgeDefDto
import com.aiworkflowstudio.core.model.ExecutionSummaryDto
import com.aiworkflowstudio.core.model.HealthResponse
import com.aiworkflowstudio.core.model.LoginRequest
import com.aiworkflowstudio.core.model.NodeCatalogItemDto
import com.aiworkflowstudio.core.model.NodeDefDto
import com.aiworkflowstudio.core.model.NodePositionDto
import com.aiworkflowstudio.core.model.ProviderModelsDto
import com.aiworkflowstudio.core.model.ProviderTestDto
import com.aiworkflowstudio.core.model.RegisterRequest
import com.aiworkflowstudio.core.model.StarterTemplate
import com.aiworkflowstudio.core.model.WorkflowCreateRequest
import com.aiworkflowstudio.core.model.WorkflowDocumentV1
import com.aiworkflowstudio.core.model.WorkflowSummaryDto
import com.aiworkflowstudio.core.model.WorkflowUpdateRequest
import com.aiworkflowstudio.core.network.NetworkClientFactory
import com.aiworkflowstudio.core.network.StudioApiService
import com.aiworkflowstudio.core.network.UrlNormalizer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class StudioRepository(
    private val prefs: AppPreferences,
    private val workflowDao: WorkflowDao,
) {
    @Volatile
    private var apiClient: StudioApiService? = null

    @Volatile
    private var activeUrl: String? = null

    fun currentBackendUrl(): String = prefs.backendUrl

    fun isDarkTheme(): Boolean = prefs.darkTheme

    fun setDarkTheme(enabled: Boolean) {
        prefs.darkTheme = enabled
    }

    fun hasSession(): Boolean = !prefs.getAccessToken().isNullOrBlank()

    fun cachedUserEmail(): String? = prefs.cachedUserEmail

    fun cachedUserName(): String? = prefs.cachedUserName

    fun updateBackendUrl(rawUrl: String): Result<String> {
        return UrlNormalizer.normalize(rawUrl).onSuccess { normalized ->
            prefs.backendUrl = normalized.removeSuffix("/")
            apiClient = null
            activeUrl = null
        }
    }

    private fun api(): StudioApiService {
        val url = prefs.backendUrl
        val existing = apiClient
        if (existing != null && activeUrl == url) return existing
        val created = NetworkClientFactory.create(url) { prefs.getAccessToken() }
        apiClient = created
        activeUrl = url
        return created
    }

    fun observeCachedWorkflows(): Flow<List<WorkflowSummaryDto>> =
        workflowDao.observeAll().map { entities ->
            entities.map { entity ->
                WorkflowSummaryDto(
                    id = entity.id,
                    name = entity.name,
                    description = entity.description,
                    schemaVersion = entity.schemaVersion,
                    isActive = entity.isActive,
                    tags = entity.tagsCsv.split(",").filter { it.isNotBlank() },
                    version = entity.version,
                    nodeCount = entity.nodeCount,
                    edgeCount = entity.edgeCount,
                    updatedAt = entity.updatedAt,
                )
            }
        }

    suspend fun checkHealth(): Result<HealthResponse> = runCatching { api().health() }

    suspend fun login(email: String, password: String): Result<AuthResponse> = runCatching {
        val response = api().login(LoginRequest(email.trim(), password))
        persistAuth(response)
        response
    }

    suspend fun register(displayName: String, email: String, password: String): Result<AuthResponse> =
        runCatching {
            val response = api().register(RegisterRequest(email.trim(), displayName.trim(), password))
            persistAuth(response)
            response
        }

    private fun persistAuth(response: AuthResponse) {
        prefs.setAccessToken(response.accessToken)
        prefs.cachedUserEmail = response.user.email
        prefs.cachedUserName = response.user.displayName
    }

    suspend fun signOut() {
        prefs.clearSession()
        workflowDao.clearAll()
    }

    suspend fun fetchDashboard(): Result<DashboardSummaryDto> = runCatching { api().dashboardSummary() }

    suspend fun refreshWorkflows(): Result<List<WorkflowSummaryDto>> = runCatching {
        val remote = api().listWorkflows()
        workflowDao.clearAll()
        workflowDao.upsertAll(
            remote.map {
                WorkflowEntity(
                    id = it.id,
                    name = it.name,
                    description = it.description,
                    schemaVersion = it.schemaVersion,
                    isActive = it.isActive,
                    tagsCsv = it.tags.joinToString(","),
                    version = it.version,
                    nodeCount = it.nodeCount,
                    edgeCount = it.edgeCount,
                    updatedAt = it.updatedAt,
                )
            }
        )
        remote
    }

    suspend fun createWorkflow(name: String, description: String, doc: WorkflowDocumentV1): Result<Unit> =
        runCatching {
            api().createWorkflow(WorkflowCreateRequest(name = name, description = description, definition = doc))
            refreshWorkflows()
            Unit
        }

    suspend fun setWorkflowActive(id: String, active: Boolean): Result<Unit> = runCatching {
        api().updateWorkflow(id, WorkflowUpdateRequest(isActive = active))
        refreshWorkflows()
        Unit
    }

    suspend fun duplicateWorkflow(id: String): Result<Unit> = runCatching {
        api().duplicateWorkflow(id)
        refreshWorkflows()
        Unit
    }

    suspend fun deleteWorkflow(id: String): Result<Unit> = runCatching {
        val response = api().deleteWorkflow(id)
        if (!response.isSuccessful) error("Delete failed (HTTP ${response.code()})")
        workflowDao.deleteById(id)
        Unit
    }

    suspend fun fetchExecutions(): Result<List<ExecutionSummaryDto>> = runCatching {
        api().listExecutions(limit = 50)
    }

    suspend fun fetchNodeCatalog(): Result<List<NodeCatalogItemDto>> = runCatching { api().listNodes() }

    suspend fun fetchProviders(): Result<List<AIProviderDto>> = runCatching { api().listProviders() }

    suspend fun createProvider(request: AIProviderCreateRequest): Result<AIProviderDto> = runCatching {
        api().createProvider(request)
    }

    suspend fun deleteProvider(id: String): Result<Unit> = runCatching {
        val response = api().deleteProvider(id)
        if (!response.isSuccessful) error("Delete provider failed (HTTP ${response.code()})")
        Unit
    }

    suspend fun testProvider(id: String): Result<ProviderTestDto> = runCatching { api().testProvider(id) }

    suspend fun discoverModels(id: String, readyOnly: Boolean = false): Result<ProviderModelsDto> =
        runCatching { api().discoverModels(id, readyOnly = readyOnly) }

    fun starterTemplates(): List<StarterTemplate> = listOf(
        StarterTemplate(
            id = "tpl_ai_research",
            title = "AI Research Assistant",
            subtitle = "Manual Trigger -> HTTP Request -> Content Extraction -> AI Research Agent -> Summarisation -> Save Report",
            categoryLabel = "AI & Research",
            document = WorkflowDocumentV1(
                name = "AI Research Assistant",
                description = "Starter draft; full node execution arrives in Phases 3–6.",
                nodes = listOf(
                    NodeDefDto("t1", "trigger.manual", "triggers", "Manual Trigger", NodePositionDto(80f, 120f)),
                    NodeDefDto("http1", "api.http_get", "api", "HTTP Request", NodePositionDto(320f, 120f)),
                    NodeDefDto("ext1", "ai.extraction", "ai", "Content Extraction", NodePositionDto(560f, 120f)),
                    NodeDefDto("agent1", "ai.research_agent", "ai", "AI Research Agent", NodePositionDto(800f, 120f)),
                    NodeDefDto("sum1", "ai.summarisation", "ai", "AI Summarisation", NodePositionDto(1040f, 120f)),
                ),
                edges = listOf(
                    EdgeDefDto("e1", "t1", targetNodeId = "http1"),
                    EdgeDefDto("e2", "http1", targetNodeId = "ext1"),
                    EdgeDefDto("e3", "ext1", targetNodeId = "agent1"),
                    EdgeDefDto("e4", "agent1", targetNodeId = "sum1"),
                ),
            ),
        ),
        StarterTemplate(
            id = "tpl_content_gen",
            title = "Automated Content Generator",
            subtitle = "Scheduled Trigger -> Collect Topics -> AI Writing Agent -> Validation -> Save Draft -> Telegram",
            categoryLabel = "Content & Comms",
            document = WorkflowDocumentV1(
                name = "Automated Content Generator",
                description = "Starter draft; scheduler and Telegram connectors arrive in Phase 5.",
                nodes = listOf(
                    NodeDefDto("t1", "trigger.schedule", "triggers", "Scheduled Trigger", NodePositionDto(80f, 120f)),
                    NodeDefDto("w1", "ai.writing_agent", "ai", "AI Writing Agent", NodePositionDto(340f, 120f)),
                    NodeDefDto("tg1", "comm.telegram", "communication", "Telegram Notification", NodePositionDto(600f, 120f)),
                ),
                edges = listOf(
                    EdgeDefDto("e1", "t1", targetNodeId = "w1"),
                    EdgeDefDto("e2", "w1", targetNodeId = "tg1"),
                ),
            ),
        ),
        StarterTemplate(
            id = "tpl_email_assistant",
            title = "AI Email Assistant",
            subtitle = "Webhook -> Extract Content -> AI Classification -> IF/ELSE -> Draft -> Human Approval -> Send Email",
            categoryLabel = "Operations",
            document = WorkflowDocumentV1(
                name = "AI Email Assistant",
                description = "Starter draft; human approval and email nodes arrive in Phases 4–5.",
                nodes = listOf(
                    NodeDefDto("t1", "trigger.webhook", "triggers", "Webhook Trigger", NodePositionDto(80f, 120f)),
                    NodeDefDto("c1", "ai.classification", "ai", "AI Classification", NodePositionDto(320f, 120f)),
                    NodeDefDto("if1", "logic.if", "logic", "IF/ELSE", NodePositionDto(560f, 120f)),
                    NodeDefDto("ap1", "logic.human_approval", "logic", "Human Approval", NodePositionDto(800f, 120f)),
                    NodeDefDto("em1", "comm.email", "communication", "Send Email", NodePositionDto(1040f, 120f)),
                ),
                edges = listOf(
                    EdgeDefDto("e1", "t1", targetNodeId = "c1"),
                    EdgeDefDto("e2", "c1", targetNodeId = "if1"),
                    EdgeDefDto("e3", "if1", sourcePort = "true", targetNodeId = "ap1"),
                    EdgeDefDto("e4", "ap1", sourcePort = "approved", targetNodeId = "em1"),
                ),
            ),
        ),
        StarterTemplate(
            id = "tpl_data_pipeline",
            title = "Data Processing Pipeline",
            subtitle = "Webhook -> JSON Parser -> Data Cleaning -> Data Transformation -> Database Insert",
            categoryLabel = "Data Engineering",
            document = WorkflowDocumentV1(
                name = "Data Processing Pipeline",
                description = "Starter draft; transform runner and DB connectors arrive in Phases 3 & 5.",
                nodes = listOf(
                    NodeDefDto("t1", "trigger.webhook", "triggers", "Webhook Trigger", NodePositionDto(80f, 120f)),
                    NodeDefDto("p1", "data.json_parser", "data", "JSON Parser", NodePositionDto(320f, 120f)),
                    NodeDefDto("tr1", "data.transformer", "data", "Data Transformer", NodePositionDto(560f, 120f)),
                    NodeDefDto("db1", "db.insert", "database", "Database Insert", NodePositionDto(800f, 120f)),
                ),
                edges = listOf(
                    EdgeDefDto("e1", "t1", targetNodeId = "p1"),
                    EdgeDefDto("e2", "p1", targetNodeId = "tr1"),
                    EdgeDefDto("e3", "tr1", targetNodeId = "db1"),
                ),
            ),
        ),
        StarterTemplate(
            id = "tpl_multi_agent",
            title = "Multi-Agent Research",
            subtitle = "Manual -> Research Agent -> Analysis Agent -> Fact-Check -> Report Writer",
            categoryLabel = "Multi-Agent AI",
            document = WorkflowDocumentV1(
                name = "Multi-Agent Research",
                description = "Starter draft; multi-agent orchestration arrives in Phase 6.",
                nodes = listOf(
                    NodeDefDto("t1", "trigger.manual", "triggers", "Manual Trigger", NodePositionDto(80f, 120f)),
                    NodeDefDto("r1", "ai.research_agent", "ai", "Research Agent", NodePositionDto(320f, 120f)),
                    NodeDefDto("m1", "ai.multi_agent", "ai", "Analysis Agent", NodePositionDto(560f, 120f)),
                    NodeDefDto("w1", "ai.writing_agent", "ai", "Report Writing Agent", NodePositionDto(800f, 120f)),
                ),
                edges = listOf(
                    EdgeDefDto("e1", "t1", targetNodeId = "r1"),
                    EdgeDefDto("e2", "r1", targetNodeId = "m1"),
                    EdgeDefDto("e3", "m1", targetNodeId = "w1"),
                ),
            ),
        ),
    )
}
