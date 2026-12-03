import asyncio

from shared.intelligence import (
    IndicatorFinding,
    IndicatorKind,
    IndicatorQuery,
    MockThreatIntelligenceProvider,
)
from shared.knowledge import EmptyKnowledgeRetriever


def test_mock_intelligence_is_unknown_without_fixture() -> None:
    provider = MockThreatIntelligenceProvider()

    result = asyncio.run(provider.lookup(IndicatorQuery(IndicatorKind.DOMAIN, "sample.invalid")))

    assert result == IndicatorFinding(status="unknown")


def test_mock_intelligence_returns_only_explicit_fixture() -> None:
    finding = IndicatorFinding(
        status="matched",
        classification="synthetic_fixture",
        confidence=0.5,
        source_id="fixture-only",
    )
    provider = MockThreatIntelligenceProvider({(IndicatorKind.DOMAIN, "fixture.invalid"): finding})

    result = asyncio.run(provider.lookup(IndicatorQuery(IndicatorKind.DOMAIN, "fixture.invalid")))

    assert result == finding


def test_empty_knowledge_retriever_abstains() -> None:
    chunks = asyncio.run(EmptyKnowledgeRetriever().retrieve("test", "en-IN"))

    assert chunks == []
