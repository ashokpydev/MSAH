import asyncio
import hashlib
import hmac
import logging
from contextlib import asynccontextmanager
from dataclasses import replace
from datetime import UTC, datetime, timedelta
from typing import Annotated
from uuid import UUID, uuid4

import httpx
from fastapi import (
    APIRouter,
    Depends,
    FastAPI,
    File,
    Form,
    Header,
    HTTPException,
    Query,
    Request,
    Response,
    UploadFile,
)
from pydantic import BaseModel, ConfigDict, Field, field_validator
from starlette.concurrency import run_in_threadpool

from shared import postgres_repository as repository
from shared.assessments import (
    Assessment,
    ReputationHit,
    assess_message,
    assess_qr,
    assess_upi,
    assess_url,
    redact_model_input,
    validate_public_url,
)
from shared.auth import (
    RefreshSession,
    decode_access_token,
    encode_access_token,
    verify_password,
    verify_refresh_token,
)
from shared.cache import check_redis
from shared.config import get_settings
from shared.database import check_database
from shared.errors import install_error_handlers
from shared.file_scan import MAX_FILE_BYTES, VERDICT_RISK, load_yara_rules, scan_bytes
from shared.health import check_dependencies
from shared.incidents import incident_recovery_guidance
from shared.investigations import INVESTIGATION_TYPES, run_investigation
from shared.logging_config import configure_logging
from shared.metrics import FILE_SCANS, install_metrics
from shared.middleware import install_request_middleware
from shared.object_storage import get_object_storage, user_prefix
from shared.postgres_repository import (
    create_refresh_session as persist_refresh_session,
)
from shared.postgres_repository import (
    create_user as persist_user,
)
from shared.postgres_repository import (
    find_user_by_id,
    persist_consent,
    persist_device,
    persist_incident,
    persist_investigation,
    persist_security_scan,
    revoke_refresh_session,
)
from shared.posture import assess_app_metadata, assess_device_posture, assess_network_posture
from shared.push import send_wake_up, validate_endpoint
from shared.request_ids import request_id_for
from shared.risk import MODEL_VERSION
from shared.store import User, store
from shared.threat_feeds import canonical_url
from shared.verification_codes import (
    CodeDeliveryUnavailable,
    code_digest,
    code_matches,
    deliver_code,
    generate_code,
)

logger = logging.getLogger(__name__)

REPORTS_PER_USER_PER_DAY = 20
FILE_SCANS_PER_USER_PER_HOUR = 20
_file_scan_times: dict[UUID, list[datetime]] = {}


def _check_file_scan_quota(user_id: UUID) -> None:
    """Per-user, per-process bound on file scans (ClamAV and YARA are CPU-heavy)."""
    now = datetime.now(UTC)
    with store.lock:
        recent = [
            moment
            for moment in _file_scan_times.get(user_id, [])
            if now - moment < timedelta(hours=1)
        ]
        if len(recent) >= FILE_SCANS_PER_USER_PER_HOUR:
            raise HTTPException(status_code=429, detail="file scan limit reached")
        recent.append(now)
        _file_scan_times[user_id] = recent


async def _notify(user_id: UUID, notification_type: str, payload_minimal: dict[str, str]) -> None:
    """Record an owner notification and send a content-free push ping.

    Push failures never fail the request: the notification stays readable through
    ``GET /api/v1/notifications``.
    """
    notification = {
        "id": str(uuid4()),
        "user_id": str(user_id),
        "type": notification_type,
        "payload": payload_minimal,
        "read_at": None,
        "created_at": datetime.now(UTC).isoformat(),
    }
    with store.lock:
        store.notifications.append(notification)
        endpoints = list(store.push_endpoints.get(user_id, []))
    await repository.persist_notification(
        user_id, notification_type, payload_minimal, UUID(notification["id"])
    )
    if not get_settings().push_enabled:
        return
    durable = await repository.list_push_endpoints(user_id)
    try:
        await send_wake_up(sorted(set(endpoints) | set(durable or [])), notification_type)
    except Exception:
        logger.warning("push dispatch failed", extra={"event": "push_failed"})


def _merge_by_id(durable: list[dict] | None, memory: list[dict], limit: int = 50) -> list[dict]:
    """Prefer durable rows; add development-only memory rows that never reached storage."""
    merged: dict[str, dict] = {}
    for row in durable or []:
        merged[str(row["id"])] = row
    for row in memory:
        merged.setdefault(str(row["id"]), row)
    return list(merged.values())[:limit]


def _iso(value: object) -> object:
    return value.isoformat() if isinstance(value, datetime) else value


def _assessment_response(
    assessment: Assessment, qr_type: str | None = None
) -> "AssessmentResponse":
    return AssessmentResponse(
        request_id=uuid4(),
        status=assessment.status,
        threat_type=assessment.threat_type,
        risk_level=assessment.risk_level,
        risk_score=assessment.risk_score,
        confidence=assessment.confidence,
        evidence=[
            AssessmentEvidence(
                id=f"e{index}",
                kind=item.kind,
                finding=item.finding,
                source_id=item.source_id,
            )
            for index, item in enumerate(assessment.evidence, start=1)
        ],
        actions=list(assessment.recommended_actions),
        decoded=assessment.decoded,
        qr_type=qr_type,
        requires_user_confirmation=assessment.requires_user_confirmation,
        analysis_version=assessment.model_version or MODEL_VERSION,
    )


async def _domain_reputation(url: str) -> ReputationHit | None:
    hostname, error = validate_public_url(url)
    if error or hostname is None:
        return None
    # Exact URL indicators (OpenPhish, URLhaus) first, then the exact host. Parent domains
    # are not matched: a listed page on a shared host must not mark the whole host.
    url_key = canonical_url(url)
    row = await repository.find_reputation("url", url_key) if url_key else None
    if row is None:
        row = await repository.find_reputation("domain", hostname.removeprefix("www."))
    if row is None:
        return None
    return ReputationHit(
        classification=row["classification"],
        confidence=float(row["confidence"]),
        source_id=row["source_id"],
    )


class MessageAnalysisRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    text: str = Field(min_length=1, max_length=8192)
    locale: str = Field(default="en-IN", pattern=r"^(en-IN|te-IN)$")


class UrlAnalysisRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    url: str = Field(min_length=1, max_length=2048)
    locale: str = Field(default="en-IN", pattern=r"^(en-IN|te-IN)$")


class AssessmentEvidence(BaseModel):
    id: str
    kind: str
    finding: str
    source_id: str


