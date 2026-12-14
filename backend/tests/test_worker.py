from background_worker.celery_app import celery_app
from background_worker.tasks import healthcheck, process_investigation

OWNER = "00000000-0000-0000-0000-0000000000aa"
INVESTIGATION = "00000000-0000-0000-0000-000000000001"


def test_worker_uses_json_and_bounded_task_limits() -> None:
    assert celery_app.conf.accept_content == ["json"]
    assert celery_app.conf.task_serializer == "json"
    assert celery_app.conf.task_soft_time_limit == 20
    assert celery_app.conf.task_time_limit == 30


def test_worker_diagnostic_task_has_no_business_side_effects() -> None:
    assert healthcheck.run() == {"status": "worker_ready", "scope": "diagnostic_only"}


def test_worker_investigation_abstains_without_evidence() -> None:
    result = process_investigation.run(
        INVESTIGATION, OWNER, "message", "See you at lunch", "en-IN", persist=False
    )
    assert result["status"] == "completed"
    assert result["risk_level"] == "unknown"
    assert result["risk_score"] is None


def test_worker_investigation_runs_deterministic_rules() -> None:
    result = process_investigation.run(
        INVESTIGATION,
        OWNER,
        "phishing",
        "URGENT your bank KYC expires, verify OTP at http://sbi-kyc-update.xyz/login",
        "en-IN",
        persist=False,
    )
    assert result["status"] == "completed"
    assert result["risk_level"] in {"high", "critical"}
    assert result["evidence"]
    assert result["explanation_source"] == "deterministic_rules"


def test_worker_rejects_oversized_investigation_payload() -> None:
    try:
        process_investigation.run(INVESTIGATION, OWNER, "message", "x" * 8193, persist=False)
    except ValueError:
        pass
    else:
        raise AssertionError("oversized payload was accepted")
