"""Accounts survive a core-api restart, and account deletion purges stored objects."""

from datetime import UTC, datetime, timedelta
from uuid import uuid4

import pytest
from fastapi.testclient import TestClient

import core_api.main as core_main
from core_api.main import create_app
from shared.auth import hash_password
from shared.object_storage import (
    DisabledObjectStorage,
    ObjectStorageError,
    S3ObjectStorage,
    user_prefix,
    validate_key,
)
from shared.store import store

PASSWORD = "long-safe-password"


def _durable_row(email: str) -> dict:
    return {
        "id": uuid4(),
        "email": email,
        "phone": None,
        "password_hash": hash_password(PASSWORD),
        "status": "active",
        "locale": "en-IN",
        "created_at": datetime.now(UTC),
    }


def _forget_process_cache(user_id) -> None:
    """Simulate a restart: the in-memory cache no longer knows the user or sessions."""
    with store.lock:
        store.users.pop(user_id, None)
        for session_id, session in list(store.sessions.items()):
            if session.user_id == user_id:
                store.refresh_tokens.pop(session.refresh_digest, None)
                store.sessions.pop(session_id, None)


def _sign_in(client: TestClient, identifier: str) -> dict:
    challenge = client.post(
        "/api/v1/auth/login", json={"identifier": identifier, "password": PASSWORD}
    )
    assert challenge.status_code == 202
    verify = client.post(
        "/api/v1/auth/verify",
        json={"challenge_id": challenge.json()["challenge_id"], "otp": "1234"},
    )
    assert verify.status_code == 200
    return verify.json()


def test_login_falls_back_to_postgres_after_restart(monkeypatch) -> None:
    row = _durable_row("durable@example.invalid")

    async def find_user(identifier: str):
        return row if identifier.lower() == row["email"] else None

    monkeypatch.setattr(core_main.repository, "find_user", find_user)
    with TestClient(create_app()) as client:
        tokens = _sign_in(client, "Durable@example.invalid")
        profile = client.get(
            "/api/v1/users/me", headers={"Authorization": f"Bearer {tokens['access_token']}"}
        )
        wrong = client.post(
            "/api/v1/auth/login",
            json={"identifier": row["email"], "password": "incorrect-password"},
        )

    assert profile.status_code == 200
    assert profile.json()["email"] == row["email"]
    assert wrong.status_code == 401
    _forget_process_cache(row["id"])


def test_durable_suspended_account_cannot_sign_in(monkeypatch) -> None:
    row = {**_durable_row("suspended@example.invalid"), "status": "suspended"}

    async def find_user(identifier: str):
        return row

    monkeypatch.setattr(core_main.repository, "find_user", find_user)
    with TestClient(create_app()) as client:
        response = client.post(
            "/api/v1/auth/login", json={"identifier": row["email"], "password": PASSWORD}
        )

    assert response.status_code == 401


def test_register_rejects_identifier_already_in_postgres(monkeypatch) -> None:
    row = _durable_row("taken@example.invalid")

    async def find_user(identifier: str):
        return row if identifier.lower() == row["email"] else None

    monkeypatch.setattr(core_main.repository, "find_user", find_user)
    with TestClient(create_app()) as client:
        response = client.post(
            "/api/v1/auth/register", json={"email": row["email"], "password": PASSWORD}
        )

    assert response.status_code == 409


def test_refresh_and_logout_use_postgres_session_after_restart(monkeypatch) -> None:
    row = _durable_row("refresh@example.invalid")
    sessions: dict[str, dict] = {}
    revoked: list = []

    async def find_user(identifier: str):
        return row if identifier.lower() == row["email"] else None

    async def find_user_by_id(user_id):
        return row if user_id == row["id"] else None

    async def persist_session(session_id, user_id, digest, expires_at):
        sessions[digest] = {
            "id": session_id,
            "user_id": user_id,
            "refresh_digest": digest,
            "expires_at": expires_at,
            "revoked_at": None,
        }
        return True

    async def get_session(digest: str):
        return sessions.get(digest)

    async def revoke(session_id):
        revoked.append(session_id)
        for item in sessions.values():
            if item["id"] == session_id:
                item["revoked_at"] = datetime.now(UTC)
        return True

    monkeypatch.setattr(core_main.repository, "find_user", find_user)
    monkeypatch.setattr(core_main.repository, "get_refresh_session", get_session)
    monkeypatch.setattr(core_main, "find_user_by_id", find_user_by_id)
    monkeypatch.setattr(core_main, "persist_refresh_session", persist_session)
    monkeypatch.setattr(core_main, "revoke_refresh_session", revoke)

    with TestClient(create_app()) as client:
        tokens = _sign_in(client, row["email"])
        _forget_process_cache(row["id"])
        refreshed = client.post(
            "/api/v1/auth/refresh", json={"refresh_token": tokens["refresh_token"]}
        )
        assert refreshed.status_code == 200
        reused = client.post(
            "/api/v1/auth/refresh", json={"refresh_token": tokens["refresh_token"]}
        )
        assert reused.status_code == 401

        _forget_process_cache(row["id"])
        new_refresh = refreshed.json()["refresh_token"]
        logout = client.post("/api/v1/auth/logout", json={"refresh_token": new_refresh})
        after_logout = client.post("/api/v1/auth/refresh", json={"refresh_token": new_refresh})

    assert logout.status_code == 204
    assert after_logout.status_code == 401
    assert len(revoked) == 2
    _forget_process_cache(row["id"])


