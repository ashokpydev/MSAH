from datetime import UTC, datetime

from shared.retention import is_expired


def test_retention_expiry_defaults() -> None:
    assert is_expired(datetime(2020, 1, 1, tzinfo=UTC), "investigations")
    assert not is_expired(datetime(2026, 12, 1, tzinfo=UTC), "investigations")


def test_unknown_resource_has_no_expiry_policy() -> None:
    assert not is_expired(datetime(2020, 1, 1, tzinfo=UTC), "unknown")
