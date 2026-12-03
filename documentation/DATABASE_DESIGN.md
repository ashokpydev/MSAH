# Database design

Alembic migration `0002_application_schema` defines users, sessions, consents, devices, investigations, incidents, reputation indicators, spam reports, chat sessions/messages, knowledge documents/chunks, agent runs, outbox events, and audit logs.

The migration includes owner foreign keys, idempotency uniqueness, reputation expiry lookup indexes, user-created indexes, and confidence constraints. It is currently syntax/lockfile-scoped but not executed against PostgreSQL in this environment.
