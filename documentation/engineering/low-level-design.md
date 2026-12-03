# Low-Level Design

**Status:** foundation-level contracts, not a complete feature implementation. See [the traceability matrix](./requirements-traceability-matrix.md) and [implementation status](./implementation-status.md).

## Repository/package boundaries

```text
backend/
  src/
    core_api/             Public FastAPI app, health routes, middleware
    ai_service/           Private FastAPI app and typed StateGraph
    background_worker/    Celery app and diagnostic-only task
    shared/               Settings, logging, DB/cache clients, provider protocols
  migrations/             Alembic environment and pgvector extension migration
  tests/                  Focused unit/contract tests
mobile/android/
  app/src/main/...        Compose shell and package boundaries
  app/src/test/...        Deterministic local policy tests
```

Imports flow inward: service adapters depend on `shared` ports and domain types; future domain policy must not depend on FastAPI, Celery, SQLAlchemy, or LangChain.

## Backend execution and error contracts

### Core API

- `GET /health/live`: process liveness only.
- `GET /health/ready`: check PostgreSQL and Redis, return `503` if either check fails.
- `X-Request-ID`: accept only 1–64 safe ASCII letters, digits, dot, underscore, or hyphen; otherwise generate a UUID. Echo it in every response.
- Error envelope: `{"error":{"code":"...","message":"...","request_id":"..."}}`; do not include stack traces, SQL, payloads, or provider details.
- No business endpoint is exposed yet.

### Private AI service

- `GET /health/live`, `GET /health/ready`; AI readiness is process-only until providers/vector retrieval are configured.
- `POST /internal/v1/analyse` requires a constant-time compared `X-Service-Token`, rejects unexpected fields, and bounds the input to 8 KiB.
- Input is already expected to be redacted by the caller. This service does not claim to implement a complete PII detector.
- Output schema includes `risk_level`, nullable `risk_score` and `confidence`, evidence, actions, references, and a policy version. No evidence produces `unknown`, null values, and no citations.

### Typed workflow

```mermaid
stateDiagram-v2
    [*] --> Validate
    Validate --> Route
    Route --> PhishingSpecialist: type=phishing
    Route --> FinanceSpecialist: type=financial
    Route --> GeneralSpecialist: type=general
    PhishingSpecialist --> Retrieve
    FinanceSpecialist --> Retrieve
    GeneralSpecialist --> Retrieve
    Retrieve --> Assess
    Assess --> Explain
    Explain --> ValidateOutput
    ValidateOutput --> [*]
```

The specialist and retrieval nodes are explicit no-provider placeholders. `StateGraph` invocation sets a recursion limit; there are no tools, model calls, URL fetches, durable checkpoints, per-user state, parallel branches, or production budget telemetry. A future graph must add typed evidence provenance, tool allowlists, timeouts, retries, token/time budgets, human approval where needed, and cross-tenant isolation before enabling providers.

### Provider ports

- `ThreatIntelligenceProvider.lookup(query) -> IndicatorFinding`: only an authorized adapter may later make external calls. The included mock is fixture-only and returns unknown when no fixture matches.
- `KnowledgeRetriever.retrieve(query, locale) -> Sequence[KnowledgeChunk]`: the included empty mock makes no evidence claims.
- No provider endpoint, key, network client, real feed, or model package is configured.

## Data and persistence

- SQLAlchemy async engine uses one explicit `DATABASE_URL`; connection checks run only for readiness.
- Alembic migration enables PostgreSQL `vector`; no user tables or data lifecycle are introduced by this foundation.
- PostgreSQL is durable authority. Redis/Celery development setup is ephemeral and not a substitute for an outbox or durable production queue.
- Future entities and retention boundaries follow `05_Database_Design.pdf`; personal records and public knowledge chunks require separate access/retention policies.

## Android

- Kotlin/Compose shell uses a placeholder application ID (`org.example.mobile`) and API 29 minimum as proposed in the SRS. Both require product/release approval.
- `core/domain` contains a pure `ScreeningPolicy`; UI/framework and persistence adapters must not determine the verdict.
- Policy precedence: trusted allowlist wins (including allow/block conflict); explicit valid block applies only when no allow conflict; automatic block requires enabled screening, opted-in blocking, and fresh verified high-confidence evidence; unknown/stale/unavailable evidence allows the call.
- No Android call-screening service, SMS permission, call-log permission, VPN, network interception, or external provider is registered.

## Configuration and operational controls

- Configuration comes from typed environment variables. `.env.example` contains conspicuously local-only values; `.env` is ignored.
- Containers run as a non-root user. Compose exposes only Core API; DB/cache/AI/worker are private.
- Structured logs include request ID, method, status, and duration only. Never add raw request content, secrets, tokens, or message/payment data to logs or traces.
- HTTP clients/provider calls, when introduced, require explicit timeouts, bounded response sizes, redirect/SSRF controls, quotas, and useful surfaced errors.