class AssessmentResponse(BaseModel):
    """SRS section 13 standard threat-analysis response.

    ``confidence`` is evidence coverage (share of model weight backed by evidence),
    not a calibrated probability.
    """

    request_id: UUID
    status: str
    threat_type: str = "unknown"
    risk_level: str
    risk_score: int | None = None
    confidence: float | None = None
    evidence: list[AssessmentEvidence] = Field(default_factory=list)
    actions: list[str] = Field(default_factory=list)
    references: list[dict[str, str]] = Field(default_factory=list)
    decoded: dict[str, str] = Field(default_factory=dict)
    qr_type: str | None = None
    requires_user_confirmation: bool = False
    analysis_version: str = MODEL_VERSION
    policy_version: str = "deterministic-v2"


class RegisterRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    email: str | None = Field(default=None, max_length=254)
    phone: str | None = Field(default=None, max_length=32)
    password: str = Field(min_length=12, max_length=128)
    locale: str = Field(default="en-IN", pattern=r"^(en-IN|te-IN)$")


class VerifyRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    challenge_id: UUID
    otp: str = Field(min_length=4, max_length=8)


class LoginRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    identifier: str = Field(min_length=3, max_length=254)
    password: str = Field(min_length=12, max_length=128)


class RefreshRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    refresh_token: str = Field(min_length=32, max_length=128)


class LogoutRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    refresh_token: str = Field(min_length=32, max_length=128)


class ConsentRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    purpose: str = Field(min_length=1, max_length=64)
    granted: bool
    policy_version: str = Field(min_length=1, max_length=32)


class DeviceRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    installation_id: str = Field(min_length=8, max_length=128)
    os_version: str = Field(min_length=1, max_length=32)


class ReputationRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    number: str = Field(min_length=3, max_length=32)
    device_id: UUID | None = None


class PushEndpointRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    endpoint: str = Field(min_length=8, max_length=512)


class ReportRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    number: str = Field(min_length=3, max_length=32)
    category: str = Field(min_length=1, max_length=64)


class QrRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    decoded_payload: str = Field(min_length=1, max_length=4096)
    locale: str = Field(default="en-IN", pattern=r"^(en-IN|te-IN)$")


class UpiRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    decoded_payment_fields: dict[str, str] = Field(max_length=20)
    locale: str = Field(default="en-IN", pattern=r"^(en-IN|te-IN)$")


class IncidentRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    investigation_id: UUID | None = None
    summary: str = Field(min_length=1, max_length=8192)
    severity: str = Field(default="moderate", pattern=r"^(low|moderate|high|critical)$")


class InvestigationRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    type: str = Field(min_length=1, max_length=32)
    redacted_input: str = Field(min_length=1, max_length=8192)
    locale: str = Field(default="en-IN", pattern=r"^(en-IN|te-IN)$")

    @field_validator("type")
    @classmethod
    def supported_type(cls, value: str) -> str:
        if value.lower() not in INVESTIGATION_TYPES:
            raise ValueError("unsupported investigation type")
        return value.lower()

    @field_validator("redacted_input")
    @classmethod
    def redact_sensitive_values(cls, value: str) -> str:
        return redact_model_input(value)


class IncidentStatusRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    status: str = Field(pattern=r"^(open|in_progress|resolved)$")


class ChatRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    text: str = Field(min_length=1, max_length=8192)
    locale: str = Field(default="en-IN", pattern=r"^(en-IN|te-IN)$")
    session_id: UUID | None = None

    @field_validator("text")
    @classmethod
    def redact_sensitive_values(cls, value: str) -> str:
        return redact_model_input(value)


class FamilyCreateRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    name: str = Field(min_length=1, max_length=64)


class FamilyInviteRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    group_id: UUID
    member_email: str = Field(min_length=3, max_length=254)
    alert_scope: str = Field(min_length=1, max_length=64)


class FamilyConsentRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    group_id: UUID
    granted: bool
    alert_scope: str = Field(min_length=1, max_length=64)


class SubscriptionRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    plan: str = Field(pattern=r"^(free|premium|family)$")


class DevicePostureRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    os_version: str = Field(min_length=1, max_length=32)
    patch_level: str | None = Field(default=None, max_length=32)
    screen_lock_enabled: bool
    integrity_available: bool = False
    integrity_label: str | None = Field(default=None, max_length=64)


class AppMetadataRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    package_name: str = Field(min_length=3, max_length=256)
    install_source: str = Field(min_length=1, max_length=64)
    permissions: list[str] = Field(default_factory=list, max_length=100)


class NetworkPostureRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    network_type: str = Field(min_length=1, max_length=32)
    ssid_is_known: bool = False
    encryption: str = Field(min_length=1, max_length=32)


async def get_current_user(authorization: str | None = Header(default=None)) -> UUID:
    if authorization is None or not authorization.lower().startswith("bearer "):
        raise HTTPException(status_code=401, detail="unauthorized")
    token = authorization.split(" ", 1)[1].strip()
    user_id = decode_access_token(token)
    if user_id is None:
        raise HTTPException(status_code=401, detail="unauthorized")
    if get_settings().environment.lower() != "development" or user_id not in store.users:
        row = await find_user_by_id(user_id)
        if row is None:
            raise HTTPException(status_code=401, detail="unauthorized")
        _cache_user(row)
    if store.users[user_id].status != "active":
        raise HTTPException(status_code=401, detail="unauthorized")
    return user_id


CurrentUser = Annotated[UUID, Depends(get_current_user)]


# Verification challenges: short life, limited attempts, code kept only as an HMAC.
CHALLENGE_TTL = timedelta(minutes=10)
CHALLENGE_MAX_ATTEMPTS = 5


async def _issue_challenge(email: str | None, phone: str | None, locale: str) -> tuple[UUID, str]:
    """Create a challenge and deliver its code. Returns (challenge id, delivery channel)."""
    now = datetime.now(UTC)
    challenge_id = uuid4()
    code = generate_code()
    with store.lock:
        for stale in [
            key
            for key, (issued_at, _) in store.challenge_meta.items()
            if now - issued_at > CHALLENGE_TTL
        ]:
            store.challenges.pop(stale, None)
            store.challenge_meta.pop(stale, None)
        store.challenges[challenge_id] = (code_digest(code), email, phone, locale)
        store.challenge_meta[challenge_id] = (now, 0)
    try:
        channel = await deliver_code(code, email, locale)
    except CodeDeliveryUnavailable:
        with store.lock:
            store.challenges.pop(challenge_id, None)
            store.challenge_meta.pop(challenge_id, None)
        raise
    return challenge_id, channel


