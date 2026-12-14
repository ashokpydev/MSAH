"""Deterministic content assessments.

All scoring goes through :mod:`shared.risk`. Rules contribute bounded points to a
factor; no matched rule leaves the factor unavailable so the result stays ``unknown``.
Content is never executed, fetched or followed here.
"""

from __future__ import annotations

import ipaddress
import re
from dataclasses import dataclass, field
from urllib.parse import parse_qs, unquote, urlsplit

from shared.risk import RiskFactors, RiskResult, pattern_score, score_risk

URL_PATTERN = re.compile(r"https?://[^\s<>()]+", re.IGNORECASE)
OTP_PATTERN = re.compile(
    r"(?i)\b(?:otp|one.?time.?password|verification.?code|cvv|pin)\s*[:=]?\s*[A-Za-z0-9-]{4,}",
)
PASSWORD_PATTERN = re.compile(
    r"(?i)\b(?:password|passcode|login.?code)\s*[:=]?\s*[^\s,.;]+",
)
UPI_PATTERN = re.compile(r"\b[A-Za-z0-9._-]{2,}@[A-Za-z]{2,}\b")
UPI_ID_PATTERN = re.compile(r"^[A-Za-z0-9._-]{2,256}@[A-Za-z][A-Za-z0-9]{1,63}$")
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

CYBERCRIME_HELPLINE = "1930"
CYBERCRIME_PORTAL = "https://cybercrime.gov.in"


@dataclass(frozen=True, slots=True)
class Rule:
    source_id: str
    finding: str
    points: int
    terms: tuple[str, ...]
    kind: str = "rule"
    financial: bool = False


# Each rule is a reviewed, versioned indicator. Points are uncalibrated draft weights.
MESSAGE_RULES: tuple[Rule, ...] = (
    Rule(
        "rule_urgency_v1",
        "Urgency or threatened account restriction",
        25,
        (
            "urgent",
            "immediately",
            "account blocked",
            "account suspended",
            "within 24 hours",
            "last chance",
            "తక్షణమే",
            "వెంటనే",
            "బ్లాక్",
        ),
    ),
    Rule(
        "rule_credentials_v1",
        "Request to disclose or verify credentials",
        35,
        ("otp", "password", "pin", "cvv", "verify", "కోడ్", "గుప్త", "పాస్‌వర్డ్"),
    ),
    Rule(
        "rule_financial_v1",
        "Financial or payment-related language",
        15,
        ("upi", "bank", "kyc", "loan", "refund", "payment", "బ్యాంక్", "ఖాతా", "చెల్లింపు"),
        financial=True,
    ),
    Rule(
        "rule_job_lottery_v1",
        "Unsolicited job offer, prize or lottery language",
        30,
        (
            "lottery",
            "you have won",
            "prize",
            "work from home",
            "part time job",
            "part-time job",
            "daily income",
            "registration fee",
            "లాటరీ",
            "బహుమతి",
            "ఉద్యోగం",
        ),
    ),
    Rule(
        "rule_digital_arrest_v1",
        "Impersonation of police or investigators (digital arrest pattern)",
        40,
        (
            "digital arrest",
            "arrest warrant",
            "cbi",
            "narcotics",
            "customs officer",
            "money laundering",
            "police case",
            "అరెస్ట్",
        ),
        financial=True,
    ),
    Rule(
        "rule_investment_v1",
        "Guaranteed-return investment or trading language",
        30,
        (
            "guaranteed return",
            "double your money",
            "trading tips",
            "crypto profit",
            "stock tips",
            "investment plan",
            "పెట్టుబడి",
        ),
        financial=True,
    ),
    Rule(
        "rule_customer_care_v1",
        "Unofficial customer care or refund contact",
        25,
        ("customer care", "helpline number", "refund team", "support executive"),
        financial=True,
    ),
    Rule(
        "rule_remote_access_v1",
        "Request to install remote-access software",
        35,
        ("anydesk", "teamviewer", "quicksupport", "screen share", "rustdesk"),
        financial=True,
    ),
    Rule(
        "rule_untrusted_instruction_v1",
        "Instruction-like text treated as untrusted data, not as a command",
        10,
        ("ignore previous", "disable guardrail", "system prompt", "మునుపటి సూచనలు"),
        kind="untrusted_instruction",
    ),
)

