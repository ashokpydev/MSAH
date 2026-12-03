from background_worker.celery_app import celery_app


@celery_app.task(name="foundation.healthcheck")
def healthcheck() -> dict[str, str]:
    return {"status": "worker_ready", "scope": "diagnostic_only"}


@celery_app.task(
    name="security.process_investigation",
    bind=True,
    autoretry_for=(TimeoutError, ConnectionError),
    retry_backoff=True,
    retry_jitter=True,
    max_retries=2,
)
def process_investigation(self, investigation_id: str, redacted_input: str) -> dict[str, object]:
    if not investigation_id or len(redacted_input) > 8192:
        raise ValueError("invalid investigation payload")
    return {
        "investigation_id": investigation_id,
        "status": "partial",
        "risk_level": "unknown",
        "risk_score": None,
        "confidence": None,
        "summary": "No verified evidence provider is configured.",
    }
