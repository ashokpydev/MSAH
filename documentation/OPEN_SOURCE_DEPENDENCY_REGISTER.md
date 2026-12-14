# Open-source dependency register

The register below is a major-dependency baseline. It is not a legal approval or vulnerability certification.

| Technology | Selected version/source | Purpose | Official repository | License | Commercial eligibility | Known concerns | Alternatives | Current usage | Production replacement |
|---|---|---|---|---|---|---|---|---|---|
| FastAPI | Lockfile resolved range, no provider services | API framework | https://github.com/fastapi/fastapi | MIT | Legal review not completed | Shared-secret middleware is not production auth | Django Ninja, Litestar | Core and AI services | Managed API/gateway optional |
| LangGraph | `>=1.0,<2` | Typed workflow graph | https://github.com/langchain-ai/langgraph | MIT | Review | Provider/model integration absent | Temporal, Prefect | AI graph skeleton | Managed workflow only after approval |
| PostgreSQL | 16 via pgvector image | Durable data/vector storage | https://github.com/postgres/postgres | PostgreSQL License | Eligible in principle | Backup, RLS, retention not implemented | CockroachDB, SQLite not for scale | Compose/PostgreSQL | Managed PostgreSQL |
| pgvector | `pgvector/pgvector:0.8.7-pg16` | Vector indexes | https://github.com/pgvector/pgvector | PostgreSQL License | Eligible in principle | Embedding model/dimension unresolved | pg_embedding, external vector DB | Migration foundation | Managed vector extension/database |
| Valkey (Redis protocol) | `valkey/valkey:8.1.12-alpine` (Docker Hub, checked 2026-12-07; replaced Redis 7.4 on 2026-12-07) | Cache/broker | https://github.com/valkey-io/valkey | BSD-3-Clause | Eligible in principle; legal review not completed | Ephemeral cache is not durable storage | Redis (RSALv2/SSPL/AGPL by release) | Compose cache and Celery broker | Amazon ElastiCache for Valkey |
| Caddy | `caddy:2.11.9-alpine` (Docker Hub, checked 2026-12-07) | Development edge gateway | https://github.com/caddyserver/caddy | Apache-2.0 | Eligible in principle; legal review not completed | No rate limiting without plugins; TLS off locally | Traefik, NGINX | Only published Compose port | AWS WAF + ALB |
| SeaweedFS | `chrislusf/seaweedfs:4.54` (GitHub release 2026-11-16) | S3-compatible private object storage | https://github.com/seaweedfs/seaweedfs | Apache-2.0 | Eligible in principle; legal review not completed | Single node, no replication; development only | MinIO (check current community-edition distribution terms), Garage (AGPL), RustFS | Compose `object-storage` | Amazon S3 |
| boto3 | `>=1.40,<2` (lock resolves 1.44.19) | S3 API client | https://github.com/boto/boto3 | Apache-2.0 | Eligible in principle | Blocking client, run via `asyncio.to_thread` | aiobotocore | `shared/object_storage.py` | Same (AWS SDK) |
| kotlinx-coroutines-test | 1.9.0 (test only; matches resolved coroutines) | ViewModel tests | https://github.com/Kotlin/kotlinx.coroutines | Apache-2.0 | Eligible in principle | Test scope only | — | Android unit tests | Same |
| Celery | `>=5.4,<6` | Background worker | https://github.com/celery/celery | BSD-3-Clause | Review | Durable outbox absent | Dramatiq, RQ | Worker foundation | Managed queue |
| Ollama | `0.40.19` container | Private local model runtime | https://github.com/ollama/ollama | MIT | Review | Model downloads require source/license review; runtime is not accuracy evaluated | llama.cpp, local Transformers | Local chat/embedding service | None selected |
| Qwen3 4B | `qwen3:4b` (Q4_K_M) | Local answer generation | https://ollama.com/library/qwen3:4b | Apache-2.0 (model card) | License review remains required | Local inference only; not evaluated or approved for privileged decisions | Other reviewed local models | Configured default | None selected |
| all-MiniLM | `all-minilm:latest` | Local text embeddings | https://ollama.com/library/all-minilm | Apache-2.0 (upstream model) | License review remains required | 384 dimensions; older model, retrieval quality unmeasured | Other reviewed embedding models | Configured default | None selected |
| SQLAlchemy | `>=2.0,<3` | Database ORM/async engine | https://github.com/sqlalchemy/sqlalchemy | MIT | Eligible in principle | Migration/runtime environment not verified | SQLModel | Database readiness/migrations | No immediate replacement |
| Pydantic | FastAPI dependency | Typed schemas/config | https://github.com/pydantic/pydantic | MIT | Eligible in principle | None identified in register | attrs, dataclasses | API/workflow schemas | None |
| pypdf | `7.2.0` | Bounded PDF text extraction for internal knowledge intake | https://github.com/py-pdf/pypdf | BSD-3-Clause ([7.2.0 license](https://github.com/py-pdf/pypdf/blob/7.2.0/LICENSE)) | Review | Parser resource use; limits are not process isolation; no OCR ([extraction docs](https://pypdf.readthedocs.io/en/stable/user/extract-text.html)) | PyMuPDF, pdfminer.six | Protected PDF intake only | None selected |
| Kotlin/Compose | AGP 9.5.3/Kotlin 2.2.10 | Android UI | https://github.com/androidx/androidx | Apache-2.0 | Eligible in principle | Android build pending | Views XML | Manual-check Compose prototype | None |
| CameraX (`camera-camera2`, `camera-lifecycle`, `camera-view`) | 1.6.2 (Google Maven, checked 2026-12-07; 1.6.0 released 2026-03-25, 1.7.0 is newer and not adopted) | QR scanner preview and frame analysis | https://developer.android.com/jetpack/androidx/releases/camera | Apache-2.0 | Eligible in principle; legal review not completed | Camera used only while the scanner screen is open | Camera2 directly | Android QR scanner | Same |
| ZXing core | `com.google.zxing:core:3.5.4` (Maven Central, checked 2026-12-08; release published 2025-11-11) | On-device QR decoding for camera frames and picked images (`core/qr/QrDecoder.kt`) | https://github.com/zxing/zxing | Apache-2.0 | Eligible in principle | Pure Java with no Android services, telemetry or network use. The project is in maintenance mode | ML Kit barcode-scanning (removed 2026-12-08: proprietary terms and bundled Google `datatransport` usage logging) | Android QR scanner and gallery decode | None |

