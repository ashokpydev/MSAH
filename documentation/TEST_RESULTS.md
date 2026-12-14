# Test results

**Backend tests:** 51 passed using the locked Python 3.12.16 environment in a Linux Docker container.

**Ruff:** lint and format checks passed for `backend/src` and `backend/tests`.

**Compose:** `docker compose config --quiet` passed. Final Core API and AI images built; Core API, AI service, Ollama, PostgreSQL, Redis, and worker reported healthy.

**PostgreSQL:** Alembic reached `0004_local_rag`. The new 384-dimensional vector column and search indexes were applied. A synthetic source was embedded, retrieved, cited by authenticated Core `/ai/chat`, and deleted through the protected source-deletion endpoint. A subsequent query returned `insufficient_evidence`. Temporary test source and user were removed.

**PDF ingestion:** The rebuilt AI-service image passed an authenticated Compose smoke test using an in-memory synthetic PDF. The endpoint extracted its text, persisted one unapproved source chunk and its embedding in PostgreSQL, and the protected delete endpoint removed it. No test corpus remains. Unit tests cover PDF validation limits and endpoint authorization/metadata forwarding. OCR and process-isolated parsing were not tested or implemented.

**Local models:** Ollama `0.40.19`, `qwen3:4b` (Q4_K_M), and `all-minilm:latest` ran in Compose. The embedding model returned 384 dimensions. Hosted LLM/embedding providers remain disabled.

**Privacy checks:** Test OTP was redacted from the prompt and response. Source URL credentials/query strings are rejected. No test corpus remains in PostgreSQL.

**Host HTTP forwarding:** `http://localhost:8000/health/live` remains unreachable from Windows. The authenticated Core-to-AI-to-Ollama path was verified from within Compose.

**Android:** With `ANDROID_HOME` and `ANDROID_SDK_ROOT` set to the installed SDK, `:app:compileDebugKotlin`, `:app:testDebugUnitTest`, `:app:assembleDebug`, and `:app:lintDebug` passed on Windows. Lint completed with warnings and no errors; all 14 JVM tests passed. The debug APK installed and cold-launched on connected V2025 (`a7e230d`); no app crash was found in inspected launch logs. Home, Protection, Scan, AI assistant, and Settings were smoke-checked, with visible accessibility text inspected. Screenshot: [android-v2025-ui-test.png](screenshots/android-v2025-ui-test.png). Full manual-check, visual-regression, and accessibility acceptance remain outstanding.

**Android runtime verification (2026-12-03):** APK version `0.1.0` was reinstalled on V2025 and launched as `org.example.mobile` without an application crash. The process remained running after launch. UI hierarchy validation confirmed the cold dashboard, Protection, Scan, AI assistant, and Settings destinations rendered their implemented and unavailable states. The local message preview accepted text and displayed a `Preview result / Review suggested` state. The URL preview accepted `http://127.0.0.1/admin` and displayed the bounded format-only result. Correction: this earlier build still attempted the development loopback endpoint; no backend service responded. The default Retrofit injection was removed in the later verification below, so local preview content is no longer submitted to that endpoint. Screenshots: [android-runtime-smoke.png](screenshots/android-runtime-smoke.png) and [android-manual-result.png](screenshots/android-manual-result.png). Docker-backed API, database, authentication, and Android-to-backend journeys were not available in this runtime session.

**2026-12-03 implementation update:** Android Retrofit/OkHttp, bounded timeouts, generic HTTP rejection handling, offline fallback mapping, and loading/error UI state compile and pass 17 JVM tests. APK assembly and lint pass. Backend persistence adapters now cover consents, investigations, devices, incidents, and security scan results in addition to users/sessions. Twenty-six focused backend tests pass. Docker/PostgreSQL migration execution remains unavailable in this Windows environment.

**Reference-aligned UI update (2026-12-03):** The Compose dashboard now uses a clear evidence/posture focal indicator that never invents a score, with Home quick-feature cards and Protection/Scan feature groups arranged in responsive grids. Live visual testing found and fixed a clipped posture-ring label and overly narrow horizontal grid cards; the ring now uses an accessible icon and the grid cards use a compact vertical layout.

**Android verification retry (2026-12-03 17:00):** `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug` passed. A forced fresh run of `:app:testDebugUnitTest --rerun-tasks` passed all 17 tests with zero failures, errors, or skips. ADB reported no connected devices; the configured `sentrynet_test` AVD cannot load because its Google APIs x86_64 system image is missing. Therefore, this run verified compilation/unit behavior/lint but did not install, launch, or interact with the current APK.

