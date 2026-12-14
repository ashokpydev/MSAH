"""User-submitted file and APK scanning with free, self-hosted engines.

Stand-in for paid multi-engine scanners. Three independent evidence sources:

1. ClamAV (GPL-2.0) daemon, reached over its INSTREAM TCP protocol. Signatures are
   downloaded by the ClamAV container's own ``freshclam`` from the ClamAV mirror.
2. YARA (BSD-3-Clause) rules shipped in ``backend/rules``.
3. For APKs: the AndroidManifest is decoded with apkInspector (Apache-2.0) and checked for
   high-risk permission combinations.

Verdict rules (deterministic, evidence-based):

- a ClamAV or ``severity = "malicious"`` YARA match is ``malicious``;
- a ``suspicious`` YARA match or a high-risk permission combination is ``suspicious``;
- otherwise the result is ``unknown``: no detection is not proof of safety;
- if ClamAV could not be reached the status is ``incomplete``.

Files are scanned in memory and are never stored or logged; only the SHA-256 and the
verdict are kept.
"""

from __future__ import annotations

import hashlib
import io
import socket
import struct
import zipfile
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any

MAX_FILE_BYTES = 20 * 1024 * 1024
MAX_MANIFEST_BYTES = 4 * 1024 * 1024
MAX_DEX_TOTAL_BYTES = 48 * 1024 * 1024
MAX_ARCHIVE_ENTRIES = 20_000
CLAMAV_TIMEOUT_SECONDS = 30.0
CLAMAV_CHUNK = 64 * 1024
YARA_TIMEOUT_SECONDS = 20

ANDROID_NS = "{http://schemas.android.com/apk/res/android}"

# Permission combinations that banking trojans and SMS stealers rely on. Each one alone
# has legitimate uses, so they raise "suspicious", never "malicious".
HIGH_RISK_COMBINATIONS: tuple[tuple[str, frozenset[str]], ...] = (
    (
        "accessibility_with_sms",
        frozenset(
            {"android.permission.BIND_ACCESSIBILITY_SERVICE", "android.permission.RECEIVE_SMS"}
        ),
    ),
    (
        "accessibility_with_overlay",
        frozenset(
            {
                "android.permission.BIND_ACCESSIBILITY_SERVICE",
                "android.permission.SYSTEM_ALERT_WINDOW",
            }
        ),
    ),
    (
        "sms_read_and_send",
        frozenset({"android.permission.READ_SMS", "android.permission.SEND_SMS"}),
    ),
    (
        "notification_listener_with_sms",
        frozenset(
            {
                "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE",
                "android.permission.RECEIVE_SMS",
            }
        ),
    ),
    (
        "device_admin_with_install",
        frozenset(
            {"android.permission.BIND_DEVICE_ADMIN", "android.permission.REQUEST_INSTALL_PACKAGES"}
        ),
    ),
)
SENSITIVE_PERMISSIONS = frozenset(
    {
        "android.permission.READ_SMS",
        "android.permission.RECEIVE_SMS",
        "android.permission.SEND_SMS",
        "android.permission.READ_CALL_LOG",
        "android.permission.READ_CONTACTS",
        "android.permission.SYSTEM_ALERT_WINDOW",
        "android.permission.REQUEST_INSTALL_PACKAGES",
        "android.permission.QUERY_ALL_PACKAGES",
        "android.permission.BIND_ACCESSIBILITY_SERVICE",
        "android.permission.BIND_DEVICE_ADMIN",
        "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE",
        "android.permission.READ_PHONE_STATE",
    }
)


@dataclass
class ApkFacts:
    package: str | None = None
    permissions: set[str] = field(default_factory=set)
    risky_combinations: list[str] = field(default_factory=list)
    dex: list[bytes] = field(default_factory=list)
    manifest_xml: bytes = b""
    error: str | None = None


@dataclass
class ScanResult:
    sha256: str
    size: int
    file_type: str
    status: str
    verdict: str
    findings: list[dict[str, str]]
    engines: dict[str, str]
    package_name: str | None = None
    sensitive_permissions: list[str] = field(default_factory=list)

    def as_dict(self) -> dict[str, Any]:
        return {
            "sha256": self.sha256,
            "size": self.size,
            "file_type": self.file_type,
            "status": self.status,
            "verdict": self.verdict,
            "findings": self.findings,
            "engines": self.engines,
            "package_name": self.package_name,
            "sensitive_permissions": self.sensitive_permissions,
        }


