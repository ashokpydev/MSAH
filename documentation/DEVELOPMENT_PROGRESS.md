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
| Local AI/RAG integration | TESTED | Ollama local chat/embeddings, authenticated text/HTML/PDF source intake/removal, PostgreSQL hybrid retrieval, citations, and abstention passed synthetic end-to-end checks; no approved corpus is preloaded |
| Core authentication | TESTED | Registration, verification, login challenge, refresh rotation, logout and deletion-foundation tests pass |
| Consent/device/incidents/dashboard | TESTED | Owner-scoped in-memory store tests pass; PostgreSQL migration added |
| QR/UPI preview | TESTED | Detected payload and invalid-format cases pass |
| Investigation API | TESTED | Idempotency and owner isolation tests pass |
| AI prompt guardrails | TESTED | Credential masking and prompt-injection evidence tests pass |
| PostgreSQL RLS/retention migration | IMPLEMENTED | Migration 0003 adds owner RLS, deletion tombstones and retention policies |
| Family/subscription/app/device/network APIs | TESTED | In-memory consent, entitlement and posture foundations |
| Android permission/share foundations | IMPLEMENTED | Camera/notification permission center and text Share Intent; call/SMS/VPN/APK remain gated |
| Android UI foundation | TESTED | Onboarding, five tabs, localized settings/theme, bounded local previews, feature availability, and device/network facts implemented. Debug build, JVM tests, lint, Android-test compilation, and four connected Compose UI tests passed on V2025 (Android 13/API 33). Dark/light dashboard and representative destination/result captures are catalogued in `documentation/UI_SCREENSHOT_CATALOG.md`. Backend-connected flows, full accessibility acceptance, and production validation remain open. |
| Live provider enablement | BLOCKED | Feature flags require credentials and are disabled by default |
| Docker image build | TESTED | Core API, AI service and worker images built successfully |
| PostgreSQL runtime and migrations | TESTED | Migrations 0001–0004 passed; vector schema, synthetic source insert/retrieval/delete, and empty-corpus abstention verified |
| Redis and worker runtime | TESTED | Redis and all Compose application containers reported healthy |
| Local embedding dimension | TESTED | Installed `all-minilm:latest` returned 384 dimensions, matching migration 0004 |
| Local chat model | TESTED | Compose downloaded and ran Ollama `qwen3:4b`; authenticated `/ai/chat` produced an answer with a validated source citation |
| RAG migration 0004 and end-to-end response | TESTED | Citation-backed response verified; protected source deletion removed the synthetic source and the subsequent empty-corpus request abstained |
| Bounded PDF ingestion | TESTED | Synthetic PDF text extracted by the rebuilt Compose AI service, embedded and persisted as unapproved in PostgreSQL, then removed; 51 backend tests pass |

## Implemented in this milestone

- Added deterministic, credential-free message analysis for English and Telugu.
- Added secret, OTP, PIN, password, card, and UPI redaction patterns.
- Added URL parsing and SSRF/private-network validation without performing network fetches.
- Added `POST /api/v1/messages/analyse` and `POST /api/v1/urls/analyse`.
- Added local Ollama chat and embedding configuration, authenticated licensed-source intake/removal, PostgreSQL hybrid retrieval, citation validation, and an insufficient-evidence response.
- Added internal PDF text intake bounded by upload size, page count, and extracted-text length. OCR is not implemented.
- Added focused tests for suspicious messages, secret inputs, private URL targets, and unknown URL reputation.
- Added external-access register and credential variable templates.

## Test execution

Commands:

- `ruff format src tests`
- `ruff check src tests`
- Containerized `uv run --locked --group dev python -m pytest` using Python 3.12.16

Results:

- 51 backend tests passed.
- Ruff lint and format checks passed.
- Compose build/start passed; PostgreSQL reports migration `0004_local_rag`.
- An authenticated Core `/ai/chat` smoke test returned a Qwen3 answer with a citation; input OTP was redacted.
- After removing the temporary synthetic source, the next query returned `insufficient_evidence`.

## External credentials

- No hosted-provider credential is configured. Local Ollama model artifacts are downloaded by a one-shot Compose initializer; inference is isolated to the internal Compose network.
- Knowledge ingestion requires a separate development-only `KNOWLEDGE_INGEST_TOKEN`; operators must provide authorized text/HTML/PDF and source/license/attribution metadata. PDFs must contain embedded text; OCR is unavailable.

## Known issues

- Android build, JVM tests, lint, APK assembly, and four connected Compose UI tests passed on V2025. Full accessibility and broader manual-check acceptance remain outstanding; current captures are catalogued in `documentation/UI_SCREENSHOT_CATALOG.md`.
- Message/URL assessment uses proposed rules, not measured or approved model/reputation evidence.
- No persistence, authentication, rate limiting, idempotency, or owner-scoped history is implemented for these endpoints.
- No source corpus is preloaded. Chat abstains until an operator ingests and explicitly approves relevant sources.
- PDF parsing is bounded but not process-isolated; OCR and reliable table/layout extraction are not implemented.
- RAG accuracy, safety, license compliance, performance, and production readiness are unverified.

