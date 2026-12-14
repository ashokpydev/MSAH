# API specification

FastAPI generates `/openapi.json` from the implementation. Health routes are unversioned; every business route is served under `/api/v1` (2026-12-07). Implemented route groups:

- Health: `/health/live`, `/health/ready`.
- Authentication: `/api/v1/auth/register`, `/auth/verify`, `/auth/login`, `/auth/refresh`, `/auth/logout`.
  - Fixed-code challenges are development-only and return 503 otherwise.
  - A challenge lasts 10 minutes and allows 5 wrong codes. A wrong code returns 422 and keeps the challenge; an expired, used-up or used challenge returns 404.
  - Login, duplicate-registration checks, refresh and logout fall back to PostgreSQL, so accounts and refresh sessions survive a Core API restart.
- Account deletion (`DELETE /api/v1/users/me`, 202) first purges the user's objects (`users/<id>/` prefix) from object storage. If storage is unavailable it returns 503 `STORAGE_UNAVAILABLE` and deletes nothing, so the client can retry.
- Public access goes through the development gateway on port 8000. `/api/v1/admin/*`, `/docs` and `/openapi.json` are not exposed there and are reachable only inside the Compose network. Request bodies are limited to 1 MB (413).
- Users: `GET /api/v1/users/me`; `DELETE /api/v1/users/me` deletes the account from PostgreSQL (cascade), writes a deletion tombstone and an `audit_logs` row, and clears process memory.
- Consents and devices: `/api/v1/consents`, `/api/v1/devices`.
- Analysis (deterministic SRS §9 scoring, `analysis_version` `srs-s9-weighted-v1-uncalibrated`): `/api/v1/messages/analyse`, `/urls/analyse`, `/qr/analyse` (returns `qr_type`, decoded fields and `requires_user_confirmation`; Wi-Fi passwords are never returned), `/upi/analyse`.
- Posture: `/api/v1/devices/scan`, `/apps/scan`, `/network/scan`; `/network/vpn/status` reports VPN as not provided.
- Call protection: `/api/v1/calls/reputation` (authenticated, looks up stored indicators; unknown when absent), `/calls/report` (idempotent, 20 reports per user per day, 429 beyond), `/threats/delta` (`signature_status` `unsigned_development_snapshot`; no signed feed exists).
- Investigations: `POST /api/v1/investigations` (types message, phishing, url, qr, upi, financial) dispatches to the Celery worker; when Redis is unreachable it runs inline and is marked `inline_fallback`. `GET /investigations/{id}` reads the persisted result.
- Incidents: `POST /api/v1/incidents`, `GET /incidents`, `GET /incidents/{id}`, `PATCH /incidents/{id}`; responses include recovery guidance with the 1930 helpline and cybercrime.gov.in.
- AI: authenticated `/api/v1/ai/chat` keeps per-session history (ownership enforced, 404 for another user's session), returns the local RAG answer, deterministic assessment and cited sources; it returns `insufficient_evidence` with a clarifying question when no approved source matches, and `ai_unavailable` with deterministic guidance when the model times out.
- Private AI service: `/internal/v1/rag/query` requires `X-Service-Token`; knowledge document create/delete routes require both `X-Service-Token` and `X-Knowledge-Ingest-Token`. These routes are internal Compose-only and never fetch submitted source URLs.
- Dashboard and notifications: `/api/v1/security/dashboard` (counts from PostgreSQL), `/api/v1/notifications`.
- Family, subscriptions and admin placeholders: `/api/v1/family/*`, `/subscriptions`, `/admin/reports`, `/admin/audit`.

The Android app in this build does not call these endpoints for protection features; it runs the mirrored rule engine on-device.

Protected routes require `Authorization: Bearer <access-token>`. Report and investigation writes require `Idempotency-Key`. Errors use a correlated JSON error object and generic messages.
