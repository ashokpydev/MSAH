from functools import lru_cache

from redis.asyncio import Redis

from shared.config import get_settings


@lru_cache
def get_redis_client() -> Redis:
    return Redis.from_url(
        get_settings().redis_url.get_secret_value(),
        socket_connect_timeout=1,
        socket_timeout=1,
        health_check_interval=30,
    )


async def check_redis() -> bool:
    return bool(await get_redis_client().ping())
