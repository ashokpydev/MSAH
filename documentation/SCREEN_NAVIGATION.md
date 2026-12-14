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
- Home quick actions can open the message and URL preview flows. Those checks use local deterministic analysis/format validation and do not send content to a backend.
- Android shared text (`ACTION_SEND` or `ACTION_PROCESS_TEXT`) is handed to the manual-check route.
- Changing language recreates the activity so the selected resource configuration is applied.
- Theme and onboarding preferences are persisted locally.

## Availability boundaries

Secondary pages without a corresponding backend, data source, or approved permission display an empty or unavailable state. This includes account-backed features, notifications, incidents, family features, and AI responses. A route or card is not evidence that the underlying capability is implemented.

## 2026-12-07 UI implementation update

Added ShieldMark, ProtectionFeatureRow and AdaptiveActionGrid. The dashboard uses a compact status hero and expandable facts. Quick-action grids use one column below 340dp or above 1.25 font scale. Protection modules use grouped rows. Header insets avoid status-bar overlap; shape and secondary-container tokens are explicit. Local analysis results now appear before the input form and submission clears focus. Backend assessment uncertainty has localized English/Telugu copy. Runtime evidence and remaining limitations are tracked in TEST_RESULTS.md and UI_SCREENSHOT_CATALOG.md.

## 2026-12-07 navigation after SRS gap remediation

This section supersedes the route list and availability boundaries above.

| Route | Screen file | Purpose |
|---|---|---|
| `home` | `ui/screens/HomeScreens.kt` | Device score ring, quick actions (QR, message, link, UPI), protection status, recent checks (type and level only), 1930 card |
| `protection` | `HomeScreens.kt` | Status rows for calls, device, network, apps, incidents, family (not connected), notifications (not connected) |
| `scan` | `HomeScreens.kt` | Scan centre: content checks plus app, device and network reviews |
| `check` | `ui/screens/CheckScreens.kt` | Message / URL / UPI input; share-sheet text arrives here |
| `result` | `CheckScreens.kt` | Threat details: score, findings, actions, decoded content, confirmation before opening, 1930/portal for financial risk |
| `qr` | `ui/screens/QrScannerScreen.kt` | CameraX + ZXing (on-device) scanner, gallery picker, torch; navigates to `result` |
| `calls` | `ui/screens/CallProtectionScreen.kt` | Call-screening role request, switches, block/allow/report, masked history |
| `device`, `network`, `apps` | `ui/screens/PostureScreens.kt` | Posture details with links to the relevant Android settings |
| `incidents` | `ui/screens/IncidentScreens.kt` | Create incident, recovery checklist, share summary, resolve/delete |
| `assistant` | `ui/screens/AssistantScreen.kt` | Deterministic on-device assistant |
| `settings`, `notifications`, `family` | `ui/screens/SettingsScreens.kt` | Preferences, privacy, local-data deletion, account-server status; notifications/family remain not connected |
| `account` | `ui/screens/AccountScreen.kt` | Debug builds: sign in or create an account (email or mobile number), enter the verification code, view the profile, sign out, delete the account with confirmation. Release builds: "not available" |
| `otp_privacy` | `ui/screens/OtpPrivacyScreen.kt` | Protection tab → "One-time codes". Shows screen lock and lock-screen message-text status (unknown when unreadable), plus three guided steps with buttons to lock-screen settings and Settings. Never reads messages or notifications |

`SecurityScreens.kt` and the `SecurityFeature` availability catalogue were removed. Nothing is opened, paid, blocked or uninstalled without a user action and, for links and payments, a confirmation dialog.
