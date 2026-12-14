# Implementation status, validation, and open items

**Last updated:** 2026-12-03
**Scope:** non-production implementation with authenticated API foundations, deterministic analysis, Android Compose UI foundation, and PostgreSQL migration targets.

## 2026-12-03 update

- Added a PostgreSQL persistence adapter for users, refresh sessions, devices, and incidents. Core API workflows retain an explicitly bounded memory fallback for isolated tests and unavailable-database development.
- Added migration `0005_business_persistence` for family groups/members, subscriptions, notifications, security scans, and reputation reports.
- Added the Retrofit/OkHttp Android API client foundation and Core API permissions. The client remains dormant in default app wiring because no endpoint/authentication is approved; Android debug build and unit tests pass with the actual SDK.
- Docker, PostgreSQL runtime migration, pgvector-dependent tests, hosted providers, and real device/backend journeys remain unverified because Docker Desktop is unavailable in this environment.
- Physical-device runtime verification on V2025 (`a7e230d`) passed for APK installation, cold launch, primary-tab rendering, local message preview, and URL-format preview. No app crash was observed. Backend connection and backend-backed end-to-end journeys remain unverified.
- Added PostgreSQL adapters for consents, investigations, and security scan results. Added Android Retrofit/OkHttp contracts, bounded timeouts, offline/rejected outcome mapping, and loading/error UI handling. Android expanded JVM suite and APK/lint pass; Docker-backed runtime remains blocked.
- Removed automatic Retrofit client injection from the Android default app container so manual message/URL previews honor the on-device/no-request disclosure. Four connected Compose UI tests now assert local outcomes and absence of an offline-backend banner.

## Implemented in this change

- Added a reference-aligned Compose dashboard posture indicator and responsive feature grids for Home, Protection, and Scan. The UI shows assessed/not-assessed evidence text rather than inventing a security score.
- Updated Android build, unit-test, and lint verification for the reference-aligned UI. A physical-device retry was blocked because no device/emulator was available to ADB.
- Read all 11 PDFs under `documentation/source_documents/`; existing files were preserved.
- Added project instructions, proposed HLD/LLD with Mermaid diagrams, architecture decisions, and the requirements traceability matrix.
- Added Docker-oriented FastAPI Core API and private AI service skeletons, a LangGraph workflow skeleton, Celery worker, SQLAlchemy/Redis readiness checks, Alembic pgvector extension migration, fixture-only intelligence/retrieval providers, and focused backend tests.
- Added a localized Kotlin/Compose UI foundation with onboarding, five-tab navigation, dashboard, protection/scan/manual-check, assistant/settings, and secondary feature/empty-state screens. Added theme preferences, reusable semantic components, device/network posture reads, Android share handling, and focused ViewModel/analyzer JVM tests.
- Kept unsupported call/SMS, QR-camera, account-backed, family, incident, AI-chat, and backend-connected features explicitly unavailable; no additional sensitive Android permissions were introduced.
- Added Dockerfiles/Compose, environment template, Python dependency lock, pre-commit configuration, GitHub Actions, and setup documentation.
- Added deterministic message and URL assessment endpoints with local-only rules and SSRF/private-network rejection.
- Added local Ollama chat and embeddings, protected text/HTML source ingestion, PostgreSQL chunk/vector persistence, hybrid retrieval, citation validation, insufficient-evidence abstention, and Core `/ai/chat` integration.
- Added authenticated PDF text extraction for RAG intake with strict upload/page/text bounds; OCR is not included.
- Added external-access, credential-template, dependency-register, and development-progress deliverables.

## Verification record