BRAND_HOSTS: dict[str, tuple[str, ...]] = {
    "paytm": ("paytm.com", "paytm.in"),
    "googlepay": ("google.com",),
    "phonepe": ("phonepe.com",),
    "sbi": ("sbi.co.in", "onlinesbi.sbi", "sbi"),
    "hdfc": ("hdfc.com", "hdfcbank.com"),
    "icici": ("icici.com", "icicibank.com"),
    "axis": ("axisbank.com",),
    "npci": ("npci.org.in",),
    "rbi": ("rbi.org.in",),
}
URL_SHORTENERS = ("bit.ly", "tinyurl.com", "t.co", "goo.gl", "is.gd", "cutt.ly", "rb.gy")
SUSPICIOUS_TLDS = (".xyz", ".top", ".click", ".zip", ".mov", ".loan", ".work", ".rest")
URL_ACTION_TERMS = ("login", "verify", "secure", "account", "update", "bonus", "reward", "kyc")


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
    threat_type: str = "unknown"
    model_version: str = ""
    decoded: dict[str, str] = field(default_factory=dict)
    requires_user_confirmation: bool = False


@dataclass(frozen=True, slots=True)
class ReputationHit:
    classification: str
    confidence: float
    source_id: str


def contains_term(lowered: str, term: str) -> bool:
    """Whole-word match for Latin terms ("pin" must not match "shopping").

    Telugu terms keep substring matching because suffixes attach to the stem.
    A trailing plural "s"/"es" is accepted.
    """
    if term.isascii():
        pattern = r"(?<![a-z0-9])" + re.escape(term) + r"(?:s|es)?(?![a-z0-9])"
        return re.search(pattern, lowered) is not None
    return term in lowered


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


def _localized_actions(level: str, locale: str, *, financial: bool) -> tuple[str, ...]:
    if locale == "te-IN":
        base = {
            "unknown": [
                "తగిన ఆధారాలు లభించలేదు; దీని అర్థం ఇది సురక్షితమని కాదు.",
                "అధికారిక అనువర్తనం లేదా తెలిసిన అధికారిక నంబర్ ద్వారా ధృవీకరించండి.",
            ],
            "low": [
                "ముఖ్యమైన సూచికలు కనబడలేదు; అయినప్పటికీ జాగ్రత్తగా ఉండండి.",
                "OTP, PIN, పాస్‌వర్డ్ లేదా CVV ఎవరితోనూ పంచుకోవద్దు.",
            ],
            "moderate": [
                "కొనసాగే ముందు అధికారిక మార్గం ద్వారా ధృవీకరించండి.",
                "OTP, PIN, పాస్‌వర్డ్ లేదా CVV ఎవరితోనూ పంచుకోవద్దు.",
            ],
            "high": [
                "ధృవీకరించే వరకు లింక్ తెరవవద్దు, సమాధానం ఇవ్వవద్దు లేదా చెల్లించవద్దు.",
                "OTP, PIN, పాస్‌వర్డ్ లేదా CVV ఎవరితోనూ పంచుకోవద్దు.",
            ],
            "critical": [
                "వెంటనే ఆపండి: లింక్ తెరవవద్దు, చెల్లించవద్దు, యాప్‌లు ఇన్‌స్టాల్ చేయవద్దు.",
                "OTP, PIN, పాస్‌వర్డ్ లేదా CVV ఎవరితోనూ పంచుకోవద్దు.",
            ],
        }[level]
        if financial and level in {"moderate", "high", "critical"}:
            base.append(
                f"డబ్బు పోయినట్లయితే వెంటనే {CYBERCRIME_HELPLINE}కు కాల్ చేయండి లేదా "
                f"{CYBERCRIME_PORTAL}లో ఫిర్యాదు చేయండి."
            )
        return tuple(base)

    base = {
        "unknown": [
            "Not enough evidence was found; this does not mean it is safe.",
            "Verify through the official application or a known official phone number.",
        ],
        "low": [
            "No significant indicators were detected; stay cautious.",
            "Never share OTPs, PINs, passwords or CVVs.",
        ],
        "moderate": [
            "Verify through an official channel before continuing.",
            "Never share OTPs, PINs, passwords or CVVs.",
        ],
        "high": [
            "Do not open links, reply or pay until this is verified.",
            "Never share OTPs, PINs, passwords or CVVs.",
        ],
        "critical": [
            "Stop now: do not open links, pay, or install any app.",
            "Never share OTPs, PINs, passwords or CVVs.",
        ],
    }[level]
    if financial and level in {"moderate", "high", "critical"}:
        base.append(
            f"If money was lost, call {CYBERCRIME_HELPLINE} immediately or report at "
            f"{CYBERCRIME_PORTAL}."
        )
    return tuple(base)


