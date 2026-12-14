import asyncio
import logging
from uuid import UUID

from background_worker.celery_app import celery_app
from shared.investigations import MAX_INPUT, run_investigation

logger = logging.getLogger(__name__)


@celery_app.task(name="foundation.healthcheck")
def healthcheck() -> dict[str, str]:
    return {"status": "worker_ready", "scope": "diagnostic_only"}


async def _store_result(
    user_id: UUID, investigation_id: UUID, status: str, result: dict[str, object]
) -> bool:
    from shared.config import get_settings
    from shared.database import get_database_engine
    from shared.postgres_repository import (
        list_push_endpoints,
        persist_notification,
        update_investigation_result,
    )
    from shared.push import send_wake_up

    try:
        stored = await update_investigation_result(user_id, investigation_id, status, result)
        if stored:
            payload = {"investigation_id": str(investigation_id)}
            await persist_notification(user_id, "investigation", payload)
            if get_settings().push_enabled:
                try:
                    await send_wake_up(await list_push_endpoints(user_id) or [], "investigation")
                except Exception:
                    logger.warning("push dispatch failed", extra={"event": "push_failed"})
        return stored
    finally:
        # Each task runs in a fresh event loop; pooled connections must not outlive it.
        await get_database_engine().dispose()


@celery_app.task(
    name="security.process_investigation",
    bind=True,
    autoretry_for=(TimeoutError, ConnectionError),
    retry_backoff=True,
    retry_jitter=True,
    max_retries=2,
)
def process_investigation(
    self,
    investigation_id: str,
    user_id: str,
    investigation_type: str,
    redacted_input: str,
    locale: str = "en-IN",
    persist: bool = True,
) -> dict[str, object]:
    if not investigation_id or not user_id or len(redacted_input) > MAX_INPUT:
        raise ValueError("invalid investigation payload")
    owner = UUID(user_id)
    investigation = UUID(investigation_id)
    try:
        result = run_investigation(investigation_type, redacted_input, locale)
        status = "completed"
    except Exception:
        # Content is never logged; only the opaque identifier.
        logger.exception("investigation failed", extra={"investigation_id": investigation_id})
        result = {
            "status": "failed",
            "risk_level": "unknown",
            "risk_score": None,
            "confidence": None,
            "summary": "The investigation could not be completed.",
        }
        status = "failed"
    if persist:
        asyncio.run(_store_result(owner, investigation, status, result))
    # "status" is the job outcome; the analysis' own completeness is "analysis_status".
    return {
        **result,
        "investigation_id": investigation_id,
        "status": status,
        "analysis_status": result.get("status"),
    }
