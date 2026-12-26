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
import com.aiworkflowstudio.core.model.ValidationResultDto
import com.aiworkflowstudio.core.model.WorkflowCreateRequest
import com.aiworkflowstudio.core.model.WorkflowDetailDto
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

    suspend fun getWorkflowDetail(id: String): Result<WorkflowDetailDto> = runCatching {
        api().getWorkflow(id)
    }

    suspend fun updateWorkflowDefinition(
        id: String,
        name: String,
        description: String,
        doc: WorkflowDocumentV1,
    ): Result<WorkflowDetailDto> = runCatching {
        val updated = api().updateWorkflow(
            id,
            WorkflowUpdateRequest(
                name = name.trim(),
                description = description.trim(),
                definition = doc,
            ),
        )
        workflowDao.upsertAll(listOf(updated.toEntity()))
        updated
    }

    suspend fun validateWorkflow(doc: WorkflowDocumentV1): Result<ValidationResultDto> = runCatching {
        api().validateWorkflow(doc)
    }

    suspend fun exportWorkflow(id: String): Result<WorkflowDocumentV1> = runCatching {
        api().exportWorkflow(id)
    }

    suspend fun importWorkflow(doc: WorkflowDocumentV1): Result<WorkflowDetailDto> = runCatching {
        val created = api().importWorkflow(doc)
        workflowDao.upsertAll(listOf(created.toEntity()))
        created
    }

    private fun WorkflowDetailDto.toEntity(): WorkflowEntity = WorkflowEntity(
        id = id,
        name = name,
        description = description,
        schemaVersion = schemaVersion,
        isActive = isActive,
        tagsCsv = tags.joinToString(","),
        version = version,
        nodeCount = nodeCount,
        edgeCount = edgeCount,
        updatedAt = updatedAt,
    )

    suspend fun fetchNodeCatalog(): Result<List<NodeCatalogItemDto>> = runCatching { api().listNodes() }

    /**
     * Offline schema fallback mirroring backend Categories A–H (`backend/app/services/node_registry.py`).
     * Used ONLY when the backend catalog request fails; every entry keeps implementationStatus="planned"
     * and never claims local execution support.
     */
    fun fallbackNodeCatalog(): List<NodeCatalogItemDto> {
        fun item(
            type: String,
            name: String,
            category: String,
            description: String,
            targetPhase: Int,
            inputs: List<String> = listOf("main"),
            outputs: List<String> = listOf("main"),
        ) = NodeCatalogItemDto(
            type = type,
            name = name,
            category = category,
            description = description,
            inputs = inputs,
            outputs = outputs,
            implementationStatus = "planned",
            targetPhase = targetPhase,
        )

        return listOf(
            // Category A: Triggers
            item("trigger.manual", "Manual Trigger", "triggers", "Start workflow manually with optional JSON payload.", 3, inputs = emptyList()),
            item("trigger.schedule", "Scheduled Trigger", "triggers", "Run on interval, calendar, or cron schedule with timezone.", 5, inputs = emptyList()),
            item("trigger.webhook", "Webhook Trigger", "triggers", "Start workflow from an authenticated HTTP webhook.", 5, inputs = emptyList()),
            item("trigger.http_event", "HTTP Event Trigger", "triggers", "Trigger from inbound HTTP event payloads.", 5, inputs = emptyList()),
            item("trigger.database_event", "Database Event Trigger", "triggers", "Trigger on database row changes/polling.", 5, inputs = emptyList()),
            item("trigger.file_upload", "File Upload Trigger", "triggers", "Trigger when a file is uploaded to the backend.", 5, inputs = emptyList()),
            item("trigger.app_event", "App Event Trigger", "triggers", "Trigger from Android or internal studio events.", 5, inputs = emptyList()),
            // Category B: AI Nodes
            item("ai.chat_completion", "AI Chat Completion", "ai", "Send prompt/messages to FreeLLMAPI or any OpenAI-compatible provider.", 4),
            item("ai.agent", "AI Agent", "ai", "Bounded autonomous agent able to invoke explicitly connected tools.", 4),
            item("ai.research_agent", "AI Research Agent", "ai", "Multi-step research agent with web/HTTP/DB tools.", 4),
            item("ai.writing_agent", "AI Writing Agent", "ai", "Drafting and editing agent with configurable style instructions.", 4),
            item("ai.classification", "AI Classification", "ai", "Classify inputs into configured labels.", 4),
            item("ai.summarisation", "AI Summarisation", "ai", "Condense long text into structured summaries.", 4),
            item("ai.translation", "AI Translation", "ai", "Translate text between languages.", 4),
            item("ai.extraction", "AI Extraction", "ai", "Extract structured entities and fields from raw text.", 4),
            item("ai.vision", "AI Vision", "ai", "Analyze images using capability-verified vision models.", 4),
            item("ai.structured_output", "AI Structured Output", "ai", "Generate schema-validated JSON output.", 4),
            item("ai.tool_calling", "AI Tool Calling", "ai", "Run tool-enabled model turns when provider supports tools.", 4),
            item("ai.multi_agent", "Multi-Agent Collaboration", "ai", "Coordinate research, analysis, and review agents across explicit edges.", 6),
            // Category C: Logic Nodes
            item("logic.if", "IF", "logic", "Route execution based on a boolean condition.", 3, outputs = listOf("true", "false")),
            item("logic.else", "ELSE", "logic", "Fallback branch paired with conditional nodes.", 3),
            item("logic.switch", "Switch", "logic", "Route items across multiple named cases.", 3, outputs = listOf("case_1", "case_2", "default")),
            item("logic.and", "AND", "logic", "Logical conjunction over boolean expressions.", 3),
            item("logic.or", "OR", "logic", "Logical disjunction over boolean expressions.", 3),
            item("logic.not", "NOT", "logic", "Logical negation of a condition.", 3),
            item("logic.compare", "Comparisons", "logic", "Compare numbers, strings, dates, or JSON fields.", 3),
            item("logic.filter", "Filters", "logic", "Filter items matching predicate rules.", 3),
            item("logic.merge", "Merge", "logic", "Combine outputs from multiple upstream branches.", 3, inputs = listOf("input_1", "input_2")),
            item("logic.split", "Split", "logic", "Split payloads or arrays into multiple branches.", 3, outputs = listOf("branch_1", "branch_2")),
            item("logic.loop", "Loop", "logic", "Bounded iterative loop with max-iteration guard.", 3),
            item("logic.for_each", "For Each", "logic", "Iterate sequentially or concurrently over array items.", 3),
            item("logic.wait", "Wait", "logic", "Pause execution until duration or resume signal.", 3),
            item("logic.delay", "Delay", "logic", "Sleep for a bounded duration before continuing.", 3),
            item("logic.stop", "Stop Workflow", "logic", "Terminate execution cleanly with optional status message.", 3, outputs = emptyList()),
            item("logic.error_handler", "Error Handler", "logic", "Catch upstream failures and execute fallback steps.", 3),
            item("logic.human_approval", "Human Approval", "logic", "Pause workflow until approved or rejected by user.", 4, outputs = listOf("approved", "rejected")),
            // Category D: Data Transformation
            item("data.json_parser", "JSON Parser", "data", "Parse JSON strings into structured objects.", 3),
            item("data.json_formatter", "JSON Formatter", "data", "Format structured objects into JSON strings.", 3),
            item("data.mapper", "Data Mapper", "data", "Map fields using expression templates.", 3),
            item("data.transformer", "Data Transformer", "data", "Transform JSON documents into target shapes.", 3),
            item("data.text_formatter", "Text Formatter", "data", "Compose text templates with node expressions.", 3),
            item("data.string_ops", "String Operations", "data", "Split, trim, replace, slice, and change casing.", 3),
            item("data.array_ops", "Array Operations", "data", "Sort, slice, flatten, pluck, and reduce arrays.", 3),
            item("data.object_ops", "Object Operations", "data", "Pick, omit, merge, and inspect object keys.", 3),
            item("data.csv_parser", "CSV Parser", "data", "Parse CSV content into JSON row arrays.", 3),
            item("data.xml_parser", "XML Parser", "data", "Parse XML documents safely into JSON objects.", 3),
            item("data.date_formatter", "Date Formatter", "data", "Parse, shift, and format timestamps with timezones.", 3),
            item("data.number_formatter", "Number Formatter", "data", "Round, parse, and format numeric values.", 3),
            item("data.regex_extractor", "Regex Extractor", "data", "Extract capture groups with timeout-safe patterns.", 3),
            item("data.filter", "Data Filter", "data", "Filter JSON arrays using field predicates.", 3),
            item("data.aggregator", "Data Aggregator", "data", "Group, sum, count, min, max, and average arrays.", 3),
            item("data.deduplicate", "Data Deduplication", "data", "Remove duplicate items by key or value hash.", 3),
            // Category E: API & Web Requests
            item("api.http_get", "HTTP GET", "api", "Perform authenticated HTTP GET request.", 5),
            item("api.http_post", "HTTP POST", "api", "Perform authenticated HTTP POST request.", 5),
            item("api.http_put", "HTTP PUT", "api", "Perform authenticated HTTP PUT request.", 5),
            item("api.http_patch", "HTTP PATCH", "api", "Perform authenticated HTTP PATCH request.", 5),
            item("api.http_delete", "HTTP DELETE", "api", "Perform authenticated HTTP DELETE request.", 5),
            item("api.custom_request", "Custom API Request", "api", "Generic HTTP client with headers, params, auth, retries.", 5),
            item("api.graphql", "GraphQL Request", "api", "Execute parameterized GraphQL queries and mutations.", 5),
            item("api.webhook_response", "Webhook Response", "api", "Return structured response payload to webhook caller.", 5, outputs = emptyList()),
            item("api.auth", "API Authentication", "api", "Attach bearer, API key, basic, or OAuth2 auth headers.", 5),
            item("api.pagination", "Pagination Handler", "api", "Iterate cursor, page, or link-header paginated APIs.", 5),
            // Category F: Isolated Code Execution
            item("code.javascript", "JavaScript Code", "code", "Run JS in an isolated worker container with resource limits.", 6),
            item("code.python", "Python Code", "code", "Run Python in an isolated worker container with resource limits.", 6),
            // Category G: Database
            item("db.postgresql", "PostgreSQL", "database", "Execute parameterized PostgreSQL operations.", 5),
            item("db.mysql", "MySQL", "database", "Execute parameterized MySQL operations.", 5),
            item("db.sqlite", "SQLite", "database", "Execute parameterized SQLite operations.", 5),
            item("db.supabase", "Supabase", "database", "Connect to Supabase REST/PostgreSQL APIs.", 5),
            item("db.read", "Database Read", "database", "Run parameterized SELECT queries.", 5),
            item("db.insert", "Database Insert", "database", "Insert validated rows into a target table.", 5),
            item("db.update", "Database Update", "database", "Update matching rows with parameterized filters.", 5),
            item("db.delete", "Database Delete", "database", "Delete matching rows (confirmation recommended).", 5),
            // Category H: Communication Integrations
            item("comm.telegram", "Telegram", "communication", "Send messages via official Telegram Bot API.", 5),
            item("comm.gmail", "Gmail", "communication", "Read/send mail via official Gmail API.", 5),
            item("comm.google_sheets", "Google Sheets", "communication", "Read/append/update rows via Google Sheets API.", 5),
            item("comm.google_drive", "Google Drive", "communication", "Read/write files via official Google Drive API.", 5),
            item("comm.discord", "Discord", "communication", "Send bot/webhook messages via Discord API.", 5),
            item("comm.slack", "Slack", "communication", "Post messages via official Slack Web API.", 5),
            item("comm.whatsapp", "WhatsApp Business API", "communication", "Send templates/messages via WhatsApp Cloud API.", 5),
            item("comm.email", "Email (SMTP)", "communication", "Send emails using encrypted SMTP credentials.", 5),
            item("comm.push", "Push Notifications", "communication", "Deliver push notifications to Android clients.", 5),
        )
    }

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