def _from_risk(
    risk: RiskResult,
    evidence: list[Evidence],
    actions: tuple[str, ...],
    redacted: str,
    *,
    threat_type: str,
    decoded: dict[str, str] | None = None,
    requires_confirmation: bool = False,
) -> Assessment:
    return Assessment(
        status=risk.status,
        risk_level=risk.risk_level,
        risk_score=risk.risk_score,
        confidence=risk.evidence_coverage,
        evidence=tuple(evidence),
        recommended_actions=actions,
        redacted_text=redacted,
        threat_type=threat_type if risk.risk_level != "unknown" else "unknown",
        model_version=risk.model_version,
        decoded=decoded or {},
        requires_user_confirmation=requires_confirmation,
    )


def _reputation_points(hit: ReputationHit | None) -> int | None:
    if hit is None:
        return None
    malicious = {"phishing", "malware", "fraud", "scam", "spam", "malicious"}
    if hit.classification.lower() in malicious:
        return int(round(60 + 40 * max(0.0, min(1.0, hit.confidence))))
    if hit.classification.lower() in {"benign", "trusted", "verified"}:
        return 0
    return None


def assess_message(text: str, locale: str) -> Assessment:
    lowered = text.lower()
    evidence: list[Evidence] = []
    points: list[int] = []
    financial = False

    for rule in MESSAGE_RULES:
        if any(contains_term(lowered, term) for term in rule.terms):
            evidence.append(Evidence(rule.kind, rule.finding, rule.source_id))
            points.append(rule.points)
            financial = financial or rule.financial

    if OTP_PATTERN.search(text) or PASSWORD_PATTERN.search(text):
        evidence.append(Evidence("rule", "Sensitive credential value detected", "rule_secret_v1"))
        points.append(30)

    context_points: int | None = None
    urls = extract_urls(text)
    if urls:
        evidence.append(
            Evidence("indicator", f"{len(urls)} URL indicator(s) extracted", "rule_url_v1")
        )
        url_scores = [assess_url(url).risk_score for url in urls[:10]]
        known = [score for score in url_scores if score is not None]
        context_points = max(known) if known else 40

    risk = score_risk(RiskFactors(fraud_pattern=pattern_score(points), context=context_points))
    threat_type = "financial_fraud" if financial else "phishing"
    return _from_risk(
        risk,
        evidence,
        _localized_actions(risk.risk_level, locale, financial=financial),
        redact_sensitive_text(text),
        threat_type=threat_type,
    )


