from __future__ import annotations

from io import BytesIO

from fastapi import HTTPException
from fastapi.testclient import TestClient
from pypdf import PdfWriter
from pypdf.generic import DecodedStreamObject, DictionaryObject, NameObject

import ai_service.main as ai_main
import ai_service.pdf_ingest as pdf_ingest
from ai_service.main import create_app
from ai_service.pdf_ingest import MAX_PDF_PAGES, MAX_PDF_TEXT_CHARS, MAX_PDF_UPLOAD_BYTES
from ai_service.schemas import KnowledgeIngestResponse
from shared.config import get_settings


def _text_pdf() -> bytes:
    writer = PdfWriter()
    page = writer.add_blank_page(width=200, height=100)
    font = DictionaryObject(
        {
            NameObject("/Type"): NameObject("/Font"),
            NameObject("/Subtype"): NameObject("/Type1"),
            NameObject("/BaseFont"): NameObject("/Helvetica"),
        }
    )
    page[NameObject("/Resources")] = DictionaryObject(
        {NameObject("/Font"): DictionaryObject({NameObject("/F1"): font})}
    )
    content = DecodedStreamObject()
    content.set_data(b"BT /F1 12 Tf 10 50 Td (Safety rule) Tj ET")
    page[NameObject("/Contents")] = content
    output = BytesIO()
    writer.write(output)
    return output.getvalue()


def test_extract_pdf_text_reads_real_pdf_text() -> None:
    assert pdf_ingest.extract_pdf_text(_text_pdf()) == "Safety rule"


def test_extract_pdf_text_normalizes_page_text(monkeypatch) -> None:
    class FakePage:
        def __init__(self, content: str) -> None:
            self.content = content

        def extract_text(self) -> str:
            return self.content

    class FakeReader:
        def __init__(self, stream, strict: bool) -> None:
            assert stream.read().startswith(b"%PDF-")
            assert strict
            self.is_encrypted = False
            self.pages = [FakePage("  Safety  "), FakePage(" basics\n")]

    monkeypatch.setattr(pdf_ingest, "PdfReader", FakeReader)

    assert pdf_ingest.extract_pdf_text(b"%PDF-1.7 fixture") == "Safety basics"


def test_extract_pdf_text_rejects_non_pdf_and_oversized_input() -> None:
    for data, expected_status in (
        (b"not a PDF", 422),
        (b"%PDF-" + b"x" * MAX_PDF_UPLOAD_BYTES, 413),
    ):
        try:
            pdf_ingest.extract_pdf_text(data)
        except HTTPException as exc:
            assert exc.status_code == expected_status
        else:
            raise AssertionError("invalid PDF input was accepted")


def test_extract_pdf_text_rejects_encrypted_and_too_many_pages(monkeypatch) -> None:
    class EncryptedReader:
        def __init__(self, stream, strict: bool) -> None:
            self.is_encrypted = True
            self.pages = [object()]

    monkeypatch.setattr(pdf_ingest, "PdfReader", EncryptedReader)
    try:
        pdf_ingest.extract_pdf_text(b"%PDF-1.7 fixture")
    except HTTPException as exc:
        assert exc.status_code == 422
    else:
        raise AssertionError("encrypted PDF was accepted")

    class TooManyPagesReader:
        def __init__(self, stream, strict: bool) -> None:
            self.is_encrypted = False
            self.pages = [object()] * (MAX_PDF_PAGES + 1)

    monkeypatch.setattr(pdf_ingest, "PdfReader", TooManyPagesReader)
    try:
        pdf_ingest.extract_pdf_text(b"%PDF-1.7 fixture")
    except HTTPException as exc:
        assert exc.status_code == 413
    else:
        raise AssertionError("PDF page limit was not enforced")


def test_extract_pdf_text_enforces_extracted_text_limit(monkeypatch) -> None:
    class FakePage:
        def extract_text(self) -> str:
            return "x" * (MAX_PDF_TEXT_CHARS + 1)

    class FakeReader:
        def __init__(self, stream, strict: bool) -> None:
            self.is_encrypted = False
            self.pages = [FakePage()]

    monkeypatch.setattr(pdf_ingest, "PdfReader", FakeReader)
    try:
        pdf_ingest.extract_pdf_text(b"%PDF-1.7 fixture")
    except HTTPException as exc:
        assert exc.status_code == 413
    else:
        raise AssertionError("extracted text limit was not enforced")


def test_pdf_ingestion_requires_both_internal_tokens(monkeypatch) -> None:
    monkeypatch.setenv("SERVICE_AUTH_TOKEN", "service-test-token")
    monkeypatch.setenv("KNOWLEDGE_INGEST_TOKEN", "ingestion-test-token")
    get_settings.cache_clear()
    try:
        with TestClient(create_app()) as client:
            response = client.post(
                "/internal/v1/knowledge/documents/pdf",
                data={"source_id": "guide-v1"},
                files={"file": ("guide.pdf", b"%PDF-1.7 fixture", "application/pdf")},
            )
    finally:
        get_settings.cache_clear()

    assert response.status_code == 401
    assert response.json()["error"]["code"] == "UNAUTHORIZED"


def test_pdf_ingestion_extracts_and_forwards_validated_metadata(monkeypatch) -> None:
    monkeypatch.setenv("SERVICE_AUTH_TOKEN", "service-test-token")
    monkeypatch.setenv("KNOWLEDGE_INGEST_TOKEN", "ingestion-test-token")
    get_settings.cache_clear()
    observed: dict[str, object] = {}

    def fake_extract(pdf_data: bytes) -> str:
        observed["pdf_data"] = pdf_data
        return "Extracted safety guidance."

    async def fake_ingest(payload):
        observed["payload"] = payload
        return KnowledgeIngestResponse(
            source_id=payload.source_id,
            version=payload.version,
            checksum="a" * 64,
            chunk_count=1,
            approved=payload.approved,
        )

    monkeypatch.setattr(ai_main, "extract_pdf_text", fake_extract)
    monkeypatch.setattr(ai_main, "ingest_knowledge_document", fake_ingest)
    try:
        with TestClient(create_app()) as client:
            response = client.post(
                "/internal/v1/knowledge/documents/pdf",
                headers={
                    "X-Service-Token": "service-test-token",
                    "X-Knowledge-Ingest-Token": "ingestion-test-token",
                },
                data={
                    "source_id": "guide-v1",
                    "source_url": "https://example.invalid/guide",
                    "title": "Safety guide",
                    "version": "1",
                    "locale": "en-IN",
                    "license": "CC-BY-4.0",
                    "attribution": "Example publisher",
                    "approved": "true",
                },
                files={"file": ("guide.pdf", b"%PDF-1.7 fixture", "application/pdf")},
            )
    finally:
        get_settings.cache_clear()

    assert response.status_code == 200
    assert observed["pdf_data"] == b"%PDF-1.7 fixture"
    payload = observed["payload"]
    assert payload.content == "Extracted safety guidance."
    assert payload.content_type == "text/plain"
    assert payload.approved is True
