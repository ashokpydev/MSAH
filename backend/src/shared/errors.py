import logging
from typing import Any

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from starlette.exceptions import HTTPException as StarletteHTTPException

from shared.persistence_errors import PersistenceUnavailable
from shared.request_ids import request_id_for
from shared.verification_codes import CodeDeliveryUnavailable

logger = logging.getLogger(__name__)


def install_error_handlers(app: FastAPI) -> None:
    @app.exception_handler(PersistenceUnavailable)
    async def handle_persistence_error(
        request: Request, exc: PersistenceUnavailable
    ) -> JSONResponse:
        return _error_response(
            request, 503, "STORAGE_UNAVAILABLE", "The service is temporarily unavailable."
        )

    @app.exception_handler(CodeDeliveryUnavailable)
    async def handle_code_delivery_error(
        request: Request, exc: CodeDeliveryUnavailable
    ) -> JSONResponse:
        return _error_response(
            request,
            503,
            "CODE_DELIVERY_UNAVAILABLE",
            "A verification code could not be sent.",
        )

    @app.exception_handler(StarletteHTTPException)
    async def handle_http_error(request: Request, exc: StarletteHTTPException) -> JSONResponse:
        messages = {
            401: ("UNAUTHORIZED", "Authentication is required."),
            403: ("FORBIDDEN", "The requested action is not permitted."),
            404: ("NOT_FOUND", "The requested resource was not found."),
            422: ("INVALID_INPUT", "The request is invalid."),
        }
        fallback = ("REQUEST_FAILED", "The request could not be completed.")
        code, message = messages.get(exc.status_code, fallback)
        return _error_response(request, exc.status_code, code, message)

    @app.exception_handler(RequestValidationError)
    async def handle_validation_error(
        request: Request, exc: RequestValidationError
    ) -> JSONResponse:
        return _error_response(request, 422, "INVALID_INPUT", "The request is invalid.")

    @app.exception_handler(Exception)
    async def handle_unexpected_error(request: Request, exc: Exception) -> JSONResponse:
        logger.error(
            "request_failed",
            extra={
                "event": "request_failed",
                "request_id": request_id_for(request),
                "error_type": type(exc).__name__,
            },
        )
        return _error_response(request, 500, "INTERNAL_ERROR", "An unexpected error occurred.")


def _error_response(request: Request, status_code: int, code: str, message: str) -> JSONResponse:
    request_id = request_id_for(request)
    body: dict[str, Any] = {"error": {"code": code, "message": message, "request_id": request_id}}
    return JSONResponse(
        status_code=status_code,
        content=body,
        headers={"X-Request-ID": request_id},
    )