**Live Android UI/functionality verification (2026-12-03, V2025 / `a7e230d`):** Rebuilt APK installed and launched; app process remained alive and no fatal app exception appeared in inspected logcat. Home, Protection, Scan, AI assistant, and Settings screens rendered. Device/network posture remained explicitly “Not assessed”; the device-check action was attempted, but no changed assessment state was confirmed. A synthetic suspicious-message sample produced “Review suggested,” and the unavailable-backend notice was visible. A format-only URL check for `https://example` returned “Basic URL format accepted” with reputation “unknown”; the UI stated it did not open the URL or check reputation. The two layout issues found during the first screenshot were corrected and the Scan cards were visually rechecked. Screenshots: [msah-dashboard-2026-12-03.png](screenshots/msah-dashboard-2026-12-03.png), [msah-scan-screen-2026-12-03.png](screenshots/msah-scan-screen-2026-12-03.png), [msah-message-result-2026-12-03.png](screenshots/msah-message-result-2026-12-03.png), and [msah-url-result-2026-12-03.png](screenshots/msah-url-result-2026-12-03.png). Backend-connected workflows, full manual QA, accessibility acceptance, and remaining unavailable features were not verified.

**Live Android UI smoke test (2026-12-03 15:34–15:37):** APK version `0.1.0` was reinstalled and cold-launched on V2025 (`a7e230d`). The app process remained running and no crash was visible in the inspected logcat window. Cold dashboard, Protection, Scan, AI Assistant, and Settings hierarchies were rendered. The suspicious-message preview returned a `Review suggested` local result and displayed `Backend unavailable. Use the local preview or try again later.` The URL preview accepted `http://127.0.0.1/admin` and retained the bounded format-only disclaimer with the same offline fallback. Dark/system/light and English/Telugu controls remained visible in Settings. AI, call, QR, financial, and application capabilities remained explicitly unavailable. Screenshot: [android-live-latest.png](screenshots/android-live-latest.png) and [android-live-message-result.png](screenshots/android-live-message-result.png).

**Production readiness:** Not established. Source rights/approval, retrieval quality, model accuracy/safety, performance, security review, and policy validation remain open.

**Current Android verification (2026-12-03, V2025 / `a7e230d`):** `:app:assembleDebug`, `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:compileDebugAndroidTestKotlin`, and `:app:connectedDebugAndroidTest` passed. The connected suite reported 4 tests, 0 failures, 0 errors, and 0 skips on V2025 (Android 13/API 33). Coverage includes primary-destination availability, local message preview, URL-format preview with unknown reputation/no URL opening, and the available-device-facts dashboard action. The app was reinstalled and exercised to capture current dark/light dashboard, Protection, Scan, Assistant, Settings, message, and URL states; see [UI_SCREENSHOT_CATALOG.md](UI_SCREENSHOT_CATALOG.md). These are focused smoke/regression checks, not full accessibility, security, provider, or backend acceptance.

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

## 2026-12-07 SRS gap remediation run

| Suite | Command | Result |
|---|---|---|
| Backend lint | `.venv/Scripts/ruff.exe check`; `ruff format --check` | Pass (52 files) |
| Backend tests | `docker run --rm --network none -v <backend>:/src:ro -v msah-test-venv:/venv msah-core-api … pytest -q -p no:cacheprovider` | 145 passed |
| Backend runtime | `docker compose build core-api worker`; `docker compose up -d --no-deps core-api worker`; `/health/ready` | All services healthy; 200 |
| Android JVM | `gradlew :app:testDebugUnitTest` | 70 passed. Suites: RiskEngine 6, ThreatRules 14, Posture 11, CallProtection 7, IncidentAndAssistant 7, SecurityAppViewModel 11, ScreeningPolicy 5, LocalPreviewAnalyzer 5, BackendDataSource 4 |
| Android connected | `ANDROID_SERIAL=emulator-5554 gradlew :app:connectedDebugAndroidTest` | 5 passed (API 33 emulator) |
| Android lint | `gradlew :app:lintDebug` | 0 errors, 23 warnings |

Not covered by automation: live call screening with the role granted, camera QR decoding, physical-device runs.

## 2026-12-07 application test session (live backend + emulator)

Backend, live against the Compose stack (`docker exec msah-core-api-1 python <script>`; core-api is not published to the host):

