# Mobile design system

This design system is the current Compose implementation baseline, not an approved brand system.

## Color and state

- Light and dark Material 3 color schemes are defined centrally in `SecurityTheme.kt`.
- A system-following option selects the device appearance; explicit light/dark options are persisted.
- Semantic success, warning, high-risk, critical, and muted colors are shared by status components.
- Status is communicated with text as well as color. `unknown`, unavailable, and not configured must not be styled or labelled as safe.
- No risk score or confidence value is shown without a verified assessment source.

## Typography

`SecurityTheme.kt` supplies a consistent sans-serif Material 3 scale: display 32/40 sp, headlines 28/36 and 22/28 sp, titles 20/26 and 16/22 sp, body 16/24, 14/21, and 12/18 sp, with corresponding label styles.

## Spacing and shapes

`DesignTokens.kt` defines spacing steps of 4, 8, 12, 16, 20, 24, 32, and 40 dp. Standard/action cards use 16 dp corners, featured cards 24 dp, buttons 16 dp, fields 12 dp, and pills 50 dp. Reusable cards use a surface border and theme surface colors.

## Accessibility and localization

- User-facing strings are resources in English (`values/strings.xml`) and Telugu (`values-te/strings.xml`).
- Interactive controls use Compose roles/semantics where applicable; icons that are decorative have no redundant description.
- Primary button controls use a 48 dp minimum height. Status pills retain a visible text label.
- Unknown evidence has a neutral semantic tone distinct from warning/critical states; supported feature actions share the reusable `QuickScanAction` pattern.
- Layout adapts between bottom navigation and a navigation rail at larger widths.
- Screen-reader, contrast, font scaling, and full-device acceptance still require manual verification; implementation does not claim WCAG certification.

## Reusable token and theme sources

- `mobile/android/app/src/main/java/org/example/mobile/ui/theme/DesignTokens.kt`
- `mobile/android/app/src/main/java/org/example/mobile/ui/theme/SecurityTheme.kt`

## 2026-12-07 UI implementation update

Added ShieldMark, ProtectionFeatureRow and AdaptiveActionGrid. The dashboard uses a compact status hero and expandable facts. Quick-action grids use one column below 340dp or above 1.25 font scale. Protection modules use grouped rows. Header insets avoid status-bar overlap; shape and secondary-container tokens are explicit. Local analysis results now appear before the input form and submission clears focus. Backend assessment uncertainty has localized English/Telugu copy. Runtime evidence and remaining limitations are tracked in TEST_RESULTS.md and UI_SCREENSHOT_CATALOG.md.

## 2026-12-08 visual refresh: hero, gradients and motion

- **Status hero.** `GradientHero` plus `HeroScoreRing` are the main surface on Home and on Threat details.
  - The background follows the risk level through `heroColors(level)`: LOW is green/teal, MODERATE amber, HIGH orange-red, CRITICAL deep red. UNKNOWN is brand blue, never green, so missing evidence never looks safe.
  - Every gradient stop keeps white text at 4.5:1 or better.
- **Motion.** The score arc sweeps in and the number counts up (1.1 s), with a slow breathing halo (1.8 s). Page dots animate their width. The value is always also shown as text.
- **Accent gradients.** `AccentGradients` (violet, blue, teal, amber, rose, indigo, slate) are used only for icon badges (`GradientIconBadge`), never to carry status. Status stays in labelled `StatusPill`s.
- **Hero figures.** The three `HeroStat` figures (recent checks, call protection, open incidents) come from on-device state only. No invented counts.
- **Safety tips.** `TipCarousel` is a swipeable pager with a peek of the next card. Tips are static, reviewed awareness content (OTP, UPI PIN, look-alike links, "digital arrest", APKs); nothing is fetched.
- **Onboarding.** Each slide has a gradient illustration panel and animated page dots, and the page position is exposed to screen readers.
- **Typography.** Section titles are `titleLarge` Bold, and a time-of-day greeting opens Home. System fonts are kept for Telugu coverage, and no font is downloaded.

## 2026-12-08 refresh, part 2: secondary screens, motion, result clarity, empty states

- **Page heroes.** `PageHero` (icon tile, title, body, optional stats) gives secondary screens the same gradient header as Home:
  - Check: the colour and question-style headline change with the mode.
  - Assistant: violet.
  - Call protection: green when active, slate when off, with Blocked, Allowed and Screened counts.
  - Account: indigo, shown when signed out.
  - Hero titles never repeat the top-bar title.
- **Settings.** Each group has a gradient icon badge and a heading for screen readers.
- **Result clarity.**
  - "What to do" comes first. Step 1 sits on the verdict's colour as "Do this first", and later steps are numbered.
  - Warning phrases in the checked message are highlighted with bold, underline and a tinted background, so colour is never the only signal. The phrases come from `ThreatRules.warningSpans`, which uses the same terms as the rules.
- **Motion and feedback.**
  - A single haptic fires when a verdict appears: reject for high or critical, confirm for low, none for moderate or unknown.
  - A sparkle burst plays once per launch, only when every device check is known and passing.
  - Onboarding pages slide in the direction of travel.
  - Loading states use shimmer skeletons, with the caption announced politely.
  - Decorative motion (shimmer, pulse, sparkles) is skipped when Android's "Remove animations" is on.
- **Empty states.** `IllustratedBadge` (a gradient disc with pulsing rings) is used for empty and first-run states. `InlineEmpty` handles empty lists inside cards.
- **Honesty kept.** No new numbers were invented: hero stats are counts from the phone. The celebration requires complete evidence. Unknown never gets a positive haptic or green colour.

## 2026-12-08 console style (adapted from a user-supplied HTML prototype)

The user shared an HTML prototype (`mobile_security_ui.html`, dark navy with a mint accent). Its visual ideas were re-implemented in Compose. No code was copied. Its product name, sample figures and demo-only claims were not used.

- **Palette** (`ui/theme/SecurityTheme.kt`):
  - Dark mode: background `#08111E`, surface `#101D2C`, outline `#233448`, muted text `#9CACC1`, mint primary `#52E3CB`, blue secondary `#73A7FF`.
  - Light mode: teal primary `#0F766E`, which gives 5.4:1 contrast with white text.
  - Status colours stay separate from the accent, so a teal button is never read as a "safe" verdict. Unknown is still grey.
- **Console panel** (`ConsolePanel`): a surface card with a soft wash of the verdict or accent colour, a faint grid that fades downwards, and a tinted border. It now backs the Home hero, every `PageHero` and the onboarding artwork. Text stays on normal surface colours, so the panel works in light and dark mode.
- **Icon wells:** solid gradient badges were replaced by tinted squares (`IconWell`, 14% tint). On the dark theme the tint is lifted towards white (`accentTint`).
- **Home layout:**
  - Date eyebrow and greeting.
  - Hero with a full-circle gauge in the verdict colour, "?" when the score is unknown, an "On this phone" live pill and a compact Review button.
  - Three stat tiles, compact two-column tool tiles with chevrons, and an assistant banner.
  - Protection status with "View all", then recent checks, tips and the 1930 card.
- **Top bar:** shield mark plus quick links to Incidents (with a red dot while any are open) and Account.
- **Bottom bar:** tonal mint indicator and a hairline divider.
- **Kept on purpose:** the result verdict panel (`RiskHeader`) keeps its saturated gradient so a critical result stays unmistakable.
