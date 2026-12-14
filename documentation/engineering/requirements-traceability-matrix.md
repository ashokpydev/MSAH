# Requirements traceability matrix

**Baseline:** the 11 draft PDFs in `documentation/source_documents/`, especially the SRS v1.0 (2 Dec 2026), testing strategy, API specification, and engineering design baselines. These sources state that targets and implementation choices require approval.

**Status meanings:** `Foundation` means only reusable structure or a bounded invariant exists; it is not a completed user-facing capability. `Not started` means no implementation is claimed. No row implies production readiness.

| Requirement IDs / source | Foundation component | Verification / trace | Status |
|---|---|---|---|
| AUTH-001..010 (SRS pp. 4, 20) | Registration, development challenge verification, token, consent and deletion foundations exist; durable identity lifecycle remains incomplete. Access-token decoding rejects expired, oversized and malformed claims. | `backend/tests/test_auth.py`: 24 supplemental host tests passed on 2026-12-04. Container runtime and complete T01/T02/T12 acceptance remain unverified this session. | Partial foundation |
| CALL-001..014 (SRS pp. 4–5; threat model TM-04/TM-12) | Android `ScreeningService` (`CallScreeningService`, user-granted `ROLE_CALL_SCREENING`) screens incoming calls on an executor, fails open, and applies `CallScreener` + `ScreeningPolicy` against an encrypted local block/allow list. User-blocked numbers are rejected with a reason; verified-spam blocking is opt-in; unknown numbers are never blocked. Masked 30-day screening history, local spam reports. Backend `/calls/reputation`, idempotent rate-limited `/calls/report`, unsigned `/threats/delta`. No licensed reputation feed or signed snapshot. | `CallProtectionTest` (7), `ScreeningPolicyTest` (5), ViewModel number tests; backend `test_api_v1_flows.py`. Role grant and live call screening not exercised on a device. T03–T05 open. | Partial |
| SMS-001..010 (SRS p. 5) | Manual/share-sheet message check on-device (`ThreatRules.assessMessage`, mirrored in backend) with English/Telugu rules for urgency, credentials, financial, job/lottery, digital arrest, investment, fake customer care, remote access and injected instructions; whole-word matching for Latin terms; secrets masked. No SMS permission or inbox access. | `ThreatRulesTest` (14), backend `test_risk_and_rules.py`; connected test `scamMessageIsCriticalAndOffersHelpline`. | Partial |
| FIN-001..012 (SRS pp. 5–6) | UPI ID and `upi://` link checks (invalid VPA, collect request, refund/prize trap, credential words, large/invalid amounts); payee/amount shown before any payment app opens; 1930 guidance for financial results. No bank/PSP integration, transaction monitoring or account access. | `ThreatRulesTest` UPI cases; backend UPI tests. T08 partially covered. | Partial |
| URL-001..012 (SRS p. 6) | On-device and backend URL rules: private/reserved/integer-IP rejection, brand impersonation, punycode, complex host, suspicious TLD, shortener, action words, http, `@` obfuscation. No fetching or redirect following. Clean URLs stay unknown (no reputation source). Links open only after a confirmation dialog. | `ThreatRulesTest`; backend T07 cases; connected test `cleanLinkIsUnknownAndNeedsConfirmationBeforeOpening`. External reputation and redirect checks unimplemented. | Partial |
| QR-001..007 (SRS p. 7) | CameraX 1.6.2 preview + ZXing core 3.5.4 (on-device, no telemetry; replaced ML Kit on 2026-12-08) with gallery picker, torch and permission-denied state. Decoded payload is classified (URL/UPI/Wi-Fi/text/other scheme) and shown before anything is opened; Wi-Fi passwords are never displayed. | `ThreatRulesTest` QR cases; `QrDecoderTest` (frame with padded rows, inverted, Unicode, picked-image pixels, invalid input); backend QR tests. Picked-image decode verified manually on the emulator. Live camera decode not covered by automated tests (emulator has no real camera input). | Partial |
| APP-001..012 (SRS p. 7) | Android inventory of launcher-visible apps (via `<queries>`, no QUERY_ALL_PACKAGES): granted sensitive permissions, accessibility services, device admins, install source; `AppPrivacy` scoring capped below critical; links to system app settings and uninstall (Android confirms). No APK upload, execution or reputation feed. | `PostureTest` app cases; backend `assess_app_metadata` tests. | Partial |
| DEV-001..010 (SRS pp. 7–8) | Device posture on Android: OS support, patch age (>180/>365 days), screen lock, root/emulator indicators, developer options, USB debugging; any unknown check keeps the score unknown; fix buttons open the relevant settings. No Play Integrity/hardware attestation. | `PostureTest` (11 total); connected test `deviceReviewListsChecks`; emulator screenshot shows expected indicators. | Partial |
| NET-001..009 (SRS p. 8) | Wi-Fi security type (API 31+), validated-internet flag and VPN transport read from connectivity APIs; open/WEP/WPA/unvalidated findings. No traffic inspection; VPN service not provided. | `PostureTest` network cases; backend network tests. | Partial |
| AI-001..015 (SRS pp. 8–9) | Backend: private AI service with local-only Ollama behind service auth; `/ai/chat` persists per-session history (owner-checked), passes it to the model as untrusted context, uses a configurable timeout and falls back to deterministic guidance (`ai_unavailable`) or a clarifying question. Android: deterministic on-device assistant (reviewed topic answers plus rule assessment of pasted content); no model on the device, no chat retention. An LLM never makes risk, blocking or payment decisions. | Backend RAG/chat tests; `IncidentAndAssistantTest` assistant cases. Production model evaluation pending. | Partial foundation |
| AGT-001..015 (SRS pp. 10–11; LLD p. 2) | Typed StateGraph, conditional specialist routing, structured response validation, recursion bound, and deterministic no-provider fallback. Parallel agents, durable checkpointing, per-user state, budgets/telemetry, human approval, and production tools are absent. | Python graph tests exercise routing and unknown-evidence output. Remaining acceptance tests: T06, T10, T15. | Foundation |
| RAG-001..015 (SRS pp. 11–13) | Authenticated bounded text/HTML ingestion and PDF text extraction (2 MiB, 50 pages, 120,000 extracted characters) store source metadata and embeddings in PostgreSQL. PDF OCR is not implemented. pgvector cosine and full-text results are combined by reciprocal-rank fusion; retrieval is restricted to active, explicitly approved sources, and model citations are checked against retrieved chunks. No corpus is preloaded and URLs are never fetched. | 51 backend tests pass. Migration 0004, synthetic text ingestion/retrieval/citation via Core chat, synthetic PDF extraction/vector persistence/deletion, and empty-corpus abstention were verified in Compose. Retrieval quality and source legality are unverified. | Partial foundation |
| Threat intelligence engine (SRS p. 13) | Provider protocol and explicit fixture-only mock; no real supplier, feed, signature, reputation endpoint, or ingestion job. | Unit tests confirm unknown by default and fixture provenance. | Foundation |
| Risk engine / acceptance (SRS pp. 13, 23–24) | SRS §9 weighted model in `backend/src/shared/risk.py` and Android `RiskEngine`: weights 0.40/0.30/0.20/0.10 renormalised over available evidence, thresholds 25/50/75, half-up rounding, `evidence_coverage` (not a probability), version `srs-s9-weighted-v1-uncalibrated`. No evidence = unknown. Weights are uncalibrated draft values. | `RiskEngineTest` (worked example = 66) and backend equivalent. Calibration on labelled data outstanding. | Partial |
| INC-001..008 (SRS p. 9) | Android incident records (Keystore AES-GCM encrypted, on-device) with per-type ordered recovery checklists, 1930 dial and portal actions, share-summary, resolve/reopen/delete; backend incident CRUD with recovery guidance and PostgreSQL reads. Nothing is reported on the user's behalf. | `IncidentAndAssistantTest`, ViewModel incident test, connected `incidentCanBeStartedWithChecklist`, backend flow tests. | Partial |
| SEC-001..024 (SRS pp. 19–20) | Previous scaffolding plus: Android local data (call lists, history, reports, incidents) encrypted with a Keystore AES-256-GCM key; user-initiated local deletion; durable account deletion with tombstone and audit row; secrets masked before display/storage; QR/link/payment opening requires confirmation. TLS, RBAC, secret management, signed feeds and a security review remain open. | ViewModel deletion test, backend deletion verified against PostgreSQL. | Partial foundation |
| API contract (SRS pp. 16–17; API spec pp. 1–2) | All business routes under `/api/v1`; idempotency on reports/investigations; daily report limit. Pagination and a frozen generated contract remain open. See `documentation/API_SPECIFICATION.md`. | Backend tests use `/api/v1` paths. | Partial foundation |
| Data model (SRS pp. 17–18; DB design pp. 1–2) | PostgreSQL + pgvector, async DB connectivity, Alembic migrations 0001–0005, approved-source metadata, vector embeddings, full-text search, RLS/lifecycle foundations, and PostgreSQL adapters for core users/sessions/devices/incidents. Business stores remain partly process-local pending repository expansion. | Migration 0005 is compiled but Docker/PostgreSQL runtime application remains unverified. Core memory fallback passed 26 focused tests. | Partial foundation |
| Worker and queue (HLD p. 1; deployment p. 1) | Celery `process_investigation` runs the deterministic analysis and persists the result to PostgreSQL; core-api pings Redis before dispatch and falls back inline. No durable outbox, SQS or dead-letter policy. | `test_worker.py`; live Compose run completed an investigation (critical, 81). | Partial foundation |
| UI/UX (SRS pp. 18–19; UI/UX design pp. 1–2) | Rebuilt Compose UI: dashboard with device score ring, quick actions, protection status, recent checks (content-free) and 1930 card; scan centre; message/link/UPI check; threat details with findings, actions, decoded content and open-confirmation; QR scanner; call protection; device, network and app-privacy screens; incidents; deterministic on-device assistant; settings with local-data deletion. English and Telugu (Telugu pending native review). | 70 JVM tests, 5 connected tests on emulator (API 33), lint 0 errors; screenshots reviewed in English and Telugu. Full accessibility audit and device matrix outstanding. | Partial |
| NFR, AI evaluation, operations (SRS pp. 19, 21–22; testing strategy pp. 1–2) | Health endpoints, structured metadata-only request logging, CI and focused unit tests scaffolded. No load, latency, battery, availability, recovery, or AI accuracy measurements. | No numerical SRS target has been measured. | Foundation |
| Family, subscription, admin, cloud deployment (SRS pp. 18, 22–25; deployment pp. 1–2) | Family groups, explicit consent/revocation and mock free/premium/family entitlements exist; admin moderation/audit placeholders and backup scripts exist. Real billing, cloud, VPN and family surveillance remain disabled. | 34 pytest tests cover family/subscription/admin foundations; production deployment remains blocked. | Partial foundation |

