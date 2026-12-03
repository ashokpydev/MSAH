# Technical debt

- Replace the memory store with PostgreSQL repositories and migrations.
- Replace development JWT implementation with a reviewed short-lived token library and managed signing keys after compatibility review.
- Add durable idempotency and outbox processing.
- Add Alembic runtime validation and database integration tests.
- Expand Android API integration, Room, DataStore, WorkManager, Hilt and permission state.
- Complete threat, RAG, model, and provider adapters behind approved interfaces.
