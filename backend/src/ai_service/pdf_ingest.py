from __future__ import annotations

import re
from io import BytesIO

from fastapi import HTTPException
from pypdf import PdfReader
from pypdf.errors import PdfReadError

MAX_PDF_UPLOAD_BYTES = 2 * 1024 * 1024
MAX_PDF_PAGES = 50
MAX_PDF_TEXT_CHARS = 120_000


def extract_pdf_text(pdf_data: bytes) -> str:
    if not pdf_data.startswith(b"%PDF-"):
        raise HTTPException(status_code=422, detail="uploaded file is not a PDF")
    if len(pdf_data) > MAX_PDF_UPLOAD_BYTES:
        raise HTTPException(status_code=413, detail="PDF exceeds the supported size limit")

    try:
        reader = PdfReader(BytesIO(pdf_data), strict=True)
        if reader.is_encrypted:
            raise HTTPException(status_code=422, detail="encrypted PDFs are not supported")
        if not reader.pages:
            raise HTTPException(status_code=422, detail="PDF contains no pages")
        if len(reader.pages) > MAX_PDF_PAGES:
            raise HTTPException(status_code=413, detail="PDF exceeds the supported page limit")

        pages: list[str] = []
        total_chars = 0
        for page in reader.pages:
            page_text = page.extract_text() or ""
            total_chars += len(page_text)
            if total_chars > MAX_PDF_TEXT_CHARS:
                raise HTTPException(
                    status_code=413,
                    detail="PDF exceeds the supported extracted-text limit",
                )
            if page_text:
                pages.append(page_text)
    except (PdfReadError, OSError, ValueError) as exc:
        raise HTTPException(status_code=422, detail="PDF could not be parsed") from exc

    content = re.sub(r"\s+", " ", " ".join(pages)).strip()
    if not content:
        raise HTTPException(status_code=422, detail="PDF contains no extractable text")
    return content
