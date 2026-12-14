# Known issues

- The in-memory store is not PostgreSQL-backed and does not provide durable service restarts.
- OTP verification uses the development challenge code and no delivery provider.
- Password and refresh-token work is development-oriented and must be replaced/validated with production secret and persistence controls.
- No real call screening, SMS, app/APK, device, network, threat, billing, family, or cloud integration is active.
- Windows host access to the published Core API port is unavailable; internal Compose service communication has been verified.
- PDF ingestion is limited to 2 MiB, 50 pages, and 120,000 extracted characters. It does not OCR scanned pages, and parsing is not isolated in a separate process.
- Retention, deletion tombstones, RLS, backup restore, and signed reputation snapshots are not implemented.
- Docker Desktop is currently unavailable, preventing Compose/PostgreSQL runtime verification in this session.
- Android Retrofit/OkHttp contracts exist, but the client is deliberately not injected by the default app container. No approved endpoint/authentication exists; backend-connected journeys are not implemented or verified.
- Local message and URL previews are bounded prototypes, not verified scam detection or reputation checks. URL reputation remains unknown.
- Android accessibility, font-scaling, permission-denial, and broader device acceptance still need manual verification. The UI test suite does not establish a full security assessment.

## 2026-12-04 current validation limits

- Access-token expiry and malformed-claim defects are fixed with 24 supplemental host regression cases. Supported Python and container execution remain unverified: Docker engine is unavailable and the project virtualenv is blocked by Windows Application Control.
- Existing PostgreSQL adapters swallow database failures and callers retain process-local state. Durable identity/session behavior and account-status enforcement require further audit; this repair does not resolve those broader issues.
- Historical status entries conflict about persistence and runtime verification. Use dated execution records; do not infer current runtime health from earlier successful checks.

## 2026-12-04 application test follow-up

Backend lint/format defects repaired; all 43 files pass Ruff checks. Android build/lint/UI-test compilation checks succeeded (37 lint warnings; initial tasks mostly up-to-date). Full backend collection is blocked by Windows Application Control on Python 3.12's pyexpat DLL. Docker is unavailable; no connected Android device, and the configured emulator image is missing. See TEST_RESULTS.md for commands and final test counts. Current results do not establish end-to-end acceptance.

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

## 2026-12-07 open items after SRS gap remediation

- Risk weights and thresholds are the SRS illustrative values and are uncalibrated. Scores are not probabilities.
- No reputation source exists, so clean URLs, UPI IDs and phone numbers are reported as unknown. This is intended, but it limits usefulness until a licensed feed is approved.
- The screening service has not been exercised on a real incoming call with `ROLE_CALL_SCREENING` granted.
- QR camera decoding has not been tested with a real camera; the gallery picker path uses the same decoder.
- Telugu strings for the new features need native-speaker review.
- Local storage uses a Keystore-encrypted SharedPreferences store rather than Room (an SRS deviation).
- Android protection features run on-device and do not call the backend. Backend and mobile parity relies on mirrored rules and both test suites.
- Lint shows 23 warnings (dependency updates, KTX suggestions, a deprecated test-rule API). None are errors.

## 2026-12-07 application test session findings

- Live call screening was verified on the API 33 emulator (blocked number rejected, unknown number allowed). It has not been run on a physical device or a real carrier call.
- Gallery QR decoding was verified. Live camera decoding is still unverified.
- Access tokens are stateless and stay valid for up to 15 minutes after logout or refresh-token revocation. Only the refresh token is revoked. A denylist or shorter lifetime needs a decision.
- `DELETE /api/v1/account` returns 202 even though the deletion has finished synchronously. 200 or 204 would describe it more accurately; clients must accept 202 for now.
- Network posture with no findings differs between platforms: the backend returns unknown, while Android returns low when the OS reports a validated, secured connection (evidence the backend request does not carry).

## 2026-12-07 infrastructure and accounts

- Development stand-ins only. There is no AWS deployment, SQS broker migration, metrics/tracing stack or Terraform/OpenTofu code.
- SeaweedFS runs as a single node without replication.
- The local gateway has no TLS.
- The Caddy gateway has no rate limiting (that needs a plugin). Core API's own limits still apply.
- Nothing writes user objects yet. The storage port is used only by readiness and the account-deletion purge.
- Development sign-in uses the fixed code `1234` and no delivery provider. Registration creates an active account before verification. If a code expires, the user signs in again rather than registering again.
- Verification challenges are held in Core API memory, so a restart between "continue" and "verify" requires asking for a new code.
- Android account features call the backend; the other protection features still run on the device only. Incidents created on the phone are not yet synced to the account.
- Telugu account strings need native-speaker review.

## 2026-12-08 Offline mode

- ~~ML Kit usage logging could contact Google while Offline mode was on.~~ Resolved 2026-12-08: ML Kit was replaced with ZXing (option A), and the offline-only flavour has no INTERNET permission (option B).
- ZXing is in maintenance mode upstream. Live camera decoding has only been checked with picked images and unit tests, not yet by pointing a real phone camera at printed codes.
- Both flavours share the placeholder application ID. The offline flavour uses `org.example.mobile.offline`. Final IDs need approval with the product name.
- Debug builds of the online flavour still allow cleartext to the local development gateway only (`src/debug`). Release builds allow no cleartext, and there is no approved production endpoint yet.
- Telugu Offline mode strings need native-speaker review.

## 2026-12-14 Free alternatives to paid services

- **OpenPhish** Community terms allow only personal, non-commercial use. The adapter exists but must stay off for a commercial product.
- **abuse.ch** (URLhaus, ThreatFox) terms are not-for-profit. Commercial use may need a paid Spamhaus subscription. Neither feed was run live (no account key).
- The URLhaus CSV column layout is visible only after login. The parser finds the URL column by header name and falls back to the third column. Check it against a real export before relying on it.
- Feed confidence values and the YARA Android heuristics are uncalibrated.
- ClamAV needs about 1 GB of memory once loaded and several minutes on first start. Until it is ready, scans report `incomplete`.
- ntfy and Mailpit run without TLS or authentication. They are for a development machine only.
- Push has not been tested on a device with a distributor app (such as ntfy) installed.
- Phone-only accounts cannot receive email codes. With `VERIFICATION_CODE_DELIVERY=email` they get `CODE_DELIVERY_UNAVAILABLE`. SMS has no free alternative in India.
- Grafana is AGPL-3.0 and ClamAV is GPL-2.0. Both run unmodified as separate services, but distribution needs a licence review.
- Tracing (OpenTelemetry), alert rules and worker metrics are not implemented.
