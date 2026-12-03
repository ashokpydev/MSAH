# Project development instructions

These instructions apply to all contributors and automated agents working in this repository.

## Product and scope

- Product, application, package, and organization names are undecided. Do not invent branding or claim the existing repository title is an approved product name. Keep generic placeholders such as `org.example.mobile` until a name and application ID are approved.
- Treat `documentation/source_documents/` as the current proposed requirements baseline. The PDFs are drafts, not proof of legal, product, or architecture approval.
- Implement foundations only until a requirement is explicitly selected for delivery. Do not add complete fraud, identity, scanning, or monitoring features as part of infrastructure work.
- Do not add real credentials, customer data, or production endpoints. Do not enable external threat feeds, model providers, telemetry, or other integrations without explicit approval and documented authorization.
- Preserve existing files. Never delete or rewrite source documents without approval. Do not push or publish changes without approval.

## Architecture and security

- Keep deployable backend services in Docker: `core-api`, `ai-service`, and `worker`. Supporting database/cache processes are Compose services. Do not document a direct-host backend run path as the normal workflow.
- Keep domain rules independent of frameworks and infrastructure. Prefer typed interfaces, dependency injection, narrow service responsibilities, and explicit error behavior.
- Security decisions must be deterministic and evidence-based. Missing, stale, or unavailable evidence is `unknown`; never infer safety or danger from absence. An LLM must not make call-screening, blocking, payment, or other privileged decisions.
- Treat user content, provider data, and retrieved documents as untrusted. Do not log submitted content, secrets, tokens, payment identifiers, or raw prompts. Minimize retention and require explicit consent before sensitive processing.
- Never scrape private messages, harvest contacts, collect banking credentials/OTPs/PINs, bypass Android controls, or perform unauthorized scanning.
- Keep service-only endpoints private and authenticated. Validate inputs and outputs, enforce request/time/resource bounds, and test owner isolation before adding user data access.
- Use migrations for schema changes. PostgreSQL is authoritative; Redis is an ephemeral cache/broker, not durable storage. Keep public knowledge indexes separate from personal data.

## Implementation and verification

- Read relevant code and requirements before editing. Make small, related changes and preserve existing behavior.
- Add focused tests for new behavior and security invariants. Run the narrowest relevant tests, lint, and type checks; report commands and actual outcomes.
- Backend services must be built and exercised through Docker Compose when Docker is available. If Docker is unavailable, state that container builds/runtime were not verified; do not imply that local tests replace them.
- Android changes must use Kotlin and Jetpack Compose and be built/tested with the configured Gradle/Android SDK. If those tools are unavailable, record the limitation.
- Keep dependency declarations and lockfiles consistent. Check compatibility against official upstream documentation and record the sources/versions checked.
- Update the requirements traceability matrix and `documentation/engineering/implementation-status.md` when scope, implementation, tests, assumptions, or validation status changes.
- Keep architecture decisions, unresolved approvals, errors, and unverified functionality explicit. Do not present proposed targets as measured results or draft policies as legal approval.
