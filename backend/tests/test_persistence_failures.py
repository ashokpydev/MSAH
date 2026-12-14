import asyncio
from types import SimpleNamespace
from uuid import uuid4

import pytest
from fastapi import FastAPI
from fastapi.testclient import TestClient

from shared import postgres_repository as repository
from shared.errors import install_error_handlers
from shared.persistence_errors import PersistenceUnavailable


@pytest.mark.parametrize("environment", ["production", "staging", "test"])
@pytest.mark.parametrize("operation", ["find_user_by_id", "revoke_refresh_session"])
def test_durable_operations_fail_closed(monkeypatch, environment, operation):
    monkeypatch.setattr(
        repository, "get_settings", lambda: SimpleNamespace(environment=environment)
    )

    def unavailable():
        raise RuntimeError("secret database connection details")

    monkeypatch.setattr(repository, "get_database_engine", unavailable)
    with pytest.raises(PersistenceUnavailable, match="Durable storage is unavailable"):
        asyncio.run(getattr(repository, operation)(uuid4()))


def test_development_fallback_is_preserved(monkeypatch):
    monkeypatch.setattr(
        repository, "get_settings", lambda: SimpleNamespace(environment="development")
    )

    def unavailable():
        raise RuntimeError("database unavailable")

    monkeypatch.setattr(repository, "get_database_engine", unavailable)
    assert asyncio.run(repository.find_user_by_id(uuid4())) is None
    assert asyncio.run(repository.revoke_refresh_session(uuid4())) is False


def test_storage_error_is_generic_and_correlated():
    app = FastAPI()
    install_error_handlers(app)

    @app.get("/storage")
    async def storage():
        raise PersistenceUnavailable("secret database connection details")

    with TestClient(app) as client:
        response = client.get("/storage")
    assert response.status_code == 503
    assert response.json()["error"]["code"] == "STORAGE_UNAVAILABLE"
    assert response.headers["X-Request-ID"] == response.json()["error"]["request_id"]
    assert "secret" not in response.text
