"""Deterministic device, application and network posture assessments.

Findings are evidence, not proof (SRS 5.7, 5.8): root/integrity labels and sensitive
permissions never establish compromise or maliciousness on their own. Scores go
through :mod:`shared.risk`; with no evidence the result is ``unknown``.
"""

from __future__ import annotations

import re
from datetime import UTC, date, datetime

from shared.risk import MODEL_VERSION, RiskFactors, pattern_score, score_risk

MIN_SUPPORTED_ANDROID_SDK = 29  # SRS section 16: proposed minimum Android 10 (API 29)

ADVERSE_INTEGRITY_LABELS = {
    "rooted",
    "root",
    "compromised",
    "failed",
    "basic_only",
    "meets_basic_integrity",
    "emulator",
    "test-keys",
    "unlocked_bootloader",
}
PASSING_INTEGRITY_LABELS = {"meets_device_integrity", "meets_strong_integrity", "passed"}

HIGH_RISK_PERMISSIONS = {
    "android.permission.BIND_ACCESSIBILITY_SERVICE": "Accessibility service",
    "android.permission.BIND_DEVICE_ADMIN": "Device administration",
    "android.permission.SYSTEM_ALERT_WINDOW": "Draw over other apps",
    "android.permission.READ_SMS": "Read SMS",
    "android.permission.RECEIVE_SMS": "Receive SMS",
    "android.permission.READ_CALL_LOG": "Read call log",
    "android.permission.REQUEST_INSTALL_PACKAGES": "Install other apps",
}
SENSITIVE_PERMISSIONS = {
    "android.permission.READ_CONTACTS": "Contacts",
    "android.permission.ACCESS_FINE_LOCATION": "Precise location",
    "android.permission.RECORD_AUDIO": "Microphone",
    "android.permission.CAMERA": "Camera",
    "android.permission.READ_EXTERNAL_STORAGE": "Storage",
    "android.permission.MANAGE_EXTERNAL_STORAGE": "All files access",
}
TRUSTED_INSTALLERS = {"com.android.vending", "play_store", "google_play"}


def _parse_patch(patch_level: str | None) -> date | None:
    if not patch_level:
        return None
    match = re.fullmatch(r"(\d{4})-(\d{2})(?:-(\d{2}))?", patch_level.strip())
    if not match:
        return None
    try:
        return date(int(match.group(1)), int(match.group(2)), int(match.group(3) or 1))
    except ValueError:
        return None


def _parse_sdk(os_version: str) -> int | None:
    digits = re.match(r"\d+", os_version.strip())
    if not digits:
        return None
    value = int(digits.group(0))
    # Accept either an API level (e.g. 34) or a release number (e.g. 14).
    if value >= 21:
        return value
    release_to_sdk = {8: 26, 9: 28, 10: 29, 11: 30, 12: 31, 13: 33, 14: 34, 15: 35, 16: 36}
    return release_to_sdk.get(value, 25 if value < 8 else None)


def _result(
    points: list[int],
    evidence: list[str],
    recommendations: list[str],
    *,
    verified_good: bool = False,
    cap: int | None = None,
) -> dict[str, object]:
    score = pattern_score(points)
    if score is not None and cap is not None:
        score = min(score, cap)
    if score is None and verified_good:
        score = 0
    risk = score_risk(RiskFactors(context=score))
    return {
        "status": "completed" if risk.risk_level != "unknown" else "partial",
        "risk_level": risk.risk_level,
        "risk_score": risk.risk_score,
        "security_score": None if risk.risk_score is None else 100 - risk.risk_score,
        "evidence": evidence,
        "recommendations": recommendations,
        "analysis_version": MODEL_VERSION,
        "note": "Findings are indicators, not proof of compromise.",
    }


