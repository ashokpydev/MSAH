# Mobile screen navigation

## Main destinations

| Tab | Route | Purpose |
|---|---|---|
| Home | `home` | Local device/network snapshot and dashboard entry points |
| Protection | `protection` | Protection availability and feature details |
| Scan | `scan` | Manual message/URL preview; no camera/QR scanning is enabled |
| Assistant | `assistant` | AI availability disclosure; no fabricated chat |
| Settings | `settings` | Theme, language, privacy, permissions, and app settings |

The main shell uses Navigation Compose. Compact layouts use a bottom navigation bar; larger layouts use a navigation rail. Secondary routes are `account`, `notifications`, `incidents`, `family`, `check`, `report`, and `feature/{featureId}`. Navigation is implemented in `SecurityApplicationContent.kt` and route identifiers in `SecurityRoutes.kt`.

## Entry and navigation behavior

- First launch shows onboarding until the preference is completed.
- Main tabs navigate as top-level destinations; secondary screens expose back navigation.
- Android shared text (`ACTION_SEND` or `ACTION_PROCESS_TEXT`) is handed to the manual-check route.
- Changing language recreates the activity so the selected resource configuration is applied.
- Theme and onboarding preferences are persisted locally.

## Availability boundaries

Secondary pages without a corresponding backend, data source, or approved permission display an empty or unavailable state. This includes account-backed features, notifications, incidents, family features, and AI responses. A route or card is not evidence that the underlying capability is implemented.