class RecordingStorage:
    enabled = True

    def __init__(self, fail: bool = False) -> None:
        self.fail = fail
        self.purged: list[str] = []

    async def delete_prefix(self, prefix: str) -> int:
        if self.fail:
            raise ObjectStorageError("unavailable")
        self.purged.append(prefix)
        return 3

    async def check(self) -> bool:
        return not self.fail


def _register(client: TestClient, email: str) -> str:
    challenge = client.post("/api/v1/auth/register", json={"email": email, "password": PASSWORD})
    verify = client.post(
        "/api/v1/auth/verify",
        json={"challenge_id": challenge.json()["challenge_id"], "otp": "1234"},
    )
    return verify.json()["access_token"]


def test_account_deletion_purges_the_users_object_prefix(monkeypatch) -> None:
    storage = RecordingStorage()
    monkeypatch.setattr(core_main, "get_object_storage", lambda: storage)
    with TestClient(create_app()) as client:
        access = _register(client, f"purge-{uuid4().hex[:8]}@example.invalid")
        headers = {"Authorization": f"Bearer {access}"}
        user_id = client.get("/api/v1/users/me", headers=headers).json()["id"]
        deleted = client.delete("/api/v1/users/me", headers=headers)

    assert deleted.status_code == 202
    assert storage.purged == [f"users/{user_id}/"]


def test_account_deletion_stops_when_object_storage_is_down(monkeypatch) -> None:
    monkeypatch.setattr(core_main, "get_object_storage", lambda: RecordingStorage(fail=True))
    with TestClient(create_app(), raise_server_exceptions=False) as client:
        access = _register(client, f"retry-{uuid4().hex[:8]}@example.invalid")
        headers = {"Authorization": f"Bearer {access}"}
        deleted = client.delete("/api/v1/users/me", headers=headers)
        still_there = client.get("/api/v1/users/me", headers=headers)

    assert deleted.status_code == 503
    assert deleted.json()["error"]["code"] == "STORAGE_UNAVAILABLE"
    assert still_there.status_code == 200


def test_readiness_includes_object_storage_only_when_enabled(monkeypatch) -> None:
    async def always(*_args, **_kwargs):
        return True

    monkeypatch.setattr(core_main, "check_database", always)
    monkeypatch.setattr(core_main, "check_redis", always)
    monkeypatch.setattr(core_main, "get_object_storage", lambda: RecordingStorage(fail=True))
    with TestClient(create_app()) as client:
        enabled = client.get("/health/ready")
    monkeypatch.setattr(core_main, "get_object_storage", lambda: DisabledObjectStorage())
    with TestClient(create_app()) as client:
        disabled = client.get("/health/ready")

    assert enabled.status_code == 503
    assert enabled.json()["checks"]["object_storage"] is False
    assert disabled.status_code == 200
    assert "object_storage" not in disabled.json()["checks"]


@pytest.mark.parametrize("key", ["", "/abs", "a/../b", "a//b", "users/x y", "-lead", "a" * 600])
def test_object_keys_are_validated(key: str) -> None:
    with pytest.raises(ValueError):
        validate_key(key)


def test_user_prefix_is_scoped_by_id() -> None:
    user_id = uuid4()
    assert user_prefix(user_id) == f"users/{user_id}/"
    assert validate_key(user_prefix(user_id))


class MissingError(Exception):
    def __init__(self, code: str) -> None:
        self.response = {"Error": {"Code": code}}


class FakeBody:
    def __init__(self, data: bytes) -> None:
        self.data = data

    def read(self, limit: int) -> bytes:
        return self.data[:limit]


class FakePaginator:
    def __init__(self, objects: dict) -> None:
        self.objects = objects

    def paginate(self, Bucket: str, Prefix: str):  # noqa: N803 - boto3 argument names
        keys = sorted(key for key in self.objects if key.startswith(Prefix))
        for start in range(0, len(keys), 1500):
            yield {"Contents": [{"Key": key} for key in keys[start : start + 1500]]}


