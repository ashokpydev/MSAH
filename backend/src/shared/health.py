import asyncio
import logging
from collections.abc import Awaitable, Callable

logger = logging.getLogger(__name__)
DependencyCheck = Callable[[], Awaitable[bool]]


async def check_dependencies(
    checks: dict[str, DependencyCheck],
) -> tuple[bool, dict[str, bool]]:
    names = list(checks)
    results = await asyncio.gather(
        *(checks[name]() for name in names),
        return_exceptions=True,
    )
    states: dict[str, bool] = {}
    for name, result in zip(names, results, strict=True):
        is_healthy = result is True
        states[name] = is_healthy
        if not is_healthy:
            error_type = type(result).__name__ if isinstance(result, Exception) else "unhealthy"
            logger.warning(
                "dependency_unavailable",
                extra={
                    "event": "dependency_unavailable",
                    "dependency": name,
                    "error_type": error_type,
                },
            )
    return all(states.values()), states
