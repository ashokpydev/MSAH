import hmac
from contextlib import asynccontextmanager

from fastapi import Depends, FastAPI, Header, HTTPException, Path, Request
from fastapi.responses import JSONResponse
from pydantic import ValidationError
from starlette.concurrency import run_in_threadpool
from starlette.datastructures import UploadFile

from ai_service.graph import run_analysis
from ai_service.pdf_ingest import MAX_PDF_UPLOAD_BYTES, extract_pdf_text
from ai_service.rag import (
    delete_knowledge_source,
    generate_grounded_answer,
    ingest_knowledge_document,
)
from ai_service.schemas import (
    AnalysisRequest,
    AnalysisResponse,
    KnowledgeDeleteResponse,
    KnowledgeIngestRequest,
    KnowledgeIngestResponse,
    KnowledgeSourceMetadata,
    RagQueryRequest,
    RagQueryResponse,
)
from shared.config import get_settings
from shared.errors import install_error_handlers
from shared.logging_config import configure_logging
from shared.metrics import install_metrics
from shared.middleware import install_request_middleware
from shared.request_ids import request_id_for

PDF_INGEST_PATH = "/internal/v1/knowledge/documents/pdf"
MAX_PDF_REQUEST_BYTES = MAX_PDF_UPLOAD_BYTES + 64 * 1024


def _pdf_request_error(
    request: Request,
    status_code: int,
    code: str,
    message: str,
) -> JSONResponse:
    request_id = request_id_for(request)
    return JSONResponse(
        status_code=status_code,
        content={
            "error": {
                "code": code,
                "message": message,
                "request_id": request_id,
            }
        },
        headers={"X-Request-ID": request_id},
    )


@asynccontextmanager
async def lifespan(app: FastAPI):
    configure_logging(get_settings().log_level)
    yield


def require_service_token(x_service_token: str | None = Header(default=None)) -> None:
    expected = get_settings().service_auth_token.get_secret_value()
    if x_service_token is None or not hmac.compare_digest(x_service_token, expected):
        raise HTTPException(status_code=401, detail="unauthorized")


def require_knowledge_ingest_token(
    x_knowledge_ingest_token: str | None = Header(default=None),
) -> None:
    expected = get_settings().knowledge_ingest_token.get_secret_value()
    if x_knowledge_ingest_token is None or not hmac.compare_digest(
        x_knowledge_ingest_token, expected
    ):
        raise HTTPException(status_code=401, detail="unauthorized")


def create_app() -> FastAPI:
    app = FastAPI(
        title="Private AI Service",
        version="0.1.0",
        description="Private RAG service using local Ollama models and approved knowledge sources.",
        lifespan=lifespan,
    )
    install_request_middleware(app)
    # Added last so it wraps the other middleware and also counts rejected requests.
    install_metrics(app, "ai-service")
    install_error_handlers(app)

    @app.middleware("http")
    async def bound_pdf_upload(request: Request, call_next):
        if request.method == "POST" and request.url.path == PDF_INGEST_PATH:
            content_length = request.headers.get("content-length")
            if content_length is None:
                return _pdf_request_error(
                    request,
                    411,
                    "CONTENT_LENGTH_REQUIRED",
                    "Content-Length is required for PDF uploads.",
                )
            try:
                request_size = int(content_length)
            except ValueError:
                return _pdf_request_error(
                    request,
                    400,
                    "INVALID_CONTENT_LENGTH",
                    "Content-Length is invalid.",
                )
            if request_size < 0 or request_size > MAX_PDF_REQUEST_BYTES:
                return _pdf_request_error(
                    request,
                    413,
                    "PAYLOAD_TOO_LARGE",
                    "PDF upload exceeds the configured request-size limit.",
                )
        return await call_next(request)

    @app.get("/health/live", tags=["health"])
    async def liveness() -> dict[str, str]:
        return {"status": "alive"}

    @app.get("/health/ready", tags=["health"])
    async def readiness() -> dict[str, str]:
        return {"status": "ready"}

    @app.post(
        "/internal/v1/analyse",
        response_model=AnalysisResponse,
        tags=["internal"],
        dependencies=[Depends(require_service_token)],
    )
    async def analyse(payload: AnalysisRequest) -> AnalysisResponse:
        result = run_analysis(payload)
        if result.request_id != payload.request_id:
            raise RuntimeError("workflow returned a mismatched request identifier")
        return result

    @app.post(
        "/internal/v1/rag/query",
        response_model=RagQueryResponse,
        tags=["internal"],
        dependencies=[Depends(require_service_token)],
    )
    async def rag_query(payload: RagQueryRequest) -> RagQueryResponse:
        return await generate_grounded_answer(payload)

    @app.post(
        "/internal/v1/knowledge/documents",
        response_model=KnowledgeIngestResponse,
        tags=["internal"],
        dependencies=[
            Depends(require_service_token),
            Depends(require_knowledge_ingest_token),
        ],
    )
    async def ingest_document(payload: KnowledgeIngestRequest) -> KnowledgeIngestResponse:
        return await ingest_knowledge_document(payload)

    @app.post(
        PDF_INGEST_PATH,
        response_model=KnowledgeIngestResponse,
        tags=["internal"],
        dependencies=[
            Depends(require_service_token),
            Depends(require_knowledge_ingest_token),
        ],
    )
    async def ingest_pdf(request: Request) -> KnowledgeIngestResponse:
        async with request.form(max_files=1, max_fields=10, max_part_size=8192) as form:
            allowed_fields = set(KnowledgeSourceMetadata.model_fields)
            received_fields = set(form.keys())
            if (
                "file" not in received_fields
                or received_fields - allowed_fields - {"file"}
                or any(len(form.getlist(name)) != 1 for name in received_fields)
            ):
                raise HTTPException(status_code=422, detail="invalid PDF ingestion form")

            upload = form.get("file")
            if not isinstance(upload, UploadFile):
                raise HTTPException(status_code=422, detail="PDF file is required")
            if upload.content_type != "application/pdf":
                raise HTTPException(status_code=415, detail="application/pdf is required")

            try:
                metadata = KnowledgeSourceMetadata.model_validate(
                    {name: form.get(name) for name in received_fields if name != "file"}
                )
            except ValidationError as exc:
                raise HTTPException(status_code=422, detail="invalid source metadata") from exc

            pdf_data = await upload.read(MAX_PDF_UPLOAD_BYTES + 1)
            if len(pdf_data) > MAX_PDF_UPLOAD_BYTES:
                raise HTTPException(status_code=413, detail="PDF exceeds the supported size limit")

            content = await run_in_threadpool(extract_pdf_text, pdf_data)
            payload = KnowledgeIngestRequest(
                **metadata.model_dump(),
                content_type="text/plain",
                content=content,
            )
            return await ingest_knowledge_document(payload)

    @app.delete(
        "/internal/v1/knowledge/documents/{source_id}",
        response_model=KnowledgeDeleteResponse,
        tags=["internal"],
        dependencies=[
            Depends(require_service_token),
            Depends(require_knowledge_ingest_token),
        ],
    )
    async def delete_document(
        source_id: str = Path(min_length=1, max_length=128, pattern=r"^[A-Za-z0-9._:-]+$"),
    ) -> KnowledgeDeleteResponse:
        return await delete_knowledge_source(source_id)

    return app


app = create_app()
