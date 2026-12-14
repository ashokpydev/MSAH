"""Free threat-feed import: the open-source stand-in for a licensed reputation supplier.

Every feed is off until its id is listed in ``THREAT_FEEDS_ENABLED``. Only the
``feed-importer`` Compose service (profile ``threat-feeds``) has internet egress; the API
and worker containers stay on the internal network.

Licence notes (checked 2026-12-14, see THREAT_INTELLIGENCE_ARCHITECTURE.md):

- ``phishing_database``: MIT. Commercial use permitted.
- ``urlhaus`` / ``threatfox`` (abuse.ch): free for not-for-profit use; commercial use may
  need a paid Spamhaus subscription. The data must not be used to train AI models.
- ``openphish``: Community feed is for personal, non-commercial use only. Not usable in a
  commercial product without a paid licence.
- ``local``: operator-supplied CSV files in ``THREAT_FEED_LOCAL_DIR``.

Feed data is reputation evidence only. It is never added to the RAG knowledge index.
Absence from every feed is ``unknown``, never "safe".

Confidence values below are per-source trust weights chosen for development. They are
not calibrated probabilities.
"""

from __future__ import annotations

import csv
import io
import json
import logging
import re
from collections.abc import Iterable, Iterator
from dataclasses import dataclass
from datetime import UTC, datetime, timedelta
from pathlib import Path
from urllib.parse import urlsplit, urlunsplit

import httpx

logger = logging.getLogger(__name__)

MAX_FEED_BYTES = 64 * 1024 * 1024
MAX_INDICATORS_PER_FEED = 1_000_000
MAX_LOCAL_FILE_BYTES = 16 * 1024 * 1024
MAX_KEY_LENGTH = 512
DOWNLOAD_TIMEOUT = httpx.Timeout(connect=10.0, read=60.0, write=10.0, pool=10.0)
USER_AGENT = "threat-feed-importer/0.1"

_DOMAIN = re.compile(r"^(?=.{1,253}$)(?!-)[a-z0-9-]{1,63}(?<!-)(\.(?!-)[a-z0-9-]{1,63}(?<!-))+$")
_KINDS = {"domain", "url", "phone", "payment_identifier"}
_CLASSIFICATIONS = {"phishing", "malware", "scam", "spam", "fraud", "malicious"}


@dataclass(frozen=True, slots=True)
class Indicator:
    kind: str
    key: str
    classification: str
    confidence: float


@dataclass(frozen=True, slots=True)
class FeedDefinition:
    id: str
    name: str
    license_ref: str
    trust_tier: str
    commercial_use: str
    url: str | None = None
    # Tried in order when the primary URL fails (same publisher, same file).
    mirrors: tuple[str, ...] = ()


FEEDS: dict[str, FeedDefinition] = {
    "phishing_database": FeedDefinition(
        id="phishing_database",
        name="Phishing.Database active domains",
        license_ref="MIT; https://github.com/Phishing-Database/Phishing.Database",
        trust_tier="community",
        commercial_use="permitted",
        url=(
            "https://raw.githubusercontent.com/Phishing-Database/Phishing.Database/"
            "master/phishing-domains-ACTIVE.txt"
        ),
        mirrors=("https://phish.co.za/latest/phishing-domains-ACTIVE.txt",),
    ),
    "openphish": FeedDefinition(
        id="openphish",
        name="OpenPhish Community feed",
        license_ref="OpenPhish Terms of Use (personal, non-commercial); https://openphish.com/terms.html",
        trust_tier="community",
        commercial_use="not_permitted",
        url="https://raw.githubusercontent.com/openphish/public_feed/refs/heads/main/feed.txt",
    ),
    "urlhaus": FeedDefinition(
        id="urlhaus",
        name="URLhaus recent malware URLs",
        license_ref="abuse.ch Terms of Use (not-for-profit); https://abuse.ch/terms-of-use/",
        trust_tier="curated",
        commercial_use="paid_subscription_may_be_required",
        url="https://urlhaus-api.abuse.ch/v2/files/exports/{auth_key}/recent.csv",
    ),
    "threatfox": FeedDefinition(
        id="threatfox",
        name="ThreatFox IOCs (last 24 hours)",
        license_ref="abuse.ch Terms of Use (not-for-profit); https://abuse.ch/terms-of-use/",
        trust_tier="curated",
        commercial_use="paid_subscription_may_be_required",
        url="https://threatfox-api.abuse.ch/api/v1/",
    ),
}

