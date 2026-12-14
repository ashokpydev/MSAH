from __future__ import annotations

import json
from datetime import UTC, datetime, timedelta
from typing import Any
from uuid import UUID, uuid4

from sqlalchemy import text

from shared.config import get_settings
from shared.database import get_database_engine
from shared.persistence_errors import PersistenceUnavailable

INVESTIGATION_RETENTION_DAYS = 30
CHAT_RETENTION_DAYS = 30
DELETION_TOMBSTONE_DAYS = 30


def _require_durable_storage() -> None:
    if get_settings().environment.lower() != "development":
        raise PersistenceUnavailable("Durable storage is unavailable") from None


async def create_user(
    user_id: UUID,
    email: str | None,
    phone: str | None,
    password_hash: str,
    locale: str,
) -> bool:
    try:
        engine = get_database_engine()
        async with engine.begin() as connection:
            await connection.execute(
                text(
                    """
                    INSERT INTO users (id, email, phone, password_hash, status, locale, created_at)
                    VALUES (:id, :email, :phone, :password_hash, 'active', :locale, :created_at)
                    """
                ),
                {
                    "id": user_id,
                    "email": email,
                    "phone": phone,
                    "password_hash": password_hash,
                    "locale": locale,
                    "created_at": datetime.now(UTC),
                },
            )
        return True
    except Exception:
        _require_durable_storage()
        return False


async def find_user(identifier: str) -> dict[str, Any] | None:
    try:
        engine = get_database_engine()
        async with engine.connect() as connection:
            row = (
                (
                    await connection.execute(
                        text(
                            """
                        SELECT id, email, phone, password_hash, status, locale, created_at
                        FROM users
                        WHERE lower(email) = lower(:identifier) OR phone = :identifier
                        LIMIT 1
                        """
                        ),
                        {"identifier": identifier},
                    )
                )
                .mappings()
                .first()
            )
        return dict(row) if row else None
    except Exception:
        _require_durable_storage()
        return None


async def find_user_by_id(user_id: UUID) -> dict[str, Any] | None:
    try:
        engine = get_database_engine()
        async with engine.connect() as connection:
            row = (
                (
                    await connection.execute(
                        text(
                            """
                        SELECT id, email, phone, password_hash, status, locale, created_at
                        FROM users
                        WHERE id = :user_id
                        LIMIT 1
                        """
                        ),
                        {"user_id": user_id},
                    )
                )
                .mappings()
                .first()
            )
        return dict(row) if row else None
    except Exception:
        _require_durable_storage()
        return None


async def create_refresh_session(
    session_id: UUID,
    user_id: UUID,
    refresh_digest: str,
    expires_at: datetime,
) -> bool:
    try:
        engine = get_database_engine()
        async with engine.begin() as connection:
            await connection.execute(
                text(
                    """
                    INSERT INTO user_sessions (id, user_id, refresh_digest, expires_at, revoked_at)
                    VALUES (:id, :user_id, :refresh_digest, :expires_at, NULL)
                    """
                ),
                {
                    "id": session_id,
                    "user_id": user_id,
                    "refresh_digest": refresh_digest,
                    "expires_at": expires_at,
                },
            )
        return True
    except Exception:
        _require_durable_storage()
        return False


async def get_refresh_session(refresh_digest: str) -> dict[str, Any] | None:
    try:
        engine = get_database_engine()
        async with engine.connect() as connection:
            row = (
                (
                    await connection.execute(
                        text(
                            """
                        SELECT id, user_id, refresh_digest, expires_at, revoked_at
                        FROM user_sessions
                        WHERE refresh_digest = :refresh_digest
                        LIMIT 1
                        """
                        ),
                        {"refresh_digest": refresh_digest},
                    )
                )
                .mappings()
                .first()
            )
        return dict(row) if row else None
    except Exception:
        _require_durable_storage()
        return None


async def revoke_refresh_session(session_id: UUID) -> bool:
    try:
        engine = get_database_engine()
        async with engine.begin() as connection:
            await connection.execute(
                text(
                    """
                    UPDATE user_sessions
                    SET revoked_at = :revoked_at
                    WHERE id = :session_id
                    """
                ),
                {"session_id": session_id, "revoked_at": datetime.now(UTC)},
            )
        return True
    except Exception:
        _require_durable_storage()
        return False


