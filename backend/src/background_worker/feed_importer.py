"""Threat feed importer: ``python -m background_worker.feed_importer [--once]``.

Runs in its own container (Compose profile ``threat-feeds``), the only backend container
with internet egress. It downloads only the feeds listed in ``THREAT_FEEDS_ENABLED`` and
loads operator CSV files from ``THREAT_FEED_LOCAL_DIR``.
"""

from __future__ import annotations

import argparse
import asyncio
import logging

import httpx

from shared.config import get_settings
from shared.database import get_database_engine
from shared.logging_config import configure_logging
from shared.metrics import FEED_IMPORTS
from shared.threat_feeds import (
    DOWNLOAD_TIMEOUT,
    FEEDS,
    USER_AGENT,
    FeedError,
    fetch_feed,
    read_local_feeds,
    record_failure,
    store_indicators,
)

logger = logging.getLogger("feed_importer")


async def import_once() -> dict[str, str]:
    settings = get_settings()
    outcomes: dict[str, str] = {}
    unknown = settings.enabled_threat_feeds - set(FEEDS)
    for feed_id in sorted(unknown):
        logger.warning(
            "ignoring unknown feed id", extra={"event": "feed_unknown", "source": feed_id}
        )
    auth_key = settings.abuse_ch_auth_key.get_secret_value() if settings.abuse_ch_auth_key else None
    async with httpx.AsyncClient(
        timeout=DOWNLOAD_TIMEOUT,
        follow_redirects=True,
        max_redirects=3,
        headers={"User-Agent": USER_AGENT},
    ) as client:
        for feed_id in sorted(settings.enabled_threat_feeds & set(FEEDS)):
            definition = FEEDS[feed_id]
            try:
                indicators = await fetch_feed(feed_id, client, auth_key)
                count = await store_indicators(
                    feed_id, definition, indicators, settings.threat_feed_interval_minutes
                )
                outcomes[feed_id] = f"ok:{count}"
                FEED_IMPORTS.labels(feed_id, "ok").inc()
            except (FeedError, httpx.HTTPError, ValueError) as error:
                # The URL can contain the auth key, so only the error type is logged.
                outcomes[feed_id] = f"failed:{type(error).__name__}"
                FEED_IMPORTS.labels(feed_id, "failed").inc()
                await record_failure(feed_id, definition, "failed")
    for source_id, indicators in read_local_feeds(settings.threat_feed_local_dir).items():
        count = await store_indicators(
            source_id, None, indicators, settings.threat_feed_interval_minutes
        )
        outcomes[source_id] = f"ok:{count}"
        FEED_IMPORTS.labels("local", "ok").inc()
    for source, outcome in outcomes.items():
        logger.info(
            "feed import", extra={"event": "feed_import", "source": source, "outcome": outcome}
        )
    return outcomes


async def run(once: bool) -> None:
    interval = max(get_settings().threat_feed_interval_minutes, 15) * 60
    while True:
        try:
            await import_once()
        except Exception:
            logger.exception("feed import run failed", extra={"event": "feed_import_failed"})
        finally:
            await get_database_engine().dispose()
        if once:
            return
        await asyncio.sleep(interval)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--once", action="store_true", help="import once and exit")
    arguments = parser.parse_args()
    configure_logging(get_settings().log_level)
    asyncio.run(run(arguments.once))


if __name__ == "__main__":
    main()
