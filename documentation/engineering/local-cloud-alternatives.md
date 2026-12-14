# Local stand-ins for the proposed AWS services

Status: development decision, 2026-12-07. Production hosting is still the draft AWS topology in `source_documents/11_Deployment_Architecture.pdf` and needs approval.

Development uses open-source services that speak the same protocols as the AWS services. The code talks to the protocol (HTTP, the Redis protocol, the S3 API), not to the vendor, so moving to AWS is a configuration change.

## Mapping

| Proposed AWS component | Development stand-in (Compose service) | License | How production switches |
|---|---|---|---|
| WAF + public ALB + TLS | `gateway`: Caddy 2.11.9 | Apache-2.0 | Point DNS at the ALB. Mirror the gateway rules there: only `/api/v1/*` and `/health/*` routed, `/api/v1/admin/*` and OpenAPI docs blocked, 1 MB body limit. Terminate TLS at the ALB. |
| ECS services | `core-api`, `ai-service`, `worker` containers | — | Same images in ECS task definitions. |
| RDS PostgreSQL | `postgres`: pgvector 0.8.7 / PostgreSQL 16 | PostgreSQL | Set `DATABASE_URL`. Run `alembic upgrade head`. |
| ElastiCache | `redis`: Valkey 8.1.12 | BSD-3-Clause | Set `REDIS_URL` to an ElastiCache Valkey endpoint. Valkey replaces Redis 7.4, which is no longer under an OSI licence. The service name stays `redis` so existing URLs keep working. |
| SQS job queue | Celery broker on Valkey | — | Set `CELERY_BROKER_URL=sqs://…` and install `celery[sqs]`. The SRS requires a broker-migration design first (outbox, idempotency, dead-letter queue). |
| S3 private storage | `object-storage`: SeaweedFS 4.54 S3 gateway | Apache-2.0 | Leave `OBJECT_STORAGE_ENDPOINT` empty, set the bucket and region, and use the ECS task IAM role instead of static keys. Bucket creation, default encryption and lifecycle rules belong to infrastructure code: the app only creates a missing bucket when `ENVIRONMENT=development`. |
| Secrets Manager | git-ignored `.env` | — | Inject the same variable names from Secrets Manager into the task definition. Settings refuse the local placeholder secrets outside development. |
| CloudWatch / OTel | Container logs (`docker compose logs`) | — | Not yet replaced. Metrics and tracing need instrumentation first. A Prometheus + Grafana + OpenTelemetry Collector profile is the proposed stand-in. |
| Terraform | Not used locally | — | Terraform is under BSL 1.1. OpenTofu (MPL-2.0) is the open-source drop-in if the licence matters. Infrastructure code is not written yet. |

## Network layout

- `application` is an internal Compose network: no egress and no published ports. Every service is on it.
- `edge` is a normal bridge network. Only `gateway` joins it, so the gateway is the only published port (`${API_PORT:-8000}` → 8080).
- Before this change, `core-api` declared a published port while attached only to the internal network. Docker does not publish ports for such containers, which is why the API was unreachable from the host and the emulator.

Android debug builds reach the gateway at `http://10.0.2.2:8000` (the emulator's alias for the host). For a USB device, run `adb reverse tcp:8000 tcp:8000` and build with `-PbackendBaseUrl=http://127.0.0.1:8000`. Release builds have no backend URL and permit no cleartext traffic.

## Object storage in the backend

`backend/src/shared/object_storage.py` defines the `ObjectStorage` port and `S3ObjectStorage`, a boto3 implementation:

- 2 s connect and 5 s read timeouts, two retries;
- path-style addressing against SeaweedFS;
- key validation (no `..`, `//` or leading `/`);
- a 10 MB object limit.

Personal objects live under `users/<user id>/`.

Account deletion purges that prefix before anything else is removed. If storage is down, the request fails with 503 and can be retried. Readiness includes `object_storage` when `OBJECT_STORAGE_ENABLED=true`.

Nothing writes user objects yet: evidence and file upload (`/files/scan`) are still approval-gated. The port exists so those features use S3 semantics from the start.

## Verification (2026-12-07)

- `docker compose up -d`: all 9 services healthy.
- `/health/ready` through the gateway reported `database`, `cache` and `object_storage` as true.
- The gateway returns 404 for `/docs`, `/openapi.json`, `/api/v1/admin/audit` and `/`, and 413 for a 2 MB body.
- Live S3 round trip through boto3 against SeaweedFS worked. Account deletion through the API removed 3 of the user's objects and left another user's object untouched.
- After a `core-api` restart, login, verification, refresh rotation and duplicate-registration rejection all work from PostgreSQL.

## Not covered

- No metrics or tracing stack.
- No SQS adapter or broker-migration design.
- No infrastructure code.
- SeaweedFS runs as a single node with no replication; it is for development only.
- No TLS locally.
