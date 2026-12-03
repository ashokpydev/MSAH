from dataclasses import dataclass
from enum import StrEnum
from typing import Protocol


class IndicatorKind(StrEnum):
    PHONE = "phone"
    DOMAIN = "domain"
    URL = "url"
    IP_ADDRESS = "ip_address"
    FILE_HASH = "file_hash"
    PAYMENT_IDENTIFIER = "payment_identifier"


@dataclass(frozen=True, slots=True)
class IndicatorQuery:
    kind: IndicatorKind
    value: str


@dataclass(frozen=True, slots=True)
class IndicatorFinding:
    status: str
    classification: str | None = None
    confidence: float | None = None
    source_id: str | None = None
    verified_at: str | None = None
    expires_at: str | None = None


class ThreatIntelligenceProvider(Protocol):
    async def lookup(self, query: IndicatorQuery) -> IndicatorFinding: ...


class MockThreatIntelligenceProvider:
    """Fixture-only provider. It does not make network requests or imply real reputation."""

    def __init__(self, fixtures: dict[tuple[IndicatorKind, str], IndicatorFinding] | None = None):
        self._fixtures = fixtures or {}

    async def lookup(self, query: IndicatorQuery) -> IndicatorFinding:
        return self._fixtures.get((query.kind, query.value), IndicatorFinding(status="unknown"))