def _challenge_response(challenge_id: UUID, channel: str) -> dict[str, str]:
    return {
        "challenge_id": str(challenge_id),
        "status": "verification_required",
        "delivery": channel,
    }


def _cache_user(row: dict) -> User:
    """Mirror a durable users row into the process cache. PostgreSQL stays authoritative."""
    user = User(
        id=row["id"],
        email=row["email"],
        phone=row["phone"],
        locale=row["locale"],
        password_hash=row["password_hash"],
        status=row["status"],
        created_at=row["created_at"],
    )
    with store.lock:
        store.users[user.id] = user
    return user


async def _authenticate(identifier: str, password: str) -> User | None:
    """Check the process cache first, then PostgreSQL, so accounts survive restarts."""
    user = store.authenticate(identifier, password)
    if user is not None:
        return user
    row = await repository.find_user(identifier)
    if row is None or row["status"] != "active":
        return None
    if not verify_password(password, row["password_hash"]):
        return None
    return _cache_user(row)


async def _refresh_session_for(digest: str) -> RefreshSession | None:
    with store.lock:
        session_id = store.refresh_tokens.get(digest)
        session = store.sessions.get(session_id) if session_id else None
    if session is not None:
        return session
    row = await repository.get_refresh_session(digest)
    if row is None:
        return None
    session = RefreshSession(
        id=row["id"],
        user_id=row["user_id"],
        refresh_digest=row["refresh_digest"],
        expires_at=row["expires_at"],
        revoked_at=row["revoked_at"],
    )
    with store.lock:
        store.sessions[session.id] = session
        store.refresh_tokens[digest] = session.id
    if session.user_id not in store.users:
        user_row = await find_user_by_id(session.user_id)
        if user_row is not None:
            _cache_user(user_row)
    return session


def require_development_identity() -> None:
    """Fixed-code challenges are a local development facility only."""
    if get_settings().environment.lower() != "development":
        raise HTTPException(status_code=503, detail="identity provider is not configured")


@asynccontextmanager
async def lifespan(app: FastAPI):
    configure_logging(get_settings().log_level)
    yield