| Check | Result | Notes |
|---|---|---|
| Source PDF extraction | Completed | `pypdf` extracted all 11 PDFs (78,623 characters, 46 pages total). `pypdf` emitted malformed cross-reference pointer warnings for several PDFs but recovered text; warnings were not repaired and original documents were not modified. |
| Repository status before changes | Clean | Existing tracked source documents and README were preserved. |
| Official dependency/runtime documentation | Reviewed | References and compatibility rationale are listed in `architecture-decisions.md`. |
| pypdf compatibility/license | Reviewed | Locked `pypdf` 7.2.0; checked official PyPI metadata, the tagged BSD-3-Clause license, and upstream text-extraction documentation. |
| Android Compose UI API references | Reviewed | Existing Compose BOM `2026.11.01` APIs were checked against Android documentation for [navigation bars](https://developer.android.com/develop/ui/compose/components/navigation-bar), [chips](https://developer.android.com/develop/ui/compose/components/chip), and [text input](https://developer.android.com/develop/ui/compose/text/user-input). The configured Android Gradle build passed. |
| Python backend lint and tests | Passed | 51 backend tests pass in a Linux Python 3.12.16 container; Ruff lint and format checks pass. |
| Deterministic message/URL analysis | Passed | 19 backend tests pass; added English/Telugu redaction, suspicious-message rules, private-network URL rejection, and unknown-reputation abstention. |
| Core authentication, consent, device, incident, investigation APIs | Passed | 29 backend tests cover registration, verification, refresh/logout, owner isolation, idempotency and admin service auth. |
| Family, subscription, app/device/network and provider gates | Passed | 34 backend tests cover consent revocation, mock entitlement, posture endpoints, VPN/APK deferral and live-provider credential guards. |
| Python dependency audit | Passed | `backend\\.venv\\Scripts\\python.exe -m pip_audit --skip-editable` reported no known vulnerabilities after updating pytest from 8.4.2 to 9.2.0. The earlier audit identified PYSEC-2026-1845; the locked test dependency was updated to a fixed version. |
| Backend type check | Not configured/run | No static type-checking tool was added; correctness evidence is limited to lint, runtime tests, and dependency resolution. |
| Docker Compose syntax | Passed | `docker compose config --quiet` succeeded. |
| Docker image build/runtime | Passed | Core API, AI service and worker images built; PostgreSQL, Redis and application containers reached healthy state. |
| PostgreSQL migrations/transaction | Passed | Alembic reached `0004_local_rag`; pgvector, RAG vector schema, synthetic source lifecycle and previous backup smoke test passed. |
| Docker Compose config/build/start/health | Passed | Final Core API and AI images built; Core, AI, Ollama, PostgreSQL, Redis and worker containers are healthy. |
| Local RAG unit tests and provider wiring | Passed | Focused tests cover chunking, HTML filtering, model-input redaction, ingestion authentication, citation validation and abstention. |
| PDF intake unit and Compose integration | Passed | PDF extraction/authentication tests pass. Rebuilt AI service accepted a synthetic unapproved PDF, persisted extracted text and its vector embedding in PostgreSQL, and deleted the test source. |
| Ollama image/model download and startup | Passed | Pinned Ollama `0.40.19` runtime and configured `qwen3:4b` / `all-minilm:latest` models started; inference is internal-only. |
| RAG migration 0004 and PostgreSQL hybrid retrieval | Passed | Migration `0004_local_rag` applied; synthetic source was embedded, retrieved, cited by `/ai/chat`, and deleted. Empty-corpus abstention also passed. |
| Android Kotlin compilation, JVM unit tests, debug APK | Passed | `:app:compileDebugKotlin`, `:app:testDebugUnitTest`, and `:app:assembleDebug` passed. APK: `mobile/android/app/build/outputs/apk/debug/app-debug.apk`. |
| Android lint | Passed with warnings | `:app:lintDebug` passed with no errors; lint/compiler reports non-blocking deprecation, resource, and configuration warnings. |
| Android install/launch | Passed | APK installed and `org.example.mobile/.MainActivity` launched on connected V2025 (`a7e230d`); no app crash was found in the inspected launch logs. |
| Android visual/UI smoke check | Partial | Latest APK build, 17 JVM tests, lint, Android-test compilation, and four connected Compose UI tests passed on V2025 (`a7e230d`, Android 13/API 33). Tests cover destination availability, local message/URL previews, and available-device-facts UI. Current dark/light and destination/result captures are catalogued in `documentation/UI_SCREENSHOT_CATALOG.md`. Backend-connected workflows and full accessibility acceptance remain outstanding. |
| External API/provider or live integration | Not configured or tested | No hosted model credentials, threat feed, external telemetry, cloud account, or hosted model integration was added. Model artifacts were downloaded for local Ollama inference. |
| Security/compliance/performance claims | Not verified | No penetration test, legal review, load/accuracy/battery/availability test, or production deployment was performed. |

## Known gaps and release blockers

- No production-approved knowledge corpus, source licensing verification, retrieval evaluation, PDF OCR/layout recovery, parser process isolation, or production-ready model evaluation.
- No Android call screening, SMS integration, default backend/AI connection, or persisted activity history. Telugu resources and four focused Android UI smoke tests exist; complete localization and accessibility acceptance remain outstanding.
- Local Compose credentials are deliberately fake development-only placeholders. They are unsuitable for shared environments and must be replaced; local service token is not production authentication.
- Backend image tags are tags rather than immutable digests; Android dependency versions and SDK baseline need ongoing compatibility review.
- CI actions, dependency audit, container scan, signing/SBOM, Android build, secret scanning, security review, and deployment pipeline need execution/approval.
- Draft SRS policies/retention schedules, phone reputation licensing, Android/Play eligibility, DPDP applicability, source licensing, cloud region, and model data-processing terms need named owners and review.

## Errors and unverified functionality

- Windows application-control issue: uv's temporary child interpreter and the project virtualenv Python executable are blocked. The full test suite was instead run in a Linux container using the locked Python 3.12 environment.
- First dependency audit found pytest 8.4.2 vulnerable (PYSEC-2026-1845); the range was raised to pytest 9.0.3 or later and the lock resolves 9.2.0. A subsequent audit found no known vulnerabilities.
- PDF parser warning: malformed xref pointers occurred during text extraction; extracted content was inspected, but extraction fidelity cannot be guaranteed for every glyph/table layout.
- Host access to the published Core API port is still unavailable on this Windows environment; internal Compose service paths and PDF ingestion were exercised end to end.
- Android UI smoke checks passed on V2025, including four focused Compose tests, but full accessibility and broader manual-check flow acceptance remain outstanding. Production model/source quality also remains unverified.

## 2026-12-04 authentication validation repair

- Reviewed repository instructions, existing implementation/status records, authentication code and Core API tests. Existing uncommitted work was preserved. The source baseline directory is `documentation/source_documents/`; `source_documentation/` in the role brief is not present.
- Fixed access-token expiry equality, malformed signed claim handling, and bounded token decoding to 4,096 characters. Invalid claims return rejection rather than raising type/attribute errors. No dependency or external integration changed.
- Added `backend/tests/test_auth.py`: 24 cases cover expiry boundaries, claim types, missing claims, invalid subjects, malformed/oversized input, tampering and issued-token round trips.
- Supplemental host validation: Python 3.14.0 / pytest 9.0.3, outside the declared Python >=3.12,<3.14 range. This does not establish supported-runtime or container acceptance. Ruff 0.17.6 lint/format checks passed for the two changed Python files.
- Docker engine pipe is unavailable. Container builds/runtime and PostgreSQL migrations were not verified this session. The project virtualenv interpreter is blocked by Windows Application Control. Static type checking is not configured; Android was unchanged and not retested.
- Resume priority: verify this repair under supported Python in Compose; then audit PostgreSQL failure behavior, refresh-session durability and account-status enforcement before expanding identity functionality. Historical test records below/above do not establish current runtime health.

Core API regression follow-up: `PYTHONPATH=backend/src python -m pytest backend/tests/test_core_api.py -q -p no:cacheprovider` completed successfully (17 tests). Together with the 24 token cases, 41 supplemental host tests passed. Token command: `python -m pytest backend/tests/test_auth.py -q -p no:cacheprovider` with the same PYTHONPATH. Ruff check and format --check passed for backend/src/shared/auth.py and backend/tests/test_auth.py. The first token run emitted a pytest cache-write warning; the subsequent cache-disabled run passed without warnings. No type checker was run.

## 2026-12-04 application test session

- Full backend suite attempted with system Python 3.14: collection failed in AI/PDF/RAG modules because pgvector is missing; this interpreter is outside the supported range.
- Retried using installed CPython 3.12.13 with `PYTHONPATH=backend/src;backend/.venv/Lib/site-packages`: collection failed in those three modules because Windows Application Control blocked the standard-library pyexpat DLL. No policy bypass was attempted. Unaffected auth/Core/provider/worker tests were selected separately.
- Android command: `gradlew.bat --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:lintDebug :app:compileDebugAndroidTestKotlin`, using JDK 17.0.19 and the installed Android SDK, succeeded. Initial result reused 57 up-to-date tasks; a forced fresh unit-test run follows separately.
- Android lint report contains 37 warnings and no errors, including runtime locale/App Bundle configuration, target SDK, extraction rules, unused resources and dependency notices. These remain review items, not production acceptance.
- Backend Ruff initially found three lint errors and two files requiring formatting. Applied import sorting in core_api/main.py and formatting in migration 0005 and postgres_repository.py, preserving behavior. `ruff check backend` and `ruff format --check backend` now pass (43 files).
- `docker compose config --quiet` passed. Docker engine is unavailable; no container build/runtime, database migration or real AI/backend end-to-end test was verified.
- `adb devices -l` returned no devices. Starting the existing headless test emulator failed because its Android 33 google_apis x86_64 system image is missing. Connected UI tests and interactive/device acceptance were not run.
- No dependencies, credentials, provider enablement or Android application source were changed in this test session. No static type checker is configured.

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

## 2026-12-07 SRS gap remediation and UI rebuild

Scope: fix the gaps found in the SRS-versus-code review and rebuild the Android UI. Approval-gated items stayed out of scope (listed at the end).

Backend
- Added `shared/risk.py` (SRS §9 weights 0.40/0.30/0.20/0.10, thresholds 25/50/75, half-up rounding, evidence coverage, `srs-s9-weighted-v1-uncalibrated`), `shared/posture.py`, `shared/incidents.py` and `shared/investigations.py`. Rewrote `shared/assessments.py`: localized rule set, strict public-URL validation, UPI/Wi-Fi/QR parsing, and whole-word term matching.
- Moved all business routes under `/api/v1`. Added PostgreSQL reads for incidents, devices, investigations, dashboard counts and notifications. Account deletion now covers PostgreSQL, with a tombstone and audit row. Logout no longer awaits while holding the lock.
- Investigations are processed by the Celery worker and persisted; core-api falls back inline when Redis is down. `/ai/chat` has session history, an ownership check, a configurable timeout (60 s) and a deterministic fallback.
- Call reputation lookup, idempotent rate-limited reports and an unsigned `/threats/delta` development snapshot were added.

Android (Kotlin/Compose, `org.example.mobile`)
- On-device `RiskEngine` and `ThreatRules` mirror the backend.
- Added posture modules (device, apps, network), call protection (`CallScreeningService` with the user-granted role), incidents with recovery checklists, and a deterministic assistant.
- Local records are stored in a Keystore AES-GCM `SecureStore`.
- New screens: dashboard, protection centre, scan centre, message/link/UPI check, threat details with open-confirmation, QR scanner (CameraX 1.6.2 + ML Kit barcode-scanning 17.3.0, bundled model), call protection, device health, network, app privacy, incidents, assistant, and settings with local-data deletion.
- All new text is in English and Telugu. Removed 128 unused strings (including copy claiming features were unavailable) and the obsolete `SecurityScreens.kt` / `SecurityFeature.kt`.
- Fixed during verification:
  - onboarding "Skip" sat under the status bar and could not be tapped;
  - two strings (`state_on`/`state_off`) overrode private Compose accessibility strings;
  - the assistant scored short questions instead of answering them;
  - the call-switch descriptions did not match `ScreeningPolicy` (user-blocked numbers are always rejected; the auto-block switch governs verified spam only).

Verification (2026-12-07)
- Backend: `ruff check` and `ruff format --check` pass. 145 pytest tests passed in a disposable container (`docker run --network none … msah-core-api … pytest -q`).
- Docker: `docker compose build core-api worker`, then `up -d --no-deps`. All six services are healthy, and `/health/ready` returns 200. Live `/api/v1/messages/analyse` returned unknown for a benign message and critical/100 for a scam message.
- Earlier the same day, a Compose run verified incident persistence across a restart, durable deletion (0 rows remaining plus 1 audit row), worker completion and chat history.
- Android: `gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug :app:connectedDebugAndroidTest` with `ANDROID_SERIAL=emulator-5554`:
  - 70 JVM tests passed;
  - 5 connected Compose tests passed on the API 33 emulator;
  - lint: 0 errors, 23 warnings (dependency-version, UseKtx and similar).
- Screenshots were reviewed for onboarding, home, network, device, check, result, call protection, assistant and Telugu home.

Not verified
- Live call screening with the role granted.
- Camera QR decoding (the emulator has no real camera input).
- The physical-device matrix, a full accessibility audit, and native review of the Telugu copy.
- Calibration of the risk weights.

Still approval-gated, not implemented
- Licensed reputation/threat feeds and signed snapshots.
- AWS/SQS/S3/Terraform.
- Billing.
- VPN.
- Production identity provider and OTP delivery.
- FCM.
- File/APK upload scanning (`/files/scan`).
- Admin portal.
- Play Integrity.

## 2026-12-07 application test session

- Ran the live end-to-end API checks against the Compose stack: 54 of 55 pass. The one mismatch was a wrong test expectation (delete returns 202). Cross-user isolation, worker investigations and database deletion were verified. Details are in `TEST_RESULTS.md`.
- Verified live Android call screening on the emulator: a blocked number is rejected, an unknown number is allowed, and the masked history entry is written. Also verified the gallery QR path, the camera-denied fallback and the open confirmation.
- Fixed two Android defects found during the session:
  - the keyboard inset was counted twice, hiding inputs;
  - the call-role state was stale on Home and Protection.
- Re-verified after the fixes: 70 JVM tests, 5 connected tests, lint 0 errors / 23 warnings.
- New open items are listed in `KNOWN_ISSUES.md`: access tokens stay valid after logout for up to 15 minutes, delete returns 202, and the network "no findings" parity difference.

## 2026-12-07 open-source development infrastructure and account sign-in

- **Infrastructure (ADR-11, `local-cloud-alternatives.md`).**
  - Added a Caddy `gateway`, the only published port, standing in for WAF/ALB.
  - Replaced Redis 7.4 with Valkey 8.1.12 (BSD-3-Clause).
  - Added SeaweedFS 4.54 as S3-compatible `object-storage`, plus an `ObjectStorage` port with a boto3 adapter.
  - Made the Celery broker configurable (`CELERY_BROKER_URL`).
  - Core API now sits behind the gateway. This fixed the long-standing "port not reachable on Windows" issue, which was really an internal-only network.
- **Backend identity durability.** Login, duplicate-registration checks, refresh and logout fall back to PostgreSQL. Verification challenges allow 5 attempts within 10 minutes. Account deletion purges the user's object prefix first and fails safely (503) when storage is down.
- **Android (ADR-12).** Debug builds connect to `http://10.0.2.2:8000`. Added an Account screen (sign in, create account, verification code, profile, sign out, delete with confirmation) in English and Telugu. The refresh token is Keystore-encrypted, the access token kept in memory, and refresh is single-flight. Release builds have no backend URL and no cleartext. Also fixed: tab re-selection and status-bar contrast in dark theme.
- **Verification.** Backend: 168 tests, ruff clean. Compose: 9 healthy services. Live gateway, storage and restart checks. Android: 96 unit tests, 5 connected tests, lint 0 errors / 24 warnings. Manual emulator run as recorded in `TEST_RESULTS.md`.
- **Not done.** AWS resources, SQS migration, observability stack, gateway rate limiting, TLS, production identity/OTP, and syncing on-device incidents to the account.

## 2026-12-07 one-time code privacy guide (USR-OTP-01, option 1)

- Added Protection → One-time codes. The app checks screen lock and whether the lock screen hides message text, then guides the user through hiding lock-screen content, locking the messaging app and consent-only autofill. No new permissions, and messages and notifications are never read.
- The app cannot verify vendor app locks such as vivo app encryption, and cannot open them because they are not exported. The guide says so.
- On the physical test phone, `lock_screen_allow_private_notifications` was changed from 1 to 0 with adb at the user's request. The Messages app lock must be set by the phone owner.
- Verification: Android unit tests 101 passed; lint 0 errors, 24 warnings (unchanged); on the physical phone, connected tests 7/7 passed.

## 2026-12-08 Android visual refresh

- **Home.** Greeting, then a risk-coloured gradient hero (animated score, headline, white "Review device" button, three live figures), then gradient quick-action tiles, a safety-tip carousel (5 tips, EN/TE) and colour-badged protection rows.
- **Other screens.** Gradient tiles on the Scan tab. Gradient badges on Protection. Gradient hero on Threat details. Illustrated onboarding with page dots.
- **Constraints kept.** No branding was invented, and no fabricated statistics. UNKNOWN is never shown in green. There are no new permissions or network calls.
- **Verification.** 101 unit tests passed. Lint: 0 errors, 24 warnings (unchanged). On the physical phone: 8/8 connected tests passed (new `homeShowsHeroActionsAndSafetyTips`), plus a manual review in light, dark and Telugu.
- **Open.** Telugu tip text needs native review. No user testing has been done yet to measure engagement.

## 2026-12-08 Offline mode (USR-OFF-01)

- **Setting.** Settings → Service connections → Offline mode. The choice is saved on the phone (`OfflineModeSetting` in `AppContainer`) and is off by default.
- **Behaviour while on.**
  - `BackendAccountRepository.call()` returns `OFFLINE_MODE` before any request, so no account request is sent.
  - Sign-out only clears the session on the phone.
  - A saved sign-in stays on the phone and resumes when Offline mode is turned off. A pending verification code is dropped.
  - Home and Account show an "Offline mode is on" banner.
- **Unchanged.** Every other feature already ran on the phone and keeps working: message, link, QR and UPI checks; device, network and app review; call protection; incidents; the assistant; and the one-time-code guide. App backup stays disabled (`allowBackup=false`), so nothing goes to cloud backup.
- **Limit.** Offline mode controls the app's own server traffic only. The bundled Google ML Kit barcode library includes Google's `datatransport` usage logger, which the app cannot switch off at runtime (see KNOWN_ISSUES).
- **Verification.**
  - Unit tests: 105 passed.
  - Lint: 0 errors, 24 warnings (unchanged).
  - Connected tests: 9/9 passed on the physical phone (Android 13) and 9/9 on the emulator. The new test is `offlineModePausesSignInAndKeepsChecksWorking`.
  - Checked manually on the phone, and Offline mode was turned off again afterwards.

## 2026-12-08 Offline-only version and ZXing (USR-OFF-01, options A and B)

- **Option A.** QR decoding now uses ZXing core 3.5.4 (`core/qr/QrDecoder.kt`), replacing ML Kit. Camera frames are decoded from the luminance plane; picked images are downscaled to at most 1600 px. No Google telemetry components remain in either merged manifest.
- **Option B.** Gradle product flavours:
  - `online` (default): every feature. Accounts use the server, and the user-controlled Offline mode switch is available.
  - `offline`: the INTERNET permission is removed (`src/offline/AndroidManifest.xml`), no network client is created, Offline mode is locked on, accounts are absent, and the label reads "(offline)".
- **Privacy hardening for the online version.**
  - Removed the unused OkHttp logging interceptor.
  - Existing protections are unchanged: TLS only in release builds; the refresh token is encrypted on the phone and the access token is kept in memory only; submitted content is never logged; app backup is disabled.
- **Task names changed** to include the flavour, for example `:app:testOnlineDebugUnitTest` and `:app:installOfflineDebug`.
- **Verification.**
  - Unit tests: 111 passed in each flavour.
  - Lint: 0 errors, 23 warnings in each flavour (one fewer than before).
  - Release APKs: `aapt` shows INTERNET absent in offline and present in online.
  - Connected tests: 9 run and 1 skipped (the other flavour's test) per flavour, on both the phone and the emulator. The Home quick-action tests now scroll to the tile first, because the offline banner moves it down.
  - Picked-image UPI QR decode was checked manually on the emulator, and the test image was deleted afterwards.

## 2026-12-08 UI refresh part 2 and home-network deployment

- **Deployment.** The development stack is served to phones on the home Wi-Fi over HTTPS (`docker-compose.lan.yml`, `scripts/lan-gateway.ps1`, Caddy local CA). Plain HTTP port 8000 is now loopback-only. Debug builds generate a network security config that trusts the dev CA for the LAN address only. See DEPLOYMENT_GUIDE.
- **UI.**
  - Secondary screens have page heroes: check, Assistant, Call protection, Account.
  - Settings groups have badges.
  - The result screen puts "What to do" first and highlights warning phrases.
  - Added verdict haptics, a once-per-launch celebration when all checks pass, sliding onboarding pages and skeleton loading.
  - Empty states are illustrated.
  - Decorative motion respects "Remove animations". Details are in DESIGN_SYSTEM.
- **Verification.**
  - Unit tests: 114 passed in each flavour. New: `WarningSpansTest` (3).
  - Lint: 0 errors, 23 warnings (unchanged).
  - Connected tests: 10 run and 1 skipped per flavour on the phone and the emulator.
    - New: `exampleMessageCanBeTriedFromTheCheckScreen`, plus "Do this first" and highlight-legend assertions.
    - Tests now scroll to buttons and wait for a verdict before asserting, because the taller headers push controls below the fold on the emulator.
    - Hero titles were changed after a test found a duplicate of the top-bar title.
  - Manual review on the phone: check, result, Call protection, Settings, Incidents and Assistant.
- **Open.**
  - Telugu text for the new strings needs native-speaker review.
  - Dark-mode and Telugu screenshots of the new screens were not reviewed this round.
  - Haptics have not been felt on the phone, because they cannot be observed over adb.

## 2026-12-08 console-style UI (adapted from a user-supplied prototype)

- **Request:** "check the code and adopt it to build better UI, no need of copy and paste".
- **What changed:** the prototype's visual ideas were re-implemented in Compose (theme, top bar, bottom bar, Home hero and stats, tool tiles, assistant banner, page heroes, onboarding art, icon wells). See `DESIGN_SYSTEM.md` and `UI_COMPONENT_REGISTER.md`.
- **What was not taken:**
  - The prototype's product name ("Mobile Shield"), which conflicts with the rule that branding is undecided.
  - Its sample figures (score 86, "24 calls blocked").
  - Its demo-only features (simulated VPN, family invitations, number reputation), because nothing backs them.
- **Evidence rule kept:** every figure on Home still comes from on-device evidence, and a missing score shows "?" in the unknown colour.
- **Verification:**
  - Unit tests: 114 passed for each version.
  - Lint: 0 errors and 23 warnings for each version, no change.
  - Connected tests on the emulator: 11 run, 0 failures, 1 skipped (flavour-specific) for each version.
  - Both versions were installed on the physical phone. Light and dark screenshots were reviewed for Home, Protection, Scan, Check and Result.
  - Connected tests were not rerun on the phone, to keep its app data.
- **Not verified:**
  - Telugu layout of the new strings, which also need native review.
  - Large-font layout of the new top-bar icons.

## 2026-12-08 UI improvements, round 4

- **Protection center:**
  - New summary panel: how many areas need attention, plus a split bar and counts for "Need attention", "Good" and "No verdict".
  - The counts come from the same status pills shown in the list. Only a "good" status counts as good; "not scanned", "not connected" and neutral states are "No verdict", never safe.
  - Status rows now put the pill beside the title, so each description fits on one line.
  - Incident management shows "None open" or "N open" instead of a bare count, and is highlighted when an incident is open.
- **Result screen:** steps 2 onwards now use filled number badges in the theme's risk colour, which is readable in dark mode.
- **Check screen:** the Message / URL / UPI chips became a full-width segmented selector with icons.
- **Verification:**
  - Unit tests: 117 passed for each version, including 3 new tests in `ProtectionTallyTest`.
  - Lint: 0 errors and 23 warnings for each version, no change.
  - Connected tests on the emulator: 11 run, 0 failures, 1 skipped for each version.
  - Light and dark screenshots reviewed on the emulator. Both versions were reinstalled on the phone with the LAN backend settings.
- **Not verified:** Telugu layout and wording of the new strings, and large-font layout of the summary panel.

## 2026-12-08 UI improvements, round 5

- **Device and Network detail screens:**
  - The header is now a console panel with the same full-circle gauge as Home.
  - It shows an uppercase area label, the verdict in the risk colour, and the explanation.
  - Below a divider: the "Based only on checks run on this phone" note and a tonal "Check again" button.
  - A missing score still shows "?" with no arc.
  - The "Open settings" fixes are now lighter text buttons with a chevron.
- **Assistant:** while the chat is empty, the four suggested questions are a vertical "Try asking" list of full-width rows. Previously they were a sideways-scrolling chip row with cut-off text.
- **Settings:**
  - Theme and Language use full-width segmented selectors.
  - There is no check icon, so the labels don't wrap unevenly, and the segments share the same height.
- **Verification:**
  - Unit tests: 117 passed for each version.
  - Lint: 0 errors and 23 warnings for each version.
  - Connected tests on the emulator: 11 run, 0 failures, 1 skipped for each version.
  - Light and dark screenshots reviewed on the emulator. Both versions were reinstalled on the phone with the LAN backend settings.
- **Not verified:** the Telugu string "Try asking", the Telugu and large-font layouts of the segmented selectors, and the phone screens for this round.

## 2026-12-14 Free alternatives to paid services

- **Request:** find an alternative for every licensed and paid service and implement it. Owner choices (2026-12-14): build monitoring, email codes, file/APK scanning and self-hosted push. Build adapters for all free feeds but keep each off until enabled. Document and keep mocks where no free option exists (SMS OTP in India, Play Billing, phone reputation).
- **Implemented:**
  - Prometheus + Grafana (profile `monitoring`).
  - Email verification codes with Mailpit (Compose default `email`).
  - Free threat-feed importer and operator CSV loader (profile `threat-feeds`; `phishing_database`, `urlhaus`, `threatfox`, `openphish`).
  - `/api/v1/files/scan` with ClamAV, YARA and APK manifest checks (profile `file-scanning`).
  - ntfy + UnifiedPush push alerts (profile `push`; Android online version only).
  - Migration `0006_free_service_alternatives`.
  - Details, licences and switches are in `free-service-alternatives.md`.
- **Licence findings:**
  - OpenPhish Community is personal, non-commercial only.
  - abuse.ch is not-for-profit; commercial use may need a paid subscription, and its data must not be used to train AI.
  - Phishing.Database is MIT.
  - Grafana (AGPL-3.0) and ClamAV (GPL-2.0) run unmodified as separate services; distribution needs legal review.
- **Verification:**
  - Backend: 233 tests passed.
  - Live Compose checks of every new service passed (see TEST_RESULTS).
  - Android: 125 unit tests per version; lint 0 errors / 23 warnings; 11 connected tests per version on the emulator.
- **Not done:**
  - Device push with a distributor app.
  - Live abuse.ch/OpenPhish runs.
  - Tracing and alerting.
  - OpenTofu and OpenBao.
  - TLS/auth for ntfy and Mailpit.
  - Production enablement of email sign-in (identity routes remain development-only).

## 2026-12-14 UI update: new screens, refinement and polish

- **Request:** update the UI. Owner choices (2026-12-14): a visual refresh that refines the current look, screens for the new backend features, and a screenshot polish pass.
- **New screens (Android, online version):**
  - **Scan a file** (Scan tab). Requires sign-in and Offline mode off. Nothing is read or sent until the consent box is ticked. Files over 20 MB are refused before reading. The upload uses a fixed part name, so the file name never leaves the phone. Results: malicious, suspicious or unknown. Unknown says that no match is not proof of safety. Incomplete scans are labelled. Uploads use their own HTTP client with longer timeouts.
  - **Notifications** now lists the account's alerts from `GET /api/v1/notifications`, showing type and time only. Signed-out, Offline-mode and offline-build states each have their own message. A tapped alert notification opens this screen; the intent extra carries no data.
- **Refinement:** cards and tiles share one corner radius (20 dp; heroes 24 dp). Switches have a visible "off" state in light and dark themes. Settings → Service connections separates the status notes from the switches.
- **Polish fixes:** the Protection tab's Notifications row shows "With an account" when alerts are available. Settings uses the same name ("Notifications") as the screen. Alert times with `+00:00` offsets are parsed. Switching tabs after opening Account, Incidents or Notifications from the top bar now shows the chosen tab instead of the page opened earlier (this bug pre-dated the update).
- **Verification:** Android 141 unit tests per version; lint 0 errors / 23 warnings per version. Connected tests: offline version 11 run, 0 failed, 1 skipped. Online version: first run had 10 failures caused by the Telugu setting left from manual testing; after a clean install, one run had 1 timeout in `scamMessageIsCriticalAndOffersHelpline` (backend analysis wait), and the next run passed (11 run, 0 failed, 1 skipped). Screenshots were reviewed in English light, English dark, Telugu light and Telugu dark. The emulator scanned EICAR (malicious, ClamAV and YARA) and a text file (unknown) against the live backend with the `file-scanning` profile.
- **Not verified:** APK scan results on a phone; push delivery with a distributor app; large-font layouts; the physical phone. Dates on the Notifications screen use the phone's locale format, not the app's language setting; this is existing behaviour, shared with the other screens.


## 2026-12-14 UI redesign: "Design A" (bold, colourful, animated)

- **Request:** the owner reviewed six prototypes (a private design canvas) and chose prototype A, asking for more colour and animation in the app.
- **Home:**
  - A gradient hero, coloured by the real device risk level: teal–blue when low, amber when moderate, red when high or critical, navy–indigo when unknown. Unknown is never shown in green.
  - The hero has an animated white score ring, slowly drifting light and an occasional shine, plus a white "Review device" button.
  - Three status tiles: Call protection, Network security, One-time codes. Each status is written out, and colour only repeats it.
  - A 2×2 grid of full-gradient check cards that cascade in and spring when pressed.
  - A rose "Lost money to fraud? Call 1930" banner. Tapping it opens the dialler; the user still places the call.
  - Removed from Home: the stat tiles and the protection-status list. Both are still covered by the Protection tab; Incidents stays in the top bar.
- **Scan tab:** a "Got something suspicious?" card that opens the message check (the clipboard is not read), the same gradient cards, and a "Your phone" list. "Scan a file" has a "New" badge.
- **Other screens:**
  - Result and file-scan heroes share the animated gradient panel.
  - Settings opens with a gradient account card.
  - The bottom-navigation selection uses the primary container colour.
- **Accessibility and motion:**
  - All motion is decorative and switches off when the system "Remove animations" setting is on.
  - Animated values are read only while drawing, so the screens do not recompose every frame and accessibility services see a stable tree. This was found and fixed during testing: an earlier build kept the UI tree from settling.
  - Text on gradient cards uses deeper colour stops (`CardGradients`), chosen to keep white text at 4.5:1 or better.
- **Strings:** new EN/TE strings are in `strings_vivid.xml`. Strings left unused by the old Home were removed from both languages.
- **Verification:** see `TEST_RESULTS.md` (2026-12-14 Design A).
- **Not verified:** large-font layouts; the "Remove animations" path on a device; TalkBack walk-through; contrast measured with a tool (the stops were chosen by calculation).

## 2026-12-14 iPhone-style blend for the main pages

- **Request:** improve the UI and animation of the welcome page, dashboard, message check, threat details, protection center, safety assistant, settings and security overview. Owner choice: blend an iPhone-like feel with the colourful Design A.
- **Shared iPhone-style layer** (`ui/components/IosComponents.kt`):
  - Large page titles. Each page shows its title large; when you scroll, the top bar's small centred title fades in with a hairline under the bar. The small copy is hidden from screen readers, so the page heading is read once.
  - iOS-style page transitions: the new page slides in over the old one, which drifts left and dims; going back reverses it. Switching tabs cross-fades.
  - A back chevron on sub-pages.
  - Tab bar with a hairline, filled icon for the selected tab, a spring bounce and a selection haptic tick.
  - A sliding segmented control (Theme, Language, check type).
  - Grouped inset lists with gradient icon squares and coloured status values with dots.
  - Filled and tinted rounded buttons.
  - In the light theme cards have no outline.
- **Pages:**
  - **Welcome:** swipeable pages; the colour panel blends between pages while swiping; a floating icon; light status-bar icons on this screen only.
  - **Home:** large "Security overview" title with the date above and the greeting below; the status tiles became a grouped list.
  - **Message check:** a colourful header, a segmented control, a borderless rounded input, tinted Paste/Clear buttons and a large Check button.
  - **Threat details:** sections cascade in; Share and Check another use the new buttons.
  - **Protection center:** a navy hero with Activity-style rings (attention, good, no verdict) and a grouped area list.
  - **Assistant:** a gradient header, suggestions as a grouped list, iMessage-style bubbles that slide in, a pill input and a round send button.
  - **Settings:** section headers above rounded cards, segmented controls, and the support links as a grouped list.
  - **Device security:** a colourful score hero with a white "Check again" button, and "All checks" as a grouped list.
- **Rules kept:**
  - Unknown is never green: the device hero is navy when there is no evidence, and the rings use green only for areas with a "good" result.
  - Statuses are written out.
  - All motion stops when "Remove animations" is on.
  - Touch targets are at least 44–48 dp.
- **Removed:** the unused `action_back` string (the welcome pages now use swipe and Continue).
- **Not verified:** Telugu on the new pages, large fonts, TalkBack, and "Remove animations" on a device.
