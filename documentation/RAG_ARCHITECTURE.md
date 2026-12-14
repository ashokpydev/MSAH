# RAG architecture

## Local implementation

The private AI service uses Ollama locally. The default chat model is `qwen3:4b` and the embedding model is `all-minilm:latest` (384 dimensions). Hosted model and embedding flags remain disabled. The Compose Ollama inference service is on the internal application network with no published host port; a separate one-shot Compose initializer downloads only the configured model artifacts and exits.

Knowledge intake accepts bounded plain text or HTML, source ID, informational source URL, version, locale, license, attribution, and an explicit `approved` flag. The protected `POST /internal/v1/knowledge/documents/pdf` endpoint additionally accepts PDFs up to 2 MiB, 50 pages, and 120,000 extracted characters. PDF intake rejects encrypted, malformed, empty-text, or oversized documents; it extracts embedded text only and does not perform OCR. These parser limits do not provide process-level isolation. The URL is citation metadata only and is never fetched; embedded URL credentials, query strings, and fragments are rejected. Ingestion requires both the service token and a separate knowledge-ingestion token. HTML script/style content is discarded, and common credentials/payment identifiers are redacted before persistence. Source versions are checksum-protected and persisted in PostgreSQL. The same two tokens protect `DELETE /internal/v1/knowledge/documents/{source_id}`, which removes all versions and cascades their chunks.

Chunks are embedded with Ollama and stored in PostgreSQL with the existing text-array field preserved and a new `vector(384)` column. Retrieval combines cosine-nearest and PostgreSQL full-text candidate ranks using reciprocal-rank fusion, restricted to active, approved sources in the requested locale. The migration adds HNSW and GIN indexes.

The model receives only the redacted user query and retrieved passages. It is instructed to treat all passage/query content as untrusted data and return structured JSON. The service validates citation chunk IDs against retrieved context and abstains if there is no relevant approved source, no answer, or an invalid citation. The model output is informational; it does not make privileged security, blocking, or payment decisions.

## Source approval and limitations

No source corpus is preloaded. Operators must have rights to use the submitted material and explicitly approve it before it can answer queries. `approved` is an intake assertion, not automated verification or legal review. Do not ingest draft requirements as verified advice, personal data, secrets, or content without documented authorization. PDF extraction covers embedded text only; OCR, comprehensive layout/table recovery, and parser process isolation are not implemented. Remote URLs are never fetched.

Local models and model execution have not been independently evaluated for accuracy, safety, latency, or production suitability. The application preserves an explicit insufficient-evidence response and citations; RAG does not make unsupported content trustworthy.

## Local model configuration

The `.env.example` defaults are `LOCAL_LLM_ENABLED=true`, `RAG_ENABLED=true`, `OLLAMA_CHAT_MODEL=qwen3:4b`, and `OLLAMA_EMBEDDING_MODEL=all-minilm:latest`. Model downloads run in a one-shot initializer attached to a separate egress network; the long-running Ollama inference service is attached only to the internal application network and does not publish a host port. Replace the development ingestion token before sharing the environment.

Apply the database upgrade with `docker compose run --rm core-api alembic upgrade head`. The initializer downloads configured local model artifacts on first startup. Use `POST /internal/v1/knowledge/documents` for text/HTML or `POST /internal/v1/knowledge/documents/pdf` for bounded PDF uploads, with both `X-Service-Token` and `X-Knowledge-Ingest-Token`, to add a licensed and attributed source. Explicit source approval is still required for retrieval. Use the same headers with `DELETE /internal/v1/knowledge/documents/{source_id}` to remove source versions. Use authenticated Core `POST /ai/chat` to query; without approved matching sources, it returns `insufficient_evidence`.
