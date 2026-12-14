"""Prometheus metrics, the open-source stand-in for CloudWatch metrics.

Labels are limited to the service name, HTTP method, the matched *route template* and the
status class. Raw paths, query strings, bodies and identifiers are never used as labels, so
user content and IDs cannot reach the metrics store and label cardinality stays bounded.

``/metrics`` is served on the service's own port. The gateway does not route it, so it is
reachable only from inside the Compose network (where Prometheus scrapes it).
"""

import time

from fastapi import FastAPI, Request, Response
from prometheus_client import CONTENT_TYPE_LATEST, Counter, Histogram, generate_latest

UNMATCHED_ROUTE = "unmatched"

HTTP_REQUESTS = Counter(
    "app_http_requests_total",
    "HTTP requests handled, by route template and status class.",
    ["service", "method", "route", "status_class"],
)
HTTP_LATENCY = Histogram(
    "app_http_request_duration_seconds",
    "HTTP request latency, by route template.",
    ["service", "method", "route"],
    buckets=(0.005, 0.01, 0.025, 0.05, 0.1, 0.25, 0.5, 1.0, 2.5, 5.0, 10.0, 30.0, 60.0),
)
FEED_IMPORTS = Counter(
    "app_threat_feed_imports_total",
    "Threat feed import runs, by source and outcome.",
    ["source", "outcome"],
)
FILE_SCANS = Counter(
    "app_file_scans_total",
    "File scans, by verdict.",
    ["verdict"],
)
NOTIFICATIONS_SENT = Counter(
    "app_push_notifications_total",
    "Push notification delivery attempts, by outcome.",
    ["outcome"],
)
CODE_DELIVERIES = Counter(
    "app_verification_code_deliveries_total",
    "Verification code deliveries, by channel and outcome.",
    ["channel", "outcome"],
)


def route_template(request: Request) -> str:
    """The matched route template (``/api/v1/incidents/{incident_id}``), never the raw path."""
    route = request.scope.get("route")
    path = getattr(route, "path", None)
    return path if isinstance(path, str) else UNMATCHED_ROUTE


def install_metrics(app: FastAPI, service: str) -> None:
    @app.middleware("http")
    async def record_metrics(request: Request, call_next):
        started = time.perf_counter()
        status_code = 500
        try:
            response = await call_next(request)
            status_code = response.status_code
            return response
        finally:
            route = route_template(request)
            if route != "/metrics":
                HTTP_REQUESTS.labels(
                    service, request.method, route, f"{status_code // 100}xx"
                ).inc()
                HTTP_LATENCY.labels(service, request.method, route).observe(
                    time.perf_counter() - started
                )

    @app.get("/metrics", include_in_schema=False)
    async def metrics() -> Response:
        return Response(generate_latest(), media_type=CONTENT_TYPE_LATEST)
