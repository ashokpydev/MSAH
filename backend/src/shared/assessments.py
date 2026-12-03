from __future__ import annotations

import ipaddress
import re
from dataclasses import dataclass
from urllib.parse import urlsplit

URL_PATTERN = re.compile(r"https?://[^\s<>()]+", re.IGNORECASE)
OTP_PATTERN = re.compile(
    r"(?i)\b(?:otp|one.?time.?password|verification.?code|cvv|pin)\s*[:=]?\s*[A-Za-z0-9-]{4,}",
)
PASSWORD_PATTERN = re.compile(
    r"(?i)\b(?:password|passcode|login.?code)\s*[:=]?\s*[^\s,.;]+",
)
UPI_PATTERN = re.compile(r"\b[A-Za-z0-9._-]{2,}@[A-Za-z]{2,}\b")
MODEL_CREDENTIAL_VALUE_PATTERN = re.compile(
    r"\b(?:otp|one.?time.?password|verification.?code|cvv|pin)\s*(?::|=)\s*[A-Za-z0-9-]{4,}\b"
    r"|\b(?:otp|cvv|pin)\s+\d{4,}\b",
    re.IGNORECASE,
)
MODEL_PASSWORD_VALUE_PATTERN = re.compile(
    r"\b(?:password|passcode|login.?code)\s*(?::|=)\s*[^\s,.;]+"
    r"|\b(?:password|passcode|login.?code)\s+"
    r"(?!(?:is|or|and|with|for|to|on|of)\b)[A-Za-z0-9_-]{8,}\b",
    re.IGNORECASE,
)

URGENCY_TERMS = (
    "urgent",
    "immediately",
    "account blocked",
    "account suspended",
    "within 24 hours",
    "తక్షణమే",
    "ఖాతా",
)
CREDENTIAL_TERMS = (
    "otp",
    "password",
    "pin",
    "cvv",
    "verify",
    "కోడ్",
    "గుప్త",
)
FINANCIAL_TERMS = (
    "upi",
    "bank",
    "kyc",
    "loan",
    "refund",
    "payment",
    "బ్యాంక్",
)


@dataclass(frozen=True, slots=True)
class Evidence:
    kind: str
    finding: str
    source_id: str


@dataclass(frozen=True, slots=True)
class Assessment:
    status: str
    risk_level: str
    risk_score: int | None
    confidence: float | None
    evidence: tuple[Evidence, ...]
    recommended_actions: tuple[str, ...]
    redacted_text: str


def redact_sensitive_text(text: str) -> str:
    redacted = OTP_PATTERN.sub("[REDACTED_OTP]", text)
    redacted = PASSWORD_PATTERN.sub("[REDACTED_PASSWORD]", redacted)
    redacted = re.sub(r"\b\d{12,19}\b", "[REDACTED_CARD]", redacted)
    redacted = UPI_PATTERN.sub("[REDACTED_UPI]", redacted)
    return redacted


def redact_model_input(text: str) -> str:
    redacted = MODEL_CREDENTIAL_VALUE_PATTERN.sub("[REDACTED_CREDENTIAL]", text)
    redacted = MODEL_PASSWORD_VALUE_PATTERN.sub("[REDACTED_CREDENTIAL]", redacted)
    redacted = re.sub(r"\b\d{12,19}\b", "[REDACTED_CARD]", redacted)
    return UPI_PATTERN.sub("[REDACTED_UPI]", redacted)


def extract_urls(text: str) -> tuple[str, ...]:
    return tuple(
        dict.fromkeys(match.group(0).rstrip(".,;)]}") for match in URL_PATTERN.finditer(text))
    )


