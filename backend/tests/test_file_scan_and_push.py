"""File scanning (ClamAV + YARA + manifest) and self-hosted push (ntfy / UnifiedPush)."""

import io
import json
import socket
import struct
import threading
import zipfile
from pathlib import Path

import httpx
import pytest
from fastapi.testclient import TestClient

import core_api.main as core
from shared import file_scan, push
from shared.config import get_settings
from shared.store import MemoryStore

RULES_DIR = str(Path(__file__).resolve().parents[1] / "rules")
EICAR = rb"X5O!P%@AP[4\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*"


@pytest.fixture
def settings_env(monkeypatch):
    def apply(**values: str) -> None:
        for key, value in values.items():
            monkeypatch.setenv(key, value)
        get_settings.cache_clear()

    yield apply
    get_settings.cache_clear()


class FakeClamd:
    """Minimal clamd INSTREAM server on localhost."""

    def __init__(self, reply: bytes):
        self.reply = reply
        self.received = b""
        self.server = socket.create_server(("127.0.0.1", 0))
        self.port = self.server.getsockname()[1]
        self.thread = threading.Thread(target=self._serve, daemon=True)
        self.thread.start()

    def _serve(self) -> None:
        conn, _ = self.server.accept()
        with conn:
            command = b""
            while not command.endswith(b"\0"):
                command += conn.recv(1)
            assert command == b"zINSTREAM\0"
            while True:
                size = struct.unpack("!L", self._exact(conn, 4))[0]
                if size == 0:
                    break
                self.received += self._exact(conn, size)
            conn.sendall(self.reply)
        self.server.close()

    @staticmethod
    def _exact(conn, size: int) -> bytes:
        data = b""
        while len(data) < size:
            data += conn.recv(size - len(data))
        return data


def _unused_port() -> int:
    with socket.socket() as probe:
        probe.bind(("127.0.0.1", 0))
        return probe.getsockname()[1]


# --- ClamAV protocol ---------------------------------------------------------------------


def test_clamav_reply_parsing() -> None:
    assert file_scan.parse_clamav_reply("stream: OK") is None
    assert (
        file_scan.parse_clamav_reply("stream: Eicar-Test-Signature FOUND") == "Eicar-Test-Signature"
    )
    with pytest.raises(file_scan.ClamAvUnavailable):
        file_scan.parse_clamav_reply("INSTREAM size limit exceeded. ERROR")


def test_clamav_stream_round_trip() -> None:
    server = FakeClamd(b"stream: Win.Test.Sample FOUND\0")
    data = b"x" * (file_scan.CLAMAV_CHUNK + 10)
    assert file_scan.clamav_scan(data, "127.0.0.1", server.port) == "Win.Test.Sample"
    server.thread.join(timeout=5)
    assert server.received == data


def test_clamav_unreachable_is_incomplete_not_clean() -> None:
    result = file_scan.scan_bytes(
        b"plain text", clamav_host="127.0.0.1", clamav_port=_unused_port(), yara_rules=None
    )
    assert result.status == "incomplete"
    assert result.verdict == "unknown"
    assert result.engines["clamav"] == "unavailable"


# --- YARA ----------------------------------------------------------------------------------


def test_shipped_rules_compile_and_detect_eicar() -> None:
    rules = file_scan.load_yara_rules(RULES_DIR)
    assert rules is not None
    assert ("eicar_test_file", "malicious") in file_scan.yara_matches(rules, [EICAR])
    assert file_scan.yara_matches(rules, [b"harmless text"]) == []


def test_dex_heuristic_is_only_suspicious() -> None:
    rules = file_scan.load_yara_rules(RULES_DIR)
    dex = b"dex\n035\0" + b"android.provider.Telephony.SMS_RECEIVED\0pdus\0abortBroadcast\0"
    assert file_scan.yara_matches(rules, [dex]) == [("android_sms_interception", "suspicious")]