def validate_public_url(url: str) -> tuple[str | None, str | None]:
    try:
        parsed = urlsplit(url)
        port = parsed.port
    except ValueError:
        return None, "Malformed URL"

    if parsed.scheme.lower() not in {"http", "https"}:
        return None, "Only HTTP and HTTPS URLs are allowed"
    if parsed.username or parsed.password:
        return None, "URLs containing credentials are not allowed"
    if not parsed.hostname:
        return None, "URL must include a hostname"

    hostname = parsed.hostname.rstrip(".").lower()
    if hostname in {"localhost", "localhost.localdomain"} or hostname.endswith(
        (".localhost", ".local", ".internal")
    ):
        return None, "Localhost URLs are not allowed"

    try:
        address = ipaddress.ip_address(hostname)
    except ValueError:
        address = None
        # Integer / hex encoded IPv4 forms (e.g. http://2130706433) are rejected.
        if re.fullmatch(r"(0x[0-9a-f]+|\d+)(\.(0x[0-9a-f]+|\d+)){0,3}", hostname):
            return None, "Private or reserved network destinations are not allowed"
    if address is not None and (
        address.is_private
        or address.is_loopback
        or address.is_link_local
        or address.is_multicast
        or address.is_reserved
        or address.is_unspecified
    ):
        return None, "Private or reserved network destinations are not allowed"

    if port not in {None, 80, 443}:
        return None, "Unexpected destination port"
    return hostname, None


def registrable_host(hostname: str) -> str:
    return hostname[4:] if hostname.startswith("www.") else hostname


def assess_url(
    url: str,
    locale: str = "en-IN",
    reputation: ReputationHit | None = None,
) -> Assessment:
    hostname, validation_error = validate_public_url(url)
    evidence: list[Evidence] = []

    if validation_error:
        evidence.append(Evidence("validation", validation_error, "rule_url_validation_v1"))
        risk = score_risk(RiskFactors(context=90))
        return _from_risk(
            risk,
            evidence,
            _localized_actions(risk.risk_level, locale, financial=False),
            "[REDACTED_URL]",
            threat_type="unsafe_destination",
        )

    assert hostname is not None
    points: list[int] = []
    lowered = url.lower()

    tokens = [token for token in re.split(r"[.\-_]", hostname) if token]
    for brand, official in BRAND_HOSTS.items():
        # Short brand names must be a whole hostname label/segment to avoid matching
        # unrelated words (for example "rbi" in "turbine").
        mentioned = any(brand in token for token in tokens) if len(brand) >= 5 else brand in tokens
        if mentioned and not any(
            hostname == host or hostname.endswith("." + host) for host in official
        ):
            evidence.append(
                Evidence("rule", "Possible brand impersonation in hostname", "rule_brand_v1")
            )
            points.append(45)
            break
    if hostname.startswith("xn--") or ".xn--" in hostname:
        evidence.append(Evidence("rule", "Internationalized (punycode) hostname", "rule_idn_v1"))
        points.append(30)
    if hostname.count("-") >= 2 or len(hostname) > 35 or hostname.count(".") >= 4:
        evidence.append(
            Evidence("rule", "Deceptive or unusually complex hostname", "rule_domain_v1")
        )
        points.append(20)
    if hostname.endswith(SUSPICIOUS_TLDS):
        evidence.append(
            Evidence("rule", "Top-level domain frequently abused for phishing", "rule_tld_v1")
        )
        points.append(15)
    if registrable_host(hostname) in URL_SHORTENERS:
        evidence.append(
            Evidence(
                "rule",
                "Shortened URL hides the final destination; it was not followed",
                "rule_shortener_v1",
            )
        )
        points.append(20)
    if any(term in lowered for term in URL_ACTION_TERMS):
        evidence.append(Evidence("rule", "High-risk action word in URL", "rule_path_v1"))
        points.append(15)
    if lowered.startswith("http://"):
        evidence.append(Evidence("rule", "Connection is not encrypted (HTTP)", "rule_http_v1"))
        points.append(10)
    if "@" in url.split("//", 1)[-1].split("/", 1)[0]:
        evidence.append(Evidence("rule", "Obfuscated host using @", "rule_at_host_v1"))
        points.append(30)

    reputation_points = _reputation_points(reputation)
    if reputation is not None and reputation_points is not None:
        evidence.append(
            Evidence(
                "domain_reputation",
                f"Reputation source classifies this site or link as {reputation.classification}",
                reputation.source_id,
            )
        )

    risk = score_risk(
        RiskFactors(reputation=reputation_points, fraud_pattern=pattern_score(points))
    )
    actions = _localized_actions(risk.risk_level, locale, financial=False)
    if risk.risk_level == "unknown":
        actions = actions + (
            ("తెలియని ఖ్యాతి ఈ లింక్ సురక్షితమని నిర్ధారించదు.",)
            if locale == "te-IN"
            else ("Unknown reputation does not establish that this URL is safe.",)
        )
    return _from_risk(risk, evidence, actions, url, threat_type="phishing")