## Next tasks

- Complete source licensing/approval and retrieval-quality review before adding real knowledge sources.
- Resolve Windows host-port forwarding for the Core API; container-to-container calls work.
- Continue Android onboarding and permission-denial behavior.

## 2026-12-03 Android UI verification update

- Four connected Compose UI tests passed on V2025: primary destination availability, local message preview, URL preview with unknown reputation/no link opening, and available-device-facts display.
- Android build, JVM unit tests, Android-test compilation, APK assembly, and lint passed. The test runner removed the app after execution; the current debug APK was reinstalled and launched for the current-build screenshot capture.
- A prior build instantiated the Retrofit client with its development loopback default despite the no-request UI disclosure. The default injection has been removed; API contracts remain dormant until an endpoint and authorization are approved.
- Captures include the Home dashboard in dark and light themes, Protection, Scan, Assistant unavailable state, Settings, and local message/URL preview screens. See `documentation/UI_SCREENSHOT_CATALOG.md`.
- The connected device check confirmed Android/API and UI rendering; a successful device-facts update remains covered by the UI test, not a full security assessment.

## 2026-12-03 implementation milestone

- Core API now persists users, refresh sessions, consents, devices, investigations, incidents, and security scan results through PostgreSQL adapters when a database is reachable.
- Migration `0005_business_persistence` adds family groups/members, subscriptions, notifications, security scans, and reputation reports.
- Android now contains Retrofit/OkHttp service contracts, bounded network timeouts, offline/rejected response mapping, and UI loading/error handling.
- The Retrofit client is not wired into the default app container; the UI previews remain local and no backend request is made without an approved connection.
- Verified: 26 focused backend tests; 17 Android JVM tests; Android APK assembly; Android lint.
- Blocked: Docker Desktop runtime, migration `0005` execution, pgvector-dependent suite, real AI/provider execution, and Android-to-backend device journeys.

## 2026-12-04 authentication validation repair

- Reviewed repository instructions, existing implementation/status records, authentication code and Core API tests. Existing uncommitted work was preserved. The source baseline directory is `documentation/source_documents/`; `source_documentation/` in the role brief is not present.
- Fixed access-token expiry equality, malformed signed claim handling, and bounded token decoding to 4,096 characters. Invalid claims return rejection rather than raising type/attribute errors. No dependency or external integration changed.
- Added `backend/tests/test_auth.py`: 24 cases cover expiry boundaries, claim types, missing claims, invalid subjects, malformed/oversized input, tampering and issued-token round trips.
- Supplemental host validation: Python 3.14.0 / pytest 9.0.3, outside the declared Python >=3.12,<3.14 range. This does not establish supported-runtime or container acceptance. Ruff 0.17.6 lint/format checks passed for the two changed Python files.
- Docker engine pipe is unavailable. Container builds/runtime and PostgreSQL migrations were not verified this session. The project virtualenv interpreter is blocked by Windows Application Control. Static type checking is not configured; Android was unchanged and not retested.
- Resume priority: verify this repair under supported Python in Compose; then audit PostgreSQL failure behavior, refresh-session durability and account-status enforcement before expanding identity functionality. Historical test records below/above do not establish current runtime health.

Core API regression follow-up: `PYTHONPATH=backend/src python -m pytest backend/tests/test_core_api.py -q -p no:cacheprovider` completed successfully (17 tests). Together with the 24 token cases, 41 supplemental host tests passed. Token command: `python -m pytest backend/tests/test_auth.py -q -p no:cacheprovider` with the same PYTHONPATH. Ruff check and format --check passed for backend/src/shared/auth.py and backend/tests/test_auth.py. The first token run emitted a pytest cache-write warning; the subsequent cache-disabled run passed without warnings. No type checker was run.

## 2026-12-04 application test follow-up

Backend lint/format defects repaired; all 43 files pass Ruff checks. Android build/lint/UI-test compilation checks succeeded (37 lint warnings; initial tasks mostly up-to-date). Full backend collection is blocked by Windows Application Control on Python 3.12's pyexpat DLL. Docker is unavailable; no connected Android device, and the configured emulator image is missing. See TEST_RESULTS.md for commands and final test counts. Current results do not establish end-to-end acceptance.

Backend final result: all 50 selected auth/Core/provider/worker tests passed under CPython 3.12.13 with the existing virtualenv packages. Command: `python -m pytest backend/tests/test_auth.py backend/tests/test_core_api.py backend/tests/test_provider_interfaces.py backend/tests/test_provider_resilience.py backend/tests/test_worker.py -q -p no:cacheprovider` with `PYTHONPATH=backend/src;backend/.venv/Lib/site-packages`. This is host unit/API-test evidence; no running PostgreSQL, Redis or model integration is established. `git diff --check` passed.