def test_clean_engines_still_give_unknown_verdict() -> None:
    server = FakeClamd(b"stream: OK\0")
    result = file_scan.scan_bytes(
        b"nothing to see",
        clamav_host="127.0.0.1",
        clamav_port=server.port,
        yara_rules=file_scan.load_yara_rules(RULES_DIR),
    )
    assert result.status == "completed"
    assert result.verdict == "unknown"


def test_eicar_is_malicious_via_yara() -> None:
    server = FakeClamd(b"stream: OK\0")
    result = file_scan.scan_bytes(
        EICAR,
        clamav_host="127.0.0.1",
        clamav_port=server.port,
        yara_rules=file_scan.load_yara_rules(RULES_DIR),
    )
    assert result.verdict == "malicious"
    assert {
        "source": "yara",
        "finding": "eicar_test_file",
        "severity": "malicious",
    } in result.findings


# --- APK -------------------------------------------------------------------------------------

MANIFEST = """<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.example.sample">
  <uses-permission android:name="android.permission.RECEIVE_SMS"/>
  <uses-permission android:name="android.permission.INTERNET"/>
  <application>
    <service android:name=".Helper"
             android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE"/>
  </application>
</manifest>"""


def _apk(entries: dict[str, bytes]) -> bytes:
    buffer = io.BytesIO()
    with zipfile.ZipFile(buffer, "w", zipfile.ZIP_DEFLATED) as archive:
        for name, data in entries.items():
            archive.writestr(name, data)
    return buffer.getvalue()


def test_manifest_permissions_include_bound_service_permissions() -> None:
    package, permissions = file_scan.permissions_from_manifest(MANIFEST)
    assert package == "com.example.sample"
    assert "android.permission.BIND_ACCESSIBILITY_SERVICE" in permissions
    assert "android.permission.RECEIVE_SMS" in permissions


def test_risky_permission_combination_is_suspicious(monkeypatch) -> None:
    import apkInspector.axml

    monkeypatch.setattr(apkInspector.axml, "get_manifest", lambda _raw: MANIFEST)
    data = _apk({"AndroidManifest.xml": b"binary-axml", "classes.dex": b"dex\n035\0"})
    assert file_scan.detect_type(data) == "apk"
    facts = file_scan.inspect_apk(data)
    assert facts.risky_combinations == ["accessibility_with_sms"]
    result = file_scan.scan_bytes(
        data, clamav_host="127.0.0.1", clamav_port=_unused_port(), yara_rules=None
    )
    assert result.verdict == "suspicious"
    assert result.package_name == "com.example.sample"
    assert "android.permission.INTERNET" not in result.sensitive_permissions


def test_oversized_manifest_is_not_decompressed() -> None:
    data = _apk({"AndroidManifest.xml": b"\0" * (file_scan.MAX_MANIFEST_BYTES + 1)})
    assert file_scan.inspect_apk(data).error == "malformed_archive"


def test_corrupted_archive_is_suspicious() -> None:
    data = b"PK\x03\x04" + b"\xff" * 200
    result = file_scan.scan_bytes(
        data, clamav_host="127.0.0.1", clamav_port=_unused_port(), yara_rules=None
    )
    assert result.verdict == "suspicious"
    assert {"source": "apk_manifest", "finding": "malformed_archive"} in result.findings


# --- File scan API --------------------------------------------------------------------------


@pytest.fixture
def client(monkeypatch):
    monkeypatch.setattr(core, "store", MemoryStore())
    monkeypatch.setattr(core, "_file_scan_times", {})
    with TestClient(core.create_app()) as test_client:
        yield test_client


def _login(client: TestClient, email: str) -> dict[str, str]:
    register = client.post(
        "/api/v1/auth/register", json={"email": email, "password": "long-safe-password"}
    )
    verify = client.post(
        "/api/v1/auth/verify",
        json={"challenge_id": register.json()["challenge_id"], "otp": "1234"},
    )
    return {"Authorization": f"Bearer {verify.json()['access_token']}"}


