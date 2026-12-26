# AI Workflow Studio

A native Android visual automation platform paired with an independent Python/FastAPI backend, PostgreSQL, Redis, and modular OpenAI-compatible AI provider routing (with **FreeLLMAPI** as the primary gateway).

> **Current Status**: **Phase 1 — Foundation** (see [DEVELOPMENT_PROGRESS.md](DEVELOPMENT_PROGRESS.md) and [docs/ROADMAP.md](docs/ROADMAP.md)).

## Repository Structure

```
.
├── android/               # Native Kotlin + Jetpack Compose + Material 3 Android app
├── backend/               # FastAPI backend, SQLAlchemy/Alembic, decoupled workflow engine
├── docs/                  # Architecture specification & phased roadmap
├── docker-compose.yml     # Local/self-hosted stack (PostgreSQL, Redis, Backend)
├── .env.example           # Environment template (no real secrets)
└── DEVELOPMENT_PROGRESS.md
```

## Quick Start — Backend (Docker Compose)

1. Copy the environment template and generate strong secrets:
   ```bash
   cp .env.example .env
   python3 -c "import secrets; print('JWT_SECRET_KEY=' + secrets.token_urlsafe(48))"
   python3 -c "from cryptography.fernet import Fernet; print('ENCRYPTION_KEY=' + Fernet.generate_key().decode())"
   ```
   Put the generated values into `.env` (never commit `.env`).

2. Start PostgreSQL, Redis, and the FastAPI backend:
   ```bash
   docker compose up --build
   ```
   Migrations run automatically on backend startup.

3. Verify the API:
   - Health check: `http://localhost:8000/health`
   - OpenAPI docs: `http://localhost:8000/docs`

## Quick Start — Backend (Local Python Development)

```bash
cd backend
python3 -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt
export DATABASE_URL=sqlite:///./dev_newflow.db
export JWT_SECRET_KEY=$(python3 -c "import secrets; print(secrets.token_urlsafe(48))")
export ENCRYPTION_KEY=$(python3 -c "from cryptography.fernet import Fernet; print(Fernet.generate_key().decode())")
alembic upgrade head
uvicorn app.main:app --reload --host 0.0.0.0 --port 8000
```

Run backend tests:
```bash
cd backend
pytest -v
```

## Connecting FreeLLMAPI

AI Workflow Studio supports **any** remote or local [FreeLLMAPI](https://github.com/tashfeenahmed/freellmapi) instance as well as other OpenAI-compatible gateways (OpenRouter, OpenAI, Groq, Cerebras, Mistral, Gemini-compatible, custom, local).

1. Run or point to your FreeLLMAPI instance (e.g., `https://your-freellmapi.example.com/v1` or `http://host.docker.internal:3001/v1`).
2. Copy the unified key from FreeLLMAPI's Keys page (starts with `freellmapi-`).
3. In AI Workflow Studio (**AI Studio → Add Provider**), enter the server URL and unified key. The key is encrypted at rest on the backend and never stored in the Android app.
4. Click **Test Connection** and **Refresh Models** to dynamically discover available models from `GET /v1/models`.

> Note: Respect upstream provider quotas, rate limits, and terms of service. AI Workflow Studio never assumes a fixed monthly free token allowance.

## Quick Start — Android App

Requirements: JDK 17+, Android SDK platform 35, Build Tools 35.0.0.

```bash
cd android
./gradlew testDebugUnitTest assembleDebug
```

Debug APK output: `android/app/build/outputs/apk/debug/app-debug.apk`.

### Pointing Android to Your Backend
- Android Emulator → host machine: `http://10.0.2.2:8000` (allowed in **debug** builds only).
- Physical device / production: use your HTTPS server URL (e.g., `https://automation.example.com`). Release builds enforce HTTPS via `network_security_config.xml`.

## Documentation
- [Architecture](docs/ARCHITECTURE.md)
- [Roadmap](docs/ROADMAP.md)
- [Development Progress](DEVELOPMENT_PROGRESS.md)
