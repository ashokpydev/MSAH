import hashlib
import hmac
import logging
from contextlib import asynccontextmanager
from datetime import UTC, datetime, timedelta
from typing import Annotated
from uuid import UUID, uuid4

import httpx
from fastapi import Depends, FastAPI, Header, HTTPException, Request, Response
from pydantic import BaseModel, ConfigDict, Field, field_validator

from shared.assessments import assess_message, assess_url, redact_model_input
from shared.auth import (
    decode_access_token,
    encode_access_token,
    verify_refresh_token,
)
from shared.cache import check_redis
from shared.config import get_settings
from shared.database import check_database
from shared.errors import install_error_handlers
from shared.health import check_dependencies
from shared.logging_config import configure_logging
from shared.middleware import install_request_middleware
from shared.request_ids import request_id_for
from shared.store import store

logger = logging.getLogger(__name__)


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
    request_id: UUID
    status: str
    risk_level: str
    risk_score: int | None = None
    confidence: float | None = None
    evidence: list[AssessmentEvidence] = Field(default_factory=list)
    actions: list[str] = Field(default_factory=list)
    references: list[dict[str, str]] = Field(default_factory=list)
    policy_version: str = "deterministic-v1"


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


def get_current_user(authorization: str | None = Header(default=None)) -> UUID:
    if authorization is None or not authorization.lower().startswith("bearer "):
        raise HTTPException(status_code=401, detail="unauthorized")
    token = authorization.split(" ", 1)[1].strip()
    user_id = decode_access_token(token)
    if user_id is None or user_id not in store.users:
        raise HTTPException(status_code=401, detail="unauthorized")
    return user_id