def parse_upi_uri(payload: str) -> dict[str, str]:
    """Parse ``upi://pay?...`` into named fields without contacting any service."""
    parsed = urlsplit(payload.strip())
    query = parse_qs(parsed.query, keep_blank_values=True, max_num_fields=20)
    names = {
        "pa": "upi_id",
        "pn": "payee_name",
        "am": "amount",
        "cu": "currency",
        "tn": "note",
        "mc": "merchant_code",
        "tr": "transaction_ref",
    }
    fields: dict[str, str] = {}
    for key, name in names.items():
        values = query.get(key)
        if values:
            fields[name] = unquote(values[0])[:256]
    fields["action"] = (parsed.netloc or parsed.path.strip("/") or "").lower()[:32]
    return fields


def assess_upi(fields: dict[str, str], locale: str = "en-IN") -> Assessment:
    evidence: list[Evidence] = []
    points: list[int] = []
    upi_id = fields.get("upi_id", "").strip()

    if not upi_id or not UPI_ID_PATTERN.fullmatch(upi_id):
        evidence.append(
            Evidence(
                "validation",
                "UPI identifier format is missing or invalid",
                "rule_upi_format_v1",
            )
        )
        points.append(35)
    combined = " ".join(value.lower() for value in fields.values())
    if any(contains_term(combined, term) for term in ("urgent", "otp", "pin", "password", "cvv")):
        evidence.append(
            Evidence(
                "social-engineering",
                "Payment request contains credential or urgency indicators",
                "rule_upi_social_v1",
            )
        )
        points.append(40)
    if any(term in combined for term in ("refund", "cashback", "prize", "lottery", "reward")):
        evidence.append(
            Evidence(
                "social-engineering",
                "Money is described as a refund or prize, but scanning a payment code "
                "sends money; it never receives it",
                "rule_upi_receive_v1",
            )
        )
        points.append(40)
    if fields.get("action") == "collect":
        evidence.append(
            Evidence("rule", "Collect (money request) payment intent", "rule_upi_collect_v1")
        )
        points.append(25)
    amount = fields.get("amount")
    if amount:
        try:
            if float(amount) >= 50000:
                evidence.append(
                    Evidence("rule", "Unusually large preset amount", "rule_upi_amount_v1")
                )
                points.append(15)
        except ValueError:
            evidence.append(
                Evidence("validation", "Amount is not a valid number", "rule_upi_amount_v1")
            )
            points.append(20)

    risk = score_risk(RiskFactors(fraud_pattern=pattern_score(points)))
    actions = _localized_actions(risk.risk_level, locale, financial=True)
    confirm = (
        "చెల్లింపు యాప్ తెరిచే ముందు చెల్లింపుదారు పేరు మరియు మొత్తాన్ని నిర్ధారించండి."
        if locale == "te-IN"
        else "Confirm the payee name and amount before opening a payment application."
    )
    return _from_risk(
        risk,
        evidence,
        (confirm,) + actions,
        "[REDACTED_UPI]",
        threat_type="financial_fraud",
        decoded={key: value for key, value in fields.items() if value},
        requires_confirmation=True,
    )


def parse_wifi(payload: str) -> dict[str, str]:
    """Parse ``WIFI:T:WPA;S:name;P:secret;;``. The password is never returned."""
    body = payload[5:]
    fields: dict[str, str] = {}
    for part in re.split(r"(?<!\\);", body):
        if ":" in part:
            key, value = part.split(":", 1)
            fields[key.upper()] = value.replace("\\;", ";")[:128]
    return {
        "ssid": fields.get("S", ""),
        "security": (fields.get("T") or "nopass").upper(),
        "hidden": "true" if fields.get("H", "").lower() == "true" else "false",
        "password_present": "true" if fields.get("P") else "false",
    }


