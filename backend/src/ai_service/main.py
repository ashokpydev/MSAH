import hmac
from contextlib import asynccontextmanager

from fastapi import Depends, FastAPI, Header, HTTPException, Path

from ai_service.graph import run_analysis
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
    RagQueryRequest,
    RagQueryResponse,
)
from shared.config import get_settings
from shared.errors import install_error_handlers
from shared.logging_config import configure_logging
from shared.middleware import install_request_middleware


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
    install_error_handlers(app)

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
