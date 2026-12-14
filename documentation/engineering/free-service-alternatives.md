# Free alternatives to paid and licensed services

Status: development decision, 2026-12-14. Requested by the project owner: "find every alternative for all licensed and paid services and implement them". Scope choices made by the owner on 2026-12-14 are recorded below. None of this is a legal or production approval.

Earlier stand-ins (Caddy, Valkey, SeaweedFS, Ollama, ZXing) are in `local-cloud-alternatives.md` and ADR-11.

## Inventory

Paid or licensed services named in `source_documents/` (SRS stack table, deployment architecture, backlog, security policy) and what replaces them in development.

| Proposed service | Free alternative | Status |
|---|---|---|
| OpenAI / Gemini / Anthropic LLM and embeddings | Ollama with local models (`qwen3:4b`, `all-minilm`) | Done earlier (ADR, RAG docs) |
| AWS WAF + ALB | Caddy gateway | Done earlier |
| ElastiCache | Valkey | Done earlier |
| S3 | SeaweedFS S3 gateway | Done earlier |
| Google ML Kit barcode | ZXing | Done earlier |
| CloudWatch metrics / OpenTelemetry backend | **Prometheus + Grafana** (Compose profile `monitoring`) | **Done in this change** (metrics only; tracing not done) |
| SMS / OTP delivery provider | **Email codes over SMTP, Mailpit in development** | **Done in this change** |
| Licensed threat / reputation feed | **Free feeds + operator CSV import** (profile `threat-feeds`) | **Done in this change**; each feed is opt-in |
| Paid multi-engine file/APK scanning | **ClamAV + YARA + APK manifest checks** (profile `file-scanning`) | **Done in this change** |
| Firebase Cloud Messaging | **ntfy + UnifiedPush** (profile `push`, online app version) | **Done in this change** |
| Terraform | OpenTofu (MPL-2.0) | Not implemented: there is no infrastructure code yet |
| Secrets Manager | Git-ignored `.env`; OpenBao is the open-source option for a shared environment | Not implemented |
| SQS | Celery on Valkey | Done earlier; SQS adapter not written |

### No free replacement (owner decision: document and keep mocks)

| Service | Why there is no free alternative | What stays |
|---|---|---|
| SMS one-time codes in India | Sending application SMS needs DLT registration with a telecom operator and a paid gateway. | Email codes. Phone-only accounts can use only the fixed development code. |
| Google Play Billing | Play policy requires Play Billing for in-app digital purchases. | Existing mock entitlement endpoint. |
| Indian phone-number reputation | No free, licensed dataset was found. | User reports (moderated, rate-limited) and the operator CSV loader. |
| Play Integrity | Free to call, but it is a Google service and needs a Play Console project. Not a paid-service question. | Not implemented; approval-gated. |

## 1. Monitoring: Prometheus + Grafana

- `backend/src/shared/metrics.py` adds request counters and latency histograms to `core-api` and `ai-service`, plus counters for feed imports, file scans, push deliveries and code deliveries.
- Labels are the **route template** (`/api/v1/incidents/{incident_id}`), method, status class and service. Raw paths, IDs, query strings and bodies are never labels.
- `/metrics` is served on each service's own port. The gateway does not route it (verified: 404 through the gateway).
- Grafana has usage reporting, update checks, news and plugin administration switched off, so it does not contact Grafana Labs.
- Start: `docker compose --profile monitoring up -d`. Grafana: <http://127.0.0.1:3000> (user `admin`, password from `GRAFANA_ADMIN_PASSWORD`). The "Application overview" dashboard is provisioned.
- Not done: distributed tracing (OpenTelemetry SDK + a trace store such as Jaeger or Tempo), alert rules, worker metrics.

## 2. Verification codes by email

- `VERIFICATION_CODE_DELIVERY`: `fixed` (code 1234, the default outside Compose) or `email` (the Compose default).
- Email mode sends a random 6-digit code. Only an HMAC of the code is kept. Codes and addresses are never logged.
- Development uses **Mailpit** (MIT), a local mail catcher: nothing leaves the machine. Read codes at <http://127.0.0.1:8025>. Production can use any SMTP server, including a self-hosted one (`SMTP_HOST`, `SMTP_PORT`, `SMTP_STARTTLS`, `SMTP_USERNAME`, `SMTP_PASSWORD`).
- If delivery fails, or the account has no email address, the API returns 503 `CODE_DELIVERY_UNAVAILABLE` and leaves no usable challenge. The app shows a specific message.
- The register/login response now includes `delivery` (`email` or `fixed_development_code`). The app uses it to say where the code is.
- Identity routes remain development-only (`ENVIRONMENT=development`). Email delivery does not enable production sign-in.

## 3. Threat feeds

Only the `feed-importer` container has internet egress. API and worker containers stay on the internal network.

| Feed id | Source | Licence / terms (checked 2026-12-14) | Commercial use | Needs |
|---|---|---|---|---|
| `phishing_database` | Phishing.Database active domains (GitHub; phish.co.za mirror) | MIT | Permitted | Nothing |
| `urlhaus` | abuse.ch URLhaus recent export | abuse.ch Terms of Use: free for not-for-profit use | May need a paid Spamhaus subscription | `ABUSE_CH_AUTH_KEY` from auth.abuse.ch |
| `threatfox` | abuse.ch ThreatFox API, last 24 h | Same as URLhaus | May need a paid subscription | `ABUSE_CH_AUTH_KEY` |
| `openphish` | OpenPhish Community feed | Personal, non-commercial use only; no security operations or detection for a business | **Not permitted** | Nothing technically, but its terms rule it out for a commercial product |
| `local:<file>` | CSV files in `configuration/threat-feeds/` | Operator's responsibility | Operator's responsibility | See that folder's README |