## Traceability rules

1. Link each future implementation PR/story to its source requirement IDs and focused test identifiers.
2. Keep unknown results distinct from low-risk or safe results.
3. Update status only after the referenced tests have actually run; preserve environment limitations and failed checks in the implementation status record.
4. The test case identifiers T01–T18 are from the supplied testing-strategy PDF; they are future acceptance cases unless explicitly covered above.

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

## 2026-12-07 SRS gap remediation

- Implemented the SRS §9 risk model in backend and Android, with no evidence meaning unknown. The gap analysis found these previous defects, now fixed: QR and device results defaulting to "low"; a QR private-address substring check; fixed placeholder scores and confidence; investigations stuck in "queued"; reads served only from memory; account deletion skipping PostgreSQL; chat without history and with a 180-second timeout; routes outside `/api/v1`; logout awaiting while holding a lock.
- Rule terms now match as whole words for Latin script ("pin" no longer matches "shopping") in both engines; Telugu terms keep substring matching.
- Android gained the protection features listed in the rows above. Room was not adopted: local records use a Keystore-encrypted SharedPreferences store (`SecureStore`), which is a documented deviation from the SRS data-layer suggestion and should be reviewed before schema-heavy features.
- Still approval-gated and not implemented: licensed reputation/threat feeds and signed snapshots, AWS/SQS/S3/Terraform deployment, billing, VPN, production identity provider and OTP delivery, FCM push, file/APK upload scanning (`/files/scan`), admin portal, Play Integrity attestation.

