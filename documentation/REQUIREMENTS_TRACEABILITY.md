# Requirements traceability

The detailed matrix remains at [documentation/engineering/requirements-traceability-matrix.md](engineering/requirements-traceability-matrix.md).

| Area | Requirement range | Actual status | Evidence |
|---|---|---|---|
| Authentication | AUTH-001..010 | Partial foundation | Core registration, challenge verification, refresh rotation, logout, profile/deletion, consent/device routes and tests |
| Calls | CALL-001..014 | Foundation/blocked | Deterministic mobile policy and reputation unknown response; Android role/provider remain blocked |
| SMS | SMS-001..010 | Partial foundation | Manual message analysis and redaction; no private/SMS access |
| URL/QR/UPI | URL/QR/FIN P0 | Partial foundation | URL, QR and UPI deterministic preview endpoints; no external reputation or payment |
| AI/agent/RAG | AI/AGT/RAG | Partial foundation | Local Ollama chat/embeddings, authenticated text/HTML/PDF text ingestion/deletion, PostgreSQL hybrid retrieval, validated citations and abstention; 51 tests and Compose smoke checks pass. OCR is not implemented. |
| Incident | INC-001..008 | Partial foundation | Incident create/get, in-memory owner isolation and dashboard foundation |
| Security | SEC-001..024 | Partial foundation | Correlation, generic errors, auth, redaction, SSRF rejection, request limits |
| Admin/subscription | SRS P1/P2 | Not started/deferred | Service-token moderation/audit placeholders; no billing or durable RBAC |
| Mobile UI | UI/UX | Partial foundation | Localized Compose onboarding and five-tab navigation; device/network facts, bounded local message/URL previews, theme/language settings, reusable status/action components, and explicit unavailable states. Build, JVM tests, lint, Android-test compilation, and four V2025 Compose UI tests pass. Dark/light and destination/result screenshots are catalogued in [UI screenshot catalog](UI_SCREENSHOT_CATALOG.md). Default app wiring makes no backend requests. Full accessibility and backend-connected acceptance remain outstanding. |
| Database | DB design | Partial foundation | Alembic migrations through 0004 applied in Compose; RAG vector/full-text schema and retrieval verified; unrelated business stores remain in-memory |
| Family P2 | FAM-001..007 | Partial foundation | Explicit consent, invitation and revocation APIs; no hidden family surveillance |
| App/device/network P1/P2 | APP/DEV/NET | Partial foundation | Scoped metadata posture endpoints and Android permission UI; APK execution and VPN disabled |
| Billing/subscription P1 | SRS 21 | Partial mock | Free/premium/family entitlement model; real payment disabled |
| Production validation | SRS 18/24/25 | Blocked | Security/performance and Play gate documents exist; environment blocked |

## 2026-12-04 AUTH/SEC validation update

Access-token decoding now rejects expiry at the current second and malformed or oversized claims. All 24 cases in backend/tests/test_auth.py pass on supplemental host Python 3.14.0. Supported Python/container verification remains pending; see TEST_RESULTS.md. Authentication remains a partial foundation.

## 2026-12-04 application test follow-up

Backend lint/format defects repaired; all 43 files pass Ruff checks. Android build/lint/UI-test compilation checks succeeded (37 lint warnings; initial tasks mostly up-to-date). Full backend collection is blocked by Windows Application Control on Python 3.12's pyexpat DLL. Docker is unavailable; no connected Android device, and the configured emulator image is missing. See TEST_RESULTS.md for commands and final test counts. Current results do not establish end-to-end acceptance.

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
