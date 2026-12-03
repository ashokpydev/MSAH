# Mobile UI component register

Reusable Compose components are in `mobile/android/app/src/main/java/org/example/mobile/ui/components/SecurityComponents.kt`.

| Component | Purpose | Usage constraints |
|---|---|---|
| `SecurityCard` | Bordered Material surface for grouped content | Uses theme surface and outline tokens |
| `SectionHeader` | Hierarchical section title with optional supporting text | Keep headings descriptive and localized |
| `StatusPill` | Text status with semantic tone | Text remains present; never use color alone or imply `safe` for unknown evidence |
| `FeatureCard` | Selectable feature summary with status and navigation affordance | Must describe availability honestly; icon is decorative and action has a label |
| `MetricCard` | Display a sourced value with title and context | Do not use for fabricated risk scores or unverified metrics |
| `EmptyState` | Explain an empty or unavailable data surface | State why the content is absent and avoid success-shaped placeholders |

Screen composition lives in `mobile/android/app/src/main/java/org/example/mobile/ui/screens/SecurityScreens.kt`; navigation bars, rail, top bar, and route host live in `ui/SecurityApplicationContent.kt`. This register describes the current foundation, not a complete component library or accessibility certification.
