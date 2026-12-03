# Open-source dependency register

The register below is a major-dependency baseline. It is not a legal approval or vulnerability certification.

| Technology | Selected version/source | Purpose | Official repository | License | Commercial eligibility | Known concerns | Alternatives | Current usage | Production replacement |
|---|---|---|---|---|---|---|---|---|---|
| FastAPI | Lockfile resolved range, no provider services | API framework | https://github.com/fastapi/fastapi | MIT | Legal review not completed | Shared-secret middleware is not production auth | Django Ninja, Litestar | Core and AI services | Managed API/gateway optional |
| LangGraph | `>=1.0,<2` | Typed workflow graph | https://github.com/langchain-ai/langgraph | MIT | Review | Provider/model integration absent | Temporal, Prefect | AI graph skeleton | Managed workflow only after approval |
| PostgreSQL | 16 via pgvector image | Durable data/vector storage | https://github.com/postgres/postgres | PostgreSQL License | Eligible in principle | Backup, RLS, retention not implemented | CockroachDB, SQLite not for scale | Compose/PostgreSQL | Managed PostgreSQL |
| pgvector | `pgvector/pgvector:0.8.7-pg16` | Vector indexes | https://github.com/pgvector/pgvector | PostgreSQL License | Eligible in principle | Embedding model/dimension unresolved | pg_embedding, external vector DB | Migration foundation | Managed vector extension/database |
| Redis/Redis-compatible | Redis 7.4 Alpine | Cache/broker | https://github.com/redis/redis | License/terms changed by release | Production terms require review | Ephemeral cache is not durable storage | Valkey | Compose cache/broker | Managed Redis/Valkey |
| Celery | `>=5.4,<6` | Background worker | https://github.com/celery/celery | BSD-3-Clause | Review | Durable outbox absent | Dramatiq, RQ | Worker foundation | Managed queue |
| Ollama | `0.40.19` container | Private local model runtime | https://github.com/ollama/ollama | MIT | Review | Model downloads require source/license review; runtime is not accuracy evaluated | llama.cpp, local Transformers | Local chat/embedding service | None selected |
| Qwen3 4B | `qwen3:4b` (Q4_K_M) | Local answer generation | https://ollama.com/library/qwen3:4b | Apache-2.0 (model card) | License review remains required | Local inference only; not evaluated or approved for privileged decisions | Other reviewed local models | Configured default | None selected |
| all-MiniLM | `all-minilm:latest` | Local text embeddings | https://ollama.com/library/all-minilm | Apache-2.0 (upstream model) | License review remains required | 384 dimensions; older model, retrieval quality unmeasured | Other reviewed embedding models | Configured default | None selected |
| SQLAlchemy | `>=2.0,<3` | Database ORM/async engine | https://github.com/sqlalchemy/sqlalchemy | MIT | Eligible in principle | Migration/runtime environment not verified | SQLModel | Database readiness/migrations | No immediate replacement |
| Pydantic | FastAPI dependency | Typed schemas/config | https://github.com/pydantic/pydantic | MIT | Eligible in principle | None identified in register | attrs, dataclasses | API/workflow schemas | None |
| Kotlin/Compose | AGP 9.5.3/Kotlin 2.2.10 | Android UI | https://github.com/androidx/androidx | Apache-2.0 | Eligible in principle | Android build pending | Views XML | Manual-check Compose prototype | None |