## 2026-12-07 development infrastructure and accounts

- Deployment architecture (proposed AWS topology): open-source development stand-ins are in place (ADR-11, `local-cloud-alternatives.md`):
  - Caddy gateway for WAF/ALB;
  - Valkey for ElastiCache;
  - SeaweedFS behind the S3 API for S3;
  - Celery on Valkey for SQS;
  - `.env` for Secrets Manager.
  Status: implemented for development and verified in Compose. AWS deployment, SQS migration, observability stack and Terraform/OpenTofu are not implemented.
- AUTH (registration, verification, sign-in, session management, account deletion):
  - Android debug builds now sign in against the development server (ADR-12).
  - The backend keeps accounts and refresh sessions across restarts, allows correction of a mistyped code (5 attempts, 10-minute lifetime), and purges user objects on deletion.
  - Status: development implementation, tested (backend 168 tests, Android 96 unit + 5 connected) and exercised manually on the emulator.
  - Production identity provider, OTP delivery, MFA and biometric unlock remain approval-gated.


## 2026-12-07 one-time code privacy (user request, not in the SRS draft)

- **USR-OTP-01.** "When I receive an OTP it should be masked until I enter the PIN; autofill only when I explicitly allow it."
  - Delivered as option 1, using the phone's own controls without SMS access.
  - New screen: Protection → One-time codes (`OtpPrivacyScreen`).
  - Reads `KeyguardManager.isDeviceSecure` and the platform lock-screen notification settings.
  - Status is `unknown` when a value is unreadable.
  - Guides the user to hide sensitive lock-screen content, lock the messaging app with the vendor app lock, and allow SMS autofill only through Android's consent prompt.