async def persist_device(
    device_id: UUID,
    user_id: UUID,
    installation_id: str,
    os_version: str,
) -> bool:
    try:
        engine = get_database_engine()
        async with engine.begin() as connection:
            await connection.execute(
                text(
                    """
                    INSERT INTO devices (id, user_id, installation_id, os_version, last_seen)
                    VALUES (:id, :user_id, :installation_id, :os_version, :last_seen)
                    ON CONFLICT (user_id, installation_id) DO UPDATE
                    SET os_version = EXCLUDED.os_version,
                        last_seen = EXCLUDED.last_seen
                    """
                ),
                {
                    "id": device_id,
                    "user_id": user_id,
                    "installation_id": installation_id,
                    "os_version": os_version,
                    "last_seen": datetime.now(UTC),
                },
            )
        return True
    except Exception:
        _require_durable_storage()
        return False


async def persist_incident(
    incident_id: UUID,
    user_id: UUID,
    investigation_id: UUID | None,
    summary: str,
    status: str,
    severity: str,
) -> bool:
    try:
        engine = get_database_engine()
        async with engine.begin() as connection:
            await connection.execute(
                text(
                    """
                    INSERT INTO incidents (
                        id, user_id, investigation_id, summary, status, severity, created_at
                    )
                    VALUES (
                        :id, :user_id, :investigation_id, :summary, :status, :severity, :created_at
                    )
                    """
                ),
                {
                    "id": incident_id,
                    "user_id": user_id,
                    "investigation_id": investigation_id,
                    "summary": summary,
                    "status": status,
                    "severity": severity,
                    "created_at": datetime.now(UTC),
                },
            )
        return True
    except Exception:
        _require_durable_storage()
        return False


async def persist_consent(
    consent_id: UUID,
    user_id: UUID,
    purpose: str,
    granted: bool,
    policy_version: str,
) -> bool:
    try:
        engine = get_database_engine()
        async with engine.begin() as connection:
            await connection.execute(
                text(
                    """
                    INSERT INTO user_consents
                        (id, user_id, purpose, granted, policy_version, recorded_at)
                    VALUES
                        (:id, :user_id, :purpose, :granted, :policy_version, :recorded_at)
                    """
                ),
                {
                    "id": consent_id,
                    "user_id": user_id,
                    "purpose": purpose,
                    "granted": granted,
                    "policy_version": policy_version,
                    "recorded_at": datetime.now(UTC),
                },
            )
        return True
    except Exception:
        _require_durable_storage()
        return False


async def persist_investigation(
    investigation_id: UUID,
    user_id: UUID,
    investigation_type: str,
    status: str,
    idempotency_key: str,
    request_hash: str,
    result_json: dict[str, Any],
) -> bool:
    try:
        engine = get_database_engine()
        async with engine.begin() as connection:
            await connection.execute(
                text(
                    """
                    INSERT INTO investigations (
                        id, user_id, type, status, idempotency_key, request_hash,
                        result_json, created_at, expires_at
                    )
                    VALUES (
                        :id, :user_id, :type, :status, :idempotency_key, :request_hash,
                        CAST(:result_json AS jsonb), :created_at, :expires_at
                    )
                    ON CONFLICT (user_id, type, idempotency_key) DO NOTHING
                    """
                ),
                {
                    "id": investigation_id,
                    "user_id": user_id,
                    "type": investigation_type,
                    "status": status,
                    "idempotency_key": idempotency_key,
                    "request_hash": request_hash,
                    "result_json": json.dumps(result_json),
                    "created_at": datetime.now(UTC),
                    "expires_at": datetime.now(UTC) + timedelta(days=INVESTIGATION_RETENTION_DAYS),
                },
            )
        return True
    except Exception:
        _require_durable_storage()
        return False


