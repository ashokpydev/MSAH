# Security and performance validation

## Security validation

- Run gitleaks or secret scanning.
- Run pip-audit and container scanning.
- Run Bandit and OWASP ZAP against a disposable environment.
- Test SSRF with reserved-address fixtures.
- Test owner isolation and RLS with two users.
- Test refresh replay, deletion tombstones and consent revocation.
- Test prompt injection and unauthorized tool calls.
- Test APK inputs only with untrusted-file fixtures in quarantine.

## Performance validation

- Local call screening target: p95 <=300 ms cache, <=100 ms local, <=4 s completion.
- Standard API target: p95 <=500 ms.
- AI target: p95 <=10 s under a documented workload.
- Start at 50 concurrent simulated users and increase until saturation.
- Run 24-hour Android battery testing against baseline.

No numeric target is claimed as measured until these tests execute.
