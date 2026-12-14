from __future__ import annotations

from functools import lru_cache

from pydantic import SecretStr, model_validator
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(case_sensitive=False, extra="ignore")

    environment: str = "development"
    log_level: str = "INFO"
    database_url: SecretStr = SecretStr(
        "postgresql+asyncpg://application:local-development-only-change-me@postgres:5432/application"
    )
    redis_url: SecretStr = SecretStr("redis://redis:6379/0")
    # Job broker. Unset means the cache URL (Valkey in development). Production can point
    # this at Amazon SQS (``sqs://``) once the broker migration is approved.
    celery_broker_url: SecretStr | None = None
    # S3-compatible private object storage. Development uses SeaweedFS; production uses
    # Amazon S3 by leaving the endpoint unset and supplying IAM credentials.
    object_storage_enabled: bool = False
    object_storage_endpoint: str | None = None
    object_storage_region: str = "ap-south-1"
    object_storage_bucket: str = "application-private"
    object_storage_access_key_id: SecretStr | None = None
    object_storage_secret_access_key: SecretStr | None = None
    service_auth_token: SecretStr = SecretStr("local-development-only-change-me")
    knowledge_ingest_token: SecretStr = SecretStr("local-knowledge-ingest-token-change-me")
    auth_signing_key: SecretStr = SecretStr("local-auth-signing-key-change-me")
    enable_live_threat_intelligence: bool = False
    enable_live_llm: bool = False
    enable_live_embeddings: bool = False
    local_llm_enabled: bool = False
    rag_enabled: bool = False
    ollama_base_url: str = "http://ollama:11434"
    ollama_chat_model: str = "qwen3:4b"
    ollama_embedding_model: str = "all-minilm:latest"
    ai_service_url: str = "http://ai-service:8001"
    # Upper bound for one assistant reply. On timeout the deterministic result is
    # still returned. The SRS P95 target (10 s) is a goal, not this hard limit.
    ai_chat_timeout_seconds: float = 60.0
    threat_intelligence_api_key: SecretStr | None = None
    llm_api_key: SecretStr | None = None
    embedding_api_key: SecretStr | None = None

    @model_validator(mode="after")
    def reject_local_secrets_outside_development(self) -> Settings:
        if self.environment.lower() != "development":
            if self.service_auth_token.get_secret_value() == "local-development-only-change-me":
                raise ValueError("SERVICE_AUTH_TOKEN must be configured outside development")
            if (
                self.knowledge_ingest_token.get_secret_value()
                == "local-knowledge-ingest-token-change-me"
            ):
                raise ValueError("KNOWLEDGE_INGEST_TOKEN must be configured outside development")
            if "local-development-only-change-me" in self.database_url.get_secret_value():
                raise ValueError("DATABASE_URL must be configured outside development")
            if self.auth_signing_key.get_secret_value() == "local-auth-signing-key-change-me":
                raise ValueError("AUTH_SIGNING_KEY must be configured outside development")
            secret = self.object_storage_secret_access_key
            if secret is not None and "local-development-only" in secret.get_secret_value():
                raise ValueError(
                    "OBJECT_STORAGE_SECRET_ACCESS_KEY must be configured outside development"
                )
        if self.enable_live_threat_intelligence and not self.threat_intelligence_api_key:
            raise ValueError("THREAT_INTELLIGENCE_API_KEY is required for live threat intelligence")
        if self.enable_live_llm and not self.llm_api_key:
            raise ValueError("LLM_API_KEY is required for live LLM use")
        if self.enable_live_embeddings and not self.embedding_api_key:
            raise ValueError("EMBEDDING_API_KEY is required for live embeddings")
        return self


@lru_cache
def get_settings() -> Settings:
    return Settings()
