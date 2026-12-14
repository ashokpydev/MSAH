from uuid import uuid4

import pytest

from shared import auth


@pytest.mark.parametrize("expiry,valid", [(999, False), (1000, False), (1001, True)])
def test_access_token_expiry_boundary(monkeypatch, expiry, valid):
    monkeypatch.setattr(auth.time, "time", lambda: 1000)
    user_id = uuid4()
    token = auth._sign({"type": "access", "sub": str(user_id), "exp": expiry})
    assert auth.decode_access_token(token) == (user_id if valid else None)


@pytest.mark.parametrize(
    "payload",
    [
        [],
        None,
        "access",
        42,
        {"type": "access"},
        {"type": "access", "exp": "2000", "sub": str(uuid4())},
        {"type": "access", "exp": None, "sub": str(uuid4())},
        {"type": "access", "exp": True, "sub": str(uuid4())},
        {"type": "access", "exp": 2000.5, "sub": str(uuid4())},
        {"type": "access", "exp": float("nan"), "sub": str(uuid4())},
        {"type": "access", "exp": 2000, "sub": 42},
        {"type": "access", "exp": 2000, "sub": []},
        {"type": "access", "exp": 2000, "sub": "invalid"},
        {"type": "refresh", "exp": 2000, "sub": str(uuid4())},
    ],
)
def test_invalid_signed_claims_are_rejected(monkeypatch, payload):
    monkeypatch.setattr(auth.time, "time", lambda: 1000)
    assert auth.decode_access_token(auth._sign(payload)) is None


@pytest.mark.parametrize(
    "token", ["", "no-separator", "bad.signature", "é.signature", None, "x" * 4097]
)
def test_malformed_or_oversized_token_is_rejected(token):
    assert auth.decode_access_token(token) is None


def test_issued_token_round_trip_and_tampering():
    user_id = uuid4()
    token = auth.encode_access_token(user_id)
    assert auth.decode_access_token(token) == user_id
    assert auth.decode_access_token("x" + token) is None
