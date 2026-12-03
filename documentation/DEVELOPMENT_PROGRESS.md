# Development progress

**Last updated:** 2026-12-03
**Current phase:** Android Compose UI foundation and local RAG foundations

## PostgreSQL local configuration

The local `.env` and `.env.example` now define `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_HOST`, `POSTGRES_PORT`, and `DATABASE_URL`. Compose uses these variables for PostgreSQL initialization and the Core API database URL. The values are development-only placeholders and must be replaced outside development.

## Status

| Item | Status | Verification |
|---|---|---|
| Docker/backend foundation | TESTED | Docker images and Compose services are available locally; previous services were healthy |
| Core API health foundation | TESTED | Backend tests pass |
| Deterministic message analysis | TESTED | English/Telugu and secret redaction cases pass |
| SSRF-safe URL analysis | TESTED | Private, loopback, reserved, malformed, and unknown-reputation cases |
| Identity/auth/consent | NOT STARTED | Requires database models, migrations, and credential policy |
| Reputation store/signed cache | NOT STARTED | Licensed evidence and signing key required |
| Android call protection | NOT STARTED | Android SDK/approval and physical device testing required |
| Local AI/RAG integration | TESTED | Ollama local chat/embeddings, authenticated source intake/removal, PostgreSQL hybrid retrieval, citations, and abstention passed a synthetic end-to-end check; no approved corpus is preloaded |
| Core authentication | TESTED | Registration, verification, login challenge, refresh rotation, logout and deletion-foundation tests pass |
| Consent/device/incidents/dashboard | TESTED | Owner-scoped in-memory store tests pass; PostgreSQL migration added |
| QR/UPI preview | TESTED | Detected payload and invalid-format cases pass |
| Investigation API | TESTED | Idempotency and owner isolation tests pass |
| AI prompt guardrails | TESTED | Credential masking and prompt-injection evidence tests pass |
| PostgreSQL RLS/retention migration | IMPLEMENTED | Migration 0003 adds owner RLS, deletion tombstones and retention policies |
| Family/subscription/app/device/network APIs | TESTED | In-memory consent, entitlement and posture foundations |
| Android permission/share foundations | IMPLEMENTED | Camera/notification permission center and text Share Intent; call/SMS/VPN/APK remain gated |
| Android UI foundation | TESTED | Onboarding, five tabs, localized settings/theme, manual check, feature availability, and device/network posture implemented; JVM tests, APK build, lint, cold launch, and five-tab smoke checks passed on V2025. Screenshot: `documentation/screenshots/android-v2025-ui-test.png`; full manual-check/accessibility acceptance remains open. |
| Live provider enablement | BLOCKED | Feature flags require credentials and are disabled by default |
| Docker image build | TESTED | Core API, AI service and worker images built successfully |
| PostgreSQL runtime and migrations | TESTED | Migrations 0001–0004 passed; vector schema, synthetic source insert/retrieval/delete, and empty-corpus abstention verified |
| Redis and worker runtime | TESTED | Redis and all Compose application containers reported healthy |
| Local embedding dimension | TESTED | Installed `all-minilm:latest` returned 384 dimensions, matching migration 0004 |
| Local chat model | TESTED | Compose downloaded and ran Ollama `qwen3:4b`; authenticated `/ai/chat` produced an answer with a validated source citation |
| RAG migration 0004 and end-to-end response | TESTED | Citation-backed response verified; protected source deletion removed the synthetic source and the subsequent empty-corpus request abstained |

## Implemented in this milestone

- Added deterministic, credential-free message analysis for English and Telugu.
- Added secret, OTP, PIN, password, card, and UPI redaction patterns.
- Added URL parsing and SSRF/private-network validation without performing network fetches.
- Added `POST /api/v1/messages/analyse` and `POST /api/v1/urls/analyse`.
- Added local Ollama chat and embedding configuration, authenticated licensed-source intake/removal, PostgreSQL hybrid retrieval, citation validation, and an insufficient-evidence response.
- Added focused tests for suspicious messages, secret inputs, private URL targets, and unknown URL reputation.
- Added external-access register and credential variable templates.

## Test execution

Commands:

- `ruff format src tests`
- `ruff check src tests`
- Containerized `uv run --locked --group dev python -m pytest` using Python 3.12.16

Results:

- 44 backend tests passed.
- Ruff lint and format checks passed.
- Compose build/start passed; PostgreSQL reports migration `0004_local_rag`.
- An authenticated Core `/ai/chat` smoke test returned a Qwen3 answer with a citation; input OTP was redacted.
- After removing the temporary synthetic source, the next query returned `insufficient_evidence`.

## External credentials

- No hosted-provider credential is configured. Local Ollama model artifacts are downloaded by a one-shot Compose initializer; inference is isolated to the internal Compose network.
- Knowledge ingestion requires a separate development-only `KNOWLEDGE_INGEST_TOKEN`; operators must provide authorized text/HTML and source/license/attribution metadata.

## Known issues

- Android Gradle compilation, unit tests, lint, APK assembly, cold launch, and primary-tab smoke checks on the connected V2025 phone passed. A dashboard screenshot is recorded; full manual-check/accessibility acceptance remains outstanding.
- Message/URL assessment uses proposed rules, not measured or approved model/reputation evidence.
- No persistence, authentication, rate limiting, idempotency, or owner-scoped history is implemented for these endpoints.
- No source corpus is preloaded. Chat abstains until an operator ingests and explicitly approves relevant sources.
- RAG accuracy, safety, license compliance, performance, and production readiness are unverified.

## Next tasks

- Complete source licensing/approval and retrieval-quality review before adding real knowledge sources.
- Resolve Windows host-port forwarding for the Core API; container-to-container calls work.
- Continue Android onboarding and permission-denial behavior.