def test_file_scan_disabled_by_default(client) -> None:
    headers = _login(client, "scan-off@example.invalid")
    response = client.post(
        "/api/v1/files/scan",
        headers=headers,
        files={"file": ("a.txt", b"x")},
        data={"consent": "true"},
    )
    assert response.status_code == 503


def test_file_scan_requires_auth_and_consent(settings_env, client) -> None:
    settings_env(FILE_SCAN_ENABLED="true")
    assert client.post("/api/v1/files/scan", files={"file": ("a.txt", b"x")}).status_code == 401
    headers = _login(client, "scan-consent@example.invalid")
    response = client.post("/api/v1/files/scan", headers=headers, files={"file": ("a.txt", b"x")})
    assert response.status_code == 422


def test_file_scan_flags_eicar_without_storing_name(settings_env, client, monkeypatch) -> None:
    server = FakeClamd(b"stream: Eicar-Test-Signature FOUND\0")
    settings_env(
        FILE_SCAN_ENABLED="true",
        CLAMAV_HOST="127.0.0.1",
        CLAMAV_PORT=str(server.port),
        YARA_RULES_DIR=RULES_DIR,
    )
    headers = _login(client, "scan@example.invalid")
    response = client.post(
        "/api/v1/files/scan",
        headers=headers,
        files={"file": ("secret-name.com", EICAR)},
        data={"consent": "true"},
    )
    assert response.status_code == 200
    body = response.json()
    assert body["verdict"] == "malicious"
    assert body["risk_level"] == "critical"
    assert "secret-name" not in json.dumps(body)
    assert "secret-name" not in json.dumps(core.store.app_scan_results)
    assert any(item["type"] == "security_alert" for item in core.store.notifications)


def test_file_scan_quota(settings_env, client, monkeypatch) -> None:
    settings_env(FILE_SCAN_ENABLED="true", CLAMAV_PORT=str(_unused_port()), CLAMAV_HOST="127.0.0.1")
    monkeypatch.setattr(core, "FILE_SCANS_PER_USER_PER_HOUR", 1)
    headers = _login(client, "quota@example.invalid")
    first = client.post(
        "/api/v1/files/scan", headers=headers, files={"file": ("a", b"1")}, data={"consent": "true"}
    )
    second = client.post(
        "/api/v1/files/scan", headers=headers, files={"file": ("a", b"2")}, data={"consent": "true"}
    )
    assert first.status_code == 200
    assert second.status_code == 429


# --- Push -------------------------------------------------------------------------------------


@pytest.fixture
def push_env(settings_env):
    settings_env(
        PUSH_ENABLED="true",
        PUSH_ALLOWED_ENDPOINT_PREFIX="http://10.0.2.2:8090",
        PUSH_INTERNAL_BASE_URL="http://ntfy:80",
    )


@pytest.mark.parametrize(
    ("endpoint", "ok"),
    [
        ("http://10.0.2.2:8090/upAbC123_x-y?up=1", True),
        ("http://10.0.2.2:8090/upAbC123", True),
        ("http://10.0.2.2:8090/up/../admin", False),
        ("http://10.0.2.2:8090/up?up=1&x=2", False),
        ("http://10.0.2.2:8090.evil.example/up", False),
        ("http://attacker.example/up", False),
        ("http://169.254.169.254/latest", False),
        ("http://10.0.2.2:8090/", False),
    ],
)
def test_push_endpoint_validation(push_env, endpoint, ok) -> None:
    assert (push.validate_endpoint(endpoint) is not None) is ok


def test_push_endpoint_is_rewritten_to_internal_server(push_env) -> None:
    assert push.internal_url("http://10.0.2.2:8090/upAbC?up=1") == "http://ntfy:80/upAbC?up=1"