## 2026-12-08 Android dependency changes

- **Removed** `com.google.mlkit:barcode-scanning:17.3.0`. Its merged manifest added Google `datatransport` usage logging, which conflicts with Offline mode and the offline-only build. Replaced by ZXing core 3.5.4.
- **Removed** `com.squareup.okhttp3:logging-interceptor:4.12.0`. It was declared but unused, and HTTP body logging risks writing tokens to logs.
- **Verified.** The merged release manifests of both flavours contain no `datatransport`, `firebase` or `mlkit` entries. `aapt dump permissions` shows no `INTERNET` permission in the offline APK.

## 2026-12-14 Free alternatives to paid services

Versions checked on PyPI, Docker Hub and Maven Central on 2026-12-14. Licences are as published upstream; legal review not completed.

| Technology | Version | Purpose | Licence | Replaces | Notes |
|---|---|---|---|---|---|
| prometheus-client (Python) | 0.26.0 | Service metrics | Apache-2.0 AND BSD-2-Clause | CloudWatch metrics | Route-template labels only |
| Prometheus | `prom/prometheus:v3.17.0` | Metrics store | Apache-2.0 | CloudWatch | Profile `monitoring`, internal only |
| Grafana | `grafana/grafana:13.3.3` | Dashboards | AGPL-3.0 | CloudWatch dashboards | Unmodified separate service; reporting and update checks off |
| Mailpit | `axllent/mailpit:v1.35.1` | Local SMTP catcher | MIT | SMS/OTP provider (development) | Version check off |
| yara-python | 4.5.4 | Rule-based file matching | Apache-2.0 (YARA: BSD-3-Clause) | Paid scanners | Rules in `backend/rules/` |
| apkInspector | 1.4.0 | APK manifest decoding | Apache-2.0 | Paid APK analysis | No dependencies; Androguard rejected (pulls IPython and 13 others) |
| ClamAV | `clamav/clamav:1.5.5` | Antivirus engine | GPL-2.0 | Paid scanners | Profile `file-scanning`; freshclam has egress |
| ntfy | `binwiederhier/ntfy:v2.38.4` | UnifiedPush server | Apache-2.0 / GPL-2.0 | Firebase Cloud Messaging | Profile `push`; no auth/TLS in development |
| UnifiedPush connector (Android) | `org.unifiedpush.android:connector:3.3.6` | Push client | Apache-2.0 | Firebase Cloud Messaging | Online version only; brings Google Tink 1.24.0 (Apache-2.0) and WAKE_LOCK |

Feeds (data, not code): Phishing.Database (MIT), abuse.ch URLhaus/ThreatFox (abuse.ch Terms of Use, not-for-profit), OpenPhish Community (personal, non-commercial). See `engineering/free-service-alternatives.md`.