- **Tests.** `OtpPrivacyRulesTest` (5) and the connected test `oneTimeCodeGuideShowsStatusAndSteps`. Verified manually on a physical Android 13 phone.
- **Not delivered (option 2, approval required).** A default-SMS-app OTP vault would need SMS permissions. That conflicts with the current rule against reading private messages and needs a product, privacy and Play-policy decision.

## 2026-12-08 offline use (user request, not in the SRS draft)

- **USR-OFF-01.** "If a user wants the application offline, provide the basic functions without any server or online storage."
  - User-controlled Offline mode setting. While it is on, the app sends no requests to its server, and account features are paused, not emulated.
  - All on-phone protection features stay available.
  - Code: `core/domain/OfflineMode.kt`, `BackendAccountRepository(offlineMode)`, `AccountViewModel(offlineMode)`, `ui/components/OfflineComponents.kt`.
- **Tests.**
  - `AccountRepositoryTest.offlineModeSendsNothingAndSignOutStaysOnThePhone`.
  - `AccountViewModelTest.offlineModePausesTheAccountAndResumesTheSavedSession` and `turningOnOfflineModeDropsAPendingVerification`.
  - `SecurityAppViewModelTest.offlineModeIsSavedAndRestored`.
  - Connected test `offlineModePausesSignInAndKeepsChecksWorking`.
- **Open (resolved 2026-12-08, approved by the user).**
  - Option A: ML Kit was replaced with ZXing, so no third-party telemetry remains in either version.
  - Option B: an `offline` product flavour (`org.example.mobile.offline`) removes the INTERNET permission and locks Offline mode on. The `online` flavour keeps every feature with the user-controlled switch.
  - Tests: `QrDecoderTest` (4), `OfflineModeSettingTest` (2), and the connected test `offlineOnlyBuildIsLockedOfflineAndHasNoInternetPermission` (offline flavour).

## 2026-12-08 UI refresh part 2 (user request)

- **USR-UI-02.** Refresh the remaining screens, add motion and feedback, make results clearer, and improve onboarding and empty states.
  - **Code.** `PageHero`, `ActionStepsCard`, `HighlightedText`, `MotionComponents.kt` and `ThreatRules.warningSpans`.
  - **Tests.** `WarningSpansTest` and the connected tests listed in implementation-status.
  - **Status.** Implemented. Native Telugu review and user testing are outstanding.
- **USR-DEP-01.** "Deploy on available open-source server." Delivered as a home-network HTTPS deployment of the existing Docker stack (Caddy, PostgreSQL, Valkey, SeaweedFS, Ollama).
  - Production hosting is not done: it needs an approved host, a domain, real secrets and a non-development sign-in code.

## 2026-12-08 console-style UI (user request)

- **USR-UI-03.** Adopt the visual ideas of the user-supplied HTML prototype without copying it.
  - **Implemented in:** `ui/components/ConsoleComponents.kt`, `ui/theme/SecurityTheme.kt`, `ui/SecurityApplicationContent.kt` (top and bottom bars), `ui/screens/HomeScreens.kt`, plus `PageHero` and the onboarding art.
  - **Verified by:** `SecurityAppSmokeTest` (updated for the new Home), unit tests and lint.
  - **Status:** implemented. Telugu text review is pending.

- **USR-UI-04.** "Improve the UI" (follow-up to USR-UI-03): Protection center overview, clearer status rows, readable result steps, and a segmented check-type selector.
  - **Implemented in:** `ui/components/ProtectionSummary.kt`, `StatusRow` in `ui/components/RiskComponents.kt`, `ActionStepsCard` in `ui/components/ResultComponents.kt`, `ManualCheckScreen` in `ui/screens/CheckScreens.kt`, and `ProtectionCenterScreen` in `ui/screens/HomeScreens.kt`.
  - **Verified by:** `ProtectionTallyTest` (only a "good" status counts as good), `SecurityAppSmokeTest`, and lint.
  - **Status:** implemented. Telugu text review is pending.

