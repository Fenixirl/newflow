# AI Workflow Studio — Architecture

## 1. System Overview

AI Workflow Studio is a decoupled, mobile-first visual automation platform composed of:

1. **Native Android Client (`android/`)** — Kotlin, Jetpack Compose, Material 3, Navigation Compose, Coroutines, Retrofit/OkHttp, Room local cache, and AndroidX WorkManager for device-side cache refresh and lightweight background sync.
2. **Independent Automation Backend (`backend/`)** — Python 3.12, FastAPI, SQLAlchemy 2, Alembic, PostgreSQL 16, Redis 7, and a modular workflow engine decoupled from HTTP transport and Android UI.
3. **AI Provider Layer (`backend/app/services/ai_providers/`)** — Provider-agnostic OpenAI-compatible gateway with **FreeLLMAPI** as the primary integration, supporting remote server URLs, dynamic model discovery (`/v1/models`), capability metadata checks, fallback profiles (`auto`, `auto:fast`, `auto:smart`, `auto:<profile>`), and additional compatible providers (OpenRouter, OpenAI, Groq, Cerebras, Mistral, Gemini-compatible, custom, local).
4. **Isolated Code Execution Workers (Phase 6)** — Dedicated containerised/sandboxed worker service for JavaScript and Python nodes with CPU, memory, timeout, filesystem, and network isolation. Arbitrary user code **never** executes in the FastAPI process.

```mermaid
flowchart LR
    Android["Android App\n(Compose + Room + WorkManager)"] -->|HTTPS REST + JWT| API["FastAPI Backend\n(/api/v1)"]
    Android -.->|SSE / WebSocket\nPhase 3| API
    API --> PG["PostgreSQL 16\n(Workflows, Executions,\nEncrypted Credentials)"]
    API --> Redis["Redis 7\n(Queues, Cache, Events)"]
    API --> Engine["Decoupled Workflow Engine\n(Validator + DAG Runner)"]
    Engine --> AI["OpenAI-Compatible Gateway\n(FreeLLMAPI, OpenRouter, etc.)"]
    Engine --> Ext["External APIs / DBs /\nComms Integrations"]
    Engine -.->|Phase 6| Sandbox["Isolated Code Worker\n(JS / Python Containers)"]
```

## 2. Key Architectural Decisions

- **Backend Independence**: All scheduling, triggers, webhooks, AI calls, database queries, and workflow executions live on the backend. Workflows continue running when the Android app is closed or the device is offline.
- **Zero Secrets on Device**: Provider API keys, database passwords, and webhook signing secrets are **never** hardcoded or stored in the Android APK. They are submitted write-only to the backend, encrypted at rest with Fernet (AES-128-CBC + HMAC-SHA256) using `ENCRYPTION_KEY`, and returned solely as masked previews (e.g., `****1a2b`).
- **Authenticated Android-to-Backend Communication**: Users register/sign in via `/api/v1/auth/*` (PBKDF2-HMAC-SHA256 password hashing with per-user random salt, HS256 JWT bearer tokens). All non-public endpoints require a valid bearer token scoped to the owning user.
- **No Hardcoded Models or Fake Responses**: Model catalogs are fetched dynamically from each configured provider's `/models` endpoint (with FreeLLMAPI capability query parameters when supported). All dashboard metrics and histories are computed strictly from persisted database rows.
- **Adaptive Android UI**: Phones (< 840dp) use a compact bottom `NavigationBar`; tablets (>= 840dp) use a persistent `NavigationRail` and reserve space for split canvas/inspector panels in Phase 2.
- **Clean Layer Boundaries**:
  - `backend/app/engine/`: Pure Python graph validation and execution logic independent of FastAPI or Android.
  - `backend/app/services/ai_providers/`: Modular provider adapters conforming to a shared abstract base class.
  - `backend/app/services/node_registry.py`: Declarative catalog for Categories A–H (Triggers, AI, Logic, Data Transformation, API/Web, Code Execution, Database, Communication) with explicit implementation status flags.
  - `android/.../core/data/StudioRepository.kt`: Single source of truth synchronizing Retrofit remote calls with Room offline cache.

