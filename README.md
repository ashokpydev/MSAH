# Project foundation

The existing repository label is `MSAH`; it is retained for continuity and is **not** an approved product, application, or organization name. Names, package identifiers, and release identity remain undecided.

This repository contains a non-production foundation based on the draft specifications in [`documentation/source_documents/`](documentation/source_documents/). It includes a Kotlin/Jetpack Compose mobile UI prototype and three Docker-managed backend processes: a FastAPI Core API, a private FastAPI/LangGraph AI service, and a Celery worker. PostgreSQL with pgvector, Redis, and a private local Ollama model runtime are configured for development.

No complete security or fraud business feature is implemented. No hosted model credentials/provider, threat-intelligence feed, external telemetry, or cloud account is configured. Local RAG uses `qwen3:4b` and `all-minilm:latest`; answers require explicitly approved, licensed knowledge sources and otherwise abstain. Model quality and source legality are not established. The Android app ID and displayed app name are placeholders.

## Requirements and architecture

- [Requirements traceability matrix](documentation/engineering/requirements-traceability-matrix.md)
- [High-Level Design](documentation/engineering/high-level-design.md)
- [Low-Level Design](documentation/engineering/low-level-design.md)
- [Architecture decisions and assumptions](documentation/engineering/architecture-decisions.md)
- [Implementation status and validation record](documentation/engineering/implementation-status.md)
- [Permanent development instructions](AGENTS.md)

The PDFs are drafts. Their targets, retention periods, risk thresholds, licensing assumptions, policies, and production architecture are not treated as approvals or measured results.

## Prerequisites

- Docker Desktop with the **Linux container engine** running, and Docker Compose v2.
- For Python dependency maintenance and focused local tests: Python 3.12 and `uv` 0.12.2.
- For Android development: Android CLI or Android Studio, Android SDK platform 37.2 and build-tools 36.0.0, JDK 17, and Gradle 9.6.0. Android tooling is not required to run backend services.

All backend services must be run through Docker; do not launch the API, AI service, or worker directly on the host as a runtime substitute.

## Local backend setup

From the repository root in PowerShell:

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
docker compose config --quiet
docker compose up --build -d
docker compose ps
Invoke-RestMethod http://localhost:8000/health/live
Invoke-RestMethod http://localhost:8000/health/ready
```

The sample values in `.env.example` are fake, local-only placeholders. They are not credentials and must never be reused in a shared or production environment. Only Core API is published to the host; AI, worker, Ollama, PostgreSQL, and Redis are on an internal Compose network. No production TLS or hosted inference integration is configured.

If Windows host port forwarding is unavailable, check Core API health from inside the container:

```powershell
docker compose exec -T core-api python -c "import urllib.request; print(urllib.request.urlopen('http://127.0.0.1:8000/health/live').read().decode())"
```

On the first Compose startup, a one-shot initializer downloads the configured local model artifacts (about 2.5 GB for the default chat model, plus the embedding model). The inference service has no published host port and is attached only to the internal application network. The initializer needs outbound HTTPS for the Ollama model registry; it does not send prompts or application content to a hosted model.

Apply all configured database migrations after the containers are healthy:

```powershell
docker compose run --rm core-api alembic upgrade head
```

Stop containers while preserving the local PostgreSQL volume:

```powershell
docker compose down
```

`docker compose down -v` deletes local database data; use it only when that deletion is intended.

### Service endpoints

| Service | Local access | Purpose |
|---|---|---|
| Core API | `http://localhost:8000` | Public-boundary skeleton, health checks, generated local OpenAPI |
| AI service | Internal only, port 8001 | Token-protected local RAG query and licensed-source ingestion/removal |
| Worker | Internal only | Celery worker; only a diagnostic task is registered |
| Ollama | Internal only, port 11434 | Local `qwen3:4b` response generation and `all-minilm:latest` embeddings |
| PostgreSQL/pgvector | Internal only, port 5432 | Local durable database; migrations through `0004_local_rag` |
| Redis | Internal only, port 6379 | Ephemeral cache/broker; not durable job storage |

Core API routes currently include `/health/live`, `/health/ready`, `/api/v1/status`, `POST /api/v1/messages/analyse`, and `POST /api/v1/urls/analyse`. The analysis routes use local deterministic rules and do not fetch URLs or call AI providers. The authenticated Core `POST /ai/chat` route calls the local RAG service and returns a generated answer, deterministic assessment, and cited source references. It returns `insufficient_evidence` if no approved matching source exists. Internal `POST /internal/v1/knowledge/documents` and `DELETE /internal/v1/knowledge/documents/{source_id}` require both `SERVICE_AUTH_TOKEN` and `KNOWLEDGE_INGEST_TOKEN`; submitted source URLs are citation metadata and are never fetched. No source corpus is preloaded. These interfaces are foundations, not a released API contract.

## Backend tests and dependency management

Tests may run on the host as development checks; this does not change the Docker-only service runtime requirement.

```powershell
uv sync --project backend
uv run --project backend ruff check .
uv run --project backend ruff format --check .
uv run --project backend python -m pytest
```

Regenerate and verify the backend lockfile after an intentional dependency change:

```powershell
uv lock --project backend --python 3.12
uv lock --project backend --check
```

## Android foundation

Open `mobile/android/` in Android Studio or build it with the Android CLI after installing JDK 17 and the configured Android SDK/build-tools. The Compose app includes onboarding, five primary destinations (Home, Protection, Scan, AI assistant, Settings), supporting detail screens, light/dark/system themes, and English/Telugu resources. It displays local device/network facts, supports bounded on-device message preview rules, validates URL format without fetching it, and can receive shared text. It does not access SMS/call history or provide automatic call screening, QR camera scanning, live reputation lookup, or payment protection. The Android app has no configured backend or AI connection and does not retain activity history; unsupported capabilities are explicitly shown as unavailable. The application ID (`org.example.mobile`) and app label remain placeholders; approve both before distribution.

With Gradle 9.6.0 and SDK platform 37.2 installed:

```powershell
Set-Location mobile/android
.\gradlew.bat --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

The latest Windows validation passed all 14 JVM unit tests, APK assembly, and Android lint (warnings, no errors). The APK was installed and the five primary tabs were smoke-checked on a connected V2025 phone; full manual-check and accessibility acceptance remain outstanding. A dashboard capture is in `documentation/screenshots/android-v2025-ui-test.png`.

## Pre-commit and CI

Install the configured local hooks with `pre-commit` available through `uvx`:

```powershell
uvx pre-commit install
uvx pre-commit run --all-files
```

GitHub Actions runs the locked Python lint/format/test checks and Android JVM tests/debug build. These workflows still need successful execution in CI. Dependency, container, secret, and application security reviews remain required before release.

## Limitations and release gates

The delivered foundation has not been security-certified, legally reviewed, load-tested, or deployed. The local Compose stack, migration 0004, 44 backend tests, and a synthetic citation-backed chat flow were verified. This Windows environment cannot reach the published Core API port at `localhost:8000`; container-to-container calls work. Android builds were run with the installed SDK and explicit `ANDROID_HOME`/`ANDROID_SDK_ROOT` values; fresh shells may need those variables set. See the [implementation status](documentation/engineering/implementation-status.md) for current validation and outstanding gaps.

Before any real user data, model, or external provider is introduced, obtain explicit product/security/privacy approval, validate current Android/Play and applicable legal obligations, authorize and license each source, define retention and secret management, and test the relevant threat controls.