- **USR-UI-05.** "Improve the UI further": console-style headers on the Device and Network detail screens, a "Try asking" list in the assistant, and segmented Theme and Language selectors in Settings.
  - **Implemented in:** `PostureHeader` in `ui/screens/PostureScreens.kt`, `SuggestionRow` in `ui/screens/AssistantScreen.kt`, and `PreferenceChoices` in `ui/screens/SettingsScreens.kt`.
  - **Verified by:** `SecurityAppSmokeTest`, unit tests, lint, and a manual screenshot review.
  - **Status:** implemented. Telugu text review is pending.

- **USR-UI-06.** "Go with A, build it into the app with more colorful more animate" (2026-12-14): the bold gradient design from prototype A, with more colour and motion.
  - **Implemented in:** `ui/components/VividComponents.kt` (`VividHero`, `GradientActionCard`, `StatusChip`, `HelplineBanner`, `NavListRow`, `pressScale`, `entrance`, `CardGradients`); Home and Scan in `ui/screens/HomeScreens.kt`; the account card in `ui/screens/SettingsScreens.kt`; `GradientHero` now uses `VividHero`.
  - **Verified by:** `SecurityAppSmokeTest` (updated), unit tests, lint, and a screenshot review in EN light/dark and TE light.
  - **Status:** implemented. Large-font, TalkBack and reduced-motion checks on a device are pending. Telugu text review is pending.

- **USR-UI-07.** "Improve the following pages UI and animation": welcome, dashboard, message check, threat details, protection center, safety assistant, settings, security overview. Owner chose a blend of an iPhone-like feel and Design A (2026-12-14).
  - **Implemented in:** `ui/components/IosComponents.kt` (large titles, `IosSegmentedControl`, `InsetGroup`/`InsetRow`, buttons, `IosEasing`), `ScreenLayout.kt` (large titles), `SecurityApplicationContent.kt` (top bar, tab bar, transitions), `ProtectionSummary.kt` (`ActivityRings`), and the screens for each page.
  - **Verified by:** unit tests, lint, `SecurityAppSmokeTest` on the connected phone, and a screenshot walk-through on the phone (light and dark).
  - **Status:** implemented. Telugu, large-font, TalkBack and reduced-motion checks are pending.

## 2026-12-14 free alternatives to paid services

Requested by the owner. Details in `free-service-alternatives.md`. These are foundations, not completed requirements.

| Requirement IDs / source | Change | Verification | Status |
|---|---|---|---|
| AUTH-002 (OTP verification) | Email verification codes over SMTP (Mailpit in development); HMAC-only storage; `CODE_DELIVERY_UNAVAILABLE`; app shows where the code was sent. SMS not available. | `test_free_alternatives_auth_metrics.py`; live Mailpit round trip; Android `AccountRepositoryTest` | Partial foundation |
| CALL-010, threat feed ingestion (SRS stack; LLD `threat_sources`) | Opt-in free feed importer, operator CSV loader, `threat_sources` registry, exact-URL lookup | `test_threat_feeds.py` (27); live Phishing.Database import | Partial foundation; licences restrict OpenPhish and abuse.ch |
| APP-001..012, `/files/scan` | ClamAV + YARA + APK manifest scan endpoint with consent, quota, size limits, no storage of files or names | `test_file_scan_and_push.py`; live EICAR and APK runs; Android "Scan a file" screen (online version, signed in, consent first; file name never sent): `AccountRepositoryTest`, `ServerFeatureViewModelsTest`, live EICAR and plain-file scans on the emulator | Partial foundation |
| Notifications / FCM (SRS stack) | ntfy + UnifiedPush; content-free pings; endpoint allow-list; online app version only | Backend tests and live ntfy ping; Android unit tests; the Notifications screen lists the account's alerts from `GET /api/v1/notifications` (type and time only) and a tapped alert notification opens it (checked on the emulator with the notification's intent); device push not tested | Partial foundation |
| Observability (SRS stack: OpenTelemetry, Prometheus, Grafana) | Prometheus metrics and Grafana dashboard | Metrics test; live scrape and dashboard | Partial: no tracing or alerts |