LOCAL_FEED_ID = "local"


# --- Canonical keys ---------------------------------------------------------------------


def canonical_domain(value: str) -> str | None:
    host = value.strip().lower().rstrip(".")
    if not host or "/" in host or ":" in host or "@" in host:
        return None
    try:
        host = host.encode("idna").decode("ascii")
    except UnicodeError:
        return None
    host = host.removeprefix("www.")
    return host if _DOMAIN.fullmatch(host) else None


def canonical_url(value: str) -> str | None:
    """Lower-case scheme and host, drop the fragment and default ports; keep path and query."""
    raw = value.strip()
    if not raw or len(raw) > 2048 or any(character.isspace() for character in raw):
        return None
    try:
        parts = urlsplit(raw)
        port = parts.port
    except ValueError:
        return None
    if parts.scheme.lower() not in {"http", "https"} or not parts.hostname:
        return None
    host = canonical_domain(parts.hostname)
    if host is None:
        return None
    scheme = parts.scheme.lower()
    default = {"http": 80, "https": 443}[scheme]
    netloc = host if port in (None, default) else f"{host}:{port}"
    key = urlunsplit((scheme, netloc, parts.path or "/", parts.query, ""))
    return key if len(key) <= MAX_KEY_LENGTH else None


def canonical_phone(value: str) -> str | None:
    digits = "".join(character for character in value if character.isdigit())
    return digits[-10:] if len(digits) >= 7 else None


def canonical_key(kind: str, value: str) -> str | None:
    if kind == "domain":
        return canonical_domain(value)
    if kind == "url":
        return canonical_url(value)
    if kind == "phone":
        return canonical_phone(value)
    if kind == "payment_identifier":
        key = value.strip().lower()
        return key if re.fullmatch(r"[a-z0-9._-]{2,256}@[a-z][a-z0-9.-]{1,63}", key) else None
    return None


# --- Parsers (pure; no I/O) ---------------------------------------------------------------


def _lines(text: str) -> Iterator[str]:
    for line in text.splitlines():
        stripped = line.strip()
        if stripped and not stripped.startswith(("#", "!", ";")):
            yield stripped


def parse_domain_list(text: str, classification: str, confidence: float) -> Iterator[Indicator]:
    for line in _lines(text):
        key = canonical_domain(line.split()[0])
        if key:
            yield Indicator("domain", key, classification, confidence)


def parse_url_list(text: str, classification: str, confidence: float) -> Iterator[Indicator]:
    for line in _lines(text):
        key = canonical_url(line)
        if key:
            yield Indicator("url", key, classification, confidence)


def parse_urlhaus_csv(text: str) -> Iterator[Indicator]:
    """URLhaus CSV export. Comment lines start with ``#``; the header may be commented.

    The column layout is only visible after login, so the URL column is found by header
    name when present and otherwise by the historical position (third column).
    Offline entries are skipped.
    """
    header: list[str] | None = None
    data_lines: list[str] = []
    for line in text.splitlines():
        if line.startswith("#"):
            candidate = line.lstrip("#").strip()
            if candidate.lower().startswith(("id,", '"id"')):
                header = next(csv.reader([candidate]))
            continue
        if line.strip():
            data_lines.append(line)
    url_index, status_index = 2, 3
    if header:
        lowered = [column.strip().strip('"').lower() for column in header]
        url_index = lowered.index("url") if "url" in lowered else url_index
        status_index = lowered.index("url_status") if "url_status" in lowered else -1
    for row in csv.reader(data_lines):
        if len(row) <= url_index:
            continue
        if 0 <= status_index < len(row) and row[status_index].strip().lower() == "offline":
            continue
        key = canonical_url(row[url_index])
        if key:
            yield Indicator("url", key, "malware", 0.8)


