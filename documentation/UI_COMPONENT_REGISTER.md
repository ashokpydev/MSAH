# Mobile UI component register

Reusable Compose components are in `mobile/android/app/src/main/java/org/example/mobile/ui/components/SecurityComponents.kt`.

| Component | Purpose | Usage constraints |
|---|---|---|
| `SecurityCard` | Bordered Material surface for grouped content | Uses theme surface and outline tokens |
| `SectionHeader` | Hierarchical section title with optional supporting text | Keep headings descriptive and localized |
| `StatusPill` | Text status with semantic tone | Text remains present; never use color alone or imply `safe` for unknown evidence |
| `FeatureCard` | Selectable feature summary with status and navigation affordance | Must describe availability honestly; icon is decorative and action has a label |
| `QuickScanAction` | Compact action card for an available local preview or a gated capability | Keep availability visible; unknown uses a neutral tone |
| `MetricCard` | Display a sourced value with title and context | Do not use for fabricated risk scores or unverified metrics |
| `EmptyState` | Explain an empty or unavailable data surface | State why the content is absent and avoid success-shaped placeholders |

Screen composition lives in `mobile/android/app/src/main/java/org/example/mobile/ui/screens/SecurityScreens.kt`; navigation bars, rail, top bar, and route host live in `ui/SecurityApplicationContent.kt`. This register describes the current foundation, not a complete component library or accessibility certification.

## 2026-12-07 UI implementation update

Added ShieldMark, ProtectionFeatureRow and AdaptiveActionGrid. The dashboard uses a compact status hero and expandable facts. Quick-action grids use one column below 340dp or above 1.25 font scale. Protection modules use grouped rows. Header insets avoid status-bar overlap; shape and secondary-container tokens are explicit. Local analysis results now appear before the input form and submission clears focus. Backend assessment uncertainty has localized English/Telugu copy. Runtime evidence and remaining limitations are tracked in TEST_RESULTS.md and UI_SCREENSHOT_CATALOG.md.

## 2026-12-07 risk and screen components

`ui/components/RiskComponents.kt` adds the following components:
- `ScoreRing`: an animated gauge with a centre label. It never relies on colour alone.
- `RiskHeader`: score, level and meaning for an assessment.
- `InfoRow`: a finding, advice, pass or unknown row with an icon.
- `TitledCard`.
- `ActionTile`.
- `StatusRow`: a navigable row with a status pill and a merged accessibility description.
- `ErrorBanner`.

Other new helpers:
- `ui/screens/ScreenLayout.kt` provides `ScreenColumn` (scrollable, max width 720 dp), `EmergencyCard` (1930 dial and portal, user-initiated) and `NoteText`.
- `ui/text/DomainText.kt` maps every domain enum to an English/Telugu string resource.
- `ui/ExternalActions.kt` is the single place that launches the dialler, browser, settings, uninstall, share and the call-screening role request.

Screens now live in the per-feature files listed in `SCREEN_NAVIGATION.md`.

## 2026-12-07 account screen

`AccountScreen` (`ui/screens/AccountScreen.kt`) uses `SecurityCard`, `StatusPill`, `LoadingState` and `UnavailableState`, plus private helpers:
- `BusyButton`: full-width, shows a spinner while busy.
- `FailureText`: error text announced through a polite live region.
- `NoticeCard`: success notices for signed out, account deleted and account created.
- `DevelopmentServerNote`: shown in debug builds only.

Rules:
- Errors for a single field appear in that field's supporting text. Errors that don't belong to one field appear above the action button.
- Password state is not saveable, so it never enters saved instance state.
- Fields declare autofill content types (username, password, new password, SMS code).
- Account deletion needs an explicit confirmation dialog. "Cancel" is the filled button and "Delete permanently" is a red text button.

## One-time code privacy guide (2026-12-07)

- `OtpPrivacyScreen` has a status card (pill, explanation, screen lock and lock-screen message text) and three numbered step cards. Step 1 opens `android.settings.LOCK_SCREEN_SETTINGS` (falling back to notification settings, then Settings). Step 2 opens Settings, because vendor app-lock screens such as vivo app encryption are not exported. Step 3 is guidance only.
- `rememberOtpPrivacyFacts()` re-reads settings on every resume, so the status updates when the user comes back from Settings.
- The Protection centre has a "One-time codes" `StatusRow` that uses the same status pill.

## Visual refresh components (2026-12-08)

`components/HeroComponents.kt`:

| Component | Purpose |
|---|---|
| `GradientHero` | Rounded gradient panel with decorative circles |
| `HeroScoreRing` | Animated white ring for gradient backgrounds |
| `HeroStat` | Translucent figure tile; tiles in a row have equal height |
| `GradientIconBadge` | Gradient square with a white icon |
| `TipCarousel` / `SafetyTip` | Swipeable safety tips |
| `PageDots` | Animated page indicator |
| `AccentGradients`, `heroColors()` | Colour tokens |

Changes to existing components:
- `ActionTile(gradient = …)` and `StatusRow(iconGradient = …)` gained optional gradient icons. Without the parameter, the previous look is unchanged.
- `RiskHeader` (non-compact) now renders as a gradient hero.

## 2026-12-08 Offline mode components (`ui/components/OfflineComponents.kt`)

| Component | Use |
|---|---|
| `OfflineModeSwitch` | Settings row: icon, title, explanation and switch; the whole row is one accessible switch (`Role.Switch`) |
| `OfflineModeBanner` | "Offline mode is on" card on Home (links to Settings) and Account (turns Offline mode off) |

## 2026-12-08 components (part 2)

| Component | File | Use |
|---|---|---|
| `PageHero` | `HeroComponents.kt` | Gradient header for secondary screens |
| `ActionStepsCard` | `ResultComponents.kt` | "What to do" with a highlighted first step |
| `HighlightedText` | `ResultComponents.kt` | Checked text with warning phrases marked |
| `IllustratedBadge` | `MotionComponents.kt` | Empty/first-run illustration |
| `SkeletonRows`, `Modifier.shimmer()` | `MotionComponents.kt` | Loading placeholders (`LoadingState` now uses them) |
| `CelebrationBurst` | `MotionComponents.kt` | One-off all-clear sparkles (decorative, hidden from accessibility) |
| `RiskHaptics` | `MotionComponents.kt` | Verdict haptic |
| `rememberReducedMotion()` | `MotionComponents.kt` | Reads the system "Remove animations" setting |
| `InlineEmpty` | `SecurityComponents.kt` | Empty list inside a card |

`EmptyState` gained a `colors` parameter and an illustrated badge. `UnavailableState` uses a gradient badge.

## 2026-12-08 console components (`ui/components/ConsoleComponents.kt`)

| Component | Purpose |
| --- | --- |
| `ConsolePanel(accent)` | Surface hero panel with an accent wash, fading grid and tinted border. Provides `LocalHeroContent` = on-surface. |
| `GaugeRing(score, color, caption)` | Full-circle gauge. Shows "?" with no arc when the score is missing, and appears without animation when animations are off. |
| `LivePill(text, color)` | Pill with a softly pulsing dot. The dot is static when animations are off. |
| `StatTile(value, label, valueColor)` | Compact figure card. The colour repeats the words. |
| `ToolTile(title, subtitle, icon, colors)` | Two-column tool tile with a tinted icon and chevron. Replaces `ActionTile` on Home and Scan. |
| `BannerCard(title, body, icon, accent)` | Full-width invitation card, used for the assistant on Home. |
| `SectionRow(title, action)` | Heading with an optional "View all" text button. |
| `IconWell`, `accentTint`, `Eyebrow` | Tinted icon square, dark-mode tint lift, and uppercase group label. |

**Changed components:**

- `PageHero` now uses `ConsolePanel`.
- `HeroStat` follows `LocalHeroContent`.
- `StatusRow`, `EmptyState`, `UnavailableState`, `InlineEmpty`, the offline banners, the settings group headers and the tip cards now use `IconWell`.
- Neutral `StatusPill` uses a secondary-colour background.

## 2026-12-08 round 4 components

| Component | Purpose |
| --- | --- |
| `ProtectionSummaryPanel(tally)` | Console panel at the top of the Protection center: headline, split bar and three counts. |
| `ProtectionTally.of(tones)` | Pure count of status tones. Only SUCCESS counts as good; NEUTRAL and UNKNOWN are "No verdict". |
| `SegmentBar(segments, description)` | Proportional coloured bar with one screen-reader description. |

**Changed components:**

- `StatusRow`: the pill moved next to the title (it wraps under the title when space runs out), and the description gets the full width.
- `ActionStepsCard`: the step numbers are filled badges in `riskColor(level)`.
- `ManualCheckScreen`: uses Material 3 `SingleChoiceSegmentedButtonRow` instead of `FilterChip`s.

## 2026-12-08 round 5 changes

- `PostureHeader` (Device and Network detail): now uses `ConsolePanel`, `GaugeRing`, `Eyebrow` and a tonal "Check again" button. `ScoreRing` is no longer used there; it is kept for now.
- `SuggestionRow` (assistant): a full-width starter question with an `IconWell` and a chevron.
- `PreferenceChoices` (Settings): a Material 3 `SingleChoiceSegmentedButtonRow` with equal-height segments and no check icon.
