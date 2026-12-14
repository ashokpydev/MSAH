from __future__ import annotations

import threading
from dataclasses import dataclass, field
from datetime import UTC, datetime, timedelta
from uuid import UUID, uuid4

from shared.auth import (
    RefreshSession,
    hash_password,
    new_refresh_token,
    verify_password,
)


@dataclass
class User:
    id: UUID
    email: str | None
    phone: str | None
    locale: str
    password_hash: str
    status: str = "active"
    created_at: datetime = field(default_factory=lambda: datetime.now(UTC))


@dataclass
class Consent:
    id: UUID
    user_id: UUID
    purpose: str
    granted: bool
    policy_version: str
    recorded_at: datetime


@dataclass
class Device:
    id: UUID
    user_id: UUID
    installation_id: str
    os_version: str
    last_seen: datetime


@dataclass
class Investigation:
    id: UUID
    user_id: UUID
    type: str
    status: str
    idempotency_key: str
    request_hash: str
    result_json: dict
    created_at: datetime
    expires_at: datetime
    redacted_input: str = ""
    locale: str = "en-IN"


@dataclass
class Incident:
    id: UUID
    user_id: UUID
    investigation_id: UUID | None
    summary: str
    status: str
    severity: str
    created_at: datetime


class MemoryStore:
    def __init__(self) -> None:
        self.lock = threading.RLock()
        self.users: dict[UUID, User] = {}
        self.sessions: dict[UUID, RefreshSession] = {}
        self.consents: dict[UUID, Consent] = {}
        self.devices: dict[UUID, Device] = {}
        self.investigations: dict[UUID, Investigation] = {}
        self.incidents: dict[UUID, Incident] = {}
        self.reputation_reports: list[dict] = []
        self.notifications: list[dict] = []
        self.push_endpoints: dict[UUID, list[str]] = {}
        self.refresh_tokens: dict[str, UUID] = {}
        self.challenges: dict[UUID, tuple[str, str | None, str | None, str]] = {}
        # Issue time and failed attempts per challenge; absent means fresh with no failures.
        self.challenge_meta: dict[UUID, tuple[datetime, int]] = {}
        self.family_groups: dict[UUID, dict] = {}
        self.entitlements: dict[UUID, dict] = {}
        self.app_scan_results: list[dict] = []
        self.device_scan_results: list[dict] = []
        self.network_results: list[dict] = []
        # Development-only fallback for chat history when PostgreSQL is unavailable.
        self.chat_sessions: dict[UUID, dict] = {}

    def create_user(
        self,
        email: str | None,
        phone: str | None,
        password: str,
        locale: str,
    ) -> tuple[User | None, str | None]:
        with self.lock:
            for user in self.users.values():
                if email and user.email == email.lower():
                    return None, "IDENTIFIER_EXISTS"
                if phone and user.phone == phone:
                    return None, "IDENTIFIER_EXISTS"
            user = User(
                id=uuid4(),
                email=email.lower() if email else None,
                phone=phone,
                locale=locale,
                password_hash=hash_password(password),
            )
            self.users[user.id] = user
            return user, None

    def authenticate(self, identifier: str, password: str) -> User | None:
        normalized = identifier.lower()
        with self.lock:
            for user in self.users.values():
                if user.email == normalized or user.phone == identifier:
                    if user.status == "active" and verify_password(password, user.password_hash):
                        return user
        return None

    def create_refresh_session(self, user_id: UUID) -> tuple[str, UUID]:
        token, digest = new_refresh_token()
        session_id = uuid4()
        with self.lock:
            self.sessions[session_id] = RefreshSession(
                id=session_id,
                user_id=user_id,
                refresh_digest=digest,
                expires_at=datetime.now(UTC) + timedelta(days=30),
            )
            self.refresh_tokens[digest] = session_id
        return token, session_id

    def revoke_refresh_session(self, session_id: UUID) -> None:
        with self.lock:
            session = self.sessions.get(session_id)
            if session:
                self.sessions[session_id] = RefreshSession(
                    id=session.id,
                    user_id=session.user_id,
                    refresh_digest=session.refresh_digest,
                    expires_at=session.expires_at,
                    revoked_at=datetime.now(UTC),
                )

    def revoke_all_for_user(self, user_id: UUID) -> None:
        with self.lock:
            for session_id, session in list(self.sessions.items()):
                if session.user_id == user_id:
                    self.revoke_refresh_session(session_id)


store = MemoryStore()
