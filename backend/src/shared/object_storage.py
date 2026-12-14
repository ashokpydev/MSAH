"""Private object storage behind the S3 API.

Development runs SeaweedFS (Apache-2.0) inside Compose; production is intended to use
Amazon S3. Both speak the same API, so switching is configuration only: leave
``OBJECT_STORAGE_ENDPOINT`` unset and supply IAM credentials for AWS.

Objects that belong to a person live under ``users/<user id>/`` so account deletion can
remove them with a single prefix purge. Object contents and keys are never logged.
"""

from __future__ import annotations

import asyncio
import logging
import re
import threading
from functools import lru_cache
from typing import Any, Protocol
from uuid import UUID

from shared.config import Settings, get_settings
from shared.persistence_errors import PersistenceUnavailable

logger = logging.getLogger(__name__)

MAX_OBJECT_BYTES = 10 * 1024 * 1024
_DELETE_BATCH = 1000
_KEY_PATTERN = re.compile(r"^[A-Za-z0-9][A-Za-z0-9/_.\-]{0,511}$")


class ObjectStorageError(PersistenceUnavailable):
    """Object storage could not complete a required operation."""


class ObjectStorage(Protocol):
    enabled: bool

    async def put(self, key: str, data: bytes, content_type: str) -> None: ...

    async def get(self, key: str) -> bytes | None: ...

    async def delete_prefix(self, prefix: str) -> int: ...

    async def check(self) -> bool: ...


def validate_key(key: str) -> str:
    """Reject keys that could escape a prefix or confuse path-style addressing."""
    if not _KEY_PATTERN.fullmatch(key) or ".." in key or "//" in key:
        raise ValueError("invalid object key")
    return key


def user_prefix(user_id: UUID) -> str:
    return f"users/{user_id}/"


class DisabledObjectStorage:
    """Used when no object store is configured. Nothing can be stored, so a purge is a no-op."""

    enabled = False

    async def put(self, key: str, data: bytes, content_type: str) -> None:
        raise ObjectStorageError("object storage is not configured")

    async def get(self, key: str) -> bytes | None:
        raise ObjectStorageError("object storage is not configured")

    async def delete_prefix(self, prefix: str) -> int:
        return 0

    async def check(self) -> bool:
        return True


class S3ObjectStorage:
    enabled = True

    def __init__(self, client: Any, bucket: str, *, create_missing_bucket: bool) -> None:
        self._client = client
        self._bucket = bucket
        self._create_missing_bucket = create_missing_bucket
        self._bucket_ready = False
        self._lock = threading.Lock()

    @classmethod
    def from_settings(cls, settings: Settings) -> S3ObjectStorage:
        import boto3
        from botocore.config import Config

        config = Config(
            connect_timeout=2,
            read_timeout=5,
            retries={"max_attempts": 2, "mode": "standard"},
            signature_version="s3v4",
            # S3-compatible servers are addressed by path; AWS uses virtual hosts.
            s3={"addressing_style": "path" if settings.object_storage_endpoint else "auto"},
        )
        key_id = settings.object_storage_access_key_id
        secret = settings.object_storage_secret_access_key
        client = boto3.client(
            "s3",
            endpoint_url=settings.object_storage_endpoint or None,
            region_name=settings.object_storage_region,
            # None lets boto3 use the IAM role in production.
            aws_access_key_id=key_id.get_secret_value() if key_id else None,
            aws_secret_access_key=secret.get_secret_value() if secret else None,
            config=config,
        )
        # Buckets are created by infrastructure code in production, never by the app.
        create = settings.environment.lower() == "development"
        return cls(client, settings.object_storage_bucket, create_missing_bucket=create)

    def _ensure_bucket(self) -> None:
        if self._bucket_ready:
            return
        with self._lock:
            if self._bucket_ready:
                return
            try:
                self._client.head_bucket(Bucket=self._bucket)
            except Exception as error:
                missing = _error_code(error) in {"404", "NoSuchBucket"}
                if not (self._create_missing_bucket and missing):
                    raise
                self._client.create_bucket(Bucket=self._bucket)
            self._bucket_ready = True

    async def _run(self, operation: str, function: Any) -> Any:
        try:
            return await asyncio.to_thread(function)
        except (ValueError, ObjectStorageError):
            raise
        except Exception as error:
            logger.warning(
                "object_storage_failed",
                extra={
                    "event": "object_storage_failed",
                    "operation": operation,
                    "error_type": type(error).__name__,
                },
            )
            raise ObjectStorageError(f"object storage {operation} failed") from error

    async def put(self, key: str, data: bytes, content_type: str) -> None:
        validate_key(key)
        if len(data) > MAX_OBJECT_BYTES:
            raise ValueError("object is too large")

        def call() -> None:
            self._ensure_bucket()
            self._client.put_object(
                Bucket=self._bucket, Key=key, Body=data, ContentType=content_type
            )

        await self._run("put", call)

    async def get(self, key: str) -> bytes | None:
        validate_key(key)

        def call() -> bytes | None:
            self._ensure_bucket()
            try:
                response = self._client.get_object(Bucket=self._bucket, Key=key)
            except Exception as error:
                if _error_code(error) in {"404", "NoSuchKey"}:
                    return None
                raise
            return response["Body"].read(MAX_OBJECT_BYTES + 1)[:MAX_OBJECT_BYTES]

        return await self._run("get", call)

    async def delete_prefix(self, prefix: str) -> int:
        validate_key(prefix)
        if not prefix.endswith("/"):
            raise ValueError("prefix must end with '/'")

        def call() -> int:
            self._ensure_bucket()
            deleted = 0
            paginator = self._client.get_paginator("list_objects_v2")
            for page in paginator.paginate(Bucket=self._bucket, Prefix=prefix):
                keys = [{"Key": item["Key"]} for item in page.get("Contents", [])]
                for start in range(0, len(keys), _DELETE_BATCH):
                    batch = keys[start : start + _DELETE_BATCH]
                    result = self._client.delete_objects(
                        Bucket=self._bucket, Delete={"Objects": batch, "Quiet": True}
                    )
                    if result.get("Errors"):
                        raise ObjectStorageError("some objects could not be deleted")
                    deleted += len(batch)
            return deleted

        return await self._run("delete_prefix", call)

    async def check(self) -> bool:
        await self._run("check", self._ensure_bucket)
        return True


def _error_code(error: Exception) -> str:
    response = getattr(error, "response", None) or {}
    return str(response.get("Error", {}).get("Code", ""))


@lru_cache
def get_object_storage() -> ObjectStorage:
    settings = get_settings()
    if not settings.object_storage_enabled:
        return DisabledObjectStorage()
    return S3ObjectStorage.from_settings(settings)