def parse_threatfox_json(text: str) -> Iterator[Indicator]:
    payload = json.loads(text)
    if not isinstance(payload, dict) or payload.get("query_status") != "ok":
        return
    for item in payload.get("data") or []:
        if not isinstance(item, dict):
            continue
        ioc_type = str(item.get("ioc_type", "")).lower()
        try:
            raw_confidence = float(item.get("confidence_level", 50))
        except (TypeError, ValueError):
            raw_confidence = 50.0
        confidence = round(min(max(raw_confidence / 100.0, 0.0), 1.0) * 0.8, 3)
        if ioc_type == "domain":
            key = canonical_domain(str(item.get("ioc", "")))
            kind = "domain"
        elif ioc_type == "url":
            key = canonical_url(str(item.get("ioc", "")))
            kind = "url"
        else:
            # ip:port and hashes are not used by any lookup yet.
            continue
        if key:
            yield Indicator(kind, key, "malware", confidence)


def parse_local_csv(text: str) -> Iterator[Indicator]:
    """Operator CSV with header ``kind,value,classification,confidence``."""
    reader = csv.DictReader(io.StringIO(text))
    for row in reader:
        kind = (row.get("kind") or "").strip().lower()
        classification = (row.get("classification") or "").strip().lower()
        if kind not in _KINDS or classification not in _CLASSIFICATIONS:
            continue
        try:
            confidence = float(row.get("confidence") or "")
        except ValueError:
            continue
        if not 0.0 <= confidence <= 1.0:
            continue
        key = canonical_key(kind, row.get("value") or "")
        if key:
            yield Indicator(kind, key, classification, round(confidence, 3))


def bounded_unique(indicators: Iterable[Indicator]) -> list[Indicator]:
    """Deduplicate by (kind, key), keeping the highest confidence; cap the count."""
    best: dict[tuple[str, str], Indicator] = {}
    for indicator in indicators:
        slot = (indicator.kind, indicator.key)
        current = best.get(slot)
        if current is None or indicator.confidence > current.confidence:
            best[slot] = indicator
        if len(best) >= MAX_INDICATORS_PER_FEED:
            break
    return list(best.values())


# --- Download -------------------------------------------------------------------------------


class FeedError(Exception):
    pass


async def _bounded_text(response: httpx.Response) -> str:
    response.raise_for_status()
    chunks: list[bytes] = []
    size = 0
    async for chunk in response.aiter_bytes():
        size += len(chunk)
        if size > MAX_FEED_BYTES:
            raise FeedError("feed exceeds size limit")
        chunks.append(chunk)
    return b"".join(chunks).decode("utf-8", errors="replace")


async def _get_text(client: httpx.AsyncClient, urls: list[str]) -> str:
    last_error: Exception | None = None
    for url in urls:
        try:
            async with client.stream("GET", url) as response:
                return await _bounded_text(response)
        except (httpx.HTTPError, FeedError) as error:
            last_error = error
    raise FeedError("all feed URLs failed") from last_error


async def fetch_feed(
    feed_id: str, client: httpx.AsyncClient, auth_key: str | None
) -> list[Indicator]:
    feed = FEEDS[feed_id]
    if feed_id == "threatfox":
        if not auth_key:
            raise FeedError("auth key missing")
        async with client.stream(
            "POST",
            feed.url or "",
            json={"query": "get_iocs", "days": 1},
            headers={"Auth-Key": auth_key},
        ) as response:
            return bounded_unique(parse_threatfox_json(await _bounded_text(response)))
    if feed_id == "urlhaus":
        if not auth_key:
            raise FeedError("auth key missing")
        url = (feed.url or "").format(auth_key=auth_key)
        return bounded_unique(parse_urlhaus_csv(await _get_text(client, [url])))
    text = await _get_text(client, [feed.url or "", *feed.mirrors])
    if feed_id == "phishing_database":
        return bounded_unique(parse_domain_list(text, "phishing", 0.6))
    return bounded_unique(parse_url_list(text, "phishing", 0.7))


