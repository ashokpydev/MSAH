# AI architecture

The private AI service provides local Ollama chat and embeddings through the configured Compose service. Defaults are `qwen3:4b` for response generation and `all-minilm:latest` for 384-dimensional embeddings. `ENABLE_LIVE_LLM` and `ENABLE_LIVE_EMBEDDINGS` remain false; no hosted model credentials or APIs are configured.

Core `/ai/chat` authenticates the user, redacts credential/card/UPI values, and sends the bounded query to the private service with a service token. The RAG service retrieves only explicitly approved knowledge documents and returns a structured answer with validated source citations or an insufficient-evidence response. Provider failure returns an explicit 503 rather than silently presenting a successful fallback.

Knowledge intake is separately protected by the service token and `KNOWLEDGE_INGEST_TOKEN`. Source URLs are metadata and are never fetched. Intake records license, attribution, version, locale, checksum, and explicit approval state in PostgreSQL. There is no default knowledge corpus.

The existing deterministic risk-assessment workflow remains separate from generated chat. LLM/RAG output is explanatory only and cannot classify risk, block calls, approve payments, or take another privileged action. Model quality, safety, and production readiness have not been established.
