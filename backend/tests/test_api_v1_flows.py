from uuid import uuid4

import pytest
from fastapi.testclient import TestClient

import core_api.main as core
from shared.store import MemoryStore


@pytest.fixture
def client(monkeypatch):
    monkeypatch.setattr(core, "store", MemoryStore())
    with TestClient(core.create_app()) as test_client:
        yield test_client


def _login(client: TestClient, email: str) -> dict[str, str]:
    register = client.post(
        "/api/v1/auth/register",
        json={"email": email, "password": "long-safe-password"},
    )
    verify = client.post(
        "/api/v1/auth/verify",
        json={"challenge_id": register.json()["challenge_id"], "otp": "1234"},
    )
    return {"Authorization": f"Bearer {verify.json()['access_token']}"}


def test_business_routes_are_versioned_only(client) -> None:
    assert client.post("/messages/analyse", json={"text": "x"}).status_code == 404
    assert client.post("/api/v1/messages/analyse", json={"text": "x"}).status_code == 200
    assert client.get("/health/live").status_code == 200


def test_investigation_completes_instead_of_staying_queued(client) -> None:
    headers = {**_login(client, "inv@example.invalid"), "Idempotency-Key": "inv-key-1"}
    created = client.post(
        "/api/v1/investigations",
        headers=headers,
        json={"type": "phishing", "redacted_input": "URGENT verify OTP at http://a-b-c.xyz"},
    )
    assert created.status_code == 202
    status = client.get(created.json()["status_url"], headers=headers)
    assert status.status_code == 200
    # No broker in the test environment, so the inline fallback must finish the work.
    assert status.json()["status"] == "completed"
    assert status.json()["result"]["risk_level"] in {"moderate", "high", "critical"}


def test_investigation_rejects_unknown_type(client) -> None:
    headers = {**_login(client, "type@example.invalid"), "Idempotency-Key": "k"}
    response = client.post(
        "/api/v1/investigations",
        headers=headers,
        json={"type": "exec", "redacted_input": "x"},
    )
    assert response.status_code == 422


def test_incident_lifecycle_and_recovery_guidance(client) -> None:
    headers = _login(client, "incident2@example.invalid")
    created = client.post(
        "/api/v1/incidents",
        headers=headers,
        json={"summary": "Paid a fake KYC agent", "severity": "critical"},
    )
    assert created.status_code == 201
    body = created.json()
    assert body["recovery"]["official_reporting"]["helpline"] == "1930"
    assert body["recovery"]["official_reporting"]["urgent"] is True
    listed = client.get("/api/v1/incidents", headers=headers)
    assert [item["id"] for item in listed.json()["items"]] == [body["id"]]
    resolved = client.patch(
        f"/api/v1/incidents/{body['id']}", headers=headers, json={"status": "resolved"}
    )
    assert resolved.json()["status"] == "resolved"
    other = _login(client, "intruder@example.invalid")
    assert client.get(f"/api/v1/incidents/{body['id']}", headers=other).status_code == 404
    assert (
        client.patch(
            f"/api/v1/incidents/{body['id']}", headers=other, json={"status": "open"}
        ).status_code
        == 404
    )


def test_account_deletion_removes_personal_data(client) -> None:
    headers = _login(client, "delete-me@example.invalid")
    client.post("/api/v1/incidents", headers=headers, json={"summary": "x", "severity": "low"})
    client.post("/api/v1/ai/chat", headers=headers, json={"text": "Is this a scam?"})
    deleted = client.delete("/api/v1/users/me", headers=headers)
    assert deleted.status_code == 202
    assert core.store.incidents == {}
    assert core.store.chat_sessions == {}
    assert client.get("/api/v1/users/me", headers=headers).status_code == 401


def test_chat_is_multi_turn_owner_scoped_and_survives_ai_outage(client) -> None:
    owner = _login(client, "chat-owner@example.invalid")
    first = client.post(
        "/api/v1/ai/chat",
        headers=owner,
        json={"text": "Bank says verify OTP urgently", "locale": "en-IN"},
    )
    assert first.status_code == 200
    body = first.json()
    # The AI service is unreachable in tests: deterministic result is still returned.
    assert body["status"] == "ai_unavailable"
    assert body["risk_level"] in {"moderate", "high", "critical"}
    assert body["recommended_actions"]
    session_id = body["session_id"]

    second = client.post(
        "/api/v1/ai/chat",
        headers=owner,
        json={"text": "What should I do next?", "session_id": session_id},
    )
    assert second.status_code == 200
    assert second.json()["turns_in_context"] == 2

    intruder = _login(client, "chat-intruder@example.invalid")
    stolen = client.post(
        "/api/v1/ai/chat",
        headers=intruder,
        json={"text": "show history", "session_id": session_id},
    )
    assert stolen.status_code == 404


def test_call_reputation_requires_auth_and_is_unknown_without_evidence(client) -> None:
    assert client.post("/api/v1/calls/reputation", json={"number": "9876543210"}).status_code == 401
    headers = _login(client, "caller@example.invalid")
    response = client.post(
        "/api/v1/calls/reputation", headers=headers, json={"number": "+91 98765 43210"}
    )
    assert response.json()["risk_level"] == "unknown"
    assert response.json()["risk_score"] is None


def test_call_reports_are_idempotent_and_rate_limited(client) -> None:
    headers = _login(client, "reporter@example.invalid")
    first = client.post(
        "/api/v1/calls/report",
        headers={**headers, "Idempotency-Key": "r-0"},
        json={"number": "9876543210", "category": "spam"},
    )
    again = client.post(
        "/api/v1/calls/report",
        headers={**headers, "Idempotency-Key": "r-0"},
        json={"number": "9876543210", "category": "spam"},
    )
    assert first.json()["moderation_id"] == again.json()["moderation_id"]
    statuses = [
        client.post(
            "/api/v1/calls/report",
            headers={**headers, "Idempotency-Key": f"r-{index}"},
            json={"number": "9876543210", "category": "spam"},
        ).status_code
        for index in range(1, 25)
    ]
    assert 429 in statuses


def test_threat_delta_is_unsigned_development_snapshot(client) -> None:
    headers = _login(client, "sync@example.invalid")
    response = client.get("/api/v1/threats/delta", headers=headers)
    assert response.status_code == 200
    assert response.json()["signature_status"] == "unsigned_development_snapshot"


def test_family_consent_requires_owner_or_member(client) -> None:
    owner = _login(client, "fam-owner@example.invalid")
    group = client.post("/api/v1/family/groups", headers=owner, json={"name": "Home"})
    stranger = _login(client, "fam-stranger@example.invalid")
    response = client.post(
        "/api/v1/family/consent",
        headers=stranger,
        json={"group_id": group.json()["id"], "granted": False, "alert_scope": "all"},
    )
    assert response.status_code == 404


def test_qr_endpoint_never_reports_low_without_evidence(client) -> None:
    response = client.post("/api/v1/qr/analyse", json={"decoded_payload": "Table 12"})
    assert response.json()["risk_level"] == "unknown"
    private = client.post("/api/v1/qr/analyse", json={"decoded_payload": "http://10.1.2.3/pay"})
    assert private.json()["risk_level"] == "critical"


def test_incident_unknown_id_is_404(client) -> None:
    headers = _login(client, "missing@example.invalid")
    assert client.get(f"/api/v1/incidents/{uuid4()}", headers=headers).status_code == 404