async def persist_security_scan(
    scan_id: UUID,
    user_id: UUID,
    kind: str,
    risk_level: str,
    result_json: dict[str, Any],
) -> bool:
    try:
        engine = get_database_engine()
        async with engine.begin() as connection:
            await connection.execute(
                text(
                    """
                    INSERT INTO security_scan_results
                        (id, user_id, kind, risk_level, result_json, created_at)
                    VALUES
                        (:id, :user_id, :kind, :risk_level,
                         CAST(:result_json AS jsonb), :created_at)
                    """
                ),
                {
                    "id": scan_id,
                    "user_id": user_id,
                    "kind": kind,
                    "risk_level": risk_level,
                    "result_json": json.dumps(result_json),
                    "created_at": datetime.now(UTC),
                },
            )
        return True
    except Exception:
        _require_durable_storage()
        return False


# --- Owner-scoped reads -------------------------------------------------------------
#
# Every read filters by ``user_id`` explicitly. The owner context is also set so the
# row-level security policies from migration 0003 apply if the connection role is not
# the table owner (or if FORCE ROW LEVEL SECURITY is enabled later).


async def _set_owner(connection: Any, user_id: UUID) -> None:
    await connection.execute(
        text("SELECT set_config('app.current_user_id', :user_id, true)"),
        {"user_id": str(user_id)},
    )


async def _owner_rows(user_id: UUID, sql: str, params: dict[str, Any]) -> list[dict[str, Any]]:
    engine = get_database_engine()
    async with engine.begin() as connection:
        await _set_owner(connection, user_id)
        result = await connection.execute(text(sql), {"user_id": user_id, **params})
        return [dict(row) for row in result.mappings().all()]


async def get_incident(user_id: UUID, incident_id: UUID) -> dict[str, Any] | None:
    try:
        rows = await _owner_rows(
            user_id,
            """
            SELECT id, user_id, investigation_id, summary, status, severity, created_at
            FROM incidents
            WHERE id = :incident_id AND user_id = :user_id
            """,
            {"incident_id": incident_id},
        )
        return rows[0] if rows else None
    except Exception:
        _require_durable_storage()
        return None


async def list_incidents(user_id: UUID, limit: int = 50) -> list[dict[str, Any]] | None:
    try:
        return await _owner_rows(
            user_id,
            """
            SELECT id, user_id, investigation_id, summary, status, severity, created_at
            FROM incidents
            WHERE user_id = :user_id
            ORDER BY created_at DESC
            LIMIT :limit
            """,
            {"limit": limit},
        )
    except Exception:
        _require_durable_storage()
        return None


async def update_incident_status(user_id: UUID, incident_id: UUID, status: str) -> bool:
    try:
        engine = get_database_engine()
        async with engine.begin() as connection:
            await _set_owner(connection, user_id)
            result = await connection.execute(
                text(
                    """
                    UPDATE incidents SET status = :status
                    WHERE id = :incident_id AND user_id = :user_id
                    """
                ),
                {"status": status, "incident_id": incident_id, "user_id": user_id},
            )
        return result.rowcount > 0
    except Exception:
        _require_durable_storage()
        return False


async def list_devices(user_id: UUID) -> list[dict[str, Any]] | None:
    try:
        return await _owner_rows(
            user_id,
            """
            SELECT id, user_id, installation_id, os_version, last_seen
            FROM devices
            WHERE user_id = :user_id
            ORDER BY last_seen DESC
            LIMIT 50
            """,
            {},
        )
    except Exception:
        _require_durable_storage()
        return None


async def get_investigation(user_id: UUID, investigation_id: UUID) -> dict[str, Any] | None:
    try:
        rows = await _owner_rows(
            user_id,
            """
            SELECT id, user_id, type, status, idempotency_key, request_hash, result_json,
                   created_at, expires_at
            FROM investigations
            WHERE id = :investigation_id AND user_id = :user_id AND expires_at > now()
            """,
            {"investigation_id": investigation_id},
        )
        return rows[0] if rows else None
    except Exception:
        _require_durable_storage()
        return None


async def find_investigation_by_key(
    user_id: UUID, investigation_type: str, idempotency_key: str
) -> dict[str, Any] | None:
    try:
        rows = await _owner_rows(
            user_id,
            """
            SELECT id, user_id, type, status, idempotency_key, request_hash, result_json,
                   created_at, expires_at
            FROM investigations
            WHERE user_id = :user_id AND type = :type AND idempotency_key = :key
            """,
            {"type": investigation_type, "key": idempotency_key},
        )
        return rows[0] if rows else None
    except Exception:
        _require_durable_storage()
        return None