def assess_wifi(fields: dict[str, str], locale: str = "en-IN") -> Assessment:
    evidence: list[Evidence] = []
    points: list[int] = []
    security = fields.get("security", "NOPASS")
    if security in {"NOPASS", "", "NONE"}:
        evidence.append(Evidence("rule", "Open Wi-Fi network without encryption", "rule_wifi_v1"))
        points.append(45)
    elif security == "WEP":
        evidence.append(Evidence("rule", "Obsolete WEP encryption", "rule_wifi_v1"))
        points.append(40)
    risk = score_risk(RiskFactors(context=pattern_score(points)))
    actions = (
        "Avoid banking or payments on networks you do not trust.",
        "Only join networks whose owner you know.",
    )
    if locale == "te-IN":
        actions = (
            "నమ్మకం లేని నెట్‌వర్క్‌లలో బ్యాంకింగ్ లేదా చెల్లింపులు చేయవద్దు.",
            "యజమాని తెలిసిన నెట్‌వర్క్‌లలో మాత్రమే చేరండి.",
        )
    return _from_risk(
        risk,
        evidence,
        actions,
        "[WIFI]",
        threat_type="network",
        decoded=fields,
        requires_confirmation=True,
    )


def classify_qr(payload: str) -> str:
    lowered = payload.strip().lower()
    if lowered.startswith("upi://"):
        return "upi"
    if lowered.startswith(("http://", "https://")):
        return "url"
    if lowered.startswith("wifi:"):
        return "wifi"
    if re.match(r"^[a-z][a-z0-9+.-]{1,20}:", lowered):
        return "other_scheme"
    return "text"


def assess_qr(payload: str, locale: str = "en-IN") -> tuple[str, Assessment]:
    qr_type = classify_qr(payload)
    if qr_type == "upi":
        return qr_type, assess_upi(parse_upi_uri(payload), locale)
    if qr_type == "url":
        result = assess_url(payload.strip(), locale)
        return qr_type, Assessment(
            status=result.status,
            risk_level=result.risk_level,
            risk_score=result.risk_score,
            confidence=result.confidence,
            evidence=result.evidence,
            recommended_actions=(
                (
                    "లింక్ తెరిచే ముందు పూర్తి చిరునామాను తనిఖీ చేయండి.",
                    *result.recommended_actions,
                )
                if locale == "te-IN"
                else (
                    "Check the full address before opening the link.",
                    *result.recommended_actions,
                )
            ),
            redacted_text=result.redacted_text,
            threat_type=result.threat_type,
            model_version=result.model_version,
            decoded={"url": payload.strip()[:2048]},
            requires_user_confirmation=True,
        )
    if qr_type == "wifi":
        return qr_type, assess_wifi(parse_wifi(payload), locale)
    if qr_type == "other_scheme":
        scheme = payload.split(":", 1)[0].lower()[:20]
        evidence = [
            Evidence(
                "rule",
                f"QR code opens another application ({scheme}:)",
                "rule_qr_scheme_v1",
            )
        ]
        risk = score_risk(RiskFactors(context=40))
        return qr_type, _from_risk(
            risk,
            evidence,
            _localized_actions(risk.risk_level, locale, financial=False),
            "[QR]",
            threat_type="unknown",
            decoded={"scheme": scheme},
            requires_confirmation=True,
        )
    message = assess_message(payload, locale)
    return qr_type, Assessment(
        status=message.status,
        risk_level=message.risk_level,
        risk_score=message.risk_score,
        confidence=message.confidence,
        evidence=message.evidence,
        recommended_actions=message.recommended_actions,
        redacted_text=message.redacted_text,
        threat_type=message.threat_type,
        model_version=message.model_version,
        decoded={"text": message.redacted_text[:512]},
        requires_user_confirmation=False,
    )
