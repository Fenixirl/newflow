# AI Workflow Studio — Implementation Roadmap

This project is built incrementally across seven verified phases. Each phase must build, pass automated tests, and update `DEVELOPMENT_PROGRESS.md` before moving to the next.

## Phase 1 — Foundation *(Current)*
**Backend**
- [x] Project structure, `pyproject.toml`, `requirements.txt`, `Dockerfile`, `docker-compose.yml` (PostgreSQL 16, Redis 7, FastAPI)
- [x] Env-driven config (`pydantic-settings`), secret redaction logging, Fernet encryption-at-rest, PBKDF2 password hashing, HS256 JWT auth
- [x] SQLAlchemy 2 ORM models + Alembic migration `0001_initial_schema.py` (users, workflows, executions, node logs, credentials, AI providers, AI agents)
- [x] REST API `/api/v1`: health, auth, dashboard summary, workflow CRUD/duplicate/validate/export/import, execution list/detail, modular node catalog (Categories A–H), AI providers (CRUD + connection test + live `/models` discovery), write-only encrypted credentials
- [x] Decoupled workflow graph validator (`schema_version = "1.0"`, cycle & edge checks)
- [x] Pytest suite covering security, validation, auth, workflows, providers (test-only mock HTTP transport), and health

**Android**
- [x] Kotlin + Jetpack Compose + Material 3 project (AGP 8.7.3, Gradle 8.9, Kotlin 2.0.21, Compose BOM 2024.12.01, compileSdk 35)
- [x] Adaptive Material 3 dark/light theme with distinct category accents
- [x] Navigation Compose across Home, My Workflows, AI Studio, Execution History, Templates, Settings, and Auth
- [x] Retrofit/OkHttp client supporting arbitrary remote backend URLs + JWT interceptor
- [x] Android Keystore AES-256-GCM encrypted preferences (no plaintext tokens on disk)
- [x] Room offline cache + AndroidX WorkManager periodic sync worker
- [x] Unit tests for workflow model serialization & backend URL validation

**Verification Gate**: `pytest` passes 100%, `docker compose config` validates, `./gradlew testDebugUnitTest assembleDebug` succeeds.

---

## Phase 2 — Visual Workflow Editor
- Interactive Jetpack Compose `Canvas` editor with grid background, pinch-to-zoom, two-finger pan, minimap/overview
- Node rendering styled by category (A–H), touch-friendly input/output connection handles, Bezier curves
- Multi-select, drag, copy/paste, delete (with confirmation), undo/redo stack
- Searchable Node Library drawer/sheet organized by Categories A–H
- Bottom-sheet node property editor on phones; persistent right-hand inspector panel on tablets
- Save/load/validate workflow JSON v1 synced to backend + Room cache

**Verification Gate**: Editor unit tests (command/undo stack, hit-testing, edge rules) + Compose UI tests + save/load round-trip against live backend.

---

## Phase 3 — Persistent Workflow Execution Engine
- Full DAG scheduler with dependency tracking, sequential + parallel branches
- Expression resolver (`{{nodes.previous_node.output}}`, `{{trigger.payload.*}}`)
- Core Triggers (`manual`), Logic (`if`, `else`, `switch`, `and`, `or`, `not`, comparisons, `filter`, `merge`, `split`, bounded `loop`, `for_each`, `wait`, `delay`, `stop`, `error_handler`, `human_approval`), Data Transformation (all 16 nodes)
- Per-node retry policies, execution timeouts, graceful cancellation
- Persistent execution & node-level input/output logs with automatic secret redaction
- Real-time SSE/WebSocket execution streaming + Android live Execution Monitor with JSON inspector & Cancel button
- Single-node test execution / partial runs

**Verification Gate**: Exhaustive engine unit tests (parallelism, branching, loops, retries, timeouts, cancellation, redaction) + live WS/SSE integration test + persistence across backend restart.

---

## Phase 4 — AI Integration & AI Agent Builder
- Complete FreeLLMAPI integration: streaming, tool calling, structured JSON output, usage endpoint (`GET /v1/usage`), `X-FreeLLM-*` headers, fallback routing (`auto:*`, `fusion`)
- Capability-gated invocation (verify vision/tools/structured/streaming support before calling)
- Additional OpenAI-compatible provider presets (OpenRouter, OpenAI, Groq, Cerebras, Mistral, Gemini-compatible, custom, local)
- All 12 AI nodes (Chat Completion, Agent, Research Agent, Writing Agent, Classification, Summarisation, Translation, Extraction, Vision, Structured Output, Tool Calling, Multi-Agent Collaboration)
- Dedicated AI Agent Builder UI (system prompt, model, memory, explicit tool bindings to connected nodes, step limit, token budget, human approval gate)
- Automatic model fallback on rate limits / transient errors

**Verification Gate**: Live provider test harness + mocked failure/429 failover tests + bounded-loop agent test + token budget enforcement test.

---

## Phase 5 — Automation, APIs, Databases & Communications
- Persistent backend scheduler (APScheduler/Celery Beat backed by PostgreSQL + Redis): one-time, minute, hourly, daily, weekly, monthly, cron, timezone-aware
- Protected webhook triggers (HMAC/bearer verification) + HTTP Event, Database Event, File Upload, App Event triggers
- All 10 API/Web Request nodes (GET/POST/PUT/PATCH/DELETE, Custom, GraphQL, Webhook Response, Auth, Pagination)
- All 8 Database nodes (PostgreSQL, MySQL, SQLite, Supabase, Read/Insert/Update/Delete) using encrypted credentials & parameterized queries
- Reusable integration framework + Category H connectors (Telegram, Gmail, Google Sheets, Google Drive, Discord, Slack, WhatsApp Business API, Email/SMTP, Push Notifications)

**Verification Gate**: Restart-survival test for scheduled jobs, webhook signature test, parameterized SQL injection tests, HTTP retry/timeout tests.

---

## Phase 6 — Advanced Features & Isolated Code Execution
- Separate Docker-isolated JavaScript & Python code execution worker service (strict memory, CPU, wall-clock timeout, read-only rootfs, seccomp, configurable egress)
- Full executable implementations for all 5 starter templates (AI Research Assistant, Automated Content Generator, AI Email Assistant, Data Processing, Multi-Agent Research)
- Workflow JSON import/export UI with schema validator + file sharing/backup
- Optional experimental n8n JSON converter (clearly scoped, never over-claiming full compatibility)
- Advanced execution analytics & token usage breakdown

**Verification Gate**: Sandbox escape/timeout/OOM tests, end-to-end execution test of all 5 templates, import fuzz/validation tests.

---

## Phase 7 — Testing, Hardening & Release
- Full regression across Android unit + Compose UI tests + Backend pytest + Docker integration stack
- API failure, offline cache, backend restart, and secret-leakage audits
- Performance profiling on phone and tablet layouts
- Signed release APK build with R8/ProGuard verification
- Complete production deployment guide (TLS reverse proxy, key rotation, backups)
