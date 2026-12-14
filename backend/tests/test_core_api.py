from uuid import uuid4

from fastapi.testclient import TestClient

import core_api.main as core_main
from core_api.main import create_app
from shared.config import get_settings


def test_health_liveness_and_request_id() -> None:
    with TestClient(create_app()) as client:
        response = client.get("/health/live", headers={"X-Request-ID": "trace-123"})

    assert response.status_code == 200
    assert response.json() == {"status": "alive"}
    assert response.headers["X-Request-ID"] == "trace-123"


def test_unsafe_request_id_is_replaced() -> None:
    with TestClient(create_app()) as client:
        response = client.get("/health/live", headers={"X-Request-ID": "bad request id"})

    assert response.status_code == 200
    assert response.headers["X-Request-ID"] != "bad request id"
    assert len(response.headers["X-Request-ID"]) == 36


def test_readiness_returns_dependency_states(monkeypatch) -> None:
    async def healthy(checks):
        return True, {"database": True, "cache": True}

    monkeypatch.setattr(core_main, "check_dependencies", healthy)
    with TestClient(create_app()) as client:
        response = client.get("/health/ready")

    assert response.status_code == 200
    assert response.json()["checks"] == {"database": True, "cache": True}


def test_readiness_surfaces_unavailable_dependency(monkeypatch) -> None:
    async def unhealthy(checks):
        return False, {"database": False, "cache": True}

    monkeypatch.setattr(core_main, "check_dependencies", unhealthy)
    with TestClient(create_app()) as client:
        response = client.get("/health/ready")

    assert response.status_code == 503
    assert response.json()["checks"]["database"] is False


def test_unexpected_error_is_generic_and_correlated() -> None:
    app = create_app()

    @app.get("/test/unexpected-error")
    async def unexpected_error():
        raise RuntimeError("sensitive request content")

    with TestClient(app, raise_server_exceptions=False) as client:
        response = client.get(
            "/test/unexpected-error",
            headers={"X-Request-ID": "error-trace-1"},
        )

    assert response.status_code == 500
    assert response.headers["X-Request-ID"] == "error-trace-1"
    assert "sensitive request content" not in response.text
    assert response.json()["error"]["code"] == "INTERNAL_ERROR"


def test_message_analysis_redaction_and_deterministic_evidence() -> None:
    with TestClient(create_app()) as client:
        response = client.post(
            "/api/v1/messages/analyse",
            json={
                "text": "URGENT: verify your OTP 123456 and password secret or account blocked",
                "locale": "en-IN",
            },
        )

    assert response.status_code == 200
    body = response.json()
    # urgency 25 + credential request 35 + credential value 30 = 90 -> critical (SRS s9)
    assert body["risk_level"] == "critical"
    assert body["risk_score"] == 90
    assert body["analysis_version"].startswith("srs-s9")
    assert body["evidence"]
    assert "123456" not in str(body)
    assert "secret" not in str(body["actions"])


def test_message_analysis_masks_telugu_and_secret_patterns() -> None:
    with TestClient(create_app()) as client:
        response = client.post(
            "/api/v1/messages/analyse",
            json={"text": "మీ OTP: 987654, బ్యాంక్ ఖాతా", "locale": "te-IN"},
        )

    assert response.status_code == 200
    assert response.json()["risk_level"] in {"moderate", "high", "critical"}
    assert "987654" not in str(response.json())


def test_url_analysis_rejects_private_destination() -> None:
    with TestClient(create_app()) as client:
        response = client.post(
            "/api/v1/urls/analyse",
            json={"url": "http://127.0.0.1/admin", "locale": "en-IN"},
        )

    assert response.status_code == 200
    body = response.json()
    assert body["risk_level"] == "critical"
    assert body["risk_score"] == 90
    assert (
        body["evidence"][0]["finding"] == "Private or reserved network destinations are not allowed"
    )


def test_url_analysis_abstains_for_no_deterministic_indicator() -> None:
    with TestClient(create_app()) as client:
        response = client.post(
            "/api/v1/urls/analyse",
            json={"url": "https://example.com/news", "locale": "en-IN"},
        )

    assert response.status_code == 200
    assert response.json()["risk_level"] == "unknown"
    assert response.json()["risk_score"] is None