def assess_message(text: str, locale: str) -> Assessment:
    lowered = text.lower()
    evidence: list[Evidence] = []

    if any(term in lowered for term in URGENCY_TERMS):
        evidence.append(
            Evidence("rule", "Urgency or threatened account restriction", "rule_urgency_v1")
        )
    if any(term in lowered for term in CREDENTIAL_TERMS):
        evidence.append(
            Evidence("rule", "Request to disclose or verify credentials", "rule_credentials_v1")
        )
    if any(term in lowered for term in FINANCIAL_TERMS):
        evidence.append(
            Evidence("rule", "Financial or payment-related language", "rule_financial_v1")
        )
    if OTP_PATTERN.search(text) or PASSWORD_PATTERN.search(text):
        evidence.append(Evidence("rule", "Sensitive credential value detected", "rule_secret_v1"))

    urls = extract_urls(text)
    if urls:
        evidence.append(
            Evidence("indicator", f"{len(urls)} URL indicator(s) extracted", "rule_url_v1")
        )

    if not evidence:
        risk_level = "low"
        score = 10
        confidence = 0.5
    elif len(evidence) >= 3:
        risk_level = "high"
        score = 82
        confidence = 0.82
    elif len(evidence) == 2:
        risk_level = "moderate"
        score = 58
        confidence = 0.7
    else:
        risk_level = "low"
        score = 25
        confidence = 0.55

    actions = [
        "Do not share OTPs, passwords, PINs, CVVs, or payment credentials.",
        "Verify the request through the official application or a known official phone number.",
    ]
    if locale == "te-IN":
        actions = [
            "OTPలు, పాస్‌వర్డ్‌లు, PINలు, CVVలు లేదా చెల్లింపు వివరాలను భాగస్వామ్యం చేయవద్దు.",
            "అధికారిక అనువర్తనం లేదా తెలుసిన అధికారిక ఫోన్ నంబర్ ద్వారా అభ్యర్థనను ధృవీకరించండి.",
        ]

    return Assessment(
        status="completed",
        risk_level=risk_level,
        risk_score=score,
        confidence=confidence,
        evidence=tuple(evidence),
        recommended_actions=tuple(actions),
        redacted_text=redact_sensitive_text(text),
    )


def validate_public_url(url: str) -> tuple[str | None, str | None]:
    try:
        parsed = urlsplit(url)
    except ValueError:
        return None, "Malformed URL"

    if parsed.scheme.lower() not in {"http", "https"}:
        return None, "Only HTTP and HTTPS URLs are allowed"
    if parsed.username or parsed.password:
        return None, "URLs containing credentials are not allowed"
    if not parsed.hostname:
        return None, "URL must include a hostname"

    hostname = parsed.hostname.rstrip(".").lower()
    if hostname in {"localhost", "localhost.localdomain"} or hostname.endswith(".localhost"):
        return None, "Localhost URLs are not allowed"

    try:
        address = ipaddress.ip_address(hostname)
    except ValueError:
        address = None
    if address is not None and (
        address.is_private
        or address.is_loopback
        or address.is_link_local
        or address.is_multicast
        or address.is_reserved
        or address.is_unspecified
    ):
        return None, "Private or reserved network destinations are not allowed"

    if parsed.port not in {None, 80, 443}:
        return None, "Unexpected destination port"
    return hostname, None


def assess_url(url: str) -> Assessment:
    hostname, validation_error = validate_public_url(url)
    evidence: list[Evidence] = []

    if validation_error:
        evidence.append(Evidence("validation", validation_error, "rule_url_validation_v1"))
        return Assessment(
            status="completed",
            risk_level="high",
            risk_score=90,
            confidence=0.95,
            evidence=tuple(evidence),
            recommended_actions=(
                "Do not open or share this URL.",
                "Verify the destination through an official application or website.",
            ),
            redacted_text="[REDACTED_URL]",
        )

    lowered = url.lower()
    suspicious_terms = ("login", "verify", "secure", "account", "update", "bonus", "reward")
    deceptive_terms = ("paytm", "googlepay", "phonepe", "sbi", "hdfc", "icici")
    if any(term in hostname for term in deceptive_terms) and not hostname.endswith(
        ("paytm.com", "google.com", "phonepe.com", "sbi.co.in", "hdfc.com", "icici.com")
    ):
        evidence.append(
            Evidence("rule", "Possible brand impersonation in hostname", "rule_brand_v1")
        )
    if "-" in hostname or len(hostname) > 35:
        evidence.append(
            Evidence("rule", "Deceptive or unusually complex hostname", "rule_domain_v1")
        )
    if any(term in lowered for term in suspicious_terms):
        evidence.append(Evidence("rule", "High-risk action word in URL", "rule_path_v1"))
    if URL_PATTERN.fullmatch(url) is None:
        evidence.append(Evidence("validation", "URL format was not recognized", "rule_format_v1"))

    if not evidence:
        return Assessment(
            status="completed",
            risk_level="unknown",
            risk_score=None,
            confidence=None,
            evidence=(),
            recommended_actions=(
                "No deterministic threat indicator was found.",
                "Unknown reputation does not establish that this URL is safe.",
            ),
            redacted_text=url,
        )

    risk_level = "high" if len(evidence) >= 2 else "moderate"
    score = 78 if risk_level == "high" else 55
    return Assessment(
        status="completed",
        risk_level=risk_level,
        risk_score=score,
        confidence=0.65,
        evidence=tuple(evidence),
        recommended_actions=(
            "Do not enter credentials or payment details.",
            "Open only a destination reached through a verified official source.",
        ),
        redacted_text=url,
    )