def read_local_feeds(directory: str) -> dict[str, list[Indicator]]:
    """One source per CSV file: ``local:<file name>``."""
    root = Path(directory)
    if not root.is_dir():
        return {}
    sources: dict[str, list[Indicator]] = {}
    for path in sorted(root.glob("*.csv"))[:50]:
        if not path.is_file() or path.stat().st_size > MAX_LOCAL_FILE_BYTES:
            continue
        source_id = f"{LOCAL_FEED_ID}:{path.name[:100]}"
        sources[source_id] = bounded_unique(
            parse_local_csv(path.read_text(encoding="utf-8", errors="replace"))
        )
    return sources


# --- Persistence ------------------------------------------------------------------------------


def expiry_for(now: datetime, interval_minutes: int) -> datetime:
    """Indicators expire unless a later import confirms them (at least one day)."""
    return now + max(timedelta(minutes=3 * interval_minutes), timedelta(days=1))


async def store_indicators(
    source_id: str,
    definition: FeedDefinition | None,
    indicators: list[Indicator],
    interval_minutes: int,
    status: str = "ok",
) -> int:
    from sqlalchemy import text

    from shared.database import get_database_engine

    now = datetime.now(UTC)
    expires_at = expiry_for(now, interval_minutes)
    engine = get_database_engine()
    async with engine.begin() as connection:
        await connection.execute(
            text(
                """
                INSERT INTO threat_sources
                    (id, name, license_ref, trust_tier, enabled, last_sync_at, last_status,
                     last_indicator_count)
                VALUES (:id, :name, :license_ref, :trust_tier, true, :now, :status, :count)
                ON CONFLICT (id) DO UPDATE SET
                    last_sync_at = EXCLUDED.last_sync_at,
                    last_status = EXCLUDED.last_status,
                    last_indicator_count = EXCLUDED.last_indicator_count,
                    enabled = true
                """
            ),
            {
                "id": source_id,
                "name": definition.name if definition else source_id,
                "license_ref": definition.license_ref if definition else "operator supplied",
                "trust_tier": definition.trust_tier if definition else "operator",
                "now": now,
                "status": status,
                "count": len(indicators),
            },
        )
        statement = text(
            """
            INSERT INTO reputation_indicators
                (id, kind, canonical_key, classification, confidence, source_id,
                 verified_at, expires_at)
            VALUES (gen_random_uuid(), :kind, :key, :classification, :confidence, :source,
                    :now, :expires_at)
            ON CONFLICT (source_id, kind, canonical_key) DO UPDATE SET
                classification = EXCLUDED.classification,
                confidence = EXCLUDED.confidence,
                verified_at = EXCLUDED.verified_at,
                expires_at = EXCLUDED.expires_at
            """
        )
        for start in range(0, len(indicators), 5000):
            batch = indicators[start : start + 5000]
            await connection.execute(
                statement,
                [
                    {
                        "kind": item.kind,
                        "key": item.key,
                        "classification": item.classification,
                        "confidence": item.confidence,
                        "source": source_id,
                        "now": now,
                        "expires_at": expires_at,
                    }
                    for item in batch
                ],
            )
        # Entries the source no longer lists are retired now rather than at expiry.
        await connection.execute(
            text(
                """
                DELETE FROM reputation_indicators
                WHERE source_id = :source AND verified_at < :now
                """
            ),
            {"source": source_id, "now": now},
        )
    return len(indicators)


async def record_failure(source_id: str, definition: FeedDefinition | None, status: str) -> None:
    from sqlalchemy import text

    from shared.database import get_database_engine

    engine = get_database_engine()
    async with engine.begin() as connection:
        await connection.execute(
            text(
                """
                INSERT INTO threat_sources
                    (id, name, license_ref, trust_tier, enabled, last_sync_at, last_status)
                VALUES (:id, :name, :license_ref, :trust_tier, true, :now, :status)
                ON CONFLICT (id) DO UPDATE SET
                    last_sync_at = EXCLUDED.last_sync_at, last_status = EXCLUDED.last_status
                """
            ),
            {
                "id": source_id,
                "name": definition.name if definition else source_id,
                "license_ref": definition.license_ref if definition else "operator supplied",
                "trust_tier": definition.trust_tier if definition else "operator",
                "now": datetime.now(UTC),
                "status": status,
            },
        )
