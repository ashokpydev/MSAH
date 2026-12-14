# Architecture decisions and assumptions

**Decision record status:** proposed foundation choices, based on the draft PDFs supplied in `documentation/source_documents/`. None constitutes product, legal, privacy, threat-feed, cloud, or production approval.

## Accepted for the foundation

| ID | Decision | Rationale / consequence |
|---|---|---|
| ADR-01 | Use three deployable backend processes: Core API, AI service, and worker. | Matches the SRS recommendation to begin with three deployables and avoid premature microservice proliferation. All run from Docker Compose. |
| ADR-02 | Keep security verdicts deterministic; AI is a bounded explanation/retrieval workflow. | Prevents a probabilistic model from making call-blocking, payment, or privileged decisions. Missing evidence remains unknown. |
| ADR-03 | Use PostgreSQL with pgvector and Redis-compatible cache/broker. | PostgreSQL owns future durable records and vectors; Redis is explicitly non-authoritative. The vector extension is enabled, but no embedding model/dimension is selected. |
| ADR-04 | Use Python 3.12 for backend containers, FastAPI, LangChain/LangGraph, SQLAlchemy async, Celery, and `uv` dependency resolution. | Python 3.12 is available locally and supported by documented package baselines; no provider integration is configured. A lockfile records the resolver output. |
| ADR-05 | Use Kotlin and Jetpack Compose with API 29 minimum as a placeholder Android baseline. | Aligns with the proposed SRS. Namespace/application ID and SDK level are provisional and must be approved before distribution. |
| ADR-06 | Local call-screening policy is allow-biased, deterministic, and independent of AI/cloud. | Unknown, expired, missing, or conflicting evidence must not trigger automatic blocking; a real Android callback is not implemented. |
| ADR-07 | Use a typed internal AI API, service token, schema validation, request bounds, and a recursion limit. | Establishes an explicit service boundary without provider secrets or model calls. The local-only token must be replaced with managed credentials before any shared deployment. |
| ADR-08 | Do not enable third-party threat feeds, LLM providers, analytics, cloud resources, uploads, or user identity flows. | User requires no unauthorized integrations or real credentials; upstream source licensing and privacy review are unresolved. |
| ADR-09 | Use fixture-only threat intelligence and empty knowledge retrieval mocks. | Makes interfaces testable without fabricating external reputation or reference results. |
| ADR-10 | Record correlation IDs and metadata-only structured logs; return generic errors. | Reduces accidental disclosure in logs/error responses; this is not a complete observability/security audit. |
| ADR-11 (2026-12-07) | Development uses open-source, protocol-compatible stand-ins for the proposed AWS services: Caddy for WAF/ALB, Valkey for ElastiCache, SeaweedFS behind the S3 API for S3, Celery on Valkey for SQS, `.env` for Secrets Manager. Production switches by configuration. | Requested by the project owner on 2026-12-07. Code depends on HTTP, the Redis protocol and the S3 API, not on vendor SDK features. This narrows ADR-08 for local infrastructure only; no hosted cloud resources are created. See `local-cloud-alternatives.md`. |
| ADR-12 (2026-12-07) | Android debug builds may sign in to the local development server (fixed development code, accounts stored only in local PostgreSQL). Release builds have no backend URL, so sign-in is unavailable. | Requested on 2026-12-07 to exercise the UI with users. Narrows ADR-08 for development only. Production identity and OTP delivery remain approval-gated. Refresh tokens are stored Keystore-encrypted, access tokens only in memory. |

## Assumptions and open decisions

1. Existing `MSAH` repository label and supplied PDFs are preserved, but no application/product name is newly selected. `org.example.mobile` and “Application name TBD” are placeholders only.
2. The SRS, engineering PDFs, risk weights, numeric targets, sample APIs, proposed retention periods, and roadmap are drafts. No target is measured, validated, legally reviewed, or approved here.
3. Docker Compose is the local backend deployment path. Docker Desktop's Linux engine is currently unavailable in the workspace; the compose topology has not been started.
4. Python 3.12 is installed locally. Dependency compatibility is bounded by the selected package ranges and a generated lockfile; `pip-audit` reports no known vulnerabilities in the current resolved environment. Deployment images are pinned by tag, not immutable digest.
5. The Android baseline uses stable AGP 9.5.3, Gradle 9.6.0, built-in Kotlin 2.2.10, Compose compiler plugin 2.2.10, compile SDK 37.2, target SDK 36, and JDK 17. Build and device validation are recorded in the implementation-status document.
6. There is no approved threat-intelligence supplier/license, model provider, embedding model/dimension, source registry, cloud account/region, production secrets manager, domain, signing key, or operational budget.
7. Identity/authentication, OTP delivery, consent persistence, API rate limiting, durable queue/outbox, RLS, deletion/retention jobs, encrypted evidence storage, admin MFA, and production TLS are not implemented.
8. A shared-secret header is acceptable only for local service-boundary scaffolding. Production must use managed secret distribution, rotation, scoped service identity, and transport protection.
9. Proposed Compose image tags and Android SDK versions must be rechecked at release and preferably pinned by digest/version catalog.

## External compatibility references checked

These sources were checked on 2 Dec 2026 as design references, not as evidence of a successful build:

- [LangChain Python installation](https://docs.langchain.com/oss/python/langchain/install): LangChain requires Python 3.10+ and provider integrations are separate packages.
- [LangGraph Python quickstart](https://docs.langchain.com/oss/python/langgraph/quickstart): uses `langgraph` and `langchain`; provider credentials are required only for provider-backed model calls. No provider package/key is configured here.
- [FastAPI Docker deployment](https://fastapi.tiangolo.com/deployment/docker/): documents Python container images and containerized FastAPI deployment.
- [SQLAlchemy asyncio](https://docs.sqlalchemy.org/en/20/orm/extensions/asyncio.html): documents `create_async_engine`/async database use.
- [Celery Redis broker](https://docs.celeryq.dev/en/stable/getting-started/backends-and-brokers/redis.html): documents the `celery[redis]` extra and Redis broker URL.
- [pgvector README](https://github.com/pgvector/pgvector): documents PostgreSQL 13+ support and `CREATE EXTENSION vector`.
- [Compose dependencies and compiler](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler): current docs specify the Compose BOM and Kotlin Compose compiler plugin approach.
- [Android Gradle Plugin 9.5 release notes](https://developer.android.com/build/releases/agp-9-5-0-release-notes): AGP 9.5 supports API 37, and specifies Gradle 9.6.0, Build Tools 36.0.0, and JDK 17.
- [Built-in Kotlin migration guide](https://developer.android.com/build/migrate-to-built-in-kotlin): AGP 9.0+ provides built-in Kotlin; AGP 9.5 uses Kotlin Gradle plugin 2.2.10 by default.
- [Built-in Kotlin migration](https://developer.android.com/build/migrate-to-built-in-kotlin): AGP 9+ supplies Kotlin; avoid separately applying the incompatible `org.jetbrains.kotlin.android` plugin.
- [Google Play target API policy](https://support.google.com/googleplay/android-developer/answer/11926878): new apps and updates must target API 36 or higher from 31 Aug 2026.
- [uv locking and syncing](https://docs.astral.sh/uv/concepts/projects/sync/): documents lockfile generation and locked/frozen sync behavior.

Resolved Python versions in `backend/uv.lock` are the concrete dependency resolution evidence. The lockfile and relevant dependency metadata must still be checked in CI on the configured Python/container platforms.
