import logging
import time
from collections import defaultdict, deque
from uuid import uuid4

from fastapi import FastAPI, Request

from shared.request_ids import _SAFE_REQUEST_ID

logger = logging.getLogger("http")
_REQUESTS: dict[str, deque[float]] = defaultdict(deque)
DEFAULT_MAX_BODY_BYTES = 32 * 1024
# Routes that accept uploads; each route still enforces its own exact limit.
MAX_BODY_BYTES_BY_PATH = {"/api/v1/files/scan": 21 * 1024 * 1024}


def install_request_middleware(app: FastAPI) -> None:
    @app.middleware("http")
    async def add_request_id_and_log(request: Request, call_next):
        from fastapi.responses import JSONResponse

        content_length = request.headers.get("content-length")
        if content_length:
            try:
                limit = MAX_BODY_BYTES_BY_PATH.get(request.url.path, DEFAULT_MAX_BODY_BYTES)
                if int(content_length) > limit:
                    request_id = str(uuid4())
                    request.state.request_id = request_id
                    return JSONResponse(
                        status_code=413,
                        content={
                            "error": {
                                "code": "PAYLOAD_TOO_LARGE",
                                "message": "The request is too large.",
                                "request_id": request_id,
                            }
                        },
                        headers={"X-Request-ID": request_id},
                    )
            except ValueError:
                pass

        now = time.monotonic()
        key = (request.client.host if request.client else "unknown") + ":" + request.url.path
        window = _REQUESTS[key]
        while window and now - window[0] > 60:
            window.popleft()
        if len(window) >= 60:
            request_id = str(uuid4())
            request.state.request_id = request_id
            return JSONResponse(
                status_code=429,
                content={
                    "error": {
                        "code": "RATE_LIMITED",
                        "message": "Too many requests.",
                        "request_id": request_id,
                    }
                },
                headers={"X-Request-ID": request_id, "Retry-After": "60"},
            )
        window.append(now)

        candidate = request.headers.get("X-Request-ID", "")
        request_id = candidate if _SAFE_REQUEST_ID.fullmatch(candidate) else str(uuid4())
        request.state.request_id = request_id
        started = time.perf_counter()
        response = await call_next(request)
        response.headers["X-Request-ID"] = request_id
        logger.info(
            "http_request",
            extra={
                "event": "http_request",
                "request_id": request_id,
                "method": request.method,
                "status_code": response.status_code,
                "duration_ms": round((time.perf_counter() - started) * 1000, 2),
            },
        )
        return response