def test_register_verify_refresh_and_profile_owner_flow() -> None:
    app = create_app()
    with TestClient(app) as client:
        register = client.post(
            "/api/v1/auth/register",
            json={
                "email": "owner@example.invalid",
                "password": "long-safe-password",
                "locale": "en-IN",
            },
        )
        assert register.status_code == 202
        challenge_id = register.json()["challenge_id"]

        verify = client.post(
            "/api/v1/auth/verify",
            json={"challenge_id": challenge_id, "otp": "1234"},
        )
        assert verify.status_code == 200
        access = verify.json()["access_token"]
        refresh = verify.json()["refresh_token"]

        profile = client.get("/api/v1/users/me", headers={"Authorization": f"Bearer {access}"})
        assert profile.status_code == 200
        assert profile.json()["email"] == "owner@example.invalid"

        refreshed = client.post("/api/v1/auth/refresh", json={"refresh_token": refresh})
        assert refreshed.status_code == 200
        assert refreshed.json()["access_token"] != access


def test_auth_rejects_wrong_password_and_duplicate_identifier() -> None:
    app = create_app()
    with TestClient(app) as client:
        first = client.post(
            "/api/v1/auth/register",
            json={"email": "duplicate@example.invalid", "password": "long-safe-password"},
        )
        duplicate = client.post(
            "/api/v1/auth/register",
            json={"email": "duplicate@example.invalid", "password": "another-safe-password"},
        )
        login = client.post(
            "/api/v1/auth/login",
            json={"identifier": "duplicate@example.invalid", "password": "incorrect-password"},
        )

    assert first.status_code == 202
    assert duplicate.status_code == 409
    assert login.status_code == 401


def test_owner_scoped_incident_and_devices() -> None:
    app = create_app()
    with TestClient(app) as client:
        register = client.post(
            "/api/v1/auth/register",
            json={"email": "incident@example.invalid", "password": "long-safe-password"},
        )
        challenge = register.json()["challenge_id"]
        verify = client.post(
            "/api/v1/auth/verify",
            json={"challenge_id": challenge, "otp": "1234"},
        )
        access = verify.json()["access_token"]
        headers = {"Authorization": f"Bearer {access}"}

        device = client.post(
            "/api/v1/devices",
            headers=headers,
            json={"installation_id": "installation-123456", "os_version": "36"},
        )
        incident = client.post(
            "/api/v1/incidents",
            headers=headers,
            json={"summary": "Suspicious account warning", "severity": "high"},
        )
        other = client.get(
            f"/api/v1/incidents/{uuid4()}",
            headers=headers,
        )
        dashboard = client.get("/api/v1/security/dashboard", headers=headers)

    assert device.status_code == 201
    assert incident.status_code == 201
    assert other.status_code == 404
    assert dashboard.status_code == 200
    assert dashboard.json()["device_count"] == 1
    assert dashboard.json()["open_incidents"] == 1


def test_qr_preview_requires_confirmation_and_upi_rejects_invalid_format() -> None:
    with TestClient(create_app()) as client:
        qr = client.post(
            "/api/v1/qr/analyse",
            json={"decoded_payload": "upi://pay?pa=merchant@upi", "locale": "en-IN"},
        )
        upi = client.post(
            "/api/v1/upi/analyse",
            json={"decoded_payment_fields": {"upi_id": "invalid"}},
        )

    assert qr.status_code == 200
    assert qr.json()["qr_type"] == "upi"
    assert qr.json()["decoded"]["upi_id"] == "merchant@upi"
    assert qr.json()["requires_user_confirmation"] is True
    # A well-formed payment code with no indicators is unknown, never "low".
    assert qr.json()["risk_level"] == "unknown"
    assert qr.json()["risk_score"] is None
    assert "confirm" in " ".join(qr.json()["actions"]).lower()
    assert upi.status_code == 200
    assert upi.json()["risk_level"] in {"moderate", "high"}


