"""Free threat-feed parsing, canonical keys, and URL reputation lookup."""

import json

import pytest
from fastapi.testclient import TestClient

import core_api.main as core
from shared import threat_feeds as feeds
from shared.config import get_settings
from shared.store import MemoryStore


@pytest.mark.parametrize(
    ("raw", "expected"),
    [
        ("WWW.Example.COM", "example.com"),
        ("example.com.", "example.com"),
        ("bücher.example", "xn--bcher-kva.example"),
        ("not a domain", None),
        ("http://example.com", None),
        ("-bad.example", None),
        ("localhost", None),
    ],
)
def test_canonical_domain(raw, expected) -> None:
    assert feeds.canonical_domain(raw) == expected


@pytest.mark.parametrize(
    ("raw", "expected"),
    [
        ("HTTPS://Login.Example.com:443/a?b=1#frag", "https://login.example.com/a?b=1"),
        ("http://example.com", "http://example.com/"),
        ("http://example.com:8080/x", "http://example.com:8080/x"),
        ("ftp://example.com/x", None),
        ("javascript:alert(1)", None),
        ("http://exa mple.com/", None),
        ("http://[::1", None),
    ],
)
def test_canonical_url(raw, expected) -> None:
    assert feeds.canonical_url(raw) == expected


def test_domain_list_skips_comments_and_invalid_lines() -> None:
    text = "# header\nphish.example\n\n!comment\nnot valid\nPHISH.example\n"
    result = feeds.bounded_unique(feeds.parse_domain_list(text, "phishing", 0.6))
    assert result == [feeds.Indicator("domain", "phish.example", "phishing", 0.6)]


def test_urlhaus_csv_uses_header_and_skips_offline() -> None:
    text = (
        "# URLhaus export\n"
        "# id,dateadded,url,url_status,last_online,threat,tags,urlhaus_link,reporter\n"
        '"1","2026-12-01","http://bad.example/a.apk","online","","malware_download","","",""\n'
        '"2","2026-12-01","http://old.example/b","offline","","malware_download","","",""\n'
    )
    result = list(feeds.parse_urlhaus_csv(text))
    assert [item.key for item in result] == ["http://bad.example/a.apk"]
    assert result[0].classification == "malware"


def test_threatfox_json_maps_domains_and_urls_only() -> None:
    payload = {
        "query_status": "ok",
        "data": [
            {"ioc": "c2.example", "ioc_type": "domain", "confidence_level": 100},
            {"ioc": "http://drop.example/x", "ioc_type": "url", "confidence_level": 50},
            {"ioc": "203.0.113.5:443", "ioc_type": "ip:port", "confidence_level": 100},
        ],
    }
    result = {
        (i.kind, i.key): i.confidence for i in feeds.parse_threatfox_json(json.dumps(payload))
    }
    assert result == {("domain", "c2.example"): 0.8, ("url", "http://drop.example/x"): 0.4}


def test_threatfox_error_status_yields_nothing() -> None:
    assert list(feeds.parse_threatfox_json('{"query_status": "no_result"}')) == []


def test_local_csv_validates_every_column() -> None:
    text = (
        "kind,value,classification,confidence\n"
        "domain,scam.example,phishing,0.9\n"
        "phone,+91 90000 00001,scam,0.7\n"
        "domain,ok.example,benign,0.9\n"
        "domain,ok2.example,phishing,1.5\n"
        "ip,203.0.113.1,malware,0.5\n"
    )
    result = list(feeds.parse_local_csv(text))
    assert [(i.kind, i.key) for i in result] == [
        ("domain", "scam.example"),
        ("phone", "9000000001"),
    ]


def test_local_feed_directory(tmp_path) -> None:
    (tmp_path / "mine.csv").write_text(
        "kind,value,classification,confidence\nurl,https://x.example/login,phishing,0.8\n",
        encoding="utf-8",
    )
    (tmp_path / "ignored.txt").write_text("phish.example\n", encoding="utf-8")
    sources = feeds.read_local_feeds(str(tmp_path))
    assert list(sources) == ["local:mine.csv"]
    assert sources["local:mine.csv"][0].key == "https://x.example/login"


def test_missing_local_directory_is_empty() -> None:
    assert feeds.read_local_feeds("/does/not/exist") == {}


def test_bounded_unique_keeps_highest_confidence() -> None:
    items = [
        feeds.Indicator("domain", "a.example", "phishing", 0.3),
        feeds.Indicator("domain", "a.example", "phishing", 0.9),
    ]
    assert feeds.bounded_unique(items)[0].confidence == 0.9


def test_abuse_ch_feeds_need_a_key(monkeypatch) -> None:
    monkeypatch.setenv("THREAT_FEEDS_ENABLED", "urlhaus")
    get_settings.cache_clear()
    try:
        with pytest.raises(ValueError):
            get_settings()
    finally:
        monkeypatch.delenv("THREAT_FEEDS_ENABLED")
        get_settings.cache_clear()


def test_feeds_record_licence_and_commercial_terms() -> None:
    assert feeds.FEEDS["phishing_database"].commercial_use == "permitted"
    assert feeds.FEEDS["openphish"].commercial_use == "not_permitted"
    for definition in feeds.FEEDS.values():
        assert definition.license_ref


@pytest.fixture
def client(monkeypatch):
    monkeypatch.setattr(core, "store", MemoryStore())
    with TestClient(core.create_app()) as test_client:
        yield test_client


def test_exact_url_indicator_raises_url_risk(client, monkeypatch) -> None:
    calls = []

    async def fake_find(kind, key):
        calls.append((kind, key))
        if kind == "url" and key == "https://pages.example/login/verify":
            return {"classification": "phishing", "confidence": 0.7, "source_id": "openphish"}
        return None

    monkeypatch.setattr(core.repository, "find_reputation", fake_find)
    listed = client.post(
        "/api/v1/urls/analyse", json={"url": "https://pages.example/login/verify#x"}
    ).json()
    assert any(item["source_id"] == "openphish" for item in listed["evidence"])

    # A different page on the same host is not marked by the URL indicator.
    other = client.post("/api/v1/urls/analyse", json={"url": "https://pages.example/about"}).json()
    assert not any(item["source_id"] == "openphish" for item in other["evidence"])
    assert ("domain", "pages.example") in calls


def test_mirror_is_used_when_primary_fails() -> None:
    import asyncio

    import httpx

    def handler(request: httpx.Request) -> httpx.Response:
        if request.url.host == "raw.githubusercontent.com":
            return httpx.Response(503)
        return httpx.Response(200, text="# list\nmirror-phish.example\n")

    async def run():
        async with httpx.AsyncClient(transport=httpx.MockTransport(handler)) as client:
            return await feeds.fetch_feed("phishing_database", client, None)

    assert [i.key for i in asyncio.run(run())] == ["mirror-phish.example"]


def test_all_urls_failing_raises_feed_error() -> None:
    import asyncio

    import httpx

    async def run():
        transport = httpx.MockTransport(lambda request: httpx.Response(500))
        async with httpx.AsyncClient(transport=transport) as client:
            return await feeds.fetch_feed("openphish", client, None)

    with pytest.raises(feeds.FeedError):
        asyncio.run(run())