async def update_investigation_result(
    user_id: UUID,
    investigation_id: UUID,
    status: str,
    result_json: dict[str, Any],
) -> bool:
    try:
        engine = get_database_engine()
        async with engine.begin() as connection:
            await _set_owner(connection, user_id)
            result = await connection.execute(
                text(
                    """
                    UPDATE investigations
                    SET status = :status, result_json = CAST(:result_json AS jsonb)
                    WHERE id = :investigation_id AND user_id = :user_id
                    """
                ),
                {
                    "status": status,
                    "result_json": json.dumps(result_json),
                    "investigation_id": investigation_id,
                    "user_id": user_id,
                },
            )
        return result.rowcount > 0
    except Exception:
        _require_durable_storage()
        return False


async def dashboard_counts(user_id: UUID) -> dict[str, int] | None:
    try:
        rows = await _owner_rows(
            user_id,
            """
            SELECT
              (SELECT count(*) FROM devices WHERE user_id = :user_id) AS device_count,
              (SELECT count(*) FROM incidents
                 WHERE user_id = :user_id AND status <> 'resolved') AS open_incidents,
              (SELECT count(*) FROM investigations
                 WHERE user_id = :user_id AND expires_at > now()) AS investigation_count,
              (SELECT count(*) FROM security_scan_results
                 WHERE user_id = :user_id) AS scan_count
            """,
            {},
        )
        return {key: int(value) for key, value in rows[0].items()} if rows else None
    except Exception:
        _require_durable_storage()
        return None


async def list_notifications(user_id: UUID, limit: int = 50) -> list[dict[str, Any]] | None:
    try:
        return await _owner_rows(
            user_id,
            """
            SELECT id, type, payload_minimal, read_at, created_at
            FROM notifications
            WHERE user_id = :user_id
            ORDER BY created_at DESC
            LIMIT :limit
            """,
            {"limit": limit},
        )
    except Exception:
        _require_durable_storage()
        return None


async def persist_notification(
    user_id: UUID,
    notification_type: str,
    payload_minimal: dict[str, Any],
    notification_id: UUID | None = None,
) -> bool:
    try:
        engine = get_database_engine()
        async with engine.begin() as connection:
            await connection.execute(
                text(
                    """
                    INSERT INTO notifications (id, user_id, type, payload_minimal, created_at)
                    VALUES (:id, :user_id, :type, CAST(:payload AS jsonb), :created_at)
                    """
                ),
                {
                    "id": notification_id or uuid4(),
                    "user_id": user_id,
                    "type": notification_type,
                    "payload": json.dumps(payload_minimal),
                    "created_at": datetime.now(UTC),
                },
            )
        return True
    except Exception:
        _require_durable_storage()
        return False


# --- Account deletion -----------------------------------------------------------------


async def delete_user_data(user_id: UUID) -> bool:
    """Delete the user row; owned rows are removed by ON DELETE CASCADE.

    A minimal tombstone (no identifiers other than the opaque user id) and an audit
    record are written in the same transaction so deletion is verifiable.
    """
    try:
        engine = get_database_engine()
        now = datetime.now(UTC)
        async with engine.begin() as connection:
            await connection.execute(
                text(
                    """
                    INSERT INTO deletion_tombstones
                        (id, user_id, deleted_at, retention_until, scope)
                    VALUES (:id, :user_id, :deleted_at, :retention_until, 'account')
                    ON CONFLICT (user_id, scope) DO NOTHING
                    """
                ),
                {
                    "id": uuid4(),
                    "user_id": user_id,
                    "deleted_at": now,
                    "retention_until": now + timedelta(days=DELETION_TOMBSTONE_DAYS),
                },
            )
            await connection.execute(
                text("DELETE FROM users WHERE id = :user_id"), {"user_id": user_id}
            )
            await connection.execute(
                text(
                    """
                    INSERT INTO audit_logs (id, actor_ref, action, target_ref, timestamp, outcome)
                    VALUES (:id, 'self', 'account.delete', :target, :timestamp, 'success')
                    """
                ),
                {"id": uuid4(), "target": f"user:{user_id}", "timestamp": now},
            )
        return True
    except Exception:
        _require_durable_storage()
        return False


