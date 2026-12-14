# Mobile UI/UX design

**Status:** Implemented Android Compose foundation; not a production-ready security product.
**Requirements baseline:** Draft UI/UX and SRS documents under `source_documents/`; pending approval.

## Experience goals

- Make device posture and next steps easy to understand without implying protection that is not running.
- Keep manual previews on-device and bounded. A preview is not a guarantee that a message, URL, device, or network is safe.
- Treat missing or unavailable evidence as unknown. Do not invent a security score, threat finding, AI answer, activity item, or enabled protection.
- Keep sensitive permissions and integrations off until a specific feature is approved and implemented.
- Provide light, dark, and system theme choices, English and Telugu UI resources, and Compose semantics for assistive technology.

## Information architecture

The primary navigation has five destinations:

1. **Home** — posture summary, device/network facts, and entry points to checks.
2. **Protection** — feature availability and details; unimplemented protections are labelled unavailable or not configured.
3. **Scan** — manual message/URL preview entry. Message analysis uses bounded local rules; URL input is format-checked only and has no reputation lookup.
4. **Assistant** — explains that AI is not configured in the Android client; it does not fabricate a response.
5. **Settings** — theme and language preferences, privacy/permission information, and app details.

Onboarding precedes the main shell on first launch. Secondary destinations include account, notifications, incidents, family, a manual-check report, and feature details. These surfaces show explicit empty, unavailable, or not-configured states where there is no underlying implementation or data.

Shared text from Android `ACTION_SEND` and `ACTION_PROCESS_TEXT` opens the manual-check flow. The application does not read the user's inbox, SMS database, contacts, or call history.

## Interaction and result language

- A manual message preview performs local deterministic checks and displays indicators and recommendations when applicable.
- A URL preview validates its format but does not fetch the URL or query external reputation.
- Device and network panels show available local facts, not an overall risk score.
- Recommendations can be copied explicitly by the user.
- No preview blocks calls, sends messages, launches a URL, scans a QR code, or makes payment decisions.
- AI, call/SMS protection, camera scanning, family sharing, incident history, and backend-connected activity remain unavailable until their integrations are approved and built.

## Verification state

The debug APK compiled, passed JVM unit tests and Android lint, and passed four connected Compose UI tests on V2025. The tests cover primary destination availability, local message and URL previews, and the available-device-facts action. The default app container does not construct or inject the Retrofit client, so local previews do not send content to the development loopback endpoint. Dark and light dashboard captures plus Protection, Scan, Assistant, Settings, and preview result states are catalogued in [UI_SCREENSHOT_CATALOG.md](UI_SCREENSHOT_CATALOG.md). This is verified foundation behavior, not full accessibility, backend integration, or production acceptance.

## 2026-12-07 UI implementation update

Added ShieldMark, ProtectionFeatureRow and AdaptiveActionGrid. The dashboard uses a compact status hero and expandable facts. Quick-action grids use one column below 340dp or above 1.25 font scale. Protection modules use grouped rows. Header insets avoid status-bar overlap; shape and secondary-container tokens are explicit. Local analysis results now appear before the input form and submission clears focus. Backend assessment uncertainty has localized English/Telugu copy. Runtime evidence and remaining limitations are tracked in TEST_RESULTS.md and UI_SCREENSHOT_CATALOG.md.
