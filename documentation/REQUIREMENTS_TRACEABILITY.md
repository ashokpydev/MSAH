# Requirements traceability

The detailed matrix remains at [documentation/engineering/requirements-traceability-matrix.md](engineering/requirements-traceability-matrix.md).

| Area | Requirement range | Actual status | Evidence |
|---|---|---|---|
| Authentication | AUTH-001..010 | Partial foundation | Core registration, challenge verification, refresh rotation, logout, profile/deletion, consent/device routes and tests |
| Calls | CALL-001..014 | Foundation/blocked | Deterministic mobile policy and reputation unknown response; Android role/provider remain blocked |
| SMS | SMS-001..010 | Partial foundation | Manual message analysis and redaction; no private/SMS access |
| URL/QR/UPI | URL/QR/FIN P0 | Partial foundation | URL, QR and UPI deterministic preview endpoints; no external reputation or payment |
| AI/agent/RAG | AI/AGT/RAG | Partial foundation | Local Ollama chat/embeddings, authenticated text/HTML source ingestion/deletion, PostgreSQL hybrid retrieval, validated citations and abstention; 44 tests and Compose smoke checks pass |
| Incident | INC-001..008 | Partial foundation | Incident create/get, in-memory owner isolation and dashboard foundation |
| Security | SEC-001..024 | Partial foundation | Correlation, generic errors, auth, redaction, SSRF rejection, request limits |
| Admin/subscription | SRS P1/P2 | Not started/deferred | Service-token moderation/audit placeholders; no billing or durable RBAC |
| Mobile UI | UI/UX | Partial foundation | Localized Compose onboarding and five-tab navigation; device/network facts, bounded manual message/URL preview, theme/language settings, reusable status/empty-state components, and explicit unavailable states. JVM tests, lint, APK build, V2025 install/cold launch, primary-tab smoke checks, and screenshot passed. Full manual-check and accessibility acceptance remain outstanding. No backend/AI connection or call/SMS monitoring. See [UI/UX design](UI_UX_DESIGN.md), [design system](DESIGN_SYSTEM.md), [navigation](SCREEN_NAVIGATION.md), [component register](UI_COMPONENT_REGISTER.md), and [device screenshot](screenshots/android-v2025-ui-test.png). |
| Database | DB design | Partial foundation | Alembic migrations through 0004 applied in Compose; RAG vector/full-text schema and retrieval verified; unrelated business stores remain in-memory |
| Family P2 | FAM-001..007 | Partial foundation | Explicit consent, invitation and revocation APIs; no hidden family surveillance |
| App/device/network P1/P2 | APP/DEV/NET | Partial foundation | Scoped metadata posture endpoints and Android permission UI; APK execution and VPN disabled |
| Billing/subscription P1 | SRS 21 | Partial mock | Free/premium/family entitlement model; real payment disabled |
| Production validation | SRS 18/24/25 | Blocked | Security/performance and Play gate documents exist; environment blocked |
