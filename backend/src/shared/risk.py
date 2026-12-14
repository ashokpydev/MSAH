"""Deterministic risk engine implementing the illustrative SRS section 9 model.

The SRS weights (reputation 40%, fraud pattern 30%, behaviour 20%, context 10%) and
thresholds are draft values that still require calibration on labelled data. They are
encoded here so that every analysis endpoint scores evidence the same way instead of
using per-endpoint constants.

Rules enforced here:
* A factor with no evidence is ``None`` (unavailable), never zero.
* If no factor has evidence the result is ``unknown`` with no score: absence of
  evidence is never reported as low risk.
* ``evidence_coverage`` is the share of model weight backed by evidence. It is a
  measure of how complete the evidence is, not a calibrated accuracy probability.
"""

from __future__ import annotations

from dataclasses import dataclass

MODEL_VERSION = "srs-s9-weighted-v1-uncalibrated"

WEIGHTS: dict[str, float] = {
    "reputation": 0.40,
    "fraud_pattern": 0.30,
    "behaviour": 0.20,
    "context": 0.10,
}

# (exclusive upper bound, level) per SRS section 9.
THRESHOLDS: tuple[tuple[int, str], ...] = (
    (25, "low"),
    (50, "moderate"),
    (75, "high"),
    (101, "critical"),
)

ACTION_BY_LEVEL: dict[str, str] = {
    "low": "No significant indicators detected",
    "moderate": "Additional verification recommended",
    "high": "Avoid interaction until verified",
    "critical": "Immediate protective action",
    "unknown": "Insufficient evidence; verify through an official source",
}


@dataclass(frozen=True, slots=True)
class RiskFactors:
    reputation: int | None = None
    fraud_pattern: int | None = None
    behaviour: int | None = None
    context: int | None = None

    def as_dict(self) -> dict[str, int | None]:
        return {
            "reputation": self.reputation,
            "fraud_pattern": self.fraud_pattern,
            "behaviour": self.behaviour,
            "context": self.context,
        }


@dataclass(frozen=True, slots=True)
class RiskResult:
    risk_level: str
    risk_score: int | None
    evidence_coverage: float | None
    status: str
    recommended_action: str
    model_version: str = MODEL_VERSION


def classify(score: int) -> str:
    if not 0 <= score <= 100:
        raise ValueError("score must be between 0 and 100")
    for upper, level in THRESHOLDS:
        if score < upper:
            return level
    return "critical"


def _bounded(value: int | None) -> int | None:
    if value is None:
        return None
    return max(0, min(100, int(value)))


def score_risk(factors: RiskFactors) -> RiskResult:
    """Combine the available factors.

    Weights are renormalised over the factors that have evidence so that missing
    reputation does not silently pull a score towards "low". The result status is
    ``partial`` whenever reputation evidence is unavailable, because the SRS treats
    verified reputation as the primary signal.
    """
    available = {
        name: bounded
        for name, value in factors.as_dict().items()
        if (bounded := _bounded(value)) is not None
    }
    status = "completed" if "reputation" in available else "partial"

    if not available:
        return RiskResult(
            risk_level="unknown",
            risk_score=None,
            evidence_coverage=None,
            status="partial",
            recommended_action=ACTION_BY_LEVEL["unknown"],
        )

    weight_total = sum(WEIGHTS[name] for name in available)
    weighted = sum(WEIGHTS[name] * value for name, value in available.items())
    # Half-up rounding so the SRS worked example (65.5) yields 66.
    score = int(weighted / weight_total + 0.5)
    level = classify(score)
    return RiskResult(
        risk_level=level,
        risk_score=score,
        evidence_coverage=round(weight_total, 2),
        status=status,
        recommended_action=ACTION_BY_LEVEL[level],
    )


def pattern_score(points: list[int]) -> int | None:
    """Sum rule points into a bounded 0-100 factor; no matched rule means no evidence."""
    if not points:
        return None
    return max(0, min(100, sum(points)))
