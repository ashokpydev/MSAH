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

`DesignTokens.kt` defines spacing steps of 4, 8, 12, 16, 20, 24, and 32 dp; cards use 20 dp corners, buttons and fields 14 dp, and pills use a fully rounded shape. Reusable cards use a surface border and theme surface colors.

## Accessibility and localization

- User-facing strings are resources in English (`values/strings.xml`) and Telugu (`values-te/strings.xml`).
- Interactive controls use Compose roles/semantics where applicable; icons that are decorative have no redundant description.
- Primary button controls use a 48 dp minimum height. Status pills retain a visible text label.
- Layout adapts between bottom navigation and a navigation rail at larger widths.
- Screen-reader, contrast, font scaling, and full-device acceptance still require manual verification; implementation does not claim WCAG certification.

## Reusable token and theme sources

- `mobile/android/app/src/main/java/org/example/mobile/ui/theme/DesignTokens.kt`
- `mobile/android/app/src/main/java/org/example/mobile/ui/theme/SecurityTheme.kt`