# --- ClamAV --------------------------------------------------------------------------------


class ClamAvUnavailable(Exception):
    pass


def clamav_scan(data: bytes, host: str, port: int) -> str | None:
    """Return the signature name if ClamAV finds one, ``None`` if it reports OK."""
    try:
        with socket.create_connection((host, port), timeout=CLAMAV_TIMEOUT_SECONDS) as conn:
            conn.sendall(b"zINSTREAM\0")
            for start in range(0, len(data), CLAMAV_CHUNK):
                chunk = data[start : start + CLAMAV_CHUNK]
                conn.sendall(struct.pack("!L", len(chunk)) + chunk)
            conn.sendall(struct.pack("!L", 0))
            reply = b""
            while not reply.endswith(b"\0") and len(reply) < 4096:
                part = conn.recv(4096)
                if not part:
                    break
                reply += part
    except OSError as error:
        raise ClamAvUnavailable(type(error).__name__) from error
    return parse_clamav_reply(reply.rstrip(b"\0").decode("utf-8", errors="replace"))


def parse_clamav_reply(reply: str) -> str | None:
    text = reply.strip()
    if text.endswith(" OK"):
        return None
    if text.endswith(" FOUND"):
        name = text.removeprefix("stream:").strip().removesuffix(" FOUND").strip()
        return name[:128] or "unnamed signature"
    raise ClamAvUnavailable("unexpected reply")


# --- YARA -----------------------------------------------------------------------------------

_compiled_rules: Any = None


def load_yara_rules(directory: str) -> Any:
    global _compiled_rules
    if _compiled_rules is None:
        import yara

        sources = {
            path.stem: str(path) for path in sorted(Path(directory).glob("*.yar")) if path.is_file()
        }
        if not sources:
            return None
        _compiled_rules = yara.compile(filepaths=sources)
    return _compiled_rules


def yara_matches(rules: Any, blobs: list[bytes]) -> list[tuple[str, str]]:
    """(rule name, severity) for every rule matching any blob."""
    found: dict[str, str] = {}
    for blob in blobs:
        for match in rules.match(data=blob, timeout=YARA_TIMEOUT_SECONDS):
            severity = str(match.meta.get("severity", "suspicious"))
            found[match.rule] = (
                severity if severity in {"malicious", "suspicious"} else "suspicious"
            )
    return sorted(found.items())


# --- APK -------------------------------------------------------------------------------------


def _bounded_read(archive: zipfile.ZipFile, info: zipfile.ZipInfo, limit: int) -> bytes:
    if info.file_size > limit:
        raise ValueError("entry too large")
    with archive.open(info) as handle:
        data = handle.read(limit + 1)
    if len(data) > limit:
        raise ValueError("entry too large")
    return data


def permissions_from_manifest(xml_text: str) -> tuple[str | None, set[str]]:
    import xml.etree.ElementTree as ElementTree

    root = ElementTree.fromstring(xml_text)
    package = root.get("package")
    permissions: set[str] = set()
    for element in root.iter():
        tag = element.tag.rsplit("}", 1)[-1]
        if tag in {"uses-permission", "uses-permission-sdk-23"}:
            name = element.get(f"{ANDROID_NS}name") or element.get("android:name")
            if name:
                permissions.add(name[:200])
        elif tag in {"service", "receiver", "activity"}:
            # Bound-service permissions (accessibility, notification listener, device admin)
            # are declared on the component, not as uses-permission.
            name = element.get(f"{ANDROID_NS}permission") or element.get("android:permission")
            if name:
                permissions.add(name[:200])
    return package, permissions