class FakeS3:
    def __init__(self, bucket_exists: bool = False) -> None:
        self.bucket_exists = bucket_exists
        self.created: list[str] = []
        self.objects: dict[str, bytes] = {}
        self.delete_batches: list[int] = []

    def head_bucket(self, Bucket: str) -> None:  # noqa: N803
        if not self.bucket_exists:
            raise MissingError("404")

    def create_bucket(self, Bucket: str) -> None:  # noqa: N803
        self.created.append(Bucket)
        self.bucket_exists = True

    def put_object(self, Bucket, Key, Body, ContentType) -> None:  # noqa: N803
        self.objects[Key] = Body

    def get_object(self, Bucket, Key):  # noqa: N803
        if Key not in self.objects:
            raise MissingError("NoSuchKey")
        return {"Body": FakeBody(self.objects[Key])}

    def get_paginator(self, name: str) -> FakePaginator:
        assert name == "list_objects_v2"
        return FakePaginator(self.objects)

    def delete_objects(self, Bucket, Delete):  # noqa: N803
        self.delete_batches.append(len(Delete["Objects"]))
        for item in Delete["Objects"]:
            self.objects.pop(item["Key"], None)
        return {}


@pytest.mark.anyio
async def test_s3_storage_round_trip_and_batched_prefix_purge() -> None:
    client = FakeS3()
    storage = S3ObjectStorage(client, "bucket", create_missing_bucket=True)
    owner, other = uuid4(), uuid4()
    for index in range(2001):
        client.objects[f"{user_prefix(owner)}evidence/{index}"] = b"x"
    await storage.put(f"{user_prefix(other)}note", b"kept", "text/plain")

    assert client.created == ["bucket"]
    assert await storage.get(f"{user_prefix(other)}note") == b"kept"
    assert await storage.get(f"{user_prefix(other)}missing") is None
    assert await storage.delete_prefix(user_prefix(owner)) == 2001
    assert all(size <= 1000 for size in client.delete_batches)
    assert list(client.objects) == [f"{user_prefix(other)}note"]
    assert await storage.check() is True


@pytest.mark.anyio
async def test_s3_storage_never_creates_buckets_outside_development() -> None:
    storage = S3ObjectStorage(FakeS3(), "bucket", create_missing_bucket=False)
    with pytest.raises(ObjectStorageError):
        await storage.check()


@pytest.mark.anyio
async def test_s3_storage_rejects_bad_input_before_any_call() -> None:
    storage = S3ObjectStorage(FakeS3(bucket_exists=True), "bucket", create_missing_bucket=False)
    with pytest.raises(ValueError):
        await storage.delete_prefix("users/no-trailing-slash")
    with pytest.raises(ValueError):
        await storage.put("../escape", b"x", "text/plain")


@pytest.mark.anyio
async def test_disabled_storage_refuses_writes_and_purges_nothing() -> None:
    storage = DisabledObjectStorage()
    assert await storage.delete_prefix("users/x/") == 0
    assert await storage.check() is True
    with pytest.raises(ObjectStorageError):
        await storage.put("users/x/a", b"x", "text/plain")


def test_expired_durable_refresh_session_is_rejected(monkeypatch) -> None:
    row = _durable_row("expired@example.invalid")
    digest_holder: dict = {}

    async def get_session(digest: str):
        digest_holder["seen"] = digest
        return {
            "id": uuid4(),
            "user_id": row["id"],
            "refresh_digest": digest,
            "expires_at": datetime.now(UTC) - timedelta(seconds=1),
            "revoked_at": None,
        }

    async def find_user_by_id(user_id):
        return row

    monkeypatch.setattr(core_main.repository, "get_refresh_session", get_session)
    monkeypatch.setattr(core_main, "find_user_by_id", find_user_by_id)
    with TestClient(create_app()) as client:
        response = client.post("/api/v1/auth/refresh", json={"refresh_token": "r" * 43})

    assert response.status_code == 401
    assert "seen" in digest_holder
    _forget_process_cache(row["id"])


def _challenge(client: TestClient) -> str:
    email = f"otp-{uuid4().hex[:8]}@example.invalid"
    response = client.post("/api/v1/auth/register", json={"email": email, "password": PASSWORD})
    return response.json()["challenge_id"]


def _verify(client: TestClient, challenge_id: str, otp: str) -> int:
    return client.post(
        "/api/v1/auth/verify", json={"challenge_id": challenge_id, "otp": otp}
    ).status_code


def test_a_mistyped_code_can_be_corrected() -> None:
    with TestClient(create_app()) as client:
        challenge_id = _challenge(client)
        assert _verify(client, challenge_id, "9999") == 422
        assert _verify(client, challenge_id, "1234") == 200
        # Single use once it succeeds.
        assert _verify(client, challenge_id, "1234") == 404


def test_challenge_is_discarded_after_five_wrong_codes() -> None:
    with TestClient(create_app()) as client:
        challenge_id = _challenge(client)
        assert [_verify(client, challenge_id, "0000") for _ in range(5)] == [422] * 5
        assert _verify(client, challenge_id, "1234") == 404


def test_expired_challenge_is_rejected() -> None:
    with TestClient(create_app()) as client:
        challenge_id = _challenge(client)
        key = next(k for k in store.challenge_meta if str(k) == challenge_id)
        with store.lock:
            store.challenge_meta[key] = (datetime.now(UTC) - timedelta(minutes=11), 0)
        assert _verify(client, challenge_id, "1234") == 404
        assert key not in store.challenges