CurrentUser = Annotated[UUID, Depends(get_current_user)]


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
    install_error_handlers(app)

    @app.get("/health/live", tags=["health"])
    async def liveness() -> dict[str, str]:
        return {"status": "alive"}

    @app.get("/health/ready", tags=["health"])
    async def readiness(response: Response) -> dict[str, object]:
        healthy, checks = await check_dependencies(
            {"database": check_database, "cache": check_redis}
        )
        if not healthy:
            response.status_code = 503
        return {"status": "ready" if healthy else "not_ready", "checks": checks}

    @app.get("/api/v1/status", tags=["foundation"])
    async def foundation_status(request: Request) -> dict[str, str]:
        return {
            "status": "foundation_only",
            "request_id": request_id_for(request),
        }

    @app.post("/api/v1/messages/analyse", response_model=AssessmentResponse, tags=["analysis"])
    async def analyse_message(payload: MessageAnalysisRequest) -> AssessmentResponse:
        assessment = assess_message(payload.text, payload.locale)
        evidence = [
            AssessmentEvidence(
                id=f"e{index}",
                kind=item.kind,
                finding=item.finding,
                source_id=item.source_id,
            )
            for index, item in enumerate(assessment.evidence, start=1)
        ]
        return AssessmentResponse(
            request_id=uuid4(),
            status=assessment.status,
            risk_level=assessment.risk_level,
            risk_score=assessment.risk_score,
            confidence=assessment.confidence,
            evidence=evidence,
            actions=list(assessment.recommended_actions),
        )

    @app.post("/api/v1/urls/analyse", response_model=AssessmentResponse, tags=["analysis"])
    async def analyse_url(payload: UrlAnalysisRequest) -> AssessmentResponse:
        assessment = assess_url(payload.url)
        evidence = [
            AssessmentEvidence(
                id=f"e{index}",
                kind=item.kind,
                finding=item.finding,
                source_id=item.source_id,
            )
            for index, item in enumerate(assessment.evidence, start=1)
        ]
        return AssessmentResponse(
            request_id=uuid4(),
            status=assessment.status,
            risk_level=assessment.risk_level,
            risk_score=assessment.risk_score,
            confidence=assessment.confidence,
            evidence=evidence,
            actions=list(assessment.recommended_actions),
        )

    @app.post("/auth/register", tags=["auth"], status_code=202)
    async def register(payload: RegisterRequest) -> dict[str, str]:
        if payload.email is None and payload.phone is None:
            raise HTTPException(status_code=422, detail="email or phone is required")
        user, error = store.create_user(
            payload.email,
            payload.phone,
            payload.password,
            payload.locale,
        )
        if error:
            raise HTTPException(status_code=409, detail="identifier already exists")
        challenge_id = uuid4()
        with store.lock:
            store.challenges[challenge_id] = (
                "1234",
                payload.email,
                payload.phone,
                payload.locale,
            )
        return {"challenge_id": str(challenge_id), "status": "verification_required"}

    @app.post("/auth/verify", tags=["auth"])
    async def verify(payload: VerifyRequest) -> dict[str, object]:
        with store.lock:
            challenge = store.challenges.pop(payload.challenge_id, None)
        if challenge is None:
            raise HTTPException(status_code=404, detail="challenge not found")
        expected_otp, email, phone, locale = challenge
        if payload.otp != expected_otp:
            raise HTTPException(status_code=422, detail="invalid verification code")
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
        refresh_token, _ = store.create_refresh_session(user.id)
        return {
            "access_token": encode_access_token(user.id),
            "refresh_token": refresh_token,
            "token_type": "bearer",
        }

    @app.post("/auth/login", tags=["auth"], status_code=202)
    async def login(payload: LoginRequest) -> dict[str, str]:
        user = store.authenticate(payload.identifier, payload.password)
        if user is None:
            raise HTTPException(status_code=401, detail="invalid credentials")
        challenge_id = uuid4()
        with store.lock:
            store.challenges[challenge_id] = ("1234", user.email, user.phone, user.locale)
        return {"challenge_id": str(challenge_id), "status": "verification_required"}

    @app.post("/auth/refresh", tags=["auth"])
    async def refresh(payload: RefreshRequest) -> dict[str, str]:
        digest = hashlib.sha256(payload.refresh_token.encode("utf-8")).hexdigest()
        with store.lock:
            session_id = store.refresh_tokens.get(digest)
            session = store.sessions.get(session_id) if session_id else None
        if session is None or session.revoked_at is not None:
            raise HTTPException(status_code=401, detail="invalid refresh token")
        if session.expires_at < datetime.now(UTC):
            raise HTTPException(status_code=401, detail="refresh token expired")
        if not verify_refresh_token(payload.refresh_token, session.refresh_digest):
            raise HTTPException(status_code=401, detail="invalid refresh token")
        store.revoke_refresh_session(session.id)
        new_token, _ = store.create_refresh_session(session.user_id)
        return {
            "access_token": encode_access_token(session.user_id),
            "refresh_token": new_token,
            "token_type": "bearer",
        }

    @app.post("/auth/logout", tags=["auth"], status_code=204)
    async def logout(payload: LogoutRequest) -> Response:
        digest = hashlib.sha256(payload.refresh_token.encode("utf-8")).hexdigest()
        with store.lock:
            session_id = store.refresh_tokens.get(digest)
            if session_id:
                store.revoke_refresh_session(session_id)
        return Response(status_code=204)

    @app.get("/users/me", tags=["users"])
    async def user_profile(user_id: CurrentUser) -> dict[str, object]:
        user = store.users[user_id]
        return {
            "id": str(user.id),
            "email": user.email,
            "phone": user.phone,
            "locale": user.locale,
            "status": user.status,
        }

    @app.delete("/users/me", tags=["users"], status_code=202)
    async def delete_user(user_id: CurrentUser) -> dict[str, str]:
        store.revoke_all_for_user(user_id)
        with store.lock:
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
        return {"status": "deletion_started"}

    @app.post("/consents", tags=["consents"])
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
        return {
            "id": str(consent.id),
            "purpose": consent.purpose,
            "granted": consent.granted,
            "policy_version": consent.policy_version,
        }

    @app.post("/devices", tags=["devices"], status_code=201)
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
        return {"id": str(device.id), "installation_id": device.installation_id}

    @app.get("/devices", tags=["devices"])
    async def list_devices(user_id: CurrentUser) -> dict[str, object]:
        devices = [
            {
                "id": str(device.id),
                "installation_id": device.installation_id,
                "os_version": device.os_version,
                "last_seen": device.last_seen.isoformat(),
            }
            for device in store.devices.values()
            if device.user_id == user_id
        ]
        return {"items": devices, "cursor": None}

    @app.post("/calls/reputation", tags=["call-security"])
    async def call_reputation(payload: ReputationRequest) -> dict[str, object]:
        normalized = "".join(character for character in payload.number if character.isdigit())
        if len(normalized) < 7:
            raise HTTPException(status_code=422, detail="invalid phone number")
        return {
            "number": normalized,
            "risk_level": "unknown",
            "risk_score": None,
            "confidence": None,
            "status": "unknown",
            "source": "no_verified_reputation_provider",
            "expires_at": None,
        }

    @app.post("/calls/report", tags=["call-security"], status_code=202)
    async def call_report(
        payload: ReportRequest,
        user_id: CurrentUser,
        idempotency_key: str | None = Header(default=None),
    ) -> dict[str, str]:
        if idempotency_key is None:
            raise HTTPException(status_code=400, detail="Idempotency-Key is required")
        normalized = "".join(character for character in payload.number if character.isdigit())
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
        return {"moderation_id": str(moderation_id), "status": "pending_moderation"}

    @app.post("/qr/analyse", tags=["analysis"])
    async def analyse_qr(payload: QrRequest) -> AssessmentResponse:
        text = payload.decoded_payload.lower()
        evidence = []
        score = 10
        level = "low"
        if "upi://" in text or "@upi" in text:
            evidence.append(
                AssessmentEvidence(
                    id="e1",
                    kind="payment",
                    finding="UPI payment payload detected",
                    source_id="rule_qr_upi_v1",
                )
            )
            score = 35
            level = "moderate"
        if text.startswith("https://") or text.startswith("http://"):
            evidence.append(
                AssessmentEvidence(
                    id="e2",
                    kind="url",
                    finding="QR payload contains a URL",
                    source_id="rule_qr_url_v1",
                )
            )
        if "127.0.0.1" in text or "localhost" in text:
            evidence.append(
                AssessmentEvidence(
                    id="e3",
                    kind="validation",
                    finding="Private or local destination detected",
                    source_id="rule_qr_ssrf_v1",
                )
            )
            level = "high"
            score = 90
        return AssessmentResponse(
            request_id=uuid4(),
            status="completed",
            risk_level=level,
            risk_score=score,
            confidence=0.65 if evidence else None,
            evidence=evidence,
            actions=[
                "Preview the decoded payment or URL data before continuing.",
                "Do not approve any payment or open an application without confirmation.",
            ],
        )

    @app.post("/upi/analyse", tags=["analysis"])
    async def analyse_upi(payload: UpiRequest) -> AssessmentResponse:
        value = " ".join(f"{key}:{value}" for key, value in payload.decoded_payment_fields.items())
        upi_id = payload.decoded_payment_fields.get("upi_id", "")
        evidence = []
        if not upi_id or "@" not in upi_id:
            evidence.append(
                AssessmentEvidence(
                    id="e1",
                    kind="validation",
                    finding="UPI identifier format is missing or invalid",
                    source_id="rule_upi_format_v1",
                )
            )
        if any(term in value.lower() for term in ("urgent", "otp", "pin", "password")):
            evidence.append(
                AssessmentEvidence(
                    id="e2",
                    kind="social-engineering",
                    finding="Payment request contains credential or urgency indicators",
                    source_id="rule_upi_social_v1",
                )
            )
        level = "high" if len(evidence) >= 2 else "moderate" if evidence else "unknown"
        score = 78 if level == "high" else 55 if level == "moderate" else None
        return AssessmentResponse(
            request_id=uuid4(),
            status="completed",
            risk_level=level,
            risk_score=score,
            confidence=0.7 if evidence else None,
            evidence=evidence,
            actions=[
                "Never share OTP, PIN, password or CVV.",
                "Verify the payee through a trusted official application.",
                "Do not make a payment until the decoded details are confirmed.",
            ],
        )

    @app.post("/incidents", tags=["incidents"], status_code=201)
    async def create_incident(
        payload: IncidentRequest,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        from shared.store import Incident

        incident = Incident(
            id=uuid4(),
            user_id=user_id,
            investigation_id=payload.investigation_id,
            summary=payload.summary,
            status="open",
            severity=payload.severity,
            created_at=datetime.now(UTC),
        )
        with store.lock:
            store.incidents[incident.id] = incident
        return {"id": str(incident.id), "status": incident.status, "severity": incident.severity}

    @app.get("/incidents/{incident_id}", tags=["incidents"])
    async def get_incident(
        incident_id: UUID,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        incident = store.incidents.get(incident_id)
        if incident is None or incident.user_id != user_id:
            raise HTTPException(status_code=404, detail="incident not found")
        return {
            "id": str(incident.id),
            "status": incident.status,
            "severity": incident.severity,
            "summary": incident.summary,
            "created_at": incident.created_at.isoformat(),
        }

    @app.post("/investigations", tags=["investigations"], status_code=202)
    async def create_investigation(
        payload: InvestigationRequest,
        user_id: CurrentUser,
        idempotency_key: str | None = Header(default=None),
    ) -> dict[str, object]:
        from shared.store import Investigation

        if idempotency_key is None:
            raise HTTPException(status_code=400, detail="Idempotency-Key is required")
        request_hash = hashlib.sha256(payload.redacted_input.encode("utf-8")).hexdigest()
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
                investigation = existing
            else:
                investigation = Investigation(
                    id=uuid4(),
                    user_id=user_id,
                    type=payload.type,
                    status="queued",
                    idempotency_key=idempotency_key,
                    request_hash=request_hash,
                    result_json={
                        "status": "partial",
                        "risk_level": "unknown",
                        "summary": "No verified provider is configured.",
                    },
                    created_at=datetime.now(UTC),
                    expires_at=datetime.now(UTC).replace(
                        hour=0,
                        minute=0,
                        second=0,
                        microsecond=0,
                    )
                    + timedelta(days=30),
                )
                store.investigations[investigation.id] = investigation
        location = f"/api/v1/investigations/{investigation.id}"
        return {
            "investigation_id": str(investigation.id),
            "status": investigation.status,
            "status_url": location,
        }

    @app.get("/investigations/{investigation_id}", tags=["investigations"])
    async def get_investigation(
        investigation_id: UUID,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        investigation = store.investigations.get(investigation_id)
        if investigation is None or investigation.user_id != user_id:
            raise HTTPException(status_code=404, detail="investigation not found")
        return {
            "id": str(investigation.id),
            "type": investigation.type,
            "status": investigation.status,
            "result": investigation.result_json,
            "created_at": investigation.created_at.isoformat(),
        }

    @app.post("/ai/chat", tags=["ai"])
    async def ai_chat(
        payload: ChatRequest,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        assessment = assess_message(payload.text, payload.locale)
        settings = get_settings()
        try:
            async with httpx.AsyncClient(timeout=httpx.Timeout(180.0, connect=3.0)) as client:
                response = await client.post(
                    f"{settings.ai_service_url.rstrip('/')}/internal/v1/rag/query",
                    headers={"X-Service-Token": settings.service_auth_token.get_secret_value()},
                    json={"query": payload.text, "locale": payload.locale},
                )
                response.raise_for_status()
            generated = response.json()
        except httpx.HTTPError as exc:
            raise HTTPException(
                status_code=503,
                detail="AI response service is unavailable",
            ) from exc
        return {
            "session_id": str(payload.session_id or uuid4()),
            "status": generated["status"],
            "risk_level": assessment.risk_level,
            "risk_score": assessment.risk_score,
            "confidence": assessment.confidence,
            "answer": generated["answer"],
            "evidence": [
                {
                    "kind": item.kind,
                    "finding": item.finding,
                    "source_id": item.source_id,
                }
                for item in assessment.evidence
            ],
            "references": generated["references"],
            "model": generated.get("model"),
        }

    @app.get("/security/dashboard", tags=["dashboard"])
    async def dashboard(user_id: CurrentUser) -> dict[str, object]:
        devices = sum(device.user_id == user_id for device in store.devices.values())
        incidents = sum(incident.user_id == user_id for incident in store.incidents.values())
        investigations = sum(
            investigation.user_id == user_id for investigation in store.investigations.values()
        )
        return {
            "status": "foundation",
            "device_count": devices,
            "open_incidents": incidents,
            "investigation_count": investigations,
            "features": {
                "message_analysis": "implemented",
                "url_analysis": "implemented",
                "qr_preview": "implemented",
                "upi_preview": "implemented",
                "call_reputation": "unknown_without_provider",
                "ai_provider": "not_configured",
            },
        }

    @app.get("/notifications", tags=["notifications"])
    async def notifications(user_id: CurrentUser) -> dict[str, object]:
        items = [item for item in store.notifications if item.get("user_id") == str(user_id)]
        return {"items": items, "cursor": None}

    @app.get("/admin/reports", tags=["administration"])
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

    @app.get("/admin/audit", tags=["administration"])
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

    @app.post("/family/groups", tags=["family"], status_code=201)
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

    @app.post("/family/invitations", tags=["family"], status_code=202)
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

    @app.post("/family/consent", tags=["family"])
    async def family_consent(
        payload: FamilyConsentRequest,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        with store.lock:
            group = store.family_groups.get(payload.group_id)
            if group is None:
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

    @app.post("/subscriptions", tags=["subscriptions"])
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

    @app.post("/devices/scan", tags=["device-security"])
    async def device_scan(
        payload: DevicePostureRequest,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        evidence = []
        risk_level = "unknown"
        if not payload.screen_lock_enabled:
            evidence.append("Screen lock is disabled")
        if payload.integrity_available and payload.integrity_label:
            evidence.append(f"Integrity label: {payload.integrity_label}")
            risk_level = "moderate"
        if not evidence:
            risk_level = "low"
        result = {
            "id": str(uuid4()),
            "user_id": str(user_id),
            "risk_level": risk_level,
            "evidence": evidence,
            "recommendations": [
                "Review Android security settings",
                "Root and integrity labels are evidence, not definitive compromise proof",
            ],
        }
        with store.lock:
            store.device_scan_results.append(result)
        return result

    @app.post("/apps/scan", tags=["application-security"])
    async def app_scan(
        payload: AppMetadataRequest,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        excessive = sorted(
            {
                permission
                for permission in payload.permissions
                if permission
                in {
                    "android.permission.READ_SMS",
                    "android.permission.READ_CALL_LOG",
                    "android.permission.READ_CONTACTS",
                    "android.permission.BIND_ACCESSIBILITY_SERVICE",
                }
            }
        )
        result = {
            "id": str(uuid4()),
            "user_id": str(user_id),
            "package_name": payload.package_name,
            "install_source": payload.install_source,
            "risk_level": "moderate" if excessive else "unknown",
            "evidence": [
                f"Sensitive or broad permission: {permission}" for permission in excessive
            ],
            "recommendations": [
                "Review application permissions",
                "No APK was executed or uploaded",
            ],
        }
        with store.lock:
            store.app_scan_results.append(result)
        return result

    @app.post("/network/scan", tags=["network-security"])
    async def network_scan(
        payload: NetworkPostureRequest,
        user_id: CurrentUser,
    ) -> dict[str, object]:
        evidence = []
        if payload.network_type.lower() in {"wifi", "unknown"} and payload.encryption.lower() in {
            "open",
            "wep",
        }:
            evidence.append("Open or weak Wi-Fi encryption indicator")
        if not payload.ssid_is_known:
            evidence.append("SSID was not verified by the user")
        result = {
            "id": str(uuid4()),
            "user_id": str(user_id),
            "risk_level": "moderate" if evidence else "unknown",
            "evidence": evidence,
            "recommendations": [
                "Avoid sensitive transactions on untrusted networks",
                "VPN interception remains disabled until explicit consent and Play review",
            ],
        }
        with store.lock:
            store.network_results.append(result)
        return result

    @app.get("/network/vpn/status", tags=["network-security"])
    async def vpn_status(user_id: CurrentUser) -> dict[str, object]:
        return {
            "enabled": False,
            "consent": False,
            "status": "deferred",
            "reason": (
                "VpnService implementation requires explicit product and Play policy approval."
            ),
        }

    return app


app = create_app()