def test_wake_up_payload_carries_no_content() -> None:
    assert json.loads(push.wake_up_payload("incident")) == {"v": 1, "type": "incident"}
    assert json.loads(push.wake_up_payload("anything else"))["type"] == "security_alert"


async def _send_with(monkeypatch, handler, endpoints):
    original = httpx.AsyncClient

    def factory(*args, **kwargs):
        return original(*args, transport=httpx.MockTransport(handler), **kwargs)

    monkeypatch.setattr(push.httpx, "AsyncClient", factory)
    return await push.send_wake_up(endpoints, "incident")


def test_send_wake_up_posts_only_to_internal_server(push_env, monkeypatch) -> None:
    import asyncio

    seen = []

    def handler(request: httpx.Request) -> httpx.Response:
        seen.append((str(request.url), request.content))
        return httpx.Response(200)

    delivered = asyncio.run(
        _send_with(
            monkeypatch,
            handler,
            ["http://10.0.2.2:8090/upGood?up=1", "http://attacker.example/upBad"],
        )
    )
    assert delivered == 1
    assert seen == [("http://ntfy/upGood?up=1", b'{"v":1,"type":"incident"}')]


def test_push_disabled_sends_nothing(monkeypatch) -> None:
    import asyncio

    def handler(request):  # pragma: no cover - must not be called
        raise AssertionError("no request expected")

    assert asyncio.run(_send_with(monkeypatch, handler, ["http://10.0.2.2:8090/up1"])) == 0


def test_push_endpoint_registration_api(push_env, client, monkeypatch) -> None:
    pings = []

    async def fake_send(endpoints, notification_type):
        pings.append((endpoints, notification_type))
        return len(endpoints)

    monkeypatch.setattr(core, "send_wake_up", fake_send)
    headers = _login(client, "push@example.invalid")
    bad = client.post(
        "/api/v1/push/endpoints", headers=headers, json={"endpoint": "http://attacker.example/up1"}
    )
    assert bad.status_code == 422
    good = client.post(
        "/api/v1/push/endpoints",
        headers=headers,
        json={"endpoint": "http://10.0.2.2:8090/upTopic1?up=1"},
    )
    assert good.status_code == 201

    client.post(
        "/api/v1/incidents",
        headers=headers,
        json={"summary": "Shared OTP with caller", "severity": "high"},
    )
    assert pings == [(["http://10.0.2.2:8090/upTopic1?up=1"], "incident")]

    other = _login(client, "push-other@example.invalid")
    client.post(
        "/api/v1/incidents", headers=other, json={"summary": "Other user", "severity": "low"}
    )
    assert pings[-1] == ([], "incident")

    assert client.request("DELETE", "/api/v1/push/endpoints", headers=headers).status_code == 204
    assert core.store.push_endpoints.get(next(iter(core.store.users))) in (None, [])


def test_push_registration_unavailable_when_disabled(client) -> None:
    headers = _login(client, "push-off@example.invalid")
    response = client.post(
        "/api/v1/push/endpoints", headers=headers, json={"endpoint": "http://10.0.2.2:8090/up1"}
    )
    assert response.status_code == 503


def test_logout_removes_push_endpoints(push_env, client) -> None:
    register = client.post(
        "/api/v1/auth/register",
        json={"email": "push-logout@example.invalid", "password": "long-safe-password"},
    )
    tokens = client.post(
        "/api/v1/auth/verify",
        json={"challenge_id": register.json()["challenge_id"], "otp": "1234"},
    ).json()
    headers = {"Authorization": f"Bearer {tokens['access_token']}"}
    client.post(
        "/api/v1/push/endpoints",
        headers=headers,
        json={"endpoint": "http://10.0.2.2:8090/upLogout1?up=1"},
    )
    assert any(core.store.push_endpoints.values())
    assert (
        client.post(
            "/api/v1/auth/logout", json={"refresh_token": tokens["refresh_token"]}
        ).status_code
        == 204
    )
    assert not any(core.store.push_endpoints.values())
