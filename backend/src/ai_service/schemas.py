from datetime import datetime
from typing import Literal
from uuid import UUID

from pydantic import AnyHttpUrl, BaseModel, ConfigDict, Field, field_validator

from shared.assessments import redact_model_input


class AnalysisRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    request_id: UUID
    analysis_type: Literal["phishing", "financial", "general"]
    redacted_input: str = Field(min_length=1, max_length=8192)
    locale: Literal["en-IN", "te-IN"] = "en-IN"

    @field_validator("redacted_input")
    @classmethod
    def redact_sensitive_values(cls, value: str) -> str:
        return redact_model_input(value)


class AnalysisResponse(BaseModel):
    model_config = ConfigDict(extra="forbid")

    request_id: UUID
    status: Literal["partial"]
    risk_level: Literal["unknown", "low", "moderate", "high", "critical"]
    risk_score: int | None = Field(default=None, ge=0, le=100)
    confidence: float | None = Field(default=None, ge=0, le=1)
    summary: str
    evidence: list[dict[str, str]] = Field(default_factory=list)
    recommended_actions: list[str] = Field(default_factory=list)
    references: list[dict[str, str]] = Field(default_factory=list)
    analysis_version: str = "foundation-0"


class ChatTurn(BaseModel):
    """A prior, already-redacted conversation turn. Treated as untrusted data."""

    model_config = ConfigDict(extra="forbid")

    role: Literal["user", "assistant"]
    text: str = Field(min_length=1, max_length=2000)

    @field_validator("text")
    @classmethod
    def redact_sensitive_values(cls, value: str) -> str:
        return redact_model_input(value)


class RagQueryRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    query: str = Field(min_length=1, max_length=8192)
    locale: Literal["en-IN", "te-IN"] = "en-IN"
    history: list[ChatTurn] = Field(default_factory=list, max_length=12)

    @field_validator("query")
    @classmethod
    def redact_sensitive_values(cls, value: str) -> str:
        return redact_model_input(value)


class KnowledgeSourceMetadata(BaseModel):
    model_config = ConfigDict(extra="forbid")

    source_id: str = Field(min_length=1, max_length=128, pattern=r"^[A-Za-z0-9._:-]+$")
    source_url: AnyHttpUrl
    title: str = Field(min_length=1, max_length=256)
    version: str = Field(min_length=1, max_length=128)
    locale: Literal["en-IN", "te-IN"]
    license: str = Field(min_length=1, max_length=128)
    attribution: str = Field(min_length=1, max_length=512)
    approved: bool = False
    published_at: datetime | None = None

    @field_validator("source_url")
    @classmethod
    def reject_url_credentials_and_tracking(cls, value: AnyHttpUrl) -> AnyHttpUrl:
        if value.username or value.password or value.query or value.fragment:
            raise ValueError("source URL must not contain credentials, query, or fragment")
        return value


class KnowledgeIngestRequest(KnowledgeSourceMetadata):
    content_type: Literal["text/plain", "text/html"]
    content: str = Field(min_length=1, max_length=200_000)


class KnowledgeReference(BaseModel):
    source_id: str
    title: str
    url: str
    license: str
    attribution: str
    excerpt: str


class RagQueryResponse(BaseModel):
    status: Literal["answered", "insufficient_evidence"]
    answer: str
    references: list[KnowledgeReference] = Field(default_factory=list)
    model: str | None = None


class KnowledgeIngestResponse(BaseModel):
    source_id: str
    version: str
    checksum: str
    chunk_count: int
    approved: bool
    already_exists: bool = False


class KnowledgeDeleteResponse(BaseModel):
    source_id: str
    deleted_versions: int = Field(ge=0)
