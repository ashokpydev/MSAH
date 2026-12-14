# Threat intelligence architecture

The threat provider protocol and fixture-only mock exist, but no live supplier is enabled. Reputation verdicts, signed snapshots, provenance, expiry, rate limits, sync jobs, and false-positive moderation are not production-verified.

Missing or unavailable evidence is unknown.

## 2026-12-14 Free feed import

A free-feed importer now fills `reputation_indicators`. Full details, licences and switches are in `engineering/free-service-alternatives.md`.

- Feeds: `phishing_database` (MIT), `urlhaus` and `threatfox` (abuse.ch, not-for-profit terms, account key needed), `openphish` (personal, non-commercial only), and operator CSV files. Every feed is off until listed in `THREAT_FEEDS_ENABLED`.
- Only the `feed-importer` container (profile `threat-feeds`) has internet egress.
- Each run is recorded in `threat_sources` (migration 0006) with its licence reference. Unconfirmed indicators expire.
- URL lookups match the exact URL, then the exact host. Parent domains are not matched.
- Feed data is never added to the RAG index. The abuse.ch terms forbid AI training use.
- Still not done: signed snapshots, false-positive moderation of feed entries, and any licensed Indian phone-number data.
- Verified 2026-12-14: one live Phishing.Database import (392,617 domains); a listed domain returned feed evidence.