# --- Chat history -----------------------------------------------------------------------


async def get_chat_session(user_id: UUID, session_id: UUID) -> dict[str, Any] | None:
    try:
        rows = await _owner_rows(
            user_id,
            """
            SELECT id, user_id, locale, created_at, expires_at
            FROM chat_sessions
            WHERE id = :session_id AND user_id = :user_id AND expires_at > now()
            """,
            {"session_id": session_id},
        )
        return rows[0] if rows else None
    except Exception:
        _require_durable_storage()
        return None


async def create_chat_session(user_id: UUID, session_id: UUID, locale: str) -> bool:
    try:
        engine = get_database_engine()
        now = datetime.now(UTC)
        async with engine.begin() as connection:
            await _set_owner(connection, user_id)
            await connection.execute(
                text(
                    """
                    INSERT INTO chat_sessions (id, user_id, locale, created_at, expires_at)
                    VALUES (:id, :user_id, :locale, :created_at, :expires_at)
                    ON CONFLICT (id) DO NOTHING
                    """
                ),
                {
                    "id": session_id,
                    "user_id": user_id,
                    "locale": locale,
                    "created_at": now,
                    "expires_at": now + timedelta(days=CHAT_RETENTION_DAYS),
                },
            )
        return True
    except Exception:
        _require_durable_storage()
        return False


async def add_chat_message(user_id: UUID, session_id: UUID, role: str, redacted_text: str) -> bool:
    """Store a message only for a session owned by ``user_id``."""
    try:
        engine = get_database_engine()
        now = datetime.now(UTC)
        async with engine.begin() as connection:
            await _set_owner(connection, user_id)
            await connection.execute(
                text(
                    """
                    INSERT INTO chat_messages
                        (id, session_id, role, redacted_text, created_at, expires_at)
                    SELECT :id, s.id, :role, :redacted_text, :created_at, :expires_at
                    FROM chat_sessions s
                    WHERE s.id = :session_id AND s.user_id = :user_id
                    """
                ),
                {
                    "id": uuid4(),
                    "session_id": session_id,
                    "user_id": user_id,
                    "role": role,
                    "redacted_text": redacted_text,
                    "created_at": now,
                    "expires_at": now + timedelta(days=CHAT_RETENTION_DAYS),
                },
            )
        return True
    except Exception:
        _require_durable_storage()
        return False


async def list_chat_messages(
    user_id: UUID, session_id: UUID, limit: int = 12
) -> list[dict[str, Any]] | None:
    try:
        rows = await _owner_rows(
            user_id,
            """
            SELECT m.role, m.redacted_text, m.created_at
            FROM chat_messages m
            JOIN chat_sessions s ON s.id = m.session_id
            WHERE m.session_id = :session_id AND s.user_id = :user_id
              AND m.expires_at > now()
            ORDER BY m.created_at DESC
            LIMIT :limit
            """,
            {"session_id": session_id, "limit": limit},
        )
        return list(reversed(rows))
    except Exception:
        _require_durable_storage()
        return None


# --- Reputation (public threat intelligence; not personal data) ------------------------


async def find_reputation(kind: str, canonical_key: str) -> dict[str, Any] | None:
    """Return the highest-confidence unexpired indicator, or None when unknown."""
    try:
        engine = get_database_engine()
        async with engine.connect() as connection:
            row = (
                (
                    await connection.execute(
                        text(
                            """
                            SELECT kind, canonical_key, classification, confidence, source_id,
                                   verified_at, expires_at
                            FROM reputation_indicators
                            WHERE kind = :kind AND canonical_key = :key AND expires_at > now()
                            ORDER BY confidence DESC, verified_at DESC
                            LIMIT 1
                            """
                        ),
                        {"kind": kind, "key": canonical_key},
                    )
                )
                .mappings()
                .first()
            )
        return dict(row) if row else None
    except Exception:
        _require_durable_storage()
        return None


