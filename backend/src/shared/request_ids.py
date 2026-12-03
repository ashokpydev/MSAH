import re
from uuid import uuid4

from fastapi import Request

_SAFE_REQUEST_ID = re.compile(r"^[A-Za-z0-9._-]{1,64}$")


def request_id_for(request: Request) -> str:
    request_id = getattr(request.state, "request_id", None)
    if request_id is not None:
        return request_id

    candidate = request.headers.get("X-Request-ID", "")
    return candidate if _SAFE_REQUEST_ID.fullmatch(candidate) else str(uuid4())