def assess_device_posture(
    *,
    os_version: str,
    patch_level: str | None,
    screen_lock_enabled: bool,
    integrity_available: bool,
    integrity_label: str | None,
    today: date | None = None,
) -> dict[str, object]:
    today = today or datetime.now(UTC).date()
    points: list[int] = []
    evidence: list[str] = []
    recommendations: list[str] = []
    checks_passed = 0

    sdk = _parse_sdk(os_version)
    if sdk is not None and sdk < MIN_SUPPORTED_ANDROID_SDK:
        points.append(30)
        evidence.append("Android version is older than Android 10 and no longer patched")
        recommendations.append("Update Android or plan to replace the device")
    elif sdk is not None:
        checks_passed += 1

    patch = _parse_patch(patch_level)
    if patch is not None:
        age_days = (today - patch).days
        if age_days > 365:
            points.append(40)
            evidence.append("Security patch is more than a year old")
            recommendations.append("Install the latest system update from Settings")
        elif age_days > 180:
            points.append(25)
            evidence.append("Security patch is more than six months old")
            recommendations.append("Install the latest system update from Settings")
        else:
            checks_passed += 1

    if not screen_lock_enabled:
        points.append(35)
        evidence.append("Screen lock is disabled")
        recommendations.append("Turn on a PIN, pattern or biometric screen lock")
    else:
        checks_passed += 1

    label = (integrity_label or "").strip().lower()
    integrity_passed = False
    if integrity_available and label in ADVERSE_INTEGRITY_LABELS:
        points.append(40)
        evidence.append(f"Integrity indicator reported: {label} (not proof of compromise)")
        recommendations.append(
            "Avoid banking on this device until the integrity indicator is explained"
        )
    elif integrity_available and label in PASSING_INTEGRITY_LABELS:
        integrity_passed = True

    if not recommendations:
        recommendations.append("Keep automatic system updates turned on")
    # "low" is only reported when every check positively passed, including integrity;
    # an unavailable integrity check keeps the result unknown.
    verified_good = integrity_passed and checks_passed >= 3
    return _result(points, evidence, recommendations, verified_good=verified_good)


def assess_app_metadata(
    *, package_name: str, install_source: str, permissions: list[str]
) -> dict[str, object]:
    points: list[int] = []
    evidence: list[str] = []
    recommendations: list[str] = []
    granted = set(permissions)

    high = sorted(
        f"{name} ({perm.rsplit('.', 1)[-1]})"
        for perm, name in HIGH_RISK_PERMISSIONS.items()
        if perm in granted
    )
    sensitive = sorted(
        f"{name} ({perm.rsplit('.', 1)[-1]})"
        for perm, name in SENSITIVE_PERMISSIONS.items()
        if perm in granted
    )
    permission_points = 20 * len(high) + 8 * len(sensitive)
    if (
        "android.permission.BIND_ACCESSIBILITY_SERVICE" in granted
        and "android.permission.SYSTEM_ALERT_WINDOW" in granted
    ):
        permission_points += 20
        evidence.append("Accessibility plus overlay: a combination used by screen-control malware")
    for name in high:
        evidence.append(f"High-impact permission: {name}")
    for name in sensitive:
        evidence.append(f"Sensitive permission: {name}")
    if permission_points:
        # Permissions alone never establish maliciousness (SRS 5.7).
        points.append(min(permission_points, 45))
        recommendations.append("Remove permissions this app does not need in Settings > Apps")

    if install_source.strip().lower() not in TRUSTED_INSTALLERS:
        points.append(25)
        evidence.append("Installed from outside the Play Store or the source is unknown")
        recommendations.append("Uninstall the app if you do not recognise where it came from")

    if not recommendations:
        recommendations.append("No excessive permissions found; reputation is not verified")
    result = _result(points, evidence, recommendations, cap=74)
    result["package_name"] = package_name
    result["install_source"] = install_source
    result["apk_executed"] = False
    return result


def assess_network_posture(
    *, network_type: str, encryption: str, ssid_is_known: bool
) -> dict[str, object]:
    points: list[int] = []
    evidence: list[str] = []
    recommendations: list[str] = []
    kind = network_type.strip().lower()
    security = encryption.strip().lower()

    if kind in {"wifi", "unknown"}:
        if security in {"open", "none", "nopass"}:
            points.append(45)
            evidence.append("Open Wi-Fi without encryption")
        elif security == "wep":
            points.append(40)
            evidence.append("Obsolete WEP Wi-Fi encryption")
        elif security in {"wpa", "wpa1", "tkip"}:
            points.append(20)
            evidence.append("Older WPA Wi-Fi encryption")
        if not ssid_is_known and kind == "wifi":
            points.append(10)
            evidence.append("SSID was not verified by the user")
    if points:
        recommendations.append("Avoid banking and payments on this network")
    recommendations.append(
        "Network filtering (VPN) is not enabled; it needs explicit consent and policy review"
    )
    return _result(points, evidence, recommendations)
