"""Email verification codes (Mailpit stand-in for SMS/OTP providers) and Prometheus metrics."""

import logging

import pytest
from fastapi.testclient import TestClient

import core_api.main as core
from shared import verification_codes
from shared.config import get_settings
from shared.store import MemoryStore


@pytest.fixture
def settings_env(monkeypatch):
    def apply(**values: str) -> None:
        for key, value in values.items():
            monkeypatch.setenv(key, value)
        get_settings.cache_clear()

    yield apply
    get_settings.cache_clear()


@pytest.fixture
def client(monkeypatch):
    monkeypatch.setattr(core, "store", MemoryStore())
    with TestClient(core.create_app()) as test_client:
        yield test_client


@pytest.fixture
def outbox(monkeypatch):
    sent = []
    monkeypatch.setattr(verification_codes, "_send_email", sent.append)
    return sent


def _register(client, email="mail@example.invalid", phone=None):
    body = {"password": "long-safe-password"}
    if email:
        body["email"] = email
    if phone:
        body["phone"] = phone
    return client.post("/api/v1/auth/register", json=body)


def test_fixed_mode_reports_development_code(client) -> None:
    response = _register(client)
    assert response.status_code == 202
    assert response.json()["delivery"] == "fixed_development_code"


def test_email_mode_sends_random_code_that_verifies(settings_env, client, outbox) -> None:
    settings_env(VERIFICATION_CODE_DELIVERY="email")
    response = _register(client)
    assert response.status_code == 202
    assert response.json()["delivery"] == "email"
    assert len(outbox) == 1
    message = outbox[0]
    assert message["To"] == "mail@example.invalid"
    code = next(word.rstrip(".") for word in message.get_content().split() if word[:6].isdigit())
    assert len(code) == 6

    challenge = response.json()["challenge_id"]
    assert (
        client.post(
            "/api/v1/auth/verify", json={"challenge_id": challenge, "otp": "1234"}
        ).status_code
        == 422
    )
    verified = client.post("/api/v1/auth/verify", json={"challenge_id": challenge, "otp": code})
    assert verified.status_code == 200
    assert "access_token" in verified.json()


def test_code_is_stored_only_as_digest(settings_env, client, outbox) -> None:
    settings_env(VERIFICATION_CODE_DELIVERY="email")
    _register(client)
    code = next(w.rstrip(".") for w in outbox[0].get_content().split() if w[:6].isdigit())
    stored = list(core.store.challenges.values())[0][0]
    assert code not in stored
    assert verification_codes.code_matches(code, stored)


def test_email_delivery_failure_leaves_no_usable_challenge(
    settings_env, client, monkeypatch, caplog
) -> None:
    settings_env(VERIFICATION_CODE_DELIVERY="email")

    def broken(_message):
        raise ConnectionRefusedError("mail server down")

    monkeypatch.setattr(verification_codes, "_send_email", broken)
    with caplog.at_level(logging.WARNING):
        response = _register(client, email="down@example.invalid")
    assert response.status_code == 503
    assert response.json()["error"]["code"] == "CODE_DELIVERY_UNAVAILABLE"
    assert core.store.challenges == {}
    assert "down@example.invalid" not in caplog.text


def test_phone_only_account_cannot_receive_email_code(settings_env, client, outbox) -> None:
    settings_env(VERIFICATION_CODE_DELIVERY="email")
    response = _register(client, email=None, phone="+919000000001")
    assert response.status_code == 503
    assert outbox == []


def test_telugu_locale_gets_telugu_message() -> None:
    message = verification_codes._build_message("t@example.invalid", "123456", "te-IN")
    assert "123456" in message.get_content()
    assert message["Subject"] != "Your verification code"


def test_invalid_delivery_mode_is_rejected(settings_env) -> None:
    with pytest.raises(ValueError):
        settings_env(VERIFICATION_CODE_DELIVERY="sms")
        get_settings()


def test_metrics_use_route_templates_not_raw_paths(client) -> None:
    client.post("/api/v1/messages/analyse", json={"text": "hello there"})
    client.get("/api/v1/incidents/0b1c2d3e-0000-4000-8000-000000000000")
    body = client.get("/metrics").text
    assert 'route="/api/v1/messages/analyse"' in body
    assert "0b1c2d3e-0000-4000-8000-000000000000" not in body
    assert "hello there" not in body
    assert 'route="/metrics"' not in body
