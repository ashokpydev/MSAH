# High-Level Design

**Status:** proposed foundation design; approval and production validation remain outstanding. It is based on the source SRS and engineering PDFs, whose proposed performance, legal, and deployment targets are not measured or approved.

## Goals and boundaries

- Android-first, local-first user experience with Kotlin and Jetpack Compose.
- Three independently deployable backend services: public Core API, private AI service, and background worker.
- PostgreSQL (pgvector extension) is authoritative. Redis-compatible storage is cache/broker only.
- Evidence collection and security policy are deterministic. AI can explain supplied evidence but cannot block calls, open links, or perform privileged actions.
- User-submitted content is opt-in, untrusted, redacted before any future model call, and not logged or persisted by this scaffold.
- Provider, model, and feed integrations remain disabled until authorization and contracts are approved.

## Component view

```mermaid
flowchart LR
    subgraph Device["Android device (local trust boundary)"]
        UI["Compose UI"]
        Local["Local rules / future encrypted cache"]
        UI --> Local
    end
    subgraph Backend["Docker Compose private network"]
        API["Core API :8000\npublic boundary"]
        AI["AI service :8001\nservice-token protected"]
        Worker["Background worker\nCelery"]
        DB[("PostgreSQL + pgvector")]
        Redis[("Redis-compatible cache / broker")]
        API --> DB
        API --> Redis
        API -. "future redacted request" .-> AI
        AI --> DB
        Worker --> Redis
        Worker --> DB
        AI --> Redis
    end
    subgraph Future["Not enabled"]
        Feed["Authorized threat source"]
        Model["Approved model provider"]
        Object["Private object storage"]
    end
    Device -->|"HTTPS in deployed environments"| API
    Worker -. "disabled connector interface" .-> Feed
    AI -. "no provider configured" .-> Model
    Worker -. "future, consent-gated evidence" .-> Object
```

Only the Core API port is published by the local Compose configuration. AI, worker, PostgreSQL, and Redis have no host port mapping. Production TLS termination, private networking, service identity, managed secrets, and egress policy still require deployment design and verification.

## Responsibilities

| Component | Responsibility | Explicit non-responsibility |
|---|---|---|
| Android | Compose shell, local-first policy boundary, future permissions and encrypted local state | No covert SMS/contact collection; no assumption that package/device signals prove compromise |
| Core API | Versioned public API boundary, request IDs, generic errors, readiness checks; future auth, consent, deterministic analysis | No direct model credentials or unbounded URL fetch |
| AI service | Private typed request, bounded graph routing, schema validation, evidence-grounded explanation interface | No public port, identity authority, independent verdict/blocking, shell/network tools, or configured LLM provider |
| Worker | Celery process, Redis broker connection, future idempotent asynchronous tasks | Redis is not durable job truth; business jobs are not implemented |
| PostgreSQL/pgvector | Authoritative future relational records and separate public knowledge vectors | No personal data in public knowledge vectors |
| Redis-compatible service | Development cache and task broker | No sole durable state, audit history, or source-of-truth data |

## Request and asynchronous workflows

### Synchronous service foundation

1. Client sends a bounded, typed request over HTTPS in non-local deployments.
2. Core API validates, checks future consent/authorization, and collects deterministic evidence.
3. If an AI explanation is approved and configured later, Core sends only redacted data to the private service using an authenticated service identity.
4. The graph validates state and output and abstains when verified evidence is absent.
5. Core returns a structured result; provider failures must preserve deterministic evidence and be surfaced as partial/unknown.

The current Core API intentionally has no business-analysis endpoint or Core-to-AI call.

### Future long-running work

Core should persist an investigation and transactional outbox entry before enqueueing an idempotent job. A worker claims work with a lease, enforces retries/deadlines, and stores a terminal result. A durable queue (for example SQS in a reviewed AWS deployment) and dead-letter policy are not implemented here; Redis delivery alone is not a durability guarantee.

### Future knowledge ingestion

An allowlisted and licensed source registry feeds a quarantined worker pipeline: validate provenance and type, sanitize, hash/deduplicate, version, chunk/embed, stage, evaluate, then atomically activate. Keep a last-known-good version and exclude expired/superseded sources. Neither ingestion nor retrieval is implemented.

## Trust and data boundaries

| Boundary | Required control |
|---|---|
| Android → Core API | TLS, bounded payloads, consent and authentication/guest scopes, rate limits; none of the production identity stack is implemented |
| Core API → AI | Private network plus service authentication, redacted typed input, deadline and schema checks; endpoint currently requires a local service token |
| Services → PostgreSQL | Parameterized ORM access, least-privilege credentials, scoped authorization/RLS before personal-data features |
| Services → Redis | Private network, scoped credentials in deployment, bounded TTLs; cache loss must not lose authoritative state |
| Worker → external source/model | Explicitly disabled; future allowlists, egress restrictions, source licenses, privacy review, and timeouts |
| Untrusted content → graph/RAG | Treat as data, not instructions; retrieval cannot grant tools or authority; no tool execution is registered |

## Failure behavior and quality attributes

- Liveness reports process availability; readiness checks PostgreSQL and Redis and returns `503` if dependencies are not ready.
- Unknown/missing/stale evidence must not become a low-risk verdict. Current AI graph emits `unknown`, null score/confidence, and no fabricated references.
- API exceptions return a generic error with a correlation ID; logs contain request metadata, not request bodies, tokens, or exception text.
- Local call decision logic is intentionally allow-biased and independent of network/model availability.
- Latency, throughput, availability, battery, recovery, model quality, and accuracy goals in the source documents are targets only. No such measurements are claimed.

## Deployment shape

Local development uses Compose with pinned major/minor image tags and a PostgreSQL volume. Only Core API is published. Production is a future decision: the source PDFs suggest AWS, private subnets, managed PostgreSQL/Redis, durable queue, object storage, secrets manager, observability, and infrastructure as code, but no cloud account, region, licensing, or deployment is configured.
