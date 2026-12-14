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
    # Sign-in verification codes. "fixed" is the development code 1234. "email" sends a
    # random code over SMTP (Mailpit in development). SMS delivery has no free alternative.
    verification_code_delivery: str = "fixed"
    smtp_host: str = "mailpit"
    smtp_port: int = 1025
    smtp_from: str = "no-reply@example.invalid"
    smtp_starttls: bool = False
    smtp_username: str | None = None
    smtp_password: SecretStr | None = None
    # Threat feeds: comma-separated feed ids, each enabled explicitly after its terms are
    # accepted (see THREAT_INTELLIGENCE_ARCHITECTURE.md). Empty means no download happens.
    threat_feeds_enabled: str = ""
    abuse_ch_auth_key: SecretStr | None = None
    threat_feed_interval_minutes: int = 360
    threat_feed_local_dir: str = "/feeds"
    # File scanning: ClamAV daemon plus YARA rules and APK manifest checks.
    file_scan_enabled: bool = False
    clamav_host: str = "clamav"
    clamav_port: int = 3310
    yara_rules_dir: str = "/app/rules"
    # Push notifications through a self-hosted ntfy server (UnifiedPush). Only endpoints
    # under this base URL are accepted, so the backend never posts to arbitrary hosts.
    push_enabled: bool = False
    push_allowed_endpoint_prefix: str | None = None
    push_internal_base_url: str | None = None
    push_timeout_seconds: float = 5.0

    @property
    def enabled_threat_feeds(self) -> set[str]:
        return {item.strip() for item in self.threat_feeds_enabled.split(",") if item.strip()}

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
        if self.verification_code_delivery not in {"fixed", "email"}:
            raise ValueError("VERIFICATION_CODE_DELIVERY must be 'fixed' or 'email'")
        if {"urlhaus", "threatfox"} & self.enabled_threat_feeds and not self.abuse_ch_auth_key:
            raise ValueError("ABUSE_CH_AUTH_KEY is required for the URLhaus/ThreatFox feeds")
        if self.push_enabled and not self.push_allowed_endpoint_prefix:
            raise ValueError("PUSH_ALLOWED_ENDPOINT_PREFIX is required when push is enabled")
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