def test_investigation_is_owner_scoped_and_idempotent() -> None:
    app = create_app()
    with TestClient(app) as client:
        register = client.post(
            "/api/v1/auth/register",
            json={"email": "investigation@example.invalid", "password": "long-safe-password"},
        )
        challenge = register.json()["challenge_id"]
        verify = client.post(
            "/api/v1/auth/verify",
            json={"challenge_id": challenge, "otp": "1234"},
        )
        access = verify.json()["access_token"]
        headers = {
            "Authorization": f"Bearer {access}",
            "Idempotency-Key": "investigation-test-key",
        }
        created = client.post(
            "/api/v1/investigations",
            headers=headers,
            json={
                "type": "phishing",
                "redacted_input": "Suspicious account warning",
                "locale": "en-IN",
            },
        )
        repeated = client.post(
            "/api/v1/investigations",
            headers=headers,
            json={
                "type": "phishing",
                "redacted_input": "Suspicious account warning",
                "locale": "en-IN",
            },
        )

    assert created.status_code == 202
    assert repeated.status_code == 202
    assert repeated.json()["investigation_id"] == created.json()["investigation_id"]


def test_admin_routes_require_service_token(monkeypatch) -> None:
    monkeypatch.setenv("SERVICE_AUTH_TOKEN", "test-admin-token")
    get_settings.cache_clear()
    try:
        with TestClient(create_app()) as client:
            unauthorized = client.get("/api/v1/admin/audit")
            authorized = client.get(
                "/api/v1/admin/audit",
                headers={"X-Service-Token": "test-admin-token"},
            )
    finally:
        get_settings.cache_clear()

    assert unauthorized.status_code == 401
    assert authorized.status_code == 200


def test_family_consent_revocation_and_mock_subscription() -> None:
    app = create_app()
    with TestClient(app) as client:
        register = client.post(
            "/api/v1/auth/register",
            json={"email": "family@example.invalid", "password": "long-safe-password"},
        )
        challenge = register.json()["challenge_id"]
        verify = client.post(
            "/api/v1/auth/verify",
            json={"challenge_id": challenge, "otp": "1234"},
        )
        access = verify.json()["access_token"]
        headers = {"Authorization": f"Bearer {access}"}
        group = client.post(
            "/api/v1/family/groups",
            headers=headers,
            json={"name": "Consent group"},
        )
        group_id = group.json()["id"]
        invitation = client.post(
            "/api/v1/family/invitations",
            headers=headers,
            json={
                "group_id": group_id,
                "member_email": "member@example.invalid",
                "alert_scope": "security_alerts",
            },
        )
        revoked = client.post(
            "/api/v1/family/consent",
            headers=headers,
            json={
                "group_id": group_id,
                "granted": False,
                "alert_scope": "security_alerts",
            },
        )
        subscription = client.post(
            "/api/v1/subscriptions",
            headers=headers,
            json={"plan": "family"},
        )

    assert group.status_code == 201
    assert invitation.status_code == 202
    assert revoked.status_code == 200
    assert revoked.json()["granted"] is False
    assert subscription.status_code == 200
    assert subscription.json()["payment_enabled"] is False


def test_device_app_and_network_posture_are_not_authoritative_claims() -> None:
    app = create_app()
    with TestClient(app) as client:
        register = client.post(
            "/api/v1/auth/register",
            json={"email": "posture@example.invalid", "password": "long-safe-password"},
        )
        verify = client.post(
            "/api/v1/auth/verify",
            json={"challenge_id": register.json()["challenge_id"], "otp": "1234"},
        )
        headers = {"Authorization": f"Bearer {verify.json()['access_token']}"}
        device = client.post(
            "/api/v1/devices/scan",
            headers=headers,
            json={
                "os_version": "36",
                "patch_level": "2026-11",
                "screen_lock_enabled": True,
                "integrity_available": True,
                "integrity_label": "unknown",
            },
        )
        app_result = client.post(
            "/api/v1/apps/scan",
            headers=headers,
            json={
                "package_name": "example.test",
                "install_source": "unknown",
                "permissions": ["android.permission.READ_SMS"],
            },
        )
        network = client.post(
            "/api/v1/network/scan",
            headers=headers,
            json={
                "network_type": "wifi",
                "ssid_is_known": False,
                "encryption": "open",
            },
        )
        vpn = client.get("/api/v1/network/vpn/status", headers=headers)

    assert device.status_code == 200
    assert app_result.status_code == 200
    assert "READ_SMS" in str(app_result.json()["evidence"])
    assert network.status_code == 200
    # open Wi-Fi 45 + unverified SSID 10 = 55 -> high
    assert network.json()["risk_level"] == "high"
    assert device.json()["risk_level"] == "unknown"
    assert vpn.status_code == 200
    assert vpn.json()["enabled"] is False