async def list_reputation_since(
    since: datetime | None, limit: int = 500
) -> list[dict[str, Any]] | None:
    try:
        engine = get_database_engine()
        async with engine.connect() as connection:
            result = await connection.execute(
                text(
                    """
                    SELECT kind, canonical_key, classification, confidence, source_id,
                           verified_at, expires_at
                    FROM reputation_indicators
                    WHERE expires_at > now()
                      AND (CAST(:since AS timestamptz) IS NULL OR verified_at > :since)
                    ORDER BY verified_at ASC
                    LIMIT :limit
                    """
                ),
                {"since": since, "limit": limit},
            )
            return [dict(row) for row in result.mappings().all()]
    except Exception:
        _require_durable_storage()
        return None


async def persist_reputation_report(
    report_id: UUID, user_id: UUID, number: str, category: str
) -> bool:
    try:
        engine = get_database_engine()
        async with engine.begin() as connection:
            await _set_owner(connection, user_id)
            await connection.execute(
                text(
                    """
                    INSERT INTO spam_reports
                        (id, user_id, subject_key, category, status, created_at)
                    VALUES
                        (:id, :user_id, :subject_key, :category, 'pending_moderation',
                         :created_at)
                    """
                ),
                {
                    "id": report_id,
                    "user_id": user_id,
                    "subject_key": f"phone:{number}",
                    "category": category,
                    "created_at": datetime.now(UTC),
                },
            )
        return True
    except Exception:
        _require_durable_storage()
        return False


async def count_recent_reports(user_id: UUID, hours: int = 24) -> int | None:
    try:
        rows = await _owner_rows(
            user_id,
            """
            SELECT count(*) AS total FROM spam_reports
            WHERE user_id = :user_id AND created_at > now() - make_interval(hours => :hours)
            """,
            {"hours": hours},
        )
        return int(rows[0]["total"]) if rows else 0
    except Exception:
        _require_durable_storage()
        return None


# --- Push endpoints (self-hosted UnifiedPush) -------------------------------------------------

MAX_PUSH_ENDPOINTS_PER_USER = 5


async def add_push_endpoint(user_id: UUID, endpoint: str) -> bool:
    """Register an endpoint; keeps only the newest few per user."""
    try:
        engine = get_database_engine()
        async with engine.begin() as connection:
            await _set_owner(connection, user_id)
            await connection.execute(
                text(
                    """
                    INSERT INTO push_endpoints (id, user_id, endpoint, created_at)
                    VALUES (:id, :user_id, :endpoint, :created_at)
                    ON CONFLICT (user_id, endpoint) DO UPDATE SET created_at = EXCLUDED.created_at
                    """
                ),
                {
                    "id": uuid4(),
                    "user_id": user_id,
                    "endpoint": endpoint,
                    "created_at": datetime.now(UTC),
                },
            )
            await connection.execute(
                text(
                    """
                    DELETE FROM push_endpoints
                    WHERE user_id = :user_id AND id NOT IN (
                        SELECT id FROM push_endpoints WHERE user_id = :user_id
                        ORDER BY created_at DESC LIMIT :keep
                    )
                    """
                ),
                {"user_id": user_id, "keep": MAX_PUSH_ENDPOINTS_PER_USER},
            )
        return True
    except Exception:
        _require_durable_storage()
        return False


async def list_push_endpoints(user_id: UUID) -> list[str] | None:
    try:
        rows = await _owner_rows(
            user_id,
            "SELECT endpoint FROM push_endpoints WHERE user_id = :user_id ORDER BY created_at DESC",
            {},
        )
        return [row["endpoint"] for row in rows]
    except Exception:
        _require_durable_storage()
        return None


async def remove_push_endpoint(user_id: UUID, endpoint: str | None) -> bool:
    """Remove one endpoint, or all of the user's endpoints when ``endpoint`` is None."""
    try:
        engine = get_database_engine()
        async with engine.begin() as connection:
            await _set_owner(connection, user_id)
            await connection.execute(
                text(
                    """
                    DELETE FROM push_endpoints
                    WHERE user_id = :user_id
                      AND (CAST(:endpoint AS text) IS NULL OR endpoint = :endpoint)
                    """
                ),
                {"user_id": user_id, "endpoint": endpoint},
            )
        return True
    except Exception:
        _require_durable_storage()
        return False