def inspect_apk(data: bytes) -> ApkFacts:
    facts = ApkFacts()
    try:
        archive = zipfile.ZipFile(io.BytesIO(data))
        entries = archive.infolist()
        if len(entries) > MAX_ARCHIVE_ENTRIES:
            facts.error = "too_many_entries"
            return facts
        by_name = {info.filename: info for info in entries}
        manifest = by_name.get("AndroidManifest.xml")
        if manifest is None:
            facts.error = "no_manifest"
            return facts
        facts.manifest_xml = _bounded_read(archive, manifest, MAX_MANIFEST_BYTES)
        budget = MAX_DEX_TOTAL_BYTES
        for info in entries:
            if info.filename.startswith("classes") and info.filename.endswith(".dex"):
                if info.file_size > budget:
                    break
                blob = _bounded_read(archive, info, budget)
                budget -= len(blob)
                facts.dex.append(blob)
    except (zipfile.BadZipFile, ValueError, RuntimeError, NotImplementedError, EOFError):
        # Deliberately malformed archives are a common evasion technique.
        facts.error = "malformed_archive"
        return facts
    try:
        from apkInspector.axml import get_manifest

        xml_text = get_manifest(io.BytesIO(facts.manifest_xml))
        facts.package, facts.permissions = permissions_from_manifest(xml_text)
    except Exception:
        facts.error = "manifest_unreadable"
        return facts
    for name, required in HIGH_RISK_COMBINATIONS:
        if required <= facts.permissions:
            facts.risky_combinations.append(name)
    return facts


def detect_type(data: bytes) -> str:
    if data.startswith(b"PK\x03\x04"):
        try:
            names = set(zipfile.ZipFile(io.BytesIO(data)).namelist())
        except zipfile.BadZipFile:
            return "zip_malformed"
        return "apk" if "AndroidManifest.xml" in names else "zip"
    if data.startswith(b"%PDF-"):
        return "pdf"
    if data.startswith(b"MZ"):
        return "windows_executable"
    if data.startswith(b"\x7fELF"):
        return "elf_executable"
    return "other"


# --- Orchestration -----------------------------------------------------------------------------


def scan_bytes(
    data: bytes,
    *,
    clamav_host: str,
    clamav_port: int,
    yara_rules: Any,
) -> ScanResult:
    findings: list[dict[str, str]] = []
    engines: dict[str, str] = {}
    malicious = suspicious = False

    file_type = detect_type(data)
    blobs = [data]
    apk: ApkFacts | None = None
    if file_type in {"apk", "zip_malformed"}:
        apk = inspect_apk(data)
        blobs.extend(apk.dex)
        if apk.manifest_xml:
            blobs.append(apk.manifest_xml)
        engines["apk_manifest"] = "error" if apk.error else "ok"
        if apk.error == "malformed_archive":
            suspicious = True
            findings.append({"source": "apk_manifest", "finding": "malformed_archive"})
        for combination in apk.risky_combinations:
            suspicious = True
            findings.append({"source": "apk_manifest", "finding": combination})

    try:
        signature = clamav_scan(data, clamav_host, clamav_port)
        engines["clamav"] = "ok"
        if signature:
            malicious = True
            findings.append({"source": "clamav", "finding": signature})
    except ClamAvUnavailable:
        engines["clamav"] = "unavailable"

    if yara_rules is None:
        engines["yara"] = "no_rules"
    else:
        try:
            for rule, severity in yara_matches(yara_rules, blobs):
                findings.append({"source": "yara", "finding": rule, "severity": severity})
                malicious = malicious or severity == "malicious"
                suspicious = suspicious or severity == "suspicious"
            engines["yara"] = "ok"
        except Exception:
            engines["yara"] = "error"

    if malicious:
        verdict = "malicious"
    elif suspicious:
        verdict = "suspicious"
    else:
        verdict = "unknown"
    complete = engines.get("clamav") == "ok" and engines.get("yara") in {"ok", "no_rules"}
    return ScanResult(
        sha256=hashlib.sha256(data).hexdigest(),
        size=len(data),
        file_type=file_type,
        status="completed" if complete else "incomplete",
        verdict=verdict,
        findings=findings,
        engines=engines,
        package_name=apk.package if apk else None,
        sensitive_permissions=sorted(apk.permissions & SENSITIVE_PERMISSIONS) if apk else [],
    )


VERDICT_RISK = {
    "malicious": ("critical", 90),
    "suspicious": ("medium", 55),
    "unknown": ("unknown", None),
}
