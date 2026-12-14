"""Self-hosted push via ntfy + UnifiedPush: the open-source stand-in for Firebase Cloud Messaging.

Privacy design: a push carries no personal content. It is a wake-up ping containing only
the notification type; the app then fetches details from ``/api/v1/notifications`` with
its own access token. So the push server never sees what the alert is about.

SSRF control: the phone gives the backend its UnifiedPush endpoint URL. The backend only
accepts URLs under ``PUSH_ALLOWED_ENDPOINT_PREFIX`` (the ntfy server as the phone sees it)
and rewrites that prefix to ``PUSH_INTERNAL_BASE_URL`` (the ntfy server on the Compose
network). It never posts to any other host.
"""

from __future__ import annotations

import json
import logging
import re
from urllib.parse import urlsplit

import httpx

from shared.config import get_settings
from shared.metrics import NOTIFICATIONS_SENT

logger = logging.getLogger(__name__)

MAX_ENDPOINT_LENGTH = 512
# ntfy topic names: letters, digits, "_" and "-", up to 64 characters. UnifiedPush adds
# "?up=1" to topics it creates.
_TOPIC = re.compile(r"^[A-Za-z0-9_-]{1,64}$")
NOTIFICATION_TYPES = {"incident", "investigation", "security_alert", "account"}


def validate_endpoint(endpoint: str) -> str | None:
    """Return the normalized endpoint if it is a topic on the approved ntfy server."""
    settings = get_settings()
    prefix = settings.push_allowed_endpoint_prefix
    if not prefix or not endpoint or len(endpoint) > MAX_ENDPOINT_LENGTH:
        return None
    prefix = prefix.rstrip("/") + "/"
    if not endpoint.startswith(prefix):
        return None
    parts = urlsplit(endpoint)
    if parts.fragment or parts.username or parts.password:
        return None
    if parts.query and parts.query != "up=1":
        return None
    topic = endpoint[len(prefix) :].split("?", 1)[0]
    if not _TOPIC.fullmatch(topic):
        return None
    return endpoint


def internal_url(endpoint: str) -> str:
    settings = get_settings()
    prefix = (settings.push_allowed_endpoint_prefix or "").rstrip("/") + "/"
    internal = (settings.push_internal_base_url or prefix).rstrip("/") + "/"
    return internal + endpoint[len(prefix) :]


def wake_up_payload(notification_type: str) -> bytes:
    kind = notification_type if notification_type in NOTIFICATION_TYPES else "security_alert"
    return json.dumps({"v": 1, "type": kind}, separators=(",", ":")).encode("utf-8")


async def send_wake_up(endpoints: list[str], notification_type: str) -> int:
    """POST a content-free ping to each endpoint. Returns how many were accepted."""
    settings = get_settings()
    if not settings.push_enabled or not endpoints:
        return 0
    delivered = 0
    payload = wake_up_payload(notification_type)
    async with httpx.AsyncClient(
        timeout=settings.push_timeout_seconds, follow_redirects=False
    ) as client:
        for endpoint in endpoints:
            if validate_endpoint(endpoint) is None:
                NOTIFICATIONS_SENT.labels("rejected_endpoint").inc()
                continue
            try:
                response = await client.post(internal_url(endpoint), content=payload)
            except httpx.HTTPError as error:
                NOTIFICATIONS_SENT.labels("failed").inc()
                logger.warning(
                    "push delivery failed",
                    extra={"event": "push_failed", "error_type": type(error).__name__},
                )
                continue
            if response.is_success:
                delivered += 1
                NOTIFICATIONS_SENT.labels("sent").inc()
            else:
                NOTIFICATIONS_SENT.labels("failed").inc()
    return delivered
