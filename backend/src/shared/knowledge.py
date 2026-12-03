from dataclasses import dataclass
from typing import Protocol


@dataclass(frozen=True, slots=True)
class KnowledgeChunk:
    source_id: str
    source_url: str
    title: str
    text: str
    published_at: str | None = None


class KnowledgeRetriever(Protocol):
    async def retrieve(self, query: str, locale: str, limit: int = 5) -> list[KnowledgeChunk]: ...


class EmptyKnowledgeRetriever:
    """Placeholder that abstains until an approved corpus and retrieval stack exist."""

    async def retrieve(self, query: str, locale: str, limit: int = 5) -> list[KnowledgeChunk]:
        return []