def create_app() -> FastAPI:
    app = FastAPI(
        title="Core API",
        version="0.1.0",
        description="Unbranded foundation API; business endpoints are not implemented.",
        lifespan=lifespan,
    )
    install_request_middleware(app)
    # Added last so it wraps the other middleware and also counts rejected requests.
    install_metrics(app, "core-api")
    install_error_handlers(app)
    # SRS section 13: every business endpoint is versioned under /api/v1.
    api = APIRouter(prefix="/api/v1")

    @app.get("/health/live", tags=["health"])
    async def liveness() -> dict[str, str]:
        return {"status": "alive"}

    @app.get("/health/ready", tags=["health"])
    async def readiness(response: Response) -> dict[str, object]:
        healthy, checks = await check_dependencies(
            {
                "database": check_database,
                "cache": check_redis,
                **(
                    {"object_storage": get_object_storage().check}
                    if get_object_storage().enabled
                    else {}
                ),
            }
        )
        if not healthy:
            response.status_code = 503
        return {"status": "ready" if healthy else "not_ready", "checks": checks}

    @api.get("/status", tags=["foundation"])
    async def foundation_status(request: Request) -> dict[str, str]:
        return {
            "status": "foundation_only",
            "request_id": request_id_for(request),
        }

    @api.post("/messages/analyse", response_model=AssessmentResponse, tags=["analysis"])
    async def analyse_message(payload: MessageAnalysisRequest) -> AssessmentResponse:
        return _assessment_response(assess_message(payload.text, payload.locale))

    @api.post("/urls/analyse", response_model=AssessmentResponse, tags=["analysis"])
    async def analyse_url(payload: UrlAnalysisRequest) -> AssessmentResponse:
        reputation = await _domain_reputation(payload.url)
        return _assessment_response(assess_url(payload.url, payload.locale, reputation))

    @api.post(
        "/auth/register",
        tags=["auth"],
        status_code=202,
        dependencies=[Depends(require_development_identity)],
    )
    async def register(payload: RegisterRequest) -> dict[str, str]:
        if payload.email is None and payload.phone is None:
            raise HTTPException(status_code=422, detail="email or phone is required")
        for identifier in (payload.email, payload.phone):
            if identifier and await repository.find_user(identifier) is not None:
                raise HTTPException(status_code=409, detail="identifier already exists")
        user, error = store.create_user(
            payload.email,
            payload.phone,
            payload.password,
            payload.locale,
        )
        if error:
            raise HTTPException(status_code=409, detail="identifier already exists")
        await persist_user(
            user.id,
            user.email,
            user.phone,
            user.password_hash,
            user.locale,
        )
        challenge_id, channel = await _issue_challenge(payload.email, payload.phone, payload.locale)
        return _challenge_response(challenge_id, channel)

    @api.post("/auth/verify", tags=["auth"], dependencies=[Depends(require_development_identity)])
    async def verify(payload: VerifyRequest) -> dict[str, object]:
        now = datetime.now(UTC)
        with store.lock:
            challenge = store.challenges.get(payload.challenge_id)
            issued_at, failures = store.challenge_meta.get(payload.challenge_id, (now, 0))
            expired = challenge is None or now - issued_at > CHALLENGE_TTL
            correct = not expired and code_matches(payload.otp, challenge[0])
            if expired or correct or failures + 1 >= CHALLENGE_MAX_ATTEMPTS:
                # Single use on success; discarded once expired or out of attempts.
                store.challenges.pop(payload.challenge_id, None)
                store.challenge_meta.pop(payload.challenge_id, None)
            else:
                store.challenge_meta[payload.challenge_id] = (issued_at, failures + 1)
        if expired:
            raise HTTPException(status_code=404, detail="challenge not found")
        if not correct:
            raise HTTPException(status_code=422, detail="invalid verification code")
        _, email, phone, locale = challenge
        user = next(
            (
                item
                for item in store.users.values()
                if (email and item.email == email.lower()) or (phone and item.phone == phone)
            ),
            None,
        )
        if user is None:
            raise HTTPException(status_code=404, detail="user not found")
        if user.status != "active":
            raise HTTPException(status_code=401, detail="unauthorized")
        refresh_token, _ = store.create_refresh_session(user.id)
        refresh_digest = hashlib.sha256(refresh_token.encode("utf-8")).hexdigest()
        session_id = store.refresh_tokens.get(refresh_digest)
        if session_id is not None:
            session = store.sessions[session_id]
            await persist_refresh_session(
                session.id,
                session.user_id,
                session.refresh_digest,
                session.expires_at,
            )
        return {
            "access_token": encode_access_token(user.id),
            "refresh_token": refresh_token,
            "token_type": "bearer",
        }

    @api.post(
        "/auth/login",
        tags=["auth"],
        status_code=202,
        dependencies=[Depends(require_development_identity)],
    )
    async def login(payload: LoginRequest) -> dict[str, str]:
        user = await _authenticate(payload.identifier, payload.password)
        if user is None:
            raise HTTPException(status_code=401, detail="invalid credentials")
        challenge_id, channel = await _issue_challenge(user.email, user.phone, user.locale)
        return _challenge_response(challenge_id, channel)

    @api.post("/auth/refresh", tags=["auth"])
    async def refresh(payload: RefreshRequest) -> dict[str, str]:
        digest = hashlib.sha256(payload.refresh_token.encode("utf-8")).hexdigest()
        session = await _refresh_session_for(digest)
        if session is None or session.revoked_at is not None:
            raise HTTPException(status_code=401, detail="invalid refresh token")
        if session.expires_at <= datetime.now(UTC):
            raise HTTPException(status_code=401, detail="refresh token expired")
        user = store.users.get(session.user_id)
        if user is None or user.status != "active":
            raise HTTPException(status_code=401, detail="invalid refresh token")
        if not verify_refresh_token(payload.refresh_token, session.refresh_digest):
            raise HTTPException(status_code=401, detail="invalid refresh token")
        store.revoke_refresh_session(session.id)
        await revoke_refresh_session(session.id)
        new_token, _ = store.create_refresh_session(session.user_id)
        new_digest = hashlib.sha256(new_token.encode("utf-8")).hexdigest()
        new_session_id = store.refresh_tokens.get(new_digest)
        if new_session_id is not None:
            new_session = store.sessions[new_session_id]
            await persist_refresh_session(
                new_session.id,
                new_session.user_id,
                new_session.refresh_digest,
                new_session.expires_at,
            )
        return {
            "access_token": encode_access_token(session.user_id),
            "refresh_token": new_token,
            "token_type": "bearer",
        }

    @api.post("/auth/logout", tags=["auth"], status_code=204)
    async def logout(payload: LogoutRequest) -> Response:
        digest = hashlib.sha256(payload.refresh_token.encode("utf-8")).hexdigest()
        # Looks in PostgreSQL too, so a session issued before a restart is still revoked.
        session = await _refresh_session_for(digest)
        if session is not None:
            store.revoke_refresh_session(session.id)
            # The durable revoke is awaited outside the thread lock so the event loop is
            # never blocked while holding it.
            await revoke_refresh_session(session.id)
            # A signed-out phone must stop receiving alerts for this account.
            with store.lock:
                store.push_endpoints.pop(session.user_id, None)
            await repository.remove_push_endpoint(session.user_id, None)
        return Response(status_code=204)

    @api.get("/users/me", tags=["users"])
    async def user_profile(user_id: CurrentUser) -> dict[str, object]:
        user = store.users[user_id]
        return {
            "id": str(user.id),
            "email": user.email,
            "phone": user.phone,
            "locale": user.locale,
            "status": user.status,
        }

    @api.delete("/users/me", tags=["users"], status_code=202)
    async def delete_user(user_id: CurrentUser) -> dict[str, str]:
        # Stored objects go first: if the object store is unavailable the request fails
        # with 503 before anything else is removed, so the client can safely retry.
        await get_object_storage().delete_prefix(user_prefix(user_id))
        store.revoke_all_for_user(user_id)
        # Durable deletion: the users row cascades to sessions, consents, devices,
        # investigations, incidents, chats, notifications, scans and reports.
        durable = await repository.delete_user_data(user_id)
        with store.lock:
            store.chat_sessions = {
                key: value
                for key, value in store.chat_sessions.items()
                if value["user_id"] != user_id
            }
            store.reputation_reports = [
                item for item in store.reputation_reports if item["user_id"] != str(user_id)
            ]
            store.notifications = [
                item for item in store.notifications if item.get("user_id") != str(user_id)
            ]
            for results in (
                store.app_scan_results,
                store.device_scan_results,
                store.network_results,
            ):
                results[:] = [item for item in results if item["user_id"] != str(user_id)]
            store.entitlements.pop(user_id, None)
            store.push_endpoints.pop(user_id, None)
            store.users.pop(user_id, None)
            store.consents = {
                key: value for key, value in store.consents.items() if value.user_id != user_id
            }
            store.devices = {
                key: value for key, value in store.devices.items() if value.user_id != user_id
            }
            store.investigations = {
                key: value
                for key, value in store.investigations.items()
                if value.user_id != user_id
            }
            store.incidents = {
                key: value for key, value in store.incidents.items() if value.user_id != user_id
            }
        return {"status": "deleted" if durable else "deleted_from_development_memory"}

    @api.post("/consents", tags=["consents"])
    async def record_consent(
        payload: ConsentRequest,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        from shared.store import Consent

        consent = Consent(
            id=uuid4(),
            user_id=user_id,
            purpose=payload.purpose,
            granted=payload.granted,
            policy_version=payload.policy_version,
            recorded_at=datetime.now(UTC),
        )
        with store.lock:
            store.consents[consent.id] = consent
        await persist_consent(
            consent.id,
            consent.user_id,
            consent.purpose,
            consent.granted,
            consent.policy_version,
        )
        return {
            "id": str(consent.id),
            "purpose": consent.purpose,
            "granted": consent.granted,
            "policy_version": consent.policy_version,
        }

    @api.post("/devices", tags=["devices"], status_code=201)
    async def register_device(
        payload: DeviceRequest,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        from shared.store import Device

        with store.lock:
            existing = next(
                (
                    item
                    for item in store.devices.values()
                    if item.user_id == user_id and item.installation_id == payload.installation_id
                ),
                None,
            )
            if existing:
                device = existing
                device.os_version = payload.os_version
                device.last_seen = datetime.now(UTC)
            else:
                device = Device(
                    id=uuid4(),
                    user_id=user_id,
                    installation_id=payload.installation_id,
                    os_version=payload.os_version,
                    last_seen=datetime.now(UTC),
                )
                store.devices[device.id] = device
        await persist_device(
            device.id,
            user_id,
            device.installation_id,
            device.os_version,
        )
        return {"id": str(device.id), "installation_id": device.installation_id}

    @api.get("/devices", tags=["devices"])
    async def list_devices(user_id: CurrentUser) -> dict[str, object]:
        durable = await repository.list_devices(user_id)
        memory = [
            {
                "id": device.id,
                "installation_id": device.installation_id,
                "os_version": device.os_version,
                "last_seen": device.last_seen,
            }
            for device in store.devices.values()
            if device.user_id == user_id
        ]
        items = [
            {
                "id": str(row["id"]),
                "installation_id": row["installation_id"],
                "os_version": row["os_version"],
                "last_seen": _iso(row["last_seen"]),
            }
            for row in _merge_by_id(durable, memory)
        ]
        return {"items": items, "cursor": None}

    @api.post("/calls/reputation", tags=["call-security"])
    async def call_reputation(
        payload: ReputationRequest,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        normalized = "".join(character for character in payload.number if character.isdigit())
        if len(normalized) < 7:
            raise HTTPException(status_code=422, detail="invalid phone number")
        row = await repository.find_reputation("phone", normalized[-10:])
        if row is None:
            # Missing reputation is unknown, never "safe" (SRS acceptance: unknown call).
            return {
                "number": normalized,
                "risk_level": "unknown",
                "risk_score": None,
                "confidence": None,
                "status": "unknown",
                "classification": None,
                "source": "no_verified_reputation",
                "expires_at": None,
            }
        confidence = float(row["confidence"])
        malicious = row["classification"].lower() in {"spam", "fraud", "scam", "malicious"}
        score = int(round(60 + 40 * confidence)) if malicious else 0
        return {
            "number": normalized,
            "risk_level": ("critical" if score >= 75 else "high") if malicious else "low",
            "risk_score": score,
            "confidence": confidence,
            "status": "verified",
            "classification": row["classification"],
            "source": row["source_id"],
            "expires_at": _iso(row["expires_at"]),
        }

    @api.post("/calls/report", tags=["call-security"], status_code=202)
    async def call_report(
        payload: ReportRequest,
        user_id: CurrentUser,
        idempotency_key: str | None = Header(default=None),
    ) -> dict[str, str]:
        if idempotency_key is None:
            raise HTTPException(status_code=400, detail="Idempotency-Key is required")
        normalized = "".join(character for character in payload.number if character.isdigit())
        if len(normalized) < 7:
            raise HTTPException(status_code=422, detail="invalid phone number")
        with store.lock:
            existing = next(
                (
                    item
                    for item in store.reputation_reports
                    if item["user_id"] == str(user_id)
                    and item["idempotency_key"] == idempotency_key
                ),
                None,
            )
            if existing:
                return {"moderation_id": existing["id"], "status": existing["status"]}
            recent_memory = sum(
                item["user_id"] == str(user_id) for item in store.reputation_reports
            )
        # Community-report manipulation control (CALL-014): reports never change
        # reputation directly; they enter moderation and are rate limited per user.
        recent = await repository.count_recent_reports(user_id)
        if max(recent or 0, recent_memory) >= REPORTS_PER_USER_PER_DAY:
            raise HTTPException(status_code=429, detail="report limit reached")
        moderation_id = uuid4()
        with store.lock:
            store.reputation_reports.append(
                {
                    "id": str(moderation_id),
                    "user_id": str(user_id),
                    "number": normalized,
                    "category": payload.category,
                    "status": "pending_moderation",
                    "idempotency_key": idempotency_key,
                }
            )
        await repository.persist_reputation_report(
            moderation_id, user_id, normalized[-10:], payload.category
        )
        return {"moderation_id": str(moderation_id), "status": "pending_moderation"}

    @api.get("/threats/delta", tags=["threat-intelligence"])
    async def threats_delta(
        user_id: CurrentUser,
        since: Annotated[datetime | None, Query()] = None,
        limit: Annotated[int, Query(ge=1, le=1000)] = 500,
    ) -> dict[str, object]:
        """Verified, unexpired public indicators for the on-device cache (CALL-010)."""
        rows = await repository.list_reputation_since(since, limit) or []
        items = [
            {
                "kind": row["kind"],
                "key": row["canonical_key"],
                "classification": row["classification"],
                "confidence": float(row["confidence"]),
                "source_id": row["source_id"],
                "verified_at": _iso(row["verified_at"]),
                "expires_at": _iso(row["expires_at"]),
            }
            for row in rows
        ]
        cursor = items[-1]["verified_at"] if len(items) == limit else None
        return {
            "items": items,
            "cursor": cursor,
            "snapshot": "verified_only",
            "signature": None,
            "signature_status": "unsigned_development_snapshot",
        }

    @api.post("/qr/analyse", tags=["analysis"], response_model=AssessmentResponse)
    async def analyse_qr(payload: QrRequest) -> AssessmentResponse:
        qr_type, assessment = assess_qr(payload.decoded_payload, payload.locale)
        if qr_type == "url":
            url = payload.decoded_payload.strip()
            reputation = await _domain_reputation(url)
            if reputation is not None:
                assessment = replace(
                    assess_url(url, payload.locale, reputation),
                    decoded={"url": url[:2048]},
                    requires_user_confirmation=True,
                )
        return _assessment_response(assessment, qr_type)

    @api.post("/upi/analyse", tags=["analysis"], response_model=AssessmentResponse)
    async def analyse_upi(payload: UpiRequest) -> AssessmentResponse:
        return _assessment_response(assess_upi(payload.decoded_payment_fields, payload.locale))

    def _incident_view(row: dict) -> dict[str, object]:
        return {
            "id": str(row["id"]),
            "investigation_id": str(row["investigation_id"])
            if row.get("investigation_id")
            else None,
            "status": row["status"],
            "severity": row["severity"],
            "summary": row["summary"],
            "created_at": _iso(row["created_at"]),
            "recovery": incident_recovery_guidance(row["severity"]),
        }

    @api.post("/incidents", tags=["incidents"], status_code=201)
    async def create_incident(
        payload: IncidentRequest,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        from shared.store import Incident

        incident = Incident(
            id=uuid4(),
            user_id=user_id,
            investigation_id=payload.investigation_id,
            summary=redact_model_input(payload.summary),
            status="open",
            severity=payload.severity,
            created_at=datetime.now(UTC),
        )
        with store.lock:
            store.incidents[incident.id] = incident
        await persist_incident(
            incident.id,
            user_id,
            incident.investigation_id,
            incident.summary,
            incident.status,
            incident.severity,
        )
        await _notify(user_id, "incident", {"incident_id": str(incident.id)})
        return _incident_view(incident.__dict__)

    @api.get("/incidents", tags=["incidents"])
    async def list_incidents(user_id: CurrentUser) -> dict[str, object]:
        durable = await repository.list_incidents(user_id)
        memory = [item.__dict__ for item in store.incidents.values() if item.user_id == user_id]
        return {"items": [_incident_view(row) for row in _merge_by_id(durable, memory)]}

    @api.get("/incidents/{incident_id}", tags=["incidents"])
    async def get_incident(
        incident_id: UUID,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        row = await repository.get_incident(user_id, incident_id)
        if row is None:
            memory = store.incidents.get(incident_id)
            if memory is None or memory.user_id != user_id:
                raise HTTPException(status_code=404, detail="incident not found")
            row = memory.__dict__
        return _incident_view(row)

    @api.patch("/incidents/{incident_id}", tags=["incidents"])
    async def update_incident(
        incident_id: UUID,
        payload: IncidentStatusRequest,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        updated = await repository.update_incident_status(user_id, incident_id, payload.status)
        with store.lock:
            memory = store.incidents.get(incident_id)
            if memory is not None and memory.user_id == user_id:
                memory.status = payload.status
                updated = True
        if not updated:
            raise HTTPException(status_code=404, detail="incident not found")
        return await get_incident(incident_id, user_id)

    async def _dispatch_investigation(investigation) -> None:
        """Queue the investigation; fall back to inline deterministic processing.

        The deterministic analysis is bounded and cheap, so a queue outage degrades to
        a synchronous result instead of leaving the record queued forever.
        """
        try:
            # Fail fast when the broker is down instead of letting the Celery producer
            # retry in a background thread.
            if not await asyncio.wait_for(check_redis(), timeout=1.5):
                raise ConnectionError("broker unavailable")
            from background_worker.celery_app import celery_app

            await asyncio.wait_for(
                asyncio.to_thread(
                    celery_app.send_task,
                    "security.process_investigation",
                    args=[
                        str(investigation.id),
                        str(investigation.user_id),
                        investigation.type,
                        investigation.redacted_input,
                        investigation.locale,
                    ],
                    retry=False,
                ),
                timeout=3,
            )
            return
        except Exception:
            logger.warning(
                "investigation queue unavailable; processing inline",
                extra={"investigation_id": str(investigation.id)},
            )
        result = run_investigation(
            investigation.type, investigation.redacted_input, investigation.locale
        )
        result["processed"] = "inline_fallback"
        with store.lock:
            investigation.status = "completed"
            investigation.result_json = result
        await repository.update_investigation_result(
            investigation.user_id, investigation.id, "completed", result
        )

    @api.post("/investigations", tags=["investigations"], status_code=202)
    async def create_investigation(
        payload: InvestigationRequest,
        user_id: CurrentUser,
        idempotency_key: str | None = Header(default=None),
    ) -> dict[str, object]:
        from shared.store import Investigation

        if idempotency_key is None:
            raise HTTPException(status_code=400, detail="Idempotency-Key is required")
        request_hash = hashlib.sha256(payload.redacted_input.encode("utf-8")).hexdigest()
        durable = await repository.find_investigation_by_key(user_id, payload.type, idempotency_key)
        if durable is not None:
            if durable["request_hash"] != request_hash:
                raise HTTPException(status_code=409, detail="idempotency key payload conflict")
            return {
                "investigation_id": str(durable["id"]),
                "status": durable["status"],
                "status_url": f"/api/v1/investigations/{durable['id']}",
            }
        with store.lock:
            existing = next(
                (
                    item
                    for item in store.investigations.values()
                    if item.user_id == user_id
                    and item.type == payload.type
                    and item.idempotency_key == idempotency_key
                ),
                None,
            )
            if existing:
                if existing.request_hash != request_hash:
                    raise HTTPException(status_code=409, detail="idempotency key payload conflict")
                return {
                    "investigation_id": str(existing.id),
                    "status": existing.status,
                    "status_url": f"/api/v1/investigations/{existing.id}",
                }
            now = datetime.now(UTC)
            investigation = Investigation(
                id=uuid4(),
                user_id=user_id,
                type=payload.type,
                status="queued",
                idempotency_key=idempotency_key,
                request_hash=request_hash,
                result_json={"status": "queued", "risk_level": "unknown"},
                created_at=now,
                expires_at=now + timedelta(days=repository.INVESTIGATION_RETENTION_DAYS),
            )
            investigation.redacted_input = payload.redacted_input
            investigation.locale = payload.locale
            store.investigations[investigation.id] = investigation
        await persist_investigation(
            investigation.id,
            investigation.user_id,
            investigation.type,
            investigation.status,
            investigation.idempotency_key,
            investigation.request_hash,
            investigation.result_json,
        )
        await _dispatch_investigation(investigation)
        return {
            "investigation_id": str(investigation.id),
            "status": investigation.status,
            "status_url": f"/api/v1/investigations/{investigation.id}",
        }

    @api.get("/investigations/{investigation_id}", tags=["investigations"])
    async def get_investigation(
        investigation_id: UUID,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        row = await repository.get_investigation(user_id, investigation_id)
        if row is None:
            memory = store.investigations.get(investigation_id)
            if memory is None or memory.user_id != user_id:
                raise HTTPException(status_code=404, detail="investigation not found")
            row = memory.__dict__
        return {
            "id": str(row["id"]),
            "type": row["type"],
            "status": row["status"],
            "result": row["result_json"],
            "created_at": _iso(row["created_at"]),
        }

    async def _load_chat_history(user_id: UUID, session_id: UUID) -> list[dict[str, str]]:
        rows = await repository.list_chat_messages(user_id, session_id)
        if rows:
            return [{"role": row["role"], "text": row["redacted_text"][:2000]} for row in rows]
        with store.lock:
            session = store.chat_sessions.get(session_id)
            if session is None or session["user_id"] != user_id:
                return []
            return list(session["messages"][-12:])

    async def _remember_chat(user_id: UUID, session_id: UUID, role: str, text_value: str) -> None:
        await repository.add_chat_message(user_id, session_id, role, text_value)
        with store.lock:
            session = store.chat_sessions.get(session_id)
            if session is not None and session["user_id"] == user_id:
                session["messages"].append({"role": role, "text": text_value[:2000]})
                del session["messages"][:-24]

    @api.post("/ai/chat", tags=["ai"])
    async def ai_chat(
        payload: ChatRequest,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        # Deterministic assessment always runs first and is returned even when the
        # language model is unavailable (SRS acceptance: LLM failure).
        assessment = assess_message(payload.text, payload.locale)
        session_id = payload.session_id
        if session_id is not None:
            durable = await repository.get_chat_session(user_id, session_id)
            with store.lock:
                memory = store.chat_sessions.get(session_id)
            owned_in_memory = memory is not None and memory["user_id"] == user_id
            if durable is None and not owned_in_memory:
                # Never reveal or continue another user's conversation (AI-004).
                raise HTTPException(status_code=404, detail="chat session not found")
        else:
            session_id = uuid4()
            await repository.create_chat_session(user_id, session_id, payload.locale)
            with store.lock:
                store.chat_sessions[session_id] = {"user_id": user_id, "messages": []}

        history = await _load_chat_history(user_id, session_id)
        settings = get_settings()
        generated: dict[str, object]
        try:
            async with httpx.AsyncClient(
                timeout=httpx.Timeout(settings.ai_chat_timeout_seconds, connect=3.0)
            ) as client:
                response = await client.post(
                    f"{settings.ai_service_url.rstrip('/')}/internal/v1/rag/query",
                    headers={"X-Service-Token": settings.service_auth_token.get_secret_value()},
                    json={"query": payload.text, "locale": payload.locale, "history": history},
                )
                response.raise_for_status()
            generated = response.json()
        except (httpx.HTTPError, ValueError):
            generated = {
                "status": "ai_unavailable",
                "answer": (
                    "AI సహాయకుడు ప్రస్తుతం అందుబాటులో లేదు. క్రింది ఫలితం నియమాల ఆధారంగా ఉంది."
                    if payload.locale == "te-IN"
                    else "The AI assistant is unavailable right now. The result below is "
                    "from deterministic rules only."
                ),
                "references": [],
                "model": None,
            }
        if generated.get("status") == "insufficient_evidence":
            # AI-007: ask for the specific details needed instead of guessing.
            generated["clarifying_question"] = (
                "దయచేసి పంపినవారు, సందేశంలోని లింక్ లేదా అడిగిన చర్య వివరాలు ఇవ్వండి."
                if payload.locale == "te-IN"
                else "Could you share who sent it, any link it contains, and what it asks "
                "you to do?"
            )
        await _remember_chat(user_id, session_id, "user", payload.text)
        await _remember_chat(user_id, session_id, "assistant", str(generated.get("answer", "")))
        return {
            "session_id": str(session_id),
            "status": generated.get("status"),
            "risk_level": assessment.risk_level,
            "risk_score": assessment.risk_score,
            "confidence": assessment.confidence,
            "answer": generated.get("answer"),
            "clarifying_question": generated.get("clarifying_question"),
            "evidence": [
                {
                    "kind": item.kind,
                    "finding": item.finding,
                    "source_id": item.source_id,
                }
                for item in assessment.evidence
            ],
            "recommended_actions": list(assessment.recommended_actions),
            "references": generated.get("references", []),
            "model": generated.get("model"),
            "turns_in_context": len(history),
        }

    @api.get("/security/dashboard", tags=["dashboard"])
    async def dashboard(user_id: CurrentUser) -> dict[str, object]:
        counts = await repository.dashboard_counts(user_id)
        if counts is None:
            counts = {
                "device_count": sum(d.user_id == user_id for d in store.devices.values()),
                "open_incidents": sum(
                    i.user_id == user_id and i.status != "resolved"
                    for i in store.incidents.values()
                ),
                "investigation_count": sum(
                    i.user_id == user_id for i in store.investigations.values()
                ),
                "scan_count": 0,
            }
        return {
            "status": "available",
            **counts,
            "features": {
                "message_analysis": "deterministic_rules",
                "url_analysis": "deterministic_rules_and_local_reputation",
                "qr_analysis": "deterministic_rules",
                "upi_analysis": "deterministic_rules",
                "call_reputation": "local_verified_indicators_only",
                "external_threat_feeds": (
                    "free_feeds_enabled"
                    if get_settings().enabled_threat_feeds
                    else "not_configured"
                ),
                # Availability is decided per request; on failure chat falls back to rules.
                "ai_assistant": "ai_service_with_deterministic_fallback",
            },
            "risk_model": MODEL_VERSION,
        }

    @api.get("/notifications", tags=["notifications"])
    async def notifications(user_id: CurrentUser) -> dict[str, object]:
        durable = await repository.list_notifications(user_id)
        memory = [item for item in store.notifications if item.get("user_id") == str(user_id)]
        items = [
            {
                "id": str(row["id"]),
                "type": row.get("type"),
                "payload": row.get("payload_minimal", row.get("payload", {})),
                "read_at": _iso(row.get("read_at")),
                "created_at": _iso(row.get("created_at")),
            }
            for row in _merge_by_id(durable, memory)
        ]
        return {"items": items, "cursor": None}

    @api.get("/admin/reports", tags=["administration"])
    async def moderation_queue(
        x_service_token: str | None = Header(default=None),
    ) -> dict[str, object]:
        from shared.config import get_settings

        expected = get_settings().service_auth_token.get_secret_value()
        if x_service_token is None:
            raise HTTPException(status_code=401, detail="unauthorized")
        if not hmac.compare_digest(x_service_token, expected):
            raise HTTPException(status_code=401, detail="unauthorized")
        return {"items": list(store.reputation_reports), "cursor": None}

    @api.get("/admin/audit", tags=["administration"])
    async def audit_placeholder(
        x_service_token: str | None = Header(default=None),
    ) -> dict[str, object]:
        from shared.config import get_settings

        expected = get_settings().service_auth_token.get_secret_value()
        if x_service_token is None or not hmac.compare_digest(x_service_token, expected):
            raise HTTPException(status_code=401, detail="unauthorized")
        return {
            "items": [],
            "status": "audit_store_not_persisted",
            "note": "Durable immutable audit storage requires the PostgreSQL migration to run.",
        }

    @api.post("/family/groups", tags=["family"], status_code=201)
    async def create_family_group(
        payload: FamilyCreateRequest,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        group_id = uuid4()
        with store.lock:
            store.family_groups[group_id] = {
                "id": str(group_id),
                "owner_id": str(user_id),
                "name": payload.name,
                "members": [],
                "status": "active",
            }
        return {"id": str(group_id), "status": "active"}

    @api.post("/family/invitations", tags=["family"], status_code=202)
    async def invite_family_member(
        payload: FamilyInviteRequest,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        with store.lock:
            group = store.family_groups.get(payload.group_id)
            if group is None or group["owner_id"] != str(user_id):
                raise HTTPException(status_code=404, detail="family group not found")
            invite_id = uuid4()
            group["members"].append(
                {
                    "invite_id": str(invite_id),
                    "email": payload.member_email,
                    "alert_scope": payload.alert_scope,
                    "consent": False,
                    "revoked": False,
                }
            )
        return {"invitation_id": str(invite_id), "status": "awaiting_consent"}

    @api.post("/family/consent", tags=["family"])
    async def family_consent(
        payload: FamilyConsentRequest,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        with store.lock:
            group = store.family_groups.get(payload.group_id)
            requester = store.users.get(user_id)
            requester_email = requester.email if requester else None
            is_owner = group is not None and group["owner_id"] == str(user_id)
            is_member = group is not None and any(
                member["email"].lower() == (requester_email or "") for member in group["members"]
            )
            # Only the group owner or an invited member may change sharing (FAM-006).
            if group is None or not (is_owner or is_member):
                raise HTTPException(status_code=404, detail="family group not found")
            if not payload.granted:
                for member in group["members"]:
                    if member["alert_scope"] == payload.alert_scope:
                        member["consent"] = False
                        member["revoked"] = True
        return {
            "group_id": str(payload.group_id),
            "granted": payload.granted,
            "alert_scope": payload.alert_scope,
        }

    @api.post("/subscriptions", tags=["subscriptions"])
    async def set_subscription(
        payload: SubscriptionRequest,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        entitlement = {
            "plan": payload.plan,
            "billing": "mock_provider",
            "status": "active",
            "payment_enabled": False,
        }
        with store.lock:
            store.entitlements[user_id] = entitlement
        return entitlement

    async def _store_scan(user_id: UUID, kind: str, result: dict, bucket: list) -> dict:
        with store.lock:
            bucket.append(result)
        await persist_security_scan(UUID(result["id"]), user_id, kind, result["risk_level"], result)
        return result

    @api.post("/devices/scan", tags=["device-security"])
    async def device_scan(
        payload: DevicePostureRequest,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        result = assess_device_posture(
            os_version=payload.os_version,
            patch_level=payload.patch_level,
            screen_lock_enabled=payload.screen_lock_enabled,
            integrity_available=payload.integrity_available,
            integrity_label=payload.integrity_label,
        )
        result.update({"id": str(uuid4()), "user_id": str(user_id)})
        return await _store_scan(user_id, "device", result, store.device_scan_results)

    @api.post("/apps/scan", tags=["application-security"])
    async def app_scan(
        payload: AppMetadataRequest,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        result = assess_app_metadata(
            package_name=payload.package_name,
            install_source=payload.install_source,
            permissions=payload.permissions,
        )
        result.update({"id": str(uuid4()), "user_id": str(user_id)})
        return await _store_scan(user_id, "application", result, store.app_scan_results)

    @api.post("/network/scan", tags=["network-security"])
    async def network_scan(
        payload: NetworkPostureRequest,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        result = assess_network_posture(
            network_type=payload.network_type,
            encryption=payload.encryption,
            ssid_is_known=payload.ssid_is_known,
        )
        result.update({"id": str(uuid4()), "user_id": str(user_id)})
        return await _store_scan(user_id, "network", result, store.network_results)

    @api.get("/network/vpn/status", tags=["network-security"])
    async def vpn_status(user_id: CurrentUser) -> dict[str, object]:
        return {
            "enabled": False,
            "consent": False,
            "status": "deferred",
            "reason": (
                "VpnService implementation requires explicit product and Play policy approval."
            ),
        }

    # --- Self-hosted push (ntfy + UnifiedPush) ------------------------------------------

    @api.post("/push/endpoints", tags=["notifications"], status_code=201)
    async def register_push_endpoint(
        payload: PushEndpointRequest, user_id: CurrentUser
    ) -> dict[str, str]:
        if not get_settings().push_enabled:
            raise HTTPException(status_code=503, detail="push notifications are not enabled")
        endpoint = validate_endpoint(payload.endpoint)
        if endpoint is None:
            raise HTTPException(
                status_code=422, detail="endpoint is not on the approved push server"
            )
        with store.lock:
            endpoints = store.push_endpoints.setdefault(user_id, [])
            if endpoint not in endpoints:
                endpoints.insert(0, endpoint)
                del endpoints[repository.MAX_PUSH_ENDPOINTS_PER_USER :]
        await repository.add_push_endpoint(user_id, endpoint)
        return {"status": "registered"}

    @api.delete("/push/endpoints", tags=["notifications"], status_code=204)
    async def unregister_push_endpoint(
        user_id: CurrentUser,
        endpoint: Annotated[str | None, Query(max_length=512)] = None,
    ) -> Response:
        with store.lock:
            if endpoint is None:
                store.push_endpoints.pop(user_id, None)
            elif endpoint in store.push_endpoints.get(user_id, []):
                store.push_endpoints[user_id].remove(endpoint)
        await repository.remove_push_endpoint(user_id, endpoint)
        return Response(status_code=204)

    # --- File and APK scanning (ClamAV + YARA + manifest checks) -------------------------

    @api.post("/files/scan", tags=["application-security"])
    async def scan_file(
        user_id: CurrentUser,
        file: Annotated[UploadFile, File()],
        consent: Annotated[bool, Form()] = False,
    ) -> dict[str, object]:
        settings = get_settings()
        if not settings.file_scan_enabled:
            raise HTTPException(status_code=503, detail="file scanning is not enabled")
        if not consent:
            raise HTTPException(
                status_code=422, detail="explicit consent is required to scan a file"
            )
        _check_file_scan_quota(user_id)
        data = await file.read(MAX_FILE_BYTES + 1)
        await file.close()
        if not data:
            raise HTTPException(status_code=422, detail="the file is empty")
        if len(data) > MAX_FILE_BYTES:
            raise HTTPException(status_code=413, detail="the file is too large")
        rules = await run_in_threadpool(load_yara_rules, settings.yara_rules_dir)
        scan = await run_in_threadpool(
            scan_bytes,
            data,
            clamav_host=settings.clamav_host,
            clamav_port=settings.clamav_port,
            yara_rules=rules,
        )
        del data
        FILE_SCANS.labels(scan.verdict).inc()
        risk_level, risk_score = VERDICT_RISK[scan.verdict]
        # The file name is user content and is neither stored nor returned.
        result = {
            "id": str(uuid4()),
            "user_id": str(user_id),
            "kind": "file",
            "risk_level": risk_level,
            "risk_score": risk_score,
            "created_at": datetime.now(UTC).isoformat(),
            **scan.as_dict(),
        }
        stored = await _store_scan(user_id, "file", result, store.app_scan_results)
        if scan.verdict in {"malicious", "suspicious"}:
            await _notify(user_id, "security_alert", {"scan_id": result["id"]})
        return {key: value for key, value in stored.items() if key != "user_id"}

    app.include_router(api)
    return app


app = create_app()
