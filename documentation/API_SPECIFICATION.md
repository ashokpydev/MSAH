# API specification

FastAPI generates `/openapi.json` from the implementation. Implemented public route groups include:

- Health: `/health/live`, `/health/ready`.
- Authentication: `/auth/register`, `/auth/verify`, `/auth/login`, `/auth/refresh`, `/auth/logout`.
- Users: `/users/me`.
- Consents and devices: `/consents`, `/devices`.
- Analysis: `/api/v1/messages/analyse`, `/api/v1/urls/analyse`, `/qr/analyse`, `/upi/analyse`.
- Call protection: `/calls/reputation`, `/calls/report`.
- Investigations: `/investigations`, `/investigations/{id}`.
- Incidents: `/incidents`, `/incidents/{id}`.
- AI: authenticated `/ai/chat` returns the local RAG answer, deterministic assessment, and cited source references; it returns `insufficient_evidence` when no approved matching source exists.
- Private AI service: `/internal/v1/rag/query` requires `X-Service-Token`; knowledge document create/delete routes require both `X-Service-Token` and `X-Knowledge-Ingest-Token`. These routes are internal Compose-only and never fetch submitted source URLs.
- Dashboard and notifications: `/security/dashboard`, `/notifications`.

Protected routes require `Authorization: Bearer <access-token>`. Report and investigation writes require `Idempotency-Key`. Errors use a correlated JSON error object and generic messages.
