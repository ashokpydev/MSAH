"""Sign-in verification codes: issue, store as a keyed hash, and deliver.

Delivery modes (``VERIFICATION_CODE_DELIVERY``):

- ``fixed``: the development code ``1234``. Nothing is sent.
- ``email``: a random 6-digit code sent over SMTP. Development uses Mailpit, a local mail
  catcher, so no message leaves the machine. Any standards-compliant SMTP server (for
  example a self-hosted Postfix) can be used instead; no paid provider is needed.

SMS has no free alternative in India (DLT registration and a paid gateway are required),
so phone-only accounts can use only the ``fixed`` development mode for now.

Codes are never logged and only their HMAC is kept in memory.
"""

import asyncio
import hashlib
import hmac
import logging
import secrets
import smtplib
from email.message import EmailMessage

from shared.config import get_settings
from shared.metrics import CODE_DELIVERIES

logger = logging.getLogger(__name__)

FIXED_DEVELOPMENT_CODE = "1234"
EMAIL_CODE_DIGITS = 6
SMTP_TIMEOUT_SECONDS = 5.0


class CodeDeliveryUnavailable(Exception):
    """The code could not be delivered; the caller must not leave a usable challenge."""


def delivery_mode() -> str:
    return get_settings().verification_code_delivery


def generate_code() -> str:
    if delivery_mode() == "fixed":
        return FIXED_DEVELOPMENT_CODE
    return f"{secrets.randbelow(10**EMAIL_CODE_DIGITS):0{EMAIL_CODE_DIGITS}d}"


def code_digest(code: str) -> str:
    key = get_settings().auth_signing_key.get_secret_value().encode("utf-8")
    return hmac.new(key, code.strip().encode("utf-8"), hashlib.sha256).hexdigest()


def code_matches(submitted: str, stored_digest: str) -> bool:
    return hmac.compare_digest(code_digest(submitted), stored_digest)


_SUBJECT = {
    "en-IN": "Your verification code",
    "te-IN": "మీ ధృవీకరణ కోడ్",
}
_BODY = {
    "en-IN": (
        "Your verification code is {code}.\n\n"
        "It expires in 10 minutes. Never share this code with anyone, including people "
        "who say they are from a bank or support team.\n\n"
        "If you did not try to sign in, you can ignore this message."
    ),
    "te-IN": (
        "మీ ధృవీకరణ కోడ్ {code}.\n\n"
        "ఇది 10 నిమిషాల్లో గడువు ముగుస్తుంది. బ్యాంక్ లేదా సపోర్ట్ నుండి అని చెప్పే వారితో సహా "
        "ఈ కోడ్‌ను ఎవరితోనూ పంచుకోవద్దు.\n\n"
        "మీరు సైన్ ఇన్ చేయడానికి ప్రయత్నించకపోతే, ఈ సందేశాన్ని విస్మరించవచ్చు."
    ),
}


def _build_message(recipient: str, code: str, locale: str) -> EmailMessage:
    settings = get_settings()
    language = locale if locale in _SUBJECT else "en-IN"
    message = EmailMessage()
    message["From"] = settings.smtp_from
    message["To"] = recipient
    message["Subject"] = _SUBJECT[language]
    message.set_content(_BODY[language].format(code=code))
    return message


def _send_email(message: EmailMessage) -> None:
    settings = get_settings()
    with smtplib.SMTP(
        settings.smtp_host, settings.smtp_port, timeout=SMTP_TIMEOUT_SECONDS
    ) as client:
        if settings.smtp_starttls:
            client.starttls()
        if settings.smtp_username and settings.smtp_password:
            client.login(settings.smtp_username, settings.smtp_password.get_secret_value())
        client.send_message(message)


async def deliver_code(code: str, email: str | None, locale: str) -> str:
    """Deliver ``code`` and return the channel used. Raises ``CodeDeliveryUnavailable``."""
    mode = delivery_mode()
    if mode == "fixed":
        CODE_DELIVERIES.labels("fixed", "skipped").inc()
        return "fixed_development_code"
    if not email:
        CODE_DELIVERIES.labels("email", "no_address").inc()
        raise CodeDeliveryUnavailable("account has no email address")
    try:
        await asyncio.to_thread(_send_email, _build_message(email, code, locale))
    except (OSError, smtplib.SMTPException) as error:
        CODE_DELIVERIES.labels("email", "failed").inc()
        # Neither the address nor the code is logged.
        logger.warning(
            "verification code delivery failed",
            extra={"event": "code_delivery_failed", "error_type": type(error).__name__},
        )
        raise CodeDeliveryUnavailable("email delivery failed") from error
    CODE_DELIVERIES.labels("email", "sent").inc()
    return "email"
