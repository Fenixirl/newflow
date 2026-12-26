"""Modular node catalog covering Categories A–H with honest implementation status."""
from app.schemas.node_catalog import NodeCatalogItem
from app.schemas.workflow import NodeCategory


def _item(
    node_type: str,
    name: str,
    category: NodeCategory,
    description: str,
    target_phase: int,
    inputs: list[str] | None = None,
    outputs: list[str] | None = None,
) -> NodeCatalogItem:
    return NodeCatalogItem(
        type=node_type,
        name=name,
        category=category,
        description=description,
        inputs=inputs if inputs is not None else ["main"],
        outputs=outputs if outputs is not None else ["main"],
        implementation_status="planned",
        target_phase=target_phase,
    )


NODE_CATALOG: list[NodeCatalogItem] = [
    # Category A: Triggers
    _item("trigger.manual", "Manual Trigger", "triggers", "Start workflow manually with optional JSON payload.", 3, inputs=[]),
    _item("trigger.schedule", "Scheduled Trigger", "triggers", "Run on interval, calendar, or cron schedule with timezone.", 5, inputs=[]),
    _item("trigger.webhook", "Webhook Trigger", "triggers", "Start workflow from an authenticated HTTP webhook.", 5, inputs=[]),
    _item("trigger.http_event", "HTTP Event Trigger", "triggers", "Trigger from inbound HTTP event payloads.", 5, inputs=[]),
    _item("trigger.database_event", "Database Event Trigger", "triggers", "Trigger on database row changes/polling.", 5, inputs=[]),
    _item("trigger.file_upload", "File Upload Trigger", "triggers", "Trigger when a file is uploaded to the backend.", 5, inputs=[]),
    _item("trigger.app_event", "App Event Trigger", "triggers", "Trigger from Android or internal studio events.", 5, inputs=[]),
    # Category B: AI Nodes
    _item("ai.chat_completion", "AI Chat Completion", "ai", "Send prompt/messages to FreeLLMAPI or any OpenAI-compatible provider.", 4),
    _item("ai.agent", "AI Agent", "ai", "Bounded autonomous agent able to invoke explicitly connected tools.", 4),
    _item("ai.research_agent", "AI Research Agent", "ai", "Multi-step research agent with web/HTTP/DB tools.", 4),
    _item("ai.writing_agent", "AI Writing Agent", "ai", "Drafting and editing agent with configurable style instructions.", 4),
    _item("ai.classification", "AI Classification", "ai", "Classify inputs into configured labels.", 4),
    _item("ai.summarisation", "AI Summarisation", "ai", "Condense long text into structured summaries.", 4),
    _item("ai.translation", "AI Translation", "ai", "Translate text between languages.", 4),
    _item("ai.extraction", "AI Extraction", "ai", "Extract structured entities and fields from raw text.", 4),
    _item("ai.vision", "AI Vision", "ai", "Analyze images using capability-verified vision models.", 4),
    _item("ai.structured_output", "AI Structured Output", "ai", "Generate schema-validated JSON output.", 4),
    _item("ai.tool_calling", "AI Tool Calling", "ai", "Run tool-enabled model turns when provider supports tools.", 4),
    _item("ai.multi_agent", "Multi-Agent Collaboration", "ai", "Coordinate research, analysis, and review agents across explicit edges.", 6),
    # Category C: Logic Nodes
    _item("logic.if", "IF", "logic", "Route execution based on a boolean condition.", 3, outputs=["true", "false"]),
    _item("logic.else", "ELSE", "logic", "Fallback branch paired with conditional nodes.", 3),
    _item("logic.switch", "Switch", "logic", "Route items across multiple named cases.", 3, outputs=["case_1", "case_2", "default"]),
    _item("logic.and", "AND", "logic", "Logical conjunction over boolean expressions.", 3),
    _item("logic.or", "OR", "logic", "Logical disjunction over boolean expressions.", 3),
    _item("logic.not", "NOT", "logic", "Logical negation of a condition.", 3),
    _item("logic.compare", "Comparisons", "logic", "Compare numbers, strings, dates, or JSON fields.", 3),
    _item("logic.filter", "Filters", "logic", "Filter items matching predicate rules.", 3),
    _item("logic.merge", "Merge", "logic", "Combine outputs from multiple upstream branches.", 3, inputs=["input_1", "input_2"]),
    _item("logic.split", "Split", "logic", "Split payloads or arrays into multiple branches.", 3, outputs=["branch_1", "branch_2"]),
    _item("logic.loop", "Loop", "logic", "Bounded iterative loop with max-iteration guard.", 3),
    _item("logic.for_each", "For Each", "logic", "Iterate sequentially or concurrently over array items.", 3),
    _item("logic.wait", "Wait", "logic", "Pause execution until duration or resume signal.", 3),
    _item("logic.delay", "Delay", "logic", "Sleep for a bounded duration before continuing.", 3),
    _item("logic.stop", "Stop Workflow", "logic", "Terminate execution cleanly with optional status message.", 3, outputs=[]),
    _item("logic.error_handler", "Error Handler", "logic", "Catch upstream failures and execute fallback steps.", 3),
    _item("logic.human_approval", "Human Approval", "logic", "Pause workflow until approved or rejected by user.", 4, outputs=["approved", "rejected"]),
    # Category D: Data Transformation
    _item("data.json_parser", "JSON Parser", "data", "Parse JSON strings into structured objects.", 3),
    _item("data.json_formatter", "JSON Formatter", "data", "Format structured objects into JSON strings.", 3),
    _item("data.mapper", "Data Mapper", "data", "Map fields using expression templates.", 3),
    _item("data.transformer", "Data Transformer", "data", "Transform JSON documents into target shapes.", 3),
    _item("data.text_formatter", "Text Formatter", "data", "Compose text templates with node expressions.", 3),
    _item("data.string_ops", "String Operations", "data", "Split, trim, replace, slice, and change casing.", 3),
    _item("data.array_ops", "Array Operations", "data", "Sort, slice, flatten, pluck, and reduce arrays.", 3),
    _item("data.object_ops", "Object Operations", "data", "Pick, omit, merge, and inspect object keys.", 3),
    _item("data.csv_parser", "CSV Parser", "data", "Parse CSV content into JSON row arrays.", 3),
    _item("data.xml_parser", "XML Parser", "data", "Parse XML documents safely into JSON objects.", 3),
    _item("data.date_formatter", "Date Formatter", "data", "Parse, shift, and format timestamps with timezones.", 3),
    _item("data.number_formatter", "Number Formatter", "data", "Round, parse, and format numeric values.", 3),
    _item("data.regex_extractor", "Regex Extractor", "data", "Extract capture groups with timeout-safe patterns.", 3),
    _item("data.filter", "Data Filter", "data", "Filter JSON arrays using field predicates.", 3),
    _item("data.aggregator", "Data Aggregator", "data", "Group, sum, count, min, max, and average arrays.", 3),
    _item("data.deduplicate", "Data Deduplication", "data", "Remove duplicate items by key or value hash.", 3),
    # Category E: API & Web Requests
    _item("api.http_get", "HTTP GET", "api", "Perform authenticated HTTP GET request.", 5),
    _item("api.http_post", "HTTP POST", "api", "Perform authenticated HTTP POST request.", 5),
    _item("api.http_put", "HTTP PUT", "api", "Perform authenticated HTTP PUT request.", 5),
    _item("api.http_patch", "HTTP PATCH", "api", "Perform authenticated HTTP PATCH request.", 5),
    _item("api.http_delete", "HTTP DELETE", "api", "Perform authenticated HTTP DELETE request.", 5),
    _item("api.custom_request", "Custom API Request", "api", "Generic HTTP client with headers, params, auth, retries.", 5),
    _item("api.graphql", "GraphQL Request", "api", "Execute parameterized GraphQL queries and mutations.", 5),
    _item("api.webhook_response", "Webhook Response", "api", "Return structured response payload to webhook caller.", 5, outputs=[]),
    _item("api.auth", "API Authentication", "api", "Attach bearer, API key, basic, or OAuth2 auth headers.", 5),
    _item("api.pagination", "Pagination Handler", "api", "Iterate cursor, page, or link-header paginated APIs.", 5),
    # Category F: Isolated Code Execution
    _item("code.javascript", "JavaScript Code", "code", "Run JS in an isolated worker container with resource limits.", 6),
    _item("code.python", "Python Code", "code", "Run Python in an isolated worker container with resource limits.", 6),
    # Category G: Database
    _item("db.postgresql", "PostgreSQL", "database", "Execute parameterized PostgreSQL operations.", 5),
    _item("db.mysql", "MySQL", "database", "Execute parameterized MySQL operations.", 5),
    _item("db.sqlite", "SQLite", "database", "Execute parameterized SQLite operations.", 5),
    _item("db.supabase", "Supabase", "database", "Connect to Supabase REST/PostgreSQL APIs.", 5),
    _item("db.read", "Database Read", "database", "Run parameterized SELECT queries.", 5),
    _item("db.insert", "Database Insert", "database", "Insert validated rows into a target table.", 5),
    _item("db.update", "Database Update", "database", "Update matching rows with parameterized filters.", 5),
    _item("db.delete", "Database Delete", "database", "Delete matching rows (confirmation recommended).", 5),
    # Category H: Communication Integrations
    _item("comm.telegram", "Telegram", "communication", "Send messages via official Telegram Bot API.", 5),
    _item("comm.gmail", "Gmail", "communication", "Read/send mail via official Gmail API.", 5),
    _item("comm.google_sheets", "Google Sheets", "communication", "Read/append/update rows via Google Sheets API.", 5),
    _item("comm.google_drive", "Google Drive", "communication", "Read/write files via official Google Drive API.", 5),
    _item("comm.discord", "Discord", "communication", "Send bot/webhook messages via Discord API.", 5),
    _item("comm.slack", "Slack", "communication", "Post messages via official Slack Web API.", 5),
    _item("comm.whatsapp", "WhatsApp Business API", "communication", "Send templates/messages via WhatsApp Cloud API.", 5),
    _item("comm.email", "Email (SMTP)", "communication", "Send emails using encrypted SMTP credentials.", 5),
    _item("comm.push", "Push Notifications", "communication", "Deliver push notifications to Android clients.", 5),
]


def list_nodes(category: NodeCategory | None = None, query: str | None = None) -> list[NodeCatalogItem]:
    items = NODE_CATALOG
    if category:
        items = [n for n in items if n.category == category]
    if query:
        q = query.strip().lower()
        items = [
            n
            for n in items
            if q in n.name.lower() or q in n.type.lower() or q in n.description.lower()
        ]
    return items