| Area | Result |
|---|---|
| End-to-end API script, 55 checks: health, `/api/v1` versioning, register/verify/refresh rotation and reuse rejection, 401s, message/URL/QR/UPI analysis, 422 validation, private-URL forms, reputation and report idempotency, 429 after 20 reports/day, incidents, investigations through the worker, chat history, dashboard, logout, account deletion | 54 pass. 1 mismatch was a wrong test expectation: delete returns `202 {"status":"deleted"}` by design, not 200 |
| Cross-user isolation (incident read/patch/list, investigation, chat session) | 404 for the other user in every case |
| Posture endpoints | open Wi-Fi high/55; no screen lock moderate/35; risky sideloaded app high/70; healthy device without integrity evidence unknown |
| Account deletion in PostgreSQL | 0 user, incident and investigation rows left; 1 audit row |
| QR parity with Android (same payloads) | `upi://pay…tn=refund collect` moderate/40 on both; `http://192.168.1.10/login` critical/90 on both |

Android, manual run on emulator-5554 (API 33) with the debug build:

| Area | Result |
|---|---|
| Call screening, live | Role granted (`cmd role add-role-holder android.app.role.CALL_SCREENING org.example.mobile 0`). Blocked `+919876543210` in the app (stored masked as `98•••••210`). `adb emu gsm call 9876543210` → telecom `SCREENING_COMPLETED [Reject]` from `ScreeningService`, disconnect cause REJECTED; history shows the masked number, "On your block list", the time and "Blocked". Unknown `8123456789` → `[Allow]` |
| QR from gallery | Camera permission denied → fallback screen offers "Open settings" and "Choose a picture instead". The system photo picker opens with no storage permission. The UPI QR decoded every field and scored moderate/40 with the refund warning. The private-URL QR scored critical/90 and has no open action |
| Open confirmation | "Open in payment app…" shows a dialog with the risk level and the raw payload. "Don't open" is the primary button, and dismissing it keeps the user in the app |

Defects found and fixed in this session:
1. **The keyboard hid the input on Call protection.** `imePadding()` was applied on top of the Scaffold padding without consuming it, so the nav bar and the keyboard were both counted. Fixed with `.consumeWindowInsets(padding)` before `.imePadding()` in `SecurityApplicationContent.kt`.
2. **Home and Protection showed call protection "Off" while the role was held.** The role was checked only on the Calls screen. `SecurityNavigation` now re-checks on every resume.

After the fixes: `gradlew :app:testDebugUnitTest :app:lintDebug :app:installDebug` gave 70 JVM tests passed and lint 0 errors / 23 warnings. `:app:connectedDebugAndroidTest` gave 5 passed. Retested on the emulator: Protection shows "On" after a cold start, and the phone field sits directly above the keyboard.

Not covered: real camera decoding, a physical device, a real carrier call.

## 2026-12-07 open-source infrastructure and account sign-in

| Suite | Command | Result |
|---|---|---|
| Backend lint | `ruff check`; `ruff format --check` | Pass (54 files) |
| Backend tests | `docker run --rm --network none … msah-core-api … pytest -p no:cacheprovider` (test venv synced with `uv sync --frozen`) | 168 passed (23 new in `test_durable_identity_and_storage.py`) |
| Compose | `docker compose build`; `docker compose up -d`; `alembic upgrade head` | 9 services healthy. Readiness through the gateway: `database`, `cache`, `object_storage` all true |
| Gateway | `curl` from the host | `/health/*` and `/api/v1/status` return 200. `/docs`, `/openapi.json`, `/api/v1/admin/audit` and `/` return 404. A 2 MB body returns 413. Security headers are present |
| Object storage, live | boto3 against SeaweedFS through `shared.object_storage` | put/get/missing work. Account deletion via the API removed 3 of the user's objects and kept another user's object |
| Restart durability, live | Register → restart core-api → sign in, verify, refresh | Duplicate registration 409, login 202, verify 200, refresh 200, reuse of the old refresh token 401 |
| API regression | `e2e.py` from the host through the gateway | 54/55. The one miss is the known test expectation of 200 for delete, which returns 202 |
| Android JVM | `gradlew :app:testDebugUnitTest` | 96 passed (new: AccountRules 7, AccountRepository 11, AccountViewModel 8) |
| Android connected | `gradlew :app:connectedDebugAndroidTest` (emulator-5554, API 33) | 5 passed |
| Android lint | `gradlew :app:lintDebug` | 0 errors, 24 warnings (one new NewerVersionAvailable for test-only kotlinx-coroutines-test 1.9.0, pinned to the resolved coroutines version) |
| Release variant | `gradlew :app:compileReleaseKotlin :app:processReleaseResources` | Compiles. `BACKEND_BASE_URL` is empty, and the network config allows no cleartext |

