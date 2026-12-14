from uuid import uuid4

import pytest
from fastapi.testclient import TestClient

import core_api.main as core
from shared.auth import encode_access_token
from shared.store import MemoryStore
from shared.verification_codes import code_digest


@pytest.fixture
def account(monkeypatch):
    memory = MemoryStore()
    monkeypatch.setattr(core, "store", memory)
    user, error = memory.create_user("test@example.invalid", None, "test-password-123", "en-IN")
    assert error is None
    return memory, user


@pytest.mark.parametrize("status", ["suspended", "deleted", "pending", "unknown"])
def test_inactive_account_cannot_access_login_verify_or_refresh(account, status):
    memory, user = account
    token = encode_access_token(user.id)
    refresh, _ = memory.create_refresh_session(user.id)
    challenge = uuid4()
    memory.challenges[challenge] = (code_digest("1234"), user.email, None, user.locale)
    user.status = status
    with TestClient(core.create_app()) as client:
        assert (
            client.get("/api/v1/users/me", headers={"Authorization": f"Bearer {token}"}).status_code
            == 401
        )
        assert (
            client.post(
                "/api/v1/auth/login",
                json={
                    "identifier": user.email,
                    "password": "test-password-123",
                },
            ).status_code
            == 401
        )
        assert (
            client.post(
                "/api/v1/auth/verify",
                json={
                    "challenge_id": str(challenge),
                    "otp": "1234",
                },
            ).status_code
            == 401
        )
        assert (
            client.post("/api/v1/auth/refresh", json={"refresh_token": refresh}).status_code == 401
        )
    assert len(memory.sessions) == 1


def test_removed_account_cannot_refresh(account):
    memory, user = account
    refresh, _ = memory.create_refresh_session(user.id)
    memory.users.pop(user.id)
    with TestClient(core.create_app()) as client:
        assert (
            client.post("/api/v1/auth/refresh", json={"refresh_token": refresh}).status_code == 401
        )


def test_inactive_database_account_is_rejected(account, monkeypatch):
    memory, user = account
    memory.users.clear()

    async def lookup(user_id):
        return {**vars(user), "status": "suspended"}

    monkeypatch.setattr(core, "find_user_by_id", lookup)
    with TestClient(core.create_app()) as client:
        response = client.get(
            "/api/v1/users/me",
            headers={
                "Authorization": f"Bearer {encode_access_token(user.id)}",
            },
        )
    assert response.status_code == 401


def test_active_account_still_authenticates(account):
    memory, user = account
    assert memory.authenticate(user.email, "test-password-123") == user
    with TestClient(core.create_app()) as client:
        assert (
            client.get(
                "/api/v1/users/me",
                headers={
                    "Authorization": f"Bearer {encode_access_token(user.id)}",
                },
            ).status_code
            == 200
        )


@pytest.mark.parametrize(
    "path,payload",
    [
        (
            "/api/v1/auth/register",
            {"email": "new@example.invalid", "password": "test-password-123"},
        ),
        (
            "/api/v1/auth/login",
            {"identifier": "test@example.invalid", "password": "test-password-123"},
        ),
        ("/api/v1/auth/verify", {"challenge_id": str(uuid4()), "otp": "1234"}),
    ],
)
def test_development_challenges_cannot_be_used_in_production(account, monkeypatch, path, payload):
    from types import SimpleNamespace

    memory, _ = account
    monkeypatch.setattr(
        core,
        "get_settings",
        lambda: SimpleNamespace(
            environment="production",
            log_level="INFO",
        ),
    )
    with TestClient(core.create_app()) as client:
        assert client.post(path, json=payload).status_code == 503
    assert not memory.challenges
    assert not memory.sessions
    assert len(memory.users) == 1


def test_production_rechecks_cached_account_status(account, monkeypatch):
    from types import SimpleNamespace

    memory, user = account
    token = encode_access_token(user.id)
    monkeypatch.setattr(
        core,
        "get_settings",
        lambda: SimpleNamespace(
            environment="production",
            log_level="INFO",
        ),
    )
    calls = []

    async def lookup(user_id):
        calls.append(user_id)
        return {**vars(user), "status": "suspended"}

    monkeypatch.setattr(core, "find_user_by_id", lookup)
    with TestClient(core.create_app()) as client:
        response = client.get("/api/v1/users/me", headers={"Authorization": f"Bearer {token}"})
    assert response.status_code == 401
    assert calls == [user.id]
    assert memory.users[user.id].status == "suspended"