Other terms to respect: the abuse.ch terms forbid using their data to train AI models without consent, so feed data is never added to the RAG knowledge index. URLhaus says its feeds are not intended for blocklisting. This app shows them as evidence and does not block anything automatically.

- Enable: set `THREAT_FEEDS_ENABLED=phishing_database` (comma-separated ids) and run `docker compose --profile threat-feeds up -d`. Empty means nothing is downloaded. Unknown ids are ignored with a warning.
- Each run upserts indicators, retires entries the source no longer lists, and records the run in `threat_sources` (migration 0006). Indicators expire after three intervals (at least one day) if not confirmed again. Download size (64 MiB) and indicator count (1,000,000) are capped.
- URL lookups check the exact URL, then the exact host. Parent domains are not matched, so a listed page on a shared host does not mark the whole host.
- Confidence values are per-source trust weights chosen for development (`phishing_database` 0.6, `openphish` 0.7, `urlhaus` 0.8, ThreatFox scaled from its own 0–100). They are not calibrated.
- Absence from every feed is still `unknown`.

## 4. File and APK scanning

`POST /api/v1/files/scan` (multipart, field `file`, plus `consent=true`). Enabled with `FILE_SCAN_ENABLED=true` and the `file-scanning` profile.

- **ClamAV 1.5.5** (GPL-2.0) daemon over its INSTREAM protocol. Its own `freshclam` downloads signatures from the ClamAV mirror, so the `clamav` container has egress. It uses about 1 GB of memory once loaded, and takes several minutes on first start.
- **YARA** (yara-python 4.5.4, Apache-2.0 bindings; YARA itself BSD-3-Clause) with rules in `backend/rules/`: the EICAR test file (`malicious`) and three Android DEX heuristics (`suspicious` only, uncalibrated).
- **APK manifest** decoded with apkInspector 1.4.0 (Apache-2.0, no dependencies). Androguard was rejected: it pulls in IPython and about 13 other packages. The archive is read with Python's `zipfile` and every entry size is checked first, so decompression bombs are not expanded. Malformed archives are reported as `suspicious`.
- Verdicts: any ClamAV hit or `malicious` YARA rule gives `malicious`. A `suspicious` rule or a high-risk permission combination gives `suspicious`. Anything else is `unknown`, never "clean". If ClamAV cannot be reached, the status is `incomplete`.
- Limits: 20 MB per file (the gateway allows 21 MB on this route only), 20 scans per user per hour. Files are scanned in memory and never stored. The file name is never stored or returned. Only the SHA-256 and the verdict are kept.

## 5. Push alerts: ntfy + UnifiedPush

- Server: **ntfy 2.38.4** (Apache-2.0 / GPL-2.0) in the `push` profile, on `127.0.0.1:8090`. The emulator reaches it at `http://10.0.2.2:8090`.
- Backend: `POST /api/v1/push/endpoints` and `DELETE /api/v1/push/endpoints` (both authenticated), table `push_endpoints` with owner row-level security. Pushes are sent when an incident is opened, when a file scan finds something, and when an investigation finishes.
- **No content in pushes.** The body is `{"v":1,"type":"incident"}`. Details stay behind sign-in in `/api/v1/notifications`.
- **SSRF control.** Only endpoints under `PUSH_ALLOWED_ENDPOINT_PREFIX` are accepted. They are rewritten to `PUSH_INTERNAL_BASE_URL` before posting, and the topic name must match `[A-Za-z0-9_-]{1,64}`. Redirects are not followed.
- Logout and account deletion remove the account's endpoints.
- Android (online version only): UnifiedPush connector 3.3.6 (Apache-2.0; pulls Google Tink for Web Push keys). Settings → Service connections → "Alerts on this phone". The user installs a distributor app such as ntfy. The app asks for the notification permission on Android 13 and later. A ping shows a generic notification only when alerts are on, the user is signed in and Offline mode is off. The offline version has no connector, no POST_NOTIFICATIONS and no WAKE_LOCK (verified with `aapt`).
- Development caveats: ntfy runs without authentication or TLS. Topics are long random names, and pings carry no content, but anyone on the same network who learns a topic could send fake "check the app" pings.

## Verification (2026-12-14)

Recorded in `TEST_RESULTS.md`. In short:

- Backend: 233 tests passed in a network-less container; Ruff lint and format clean. 65 of these are new.
- Live Compose run:
  - Email sign-in code delivered to Mailpit, wrong code rejected, real code verified.
  - Prometheus scraping both services, and the Grafana dashboard provisioned.
  - Push ping received on an ntfy topic with only `{"v":1,"type":"incident"}`, and the cloud-metadata address rejected.
  - Phishing.Database import of 392,617 domains, and a listed domain shown with feed evidence.
  - ClamAV and YARA both flag EICAR; a real binary APK manifest decoded; 3 MB upload through the gateway.
- Android: 125 unit tests in each version; lint 0 errors / 23 warnings in each version (unchanged); merged-manifest permissions checked.

## Not covered

- Push on a real phone or emulator with a distributor app installed. The backend-to-ntfy half is verified; the Android receiver is compiled and unit-tested, but not exercised end to end.
- Live abuse.ch imports (needs an account key) and OpenPhish (its terms rule it out).
- OpenTelemetry tracing, alerting, OpenTofu, OpenBao.
- TLS and authentication for ntfy and Mailpit; neither is suitable outside a development machine as configured.
- A licence review of AGPL-3.0 Grafana and GPL-2.0 ClamAV for any distribution. Both run unmodified as separate services.
