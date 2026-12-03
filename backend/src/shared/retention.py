from __future__ import annotations

from datetime import UTC, datetime, timedelta

RETENTION_DAYS = {
    "investigations": 30,
    "chat_messages": 30,
    "incident_evidence": 90,
    "audit_logs": 180,
}


def is_expired(created_at: datetime, resource_type: str) -> bool:
    days = RETENTION_DAYS.get(resource_type)
    if days is None:
        return False
    return datetime.now(UTC) >= created_at + timedelta(days=days)