## 3. Versioned Workflow Document Schema (`schema_version = "1.0"`)

Every workflow is stored as structured JSON validated by `backend/app/engine/validator.py` before save/import or execution:

```json
{
  "schema_version": "1.0",
  "name": "Example Research Flow",
  "description": "Fetch a page, summarize via FreeLLMAPI, return JSON",
  "nodes": [
    {
      "id": "trigger_1",
      "type": "trigger.manual",
      "category": "triggers",
      "label": "Manual Trigger",
      "position": { "x": 120.0, "y": 160.0 },
      "config": {}
    },
    {
      "id": "http_1",
      "type": "api.http_get",
      "category": "api",
      "label": "Fetch Source",
      "position": { "x": 420.0, "y": 160.0 },
      "config": { "url": "{{trigger.payload.url}}" }
    }
  ],
  "edges": [
    {
      "id": "edge_1",
      "source_node_id": "trigger_1",
      "source_port": "main",
      "target_node_id": "http_1",
      "target_port": "main",
      "condition": null
    }
  ],
  "settings": {
    "timeout_seconds": 300,
    "max_retries": 2,
    "error_policy": "stop"
  }
}
```

### Internal Data Interchange & Expressions

- JSON is the universal internal interchange format between nodes.
- Expressions reference prior node outputs and trigger payloads via double-brace syntax, e.g. `{{nodes.previous_node.output}}` or `{{trigger.payload.email}}`.
- Graph validation rejects: unsupported `schema_version`, duplicate node/edge IDs, dangling edge references, self-loops, and cycles (unless explicitly inside a bounded loop construct introduced in Phase 3).

## 4. FreeLLMAPI Integration Design

Grounded in [tashfeenahmed/freellmapi](https://github.com/tashfeenahmed/freellmapi):

- Configurable **remote base URL** (e.g. `https://llm.example.com/v1` or `http://10.0.2.2:3001/v1` in emulator dev; `/v1` normalized cleanly without duplicating `/v1/v1`).
- Unified API key sent via `Authorization: Bearer <key>` (never logged or returned in plaintext).
- Model discovery calls `GET {base_url}/models` (optionally passing `?execution_status=ready`, `?supports_tools=true`, `?supports_vision=true`, `?min_context=<n>` for FreeLLMAPI gateways).
- Inference supports `model` values including explicit IDs as well as FreeLLMAPI routing strategies (`auto`, `auto:fast`, `auto:smart`, `auto:<profile>`, `fusion`).
- Supports optional FreeLLMAPI headers (`X-FreeLLM-Cache`, `X-FreeLLM-Compress`, `X-FreeLLM-Task-Type`).
- Upstream provider quotas, rate limits, and terms of service are respected; no fixed monthly token allowance is promised or assumed.
- Capability flags (streaming, tool calling, vision, structured output) are checked per model before invoking those features in Phase 4.

## 5. Security Architecture

| Layer | Control |
| --- | --- |
| Credentials at rest | Fernet authenticated encryption using env-provided `ENCRYPTION_KEY`; plaintext never serialized in responses |
| Passwords | PBKDF2-HMAC-SHA256 (310,000 iterations) with per-user random 16-byte salt |
| API Auth | HS256 JWT bearer tokens; ownership check on every user resource query |
| Secret redaction | Central log filter + recursive dict sanitizer redacts keys matching `api_key`, `password`, `secret`, `token`, `authorization`, `dsn` |
| Network transport | HTTPS enforced in release Android `network_security_config.xml`; debug-only cleartext override for dev testing |
| Device storage | Auth token encrypted via Android Keystore (AES-256-GCM) before storage in SharedPreferences |
| Imports | Strict Pydantic + DAG validation before storing or executing imported JSON workflows |
| Code execution (Phase 6) | Separate isolated container worker with CPU/memory/time/filesystem/network limits |
| Destructive actions | Confirmation dialogs in Android UI before deleting workflows or disconnecting providers |