Manual UI run on the emulator against the live stack:
1. Onboarding (4 steps).
2. Settings shows "Accounts: local development server".
3. Create account: a weak password is shown on the field; the code is masked as `as•••@example.invalid`; a wrong code shows a correctable error; the right code signs in with "Account created".
4. A wrong password gives a generic credentials error.
5. The session survives an app kill plus a core-api restart. The refresh token on disk is ciphertext (124-character base64 value).
6. Sign out.
7. A mobile-number account is created as `+919876501234` and displayed as `+91 98765 01234`.
8. Account deletion asks for confirmation; the PostgreSQL user count went from 1 to 0.
9. Offline: with the gateway stopped, "Can't reach the server"; retry works after restart.
10. Telugu and dark-theme screens reviewed.

Defects found and fixed in this run:
1. **Core API could not be reached from the host or emulator.** It was attached only to an `internal` network, so Docker never published its port. Fixed with the gateway on a separate `edge` network.
2. **Accounts and refresh sessions were lost on a Core API restart.** Login, duplicate checks, refresh and logout read only the in-memory cache. They now fall back to PostgreSQL.
3. **One mistyped verification code destroyed the challenge**, so "try again" could never succeed. Challenges now allow 5 attempts within 10 minutes.
4. **Errors appeared twice** (field hint and form error). Field errors now show only on their field.
5. **A phone-only account showed its number twice.**
6. **Re-tapping the current bottom tab from a sub-page restored the sub-page** instead of the tab's top page.
7. **Dark app theme on a light phone left dark status-bar icons on a dark bar.** System bar styles now follow the app theme.
8. **The SeaweedFS container failed to start** under `cap_drop: ALL` as root. It now runs as the image's `seaweed` user (1000).

Test users left in the development database: `asha.tester@example.invalid` / `Tester-pass-2026` (English) and `+919876501234` / `Ravi-test-pass-26` (Telugu). Verification code `1234`. Development only.

### 2026-12-07 physical device run (Android 13, API 33, security patch 2023-10-01)

Setup: `adb reverse tcp:8000 tcp:8000`; `gradlew :app:installDebug -PbackendBaseUrl=http://127.0.0.1:8000` (debug network config allows cleartext only to 127.0.0.1 / 10.0.2.2).

| Check | Result |
|---|---|
| `gradlew :app:connectedDebugAndroidTest` on the phone | 6/6 passed (includes new `homeTabLeavesPagesOpenedFromHome`) |
| Onboarding → dashboard | Renders correctly at 1080×2400 |
| Device security | Score 30 / High risk. The reasons are accurate: patch older than a year, developer options and USB debugging on (needed for this test). Root/emulator indicators OK, screen lock OK |
| Message check | KYC/OTP scam message → Critical risk with three warning signs; only type and result are listed in Recent checks |
| Account over USB | Sign in, masked-identifier code screen, code `1234`, profile, session kept after force-stop, sign out all passed |

Defect found on the device and fixed: tapping **Home** on a page opened from Home (for example Device security via "Review device") did nothing. The tab navigation saved that page under the start destination and immediately restored it. `navigateToMainDestination` now pops back to the start destination for the Home tab.

Observed, not app defects:
- Typing with `adb input text` through Gboard inserts a space after "." (auto-space), so `bit.ly` became `bit. ly` in the field before the app read it. Pasted text is unaffected.
- Google Password Manager offered to save the test password; this was declined.

### 2026-12-07 one-time code privacy guide (physical phone)

| Check | Result |
|---|---|
| `gradlew :app:testDebugUnitTest` | 101 passed (new `OtpPrivacyRulesTest`: 5) |
| `gradlew :app:lintDebug` | 0 errors, 24 warnings (unchanged) |
| `gradlew :app:connectedDebugAndroidTest` (phone) | 7/7 passed (new `oneTimeCodeGuideShowsStatusAndSteps`) |
| Status on the phone after `settings put secure lock_screen_allow_private_notifications 0` | Protected; Screen lock On; Message text Hidden. The platform setting is readable on this vivo build |
| "Open lock screen settings" | Opens `LockScreenSettingsActivity` ("Show sensitive content only when unlocked") |
| "Open Settings" | Opens the Settings home page. vivo `VivoSecretAndAppEncryption` is not exported, so no app can open it directly |
| "Shown → Needs attention" on the device | Not exercised on the phone, to avoid weakening the user's setting. Covered by unit tests |

### 2026-12-08 visual refresh