Android final result: forced `gradlew.bat --no-daemon :app:testDebugUnitTest --rerun-tasks` passed, 25 tasks executed. Fresh XML reports show 17 tests, zero failures/errors (BackendDataSource 3, LocalPreviewAnalyzer 5, ScreeningPolicy 5, SecurityAppViewModel 4). Compilation emitted deprecation, annotation-target and ViewModel generic-nullability warnings. Device UI and backend end-to-end acceptance remain blocked as described above.

## 2026-12-04 live UI launch

Installed the existing debug APK with adb install -r on connected V2025, launched org.example.mobile/.MainActivity, and confirmed rendered Home, Protection and Scan screens. Captured current-home.png, current-protection.png and current-scan.png under documentation/screenshots. Left the app on Home. This verifies launch/navigation/rendering only; backend integration and full security assessment remain unverified. The missing emulator system image was installed, but the physical phone was used for this session.

## 2026-12-04 identity hardening implementation

- Added active-account enforcement for login, challenge verification, refresh and protected requests. Missing refresh owners are rejected; refresh expiry equality is expired. Outside development, protected requests re-read database status rather than trusting a cached user.
- Fixed-code registration/login/verification routes are explicitly development-only and return 503 outside development. Production identity-provider integration remains unimplemented, not implicitly enabled by setting secrets.
- PostgreSQL adapters now raise a typed PersistenceUnavailable error on failure outside development. API responses use generic correlated 503 STORAGE_UNAVAILABLE errors. Development fallback remains explicit in behavior; no production durability claim is made.
- Added account-status and persistence-failure regression tests. No dependencies, integrations, Android source or schemas changed.
- Remaining: durable login/challenges, atomic refresh rotation, logout and deletion, cache rollback/invalidation, cross-process account lifecycle, and repository read/write completeness. Existing deletion can remove only local state and is not a verified durable deletion workflow. Development fallback is unsuitable for real data. This change does not complete authentication or the application.
- Docker engine remains unavailable; no container builds/runtime or PostgreSQL transaction behavior verified. Tests use installed CPython 3.12.13 with existing backend virtualenv packages via PYTHONPATH. AI/PDF/RAG collection remains affected by Windows Application Control; Android unchanged/not retested.

Validation: 59 tests passed in the combined auth/account-status/persistence/Core API run. After adding the cached-account regression, all 11 account-status tests passed separately (60 unique cases across these runs). Commands: `python -m pytest backend/tests/test_persistence_failures.py backend/tests/test_account_status.py backend/tests/test_auth.py backend/tests/test_core_api.py -q -p no:cacheprovider` and a focused rerun of test_account_status.py, using CPython 3.12.13 and existing virtualenv packages. `ruff check backend`, `ruff format --check backend` (46 files) and `git diff --check` passed. Static type checking is not configured. Resume with durable auth/session/deletion design and transactional repository integration; do not enable real users against the current development identity flow.

## 2026-12-07 resumed implementation and verification

- Built the pending Compose redesign: compact device-status hero, expandable facts, grouped protection rows, adaptive quick-action grids, original shield drawing, theme refinements and corrected status-bar insets. Local checks remain local; no backend endpoint was enabled in Android.
- Fixed backend assessment mapping: unknown/unrecognized risk and incomplete statuses now remain unknown, with dedicated English/Telugu explanations. Added a JVM regression covering unknown, unexpected, queued, unavailable and empty response states.
- First emulator smoke run found two real usability regressions: message/URL results were below the form while the keyboard stayed open. Changed submission to clear focus and show results above the form, with a polite accessibility announcement and scroll to the result.
- Android unit tests: 18 passed. Latest lint report has 41 warnings and no errors; final connected-test result recorded separately. APK build succeeds. Warnings and complete accessibility acceptance remain open.
- Restored Docker Desktop. Rebuilt core-api, ai-service and worker using Docker Compose. Restarted the rebuilt local services without deleting volumes. PostgreSQL migration 0005_business_persistence applied successfully and Alembic reports head.
- Core, AI, worker, PostgreSQL, Redis and Ollama containers are healthy. Core /health/ready reports database=true and cache=true.
- Full backend suite: 94 tests passed in a disposable Linux container using locked dependencies and Python 3.12.16. This removes the Windows pyexpat collection blocker for test execution; it does not establish production or complete user-journey acceptance.
- Commands: docker compose build core-api ai-service worker; docker compose up -d --no-deps core-api ai-service worker; docker compose exec -T core-api alembic upgrade head; alembic current; Gradle assembleDebug/testDebugUnitTest/lintDebug/connectedDebugAndroidTest. Container pytest used a temporary copy of backend source/tests with uv run --locked --group dev and no host source mutation.
- Still pending: durable identity/session/deletion lifecycle, authenticated mobile integration, licensed reputation/corpus, remaining functional modules, complete accessibility/localization/device matrix, security/performance/recovery validation, signing and release approvals. No production readiness claim.
