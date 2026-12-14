"""Deterministic investigation execution shared by the worker and the inline fallback."""

from __future__ import annotations

from typing import Any

from shared.assessments import (
    Assessment,
    assess_message,
    assess_qr,
    assess_upi,
    assess_url,
    extract_urls,
    parse_upi_uri,
)

INVESTIGATION_TYPES = ("message", "phishing", "url", "qr", "upi", "financial")
MAX_INPUT = 8192


def _serialize(assessment: Assessment, investigation_type: str) -> dict[str, Any]:
    return {
        "status": assessment.status,
        "threat_type": assessment.threat_type,
        "risk_level": assessment.risk_level,
        "risk_score": assessment.risk_score,
        "confidence": assessment.confidence,
        "evidence": [
            {
                "id": f"e{index}",
                "kind": item.kind,
                "finding": item.finding,
                "source_id": item.source_id,
            }
            for index, item in enumerate(assessment.evidence, start=1)
        ],
        "recommended_actions": list(assessment.recommended_actions),
        "decoded": assessment.decoded,
        "requires_user_confirmation": assessment.requires_user_confirmation,
        "analysis_version": assessment.model_version,
        "investigation_type": investigation_type,
        "explanation_source": "deterministic_rules",
    }


def run_investigation(investigation_type: str, redacted_input: str, locale: str) -> dict[str, Any]:
    if len(redacted_input) > MAX_INPUT:
        raise ValueError("invalid investigation payload")
    kind = investigation_type.lower()
    if kind == "url":
        urls = extract_urls(redacted_input)
        assessment = assess_url(urls[0] if urls else redacted_input.strip(), locale)
    elif kind == "qr":
        _, assessment = assess_qr(redacted_input, locale)
    elif kind == "upi" and redacted_input.strip().lower().startswith("upi://"):
        assessment = assess_upi(parse_upi_uri(redacted_input), locale)
    else:
        assessment = assess_message(redacted_input, locale)
    return _serialize(assessment, kind)