| Check | Result |
|---|---|
| `gradlew :app:testDebugUnitTest` | 101 passed |
| `gradlew :app:lintDebug` | 0 errors, 24 warnings (unchanged; none in new files) |
| `gradlew :app:connectedDebugAndroidTest` (physical phone, Android 13) | 8/8 passed after fixing two errors in the new test itself: a duplicate "Recent checks" text, and scrolling inside the horizontal pager |
| Manual on the phone | Onboarding, Home (light, dark, Telugu), Scan tab (dark) and Threat details (Critical) reviewed. Fixed unequal hero stat heights when a Telugu label wraps. Theme and language were restored to System default afterwards |

## 2026-12-08 Offline mode

| Check | Result |
|---|---|
| `gradlew :app:testDebugUnitTest` | 105 passed (4 new) |
| `gradlew :app:lintDebug` | 0 errors, 24 warnings (one new `UseKtx` warning was fixed) |
| `gradlew :app:connectedDebugAndroidTest` (physical phone Android 13 + emulator) | 9/9 passed on each |
| Manual on the phone | Settings switch, "Accounts: paused by Offline mode" text and Home banner reviewed. Offline mode was turned off again afterwards |

## 2026-12-08 Offline-only version and ZXing

| Check | Result |
|---|---|
| `gradlew :app:testOnlineDebugUnitTest :app:testOfflineDebugUnitTest` | 111 passed in each |
| `gradlew :app:lintOnlineDebug :app:lintOfflineDebug` | 0 errors, 23 warnings in each |
| `gradlew :app:assembleOnlineRelease :app:assembleOfflineRelease` + `aapt dump permissions` | Offline APK has no INTERNET; online has INTERNET; no datatransport, firebase or mlkit entries in either merged manifest |
| `gradlew :app:connectedOnlineDebugAndroidTest :app:connectedOfflineDebugAndroidTest` (phone Android 13 + emulator) | Each run: 10 tests, 0 failures, 1 skipped (the other flavour's test). The first offline run failed in `cleanLinkIsUnknownAndNeedsConfirmationBeforeOpening`: the test tapped an off-screen tile. Fixed by scrolling to the tile first |
| Manual (emulator, offline flavour) | Picked a generated UPI QR image and saw the correct payee, name and amount. Settings showed the switch locked on and "Accounts: not in the offline version" |
| Phone install after the tests | Not done: the phone reported `unauthorized` to adb (USB debugging prompt pending) |

## 2026-12-08 Home-network (LAN) HTTPS deployment

| Check | Result |
|---|---|
| `scripts/lan-gateway.ps1 -LanHost 192.168.1.3` | Stack healthy; gateway published on `127.0.0.1:8000` and `192.168.1.3:8443`; root CA exported |
| HTTPS from the PC with the dev CA (Python `ssl`) | `/health/live` 200, `/health/ready` 200 (database, cache, object storage true), `/docs` 404, `/api/v1/admin/x` 404 |
| HTTPS without the dev CA | Rejected (certificate verification failed) |
| `http://192.168.1.3:8000` | Connection refused (plain HTTP no longer on the network) |
| `generateDevNetworkSecurityConfig` with `http://192.168.1.3:8000` | Build fails with the HTTPS-required message |
| Online debug APK (`aapt dump xmltree`) | Generated config has a LAN domain with the dev trust anchor; `res/raw/dev_backend_ca.crt` packaged |
| Physical phone over Wi-Fi, `adb reverse` removed | Port 8443 reachable; created test account `wifi-test@example.invalid`, verified with the development code, and saw "Account created. You're signed in." The Google Password Manager save prompt was declined |

## 2026-12-08 UI refresh part 2

| Check | Result |
|---|---|
| `gradlew :app:testOnlineDebugUnitTest :app:testOfflineDebugUnitTest` | 114 passed in each (3 new in `WarningSpansTest`) |
| `gradlew :app:lintOnlineDebug :app:lintOfflineDebug` | 0 errors, 23 warnings. Two new warnings (modifier order) were fixed, and two strings left unused by the change were removed |
| `gradlew :app:connectedOnlineDebugAndroidTest :app:connectedOfflineDebugAndroidTest` (phone + emulator, LAN HTTPS backend) | 11 tests, 0 failures, 1 skipped per run. Earlier runs failed for three reasons, all fixed: a hero title duplicated the top-bar title (titles changed); the emulator test tapped "Check locally" below the fold (now scrolls); and an assertion ran before the transition settled (now waits) |
| Manual on the phone | Check screen hero and example button; result with "Do this first", numbered steps and highlighted phrases (URGENT, bank, verify, KYC); Call protection hero with counts; Settings badges; Incidents illustrated empty state; Assistant hero |

## 2026-12-08 console-style UI

| Command | Result |
| --- | --- |
| `./gradlew :app:testOnlineDebugUnitTest :app:testOfflineDebugUnitTest` | 114 tests, 0 failures each |
| `./gradlew :app:lintOnlineDebug :app:lintOfflineDebug` | 0 errors, 23 warnings each. A new `UnusedResources` warning (`quick_actions_title`) was fixed by reusing the string on the Scan tab. |
| `ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedOnlineDebugAndroidTest :app:connectedOfflineDebugAndroidTest` | **First run:** 3 failures (online) and 4 failures (offline). The tests asserted the old Home layout: "Quick actions" heading, mixed-case "Device security", and the tips position. One offline run also hit the 5 s wait for "Critical risk". **After the fixes:** 11 run, 0 failures, 1 skipped for each version. Fixes: tests updated to "Check something", case-insensitive label match, scroll to the 1930 card for the tips, and the wait raised to 10 s. |
| Physical phone (vivo, Android 13) | Both versions installed. Light and dark screenshots reviewed. Connected tests not rerun on the phone. |

## 2026-12-08 UI improvements, round 4

| Command | Result |
| --- | --- |
| `./gradlew :app:testOnlineDebugUnitTest :app:testOfflineDebugUnitTest` | 117 tests, 0 failures each (3 new in `ProtectionTallyTest`) |
| `./gradlew :app:lintOnlineDebug :app:lintOfflineDebug` | 0 errors, 23 warnings each. A new `PluralsCandidate` warning on the summary bar's screen-reader text was fixed by rewording it. |
| `ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedOnlineDebugAndroidTest :app:connectedOfflineDebugAndroidTest` | 11 run, 0 failures, 1 skipped for each version |
| Emulator, manual | Light and dark screenshots: Protection center (summary and rows), Check screen (segmented selector), Result (step badges). |
| Physical phone | Both versions reinstalled with the LAN HTTPS backend settings. Connected tests not run on the phone. |

## 2026-12-08 UI improvements, round 5

| Command | Result |
| --- | --- |
| `./gradlew :app:testOnlineDebugUnitTest :app:testOfflineDebugUnitTest` | 117 tests, 0 failures each |
| `./gradlew :app:lintOnlineDebug :app:lintOfflineDebug` | 0 errors, 23 warnings each |
| `ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedOnlineDebugAndroidTest :app:connectedOfflineDebugAndroidTest` | 11 run, 0 failures, 1 skipped for each version |
| Emulator, manual | Assistant "Try asking" list (light). Settings segmented selectors (light and dark); the first attempt had uneven segment heights from the check icon, which was fixed. Device detail (light) and Network detail (dark) headers. |
| Physical phone | Both versions reinstalled with the LAN HTTPS backend settings. Connected tests not run on the phone. |

## 2026-12-10 re-verification (no code changes)

| Command | Result |
| --- | --- |
| `docker run --rm --network none … msah-core-api … pytest -q -p no:cacheprovider` (current `backend/` mounted read-only, test venv synced offline with `uv sync --frozen --group dev`) | 168 passed |
| `ruff check src tests`; `ruff format --check src tests` | All checks passed; 48 files already formatted |
| `docker compose ps` after Docker Desktop restart | 8 services healthy: ai-service, core-api, gateway, object-storage, ollama, postgres, redis, worker. Images were not rebuilt |
| `./gradlew :app:testOnlineDebugUnitTest :app:testOfflineDebugUnitTest` (`ANDROID_HOME` set to the user-profile SDK; there is no `local.properties`) | 117 tests, 0 failures each |
| `./gradlew :app:lintOnlineDebug :app:lintOfflineDebug` | 0 errors, 23 warnings each (lint analysis was up to date in Gradle, so inputs are unchanged since the last lint run) |
| `ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedOnlineDebugAndroidTest :app:connectedOfflineDebugAndroidTest` (AVD `sentrynet_test`, API 33) | 11 run, 0 failures, 1 skipped for each version (the skip is the other version's test). |
| Physical phone V2025 (`a7e230d`, Android 13): `ANDROID_SERIAL=a7e230d ./gradlew :app:installOnlineDebug :app:installOnlineDebugAndroidTest :app:installOfflineDebug :app:installOfflineDebugAndroidTest -PbackendBaseUrl=https://192.168.1.3:8443 -PbackendCa=dev-ca/lan-root.crt`, then `adb shell am instrument -w -r <package>.test/androidx.test.runner.AndroidJUnitRunner` for each version | `OK (11 tests)` for each version, with 1 assumption skip each (the other version's test). The tests were run without Gradle's connected task, so the apps were not uninstalled and their data was kept. Both versions now carry the current code and the LAN HTTPS backend settings |

## 2026-12-14 free alternatives to paid services

| Command | Result |
| --- | --- |
| `docker run --rm --network none … msah-core-api … pytest -p no:cacheprovider` (dev tools in a reusable `msah-test-venv` volume) | 233 passed (168 before; 65 new: `test_threat_feeds.py` 27, `test_file_scan_and_push.py` 30, `test_free_alternatives_auth_metrics.py` 8) |
| `ruff check src tests`; `ruff format --check src tests migrations` | All checks passed; 64 files formatted |
| `uv lock` in a `python:3.12-slim-bookworm` container | Added only apkinspector 1.4.0, prometheus-client 0.26.0, yara-python 4.5.4 |
| `docker compose config --quiet`, with and without all four new profiles | Valid |
| `caddy validate` for `Caddyfile` and `Caddyfile.lan` (with `LAN_HOST` set) | Valid |
| `docker compose exec core-api alembic upgrade head` | `0006_free_service_alternatives (head)` |
| Live: register through the gateway with `VERIFICATION_CODE_DELIVERY=email` | 202 `delivery: email`; 6-digit code found in Mailpit; `1234` rejected (422); real code verified. Core API logs contain no email address. |
| Live: `GET /metrics` through the gateway | 404 (internal only) |
| Live: profile `monitoring` | Prometheus healthy; Grafana query returned per-route counters; "Application overview" dashboard provisioned |
| Live: profile `push`, `PUSH_ENABLED=true` | Endpoint registered (201); `http://169.254.169.254/…` rejected (422); creating an incident delivered `{"v":1,"type":"incident"}` to the ntfy topic and nothing else |
| Live: `THREAT_FEEDS_ENABLED=phishing_database`, `feed-importer --once` | phish.co.za returned 503, so the GitHub copy was made primary (mirror fallback added and tested); 392,617 domains imported; `threat_sources` row records the MIT licence; a listed domain's URL check included `phishing_database` evidence. Temporary local test CSV and its rows were removed afterwards. |
| Live: profile `file-scanning`, `FILE_SCAN_ENABLED=true` | ClamAV loaded about 3.6 million signatures (about 1 GB RAM). EICAR: `malicious` from ClamAV and YARA. Text and 3 MB random files: `unknown`, status `completed`. Missing consent: 422. 90 MB debug APK rejected at the gateway (over 21 MB). A 13.7 KB archive with the app's real binary manifest: `apk`, package decoded, all engines ok. |
| `./gradlew :app:testOnlineDebugUnitTest :app:testOfflineDebugUnitTest` | 125 tests, 0 failures each (117 before) |
| `./gradlew :app:assembleOnlineDebug :app:assembleOfflineDebug :app:lintOnlineDebug :app:lintOfflineDebug` | Built; lint 0 errors, 23 warnings each (unchanged) |
| `aapt dump permissions` on both debug APKs | Online: INTERNET, POST_NOTIFICATIONS, WAKE_LOCK, UnifiedPush components present. Offline: none of these, and no UnifiedPush components. |
| `ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedOnlineDebugAndroidTest :app:connectedOfflineDebugAndroidTest` (AVD `sentrynet_test`, API 33) | 11 run, 0 failures, 1 skipped each (the other version's test) |

Not run: push on a device with a UnifiedPush distributor installed; live abuse.ch and OpenPhish imports; physical phone.

**Visual review and fixes (emulator, online debug build).** The Settings alerts row, the email-code verify screen (masked address, local mail viewer hint) and the signed-in account card were checked by screenshot. Two problems were found and fixed: (1) the alerts switch asked for notification permission before checking sign-in; `PushRegistrar.readyToEnable()` now checks offline mode and sign-in first, and the permission is asked only after both pass. (2) The Privacy permissions text (EN/TE) did not mention notifications; it now does.

| Command / check | Result |
|---|---|
| `./gradlew :app:testOnlineDebugUnitTest :app:testOfflineDebugUnitTest :app:lintOnlineDebug :app:lintOfflineDebug` | 125 tests, 0 failures each; lint 0 errors, 23 warnings each (unchanged) |
| Emulator, app data cleared, signed out, notification permission revoked: tap "Alerts on this phone" | No permission dialog; "Sign in to your account first." shown. Privacy text lists notifications |

Not rerun after this fix: connected tests; the signed-in path with a UnifiedPush distributor installed.

## 2026-12-14 UI update (new screens, refinement, polish)

| Command / check | Result |
|---|---|
| `./gradlew :app:testOnlineDebugUnitTest :app:testOfflineDebugUnitTest` | 141 tests, 0 failures each (125 before; 16 new: repository alerts/file-scan mapping, view models, alert time parsing) |
| `./gradlew :app:lintOnlineDebug :app:lintOfflineDebug` | 0 errors, 23 warnings each (unchanged) |
| `ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedOnlineDebugAndroidTest :app:connectedOfflineDebugAndroidTest` | Offline: 11 run, 0 failures, 1 skipped. Online: first run, 10 failures. The app kept the Telugu language from manual testing, so English text checks failed. After a clean install: 1 timeout (`scamMessageIsCriticalAndOffersHelpline`, 10 s wait for the backend analysis). Rerun: 11 run, 0 failures, 1 skipped |
| Emulator, live backend with `FILE_SCAN_ENABLED=true` and profile `file-scanning`, signed-in test account | EICAR file: "Known malware found" (ClamAV `Eicar-Test-Signature`, YARA `eicar_test_file`). Plain text file: "No known threats found", with the not-proof-of-safety note. The scan created a security alert, which the Notifications screen listed with its time |
| Notification intent (`--ez org.example.mobile.extra.OPEN_ALERTS true`) | Opens the Notifications screen |
| Screenshots: EN light/dark, TE light/dark | Reviewed. Fixed: faint "off" switches, stale "Not connected" on the Notifications row, the "Notification center" name, alert times not shown, and tab switching that reopened Account |

Not run: APK upload from a phone, push delivery with a distributor app, large-font layouts, physical phone. After the checks the backend was restored to defaults (file scanning off, ClamAV stopped).


## 2026-12-14 Design A redesign

| Command / check | Result |
|---|---|
| `./gradlew :app:testOnlineDebugUnitTest :app:testOfflineDebugUnitTest` | 141 tests, 0 failures each |
| `./gradlew :app:lintOnlineDebug :app:lintOfflineDebug` | 0 errors, 23 warnings each (29 before the unused strings were removed) |
| Instrumented tests on the emulator (`adb install` + `am instrument`), online and offline | OK (11 tests) each, after two test updates: Home now asserts the One-time codes tile and the 1930 banner instead of the removed "Open incidents" tile; the tip-carousel check no longer uses `performScrollTo` inside the horizontal pager; "Check something" is scrolled into view (the offline banner pushes it down) |
| `./gradlew connectedOnlineDebugAndroidTest` (first attempt) | 1 failure per device (tip check, fixed above). It also ran on the connected physical phone and uninstalled the online app there, as AGP does after connected tests. The app was reinstalled on the phone with the LAN settings; its local preferences and onboarding state were lost (it was signed out) |
| Screenshots on the emulator: EN light, EN dark (Home, Scan, Settings, scam result), TE light | Reviewed. Fixed: the 1930 banner was cramped in Telugu (button moved under the text); `uiautomator dump` intermittently failed because animations recomposed every frame (reads moved into the draw phase) |

Not run: large fonts, TalkBack, "Remove animations" on a device, the phone's screenshot tour with this build.

## 2026-12-14 iPhone-style blend (connected phone only)

| Command / check | Result |
|---|---|
| `./gradlew :app:testOnlineDebugUnitTest :app:testOfflineDebugUnitTest` | 141 tests, 0 failures each |
| `./gradlew :app:lintOnlineDebug :app:lintOfflineDebug` | 0 errors, 23 warnings each (two new warnings fixed: non-lambda offset, unused `action_back`) |
| Phone V2025 (Android 13), `adb install -r` + `am instrument`, offline version | OK (11 tests) |
| Phone V2025, online version | First run: 1 failure (`offlineModePausesSignInAndKeepsChecksWorking`, 10 s wait for "Critical risk"). Run alone: OK. Full rerun: OK (11 tests) |
| Phone screenshot walk-through: welcome (light status icons fixed during the walk-through), Home, message check, threat details, protection center, assistant (one suggestion), settings, device security; dark mode on Home, Protection, Settings | Reviewed. The online app's data was cleared with `pm clear` to show the welcome pages (it held only the onboarding flag and default settings; signed out). The theme was set back to System default afterwards |

The emulator was not used (owner instruction).
