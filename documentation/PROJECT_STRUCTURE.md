# Project structure

- `backend/src/core_api/`: public Core API.
- `backend/src/ai_service/`: private typed AI/LangGraph service.
- `backend/src/background_worker/`: Celery worker.
- `backend/src/shared/`: configuration, authentication, storage, redaction, middleware, health and provider protocols.
- `backend/migrations/`: Alembic migrations.
- `backend/tests/`: focused pytest suite.
- `mobile/android/`: Kotlin/Jetpack Compose Android foundation.
- `documentation/source_documents/`: read-only proposed requirements PDFs.
- `documentation/engineering/`: traceability and implementation records.
- `configuration/`: external access and credential templates.
