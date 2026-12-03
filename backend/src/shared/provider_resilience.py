from __future__ import annotations

import time
from collections.abc import Callable
from dataclasses import dataclass
from typing import Protocol, TypeVar

T = TypeVar("T")


class EvidenceProvider(Protocol):
    async def lookup(self, indicator: str) -> T: ...


@dataclass(slots=True)
class CircuitState:
    failures: int = 0
    open_until: float = 0
    half_open: bool = False


class CircuitBreaker:
    def __init__(self, failure_threshold: int = 3, cooldown_seconds: float = 30) -> None:
        self.failure_threshold = failure_threshold
        self.cooldown_seconds = cooldown_seconds
        self.state = CircuitState()

    async def call(self, operation: Callable[[], T]) -> T:
        now = time.monotonic()
        if self.state.open_until > now:
            raise TimeoutError("provider circuit is open")
        try:
            result = await operation()
            self.state.failures = 0
            self.state.open_until = 0
            return result
        except Exception:
            self.state.failures += 1
            if self.state.failures >= self.failure_threshold:
                self.state.open_until = now + self.cooldown_seconds
            raise
