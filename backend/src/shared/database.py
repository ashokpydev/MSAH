from __future__ import annotations

import asyncio
from functools import lru_cache
from typing import TYPE_CHECKING

from shared.config import get_settings

if TYPE_CHECKING:
    from sqlalchemy.ext.asyncio import AsyncEngine


@lru_cache
def get_database_engine() -> AsyncEngine:
    from sqlalchemy.ext.asyncio import create_async_engine

    settings = get_settings()
    return create_async_engine(
        settings.database_url.get_secret_value(),
        pool_pre_ping=True,
        pool_size=5,
        max_overflow=5,
    )


async def check_database() -> bool:
    engine = get_database_engine()

    async def connect() -> bool:
        async with engine.connect():
            return True

    return await asyncio.wait_for(connect(), timeout=2)
