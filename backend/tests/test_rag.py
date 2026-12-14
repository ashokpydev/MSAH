import asyncio
from uuid import uuid4

from fastapi.testclient import TestClient

from ai_service import rag
from ai_service.main import create_app
from ai_service.rag import _chunk_content, _normalize_content
from ai_service.schemas import KnowledgeIngestRequest, RagQueryRequest
from shared.config import get_settings


def _enable_local_rag(monkeypatch) -> None:
    monkeypatch.setenv("LOCAL_LLM_ENABLED", "true")
    monkeypatch.setenv("RAG_ENABLED", "true")
    get_settings.cache_clear()


def test_html_ingestion_removes_script_and_collapses_text() -> None:
    normalized = _normalize_content(
        "<h1>Safety</h1><script>do not index</script><p>Use a passcode.</p>",
        "text/html",
    )

    assert normalized == "Safety Use a passcode."


def test_chunking_is_bounded_and_overlaps() -> None:
    content = "word " * 500
    chunks = _chunk_content(content, max_chars=500, overlap=50)

    assert len(chunks) > 1
    assert all(len(chunk) <= 500 for chunk in chunks)
    assert chunks[0].split()[-8:] == chunks[1].split()[:8]


def test_rag_abstains_without_retrieved_approved_evidence(monkeypatch) -> None:
    _enable_local_rag(monkeypatch)

    class FakeOllama:
        async def embed(self, texts):
            return [[0.0] * rag.EMBEDDING_DIMENSION]

        async def generate(self, query, locale, chunks, history=None):
            raise AssertionError("generation must not run without retrieved evidence")

    async def no_evidence(*args, **kwargs):
        return []

    monkeypatch.setattr(rag, "OllamaClient", FakeOllama)
    monkeypatch.setattr(rag, "_retrieve", no_evidence)
    try:
        response = asyncio.run(
            rag.generate_grounded_answer(RagQueryRequest(query="What should I do?"))
        )
    finally:
        get_settings.cache_clear()

    assert response.status == "insufficient_evidence"
    assert response.references == []


def test_rag_rejects_model_citations_outside_retrieved_context(monkeypatch) -> None:
    _enable_local_rag(monkeypatch)
    chunk_id = str(uuid4())
    chunk = {
        "id": chunk_id,
        "source_id": "approved-guide",
        "url": "https://example.invalid/guide",
        "title": "Approved guide",
        "license": "CC-BY-4.0",
        "attribution": "Example publisher",
        "text": "Never share one-time passcodes.",
    }

    class FakeOllama:
        async def embed(self, texts):
            return [[0.0] * rag.EMBEDDING_DIMENSION]

        async def generate(self, query, locale, chunks, history=None):
            return {"answer": "Share no passcodes.", "citations": ["invented-source"]}

    async def retrieved(*args, **kwargs):
        return [chunk]

    monkeypatch.setattr(rag, "OllamaClient", FakeOllama)
    monkeypatch.setattr(rag, "_retrieve", retrieved)
    try:
        response = asyncio.run(
            rag.generate_grounded_answer(RagQueryRequest(query="What should I do?"))
        )
    finally:
        get_settings.cache_clear()

    assert response.status == "insufficient_evidence"
    assert response.references == []


def test_rag_returns_only_validated_source_citations(monkeypatch) -> None:
    _enable_local_rag(monkeypatch)
    chunk_id = str(uuid4())
    chunk = {
        "id": chunk_id,
        "source_id": "approved-guide",
        "url": "https://example.invalid/guide",
        "title": "Approved guide",
        "license": "CC-BY-4.0",
        "attribution": "Example publisher",
        "text": "Never share one-time passcodes.",
    }

    class FakeOllama:
        async def embed(self, texts):
            return [[0.0] * rag.EMBEDDING_DIMENSION]

        async def generate(self, query, locale, chunks, history=None):
            return {"answer": "Do not share passcodes.", "citations": [chunk_id]}

    async def retrieved(*args, **kwargs):
        return [chunk]

    monkeypatch.setattr(rag, "OllamaClient", FakeOllama)
    monkeypatch.setattr(rag, "_retrieve", retrieved)
    try:
        response = asyncio.run(
            rag.generate_grounded_answer(RagQueryRequest(query="What should I do?"))
        )
    finally:
        get_settings.cache_clear()

    assert response.status == "answered"
    assert response.answer == "Do not share passcodes."
    assert [reference.source_id for reference in response.references] == ["approved-guide"]


def test_ingestion_requires_source_license_and_attribution() -> None:
    try:
        KnowledgeIngestRequest(
            source_id="guide-v1",
            source_url="https://example.invalid/guide",
            title="Guide",
            version="1",
            locale="en-IN",
            content_type="text/plain",
            content="Approved source text.",
        )
    except ValueError as exc:
        assert "license" in str(exc)
    else:
        raise AssertionError("ingestion accepted missing source license metadata")


def test_ingestion_rejects_credentials_or_tracking_in_source_url() -> None:
    try:
        KnowledgeIngestRequest(
            source_id="guide-v1",
            source_url="https://user:password@example.invalid/guide?token=secret",
            title="Guide",
            version="1",
            locale="en-IN",
            license="CC-BY-4.0",
            attribution="Example publisher",
            content_type="text/plain",
            content="Approved source text.",
        )
    except ValueError as exc:
        assert "credentials" in str(exc)
    else:
        raise AssertionError("ingestion accepted sensitive source URL components")


def test_rag_query_redacts_credentials_before_embedding() -> None:
    request = RagQueryRequest(query="OTP 123456 and card 4111111111111111 and UPI user@bank")

    assert "[REDACTED_CREDENTIAL]" in request.query
    assert "[REDACTED_CARD]" in request.query
    assert "[REDACTED_UPI]" in request.query


def test_model_redaction_preserves_general_safety_guidance() -> None:
    request = RagQueryRequest(query="Never share your one-time password with callers. OTP: 123456.")

    assert "one-time password with callers" in request.query
    assert "123456" not in request.query


def test_knowledge_ingestion_requires_separate_ingestion_token(monkeypatch) -> None:
    monkeypatch.setenv("SERVICE_AUTH_TOKEN", "service-test-token")
    monkeypatch.setenv("KNOWLEDGE_INGEST_TOKEN", "ingestion-test-token")
    get_settings.cache_clear()
    try:
        with TestClient(create_app()) as client:
            response = client.post(
                "/internal/v1/knowledge/documents",
                headers={"X-Service-Token": "service-test-token"},
                json={
                    "source_id": "guide-v1",
                    "source_url": "https://example.invalid/guide",
                    "title": "Guide",
                    "version": "1",
                    "locale": "en-IN",
                    "license": "CC-BY-4.0",
                    "attribution": "Example publisher",
                    "content_type": "text/plain",
                    "content": "Approved source text.",
                    "approved": True,
                },
            )
            delete_response = client.delete(
                "/internal/v1/knowledge/documents/guide-v1",
                headers={"X-Service-Token": "service-test-token"},
            )
    finally:
        get_settings.cache_clear()

    assert response.status_code == 401
    assert delete_response.status_code == 401
