# SubLite v5.2.0 (Redesign)

## What's New
- **iOS-Style Collapsible & Pinnable Settings**: Settings categories now start collapsed as compact cards. Tap to smoothly expand or collapse a single category, and long-press to pin/unpin it to the top.
- **French & German Support**: Added French (`Français`) and German (`Deutsch`) interface languages alongside Turkish and English.
- **Wavy Box Upgrade**: Wavy Box now waves all four edges (top, right, bottom, left) with adjustable wave height and spacing sliders.
- **Border & Tab Indicator Controls**:
  - Added inline card border opacity/brightness slider right beside border width.
  - Fixed the selected bottom tab pill corner radius to match the outer Liquid Glass capsule (`28.dp` inside `34.dp`).
  - Removed the random complementary hue shift so the active tab indicator follows the active theme harmoniously, with an adjustable brightness/opacity slider.
- **Liquid Glass & Card Styles Across All Tabs**:
  - Removed the outer bottom padding on tabs 1–4 so scrollable content always flows full-bleed behind the Liquid Glass bar.
  - Applied active card styles (`Soft Rounded`, `Full Square`, `Wavy Box`, `Liquid Glass`) consistently across Subtitles, Compare, Projects, and Settings.
  - Removed English parenthetical suffixes from Turkish Liquid Glass labels.
  - Added Copy / Import JSON buttons for custom Liquid Glass parameters next to Reset Defaults.
- **General Settings Export / Import**: Copy or import general preferences (language, CPS, AI config, theme, appearance, Liquid Glass, Wavy Box, custom toggles) as JSON — excluding default export folder URI, ASS styles, and glossary. Theme JSON exports now include all new v5.2.0 properties.
- **Timeline Vertical Scrolling Fix**: Switched background pan gesture to `detectHorizontalDragGestures` so vertical lane scrolling works cleanly.
- **Softer Selection Chips**: Lowered `FilterChip` border and fill contrast to remove harsh inverted white outlines.
- **Safe Modularization**: Extracted `EditCueDialog.kt`, `AssTagParser.kt`, `SettingsLiquidGlassSection.kt`, `SettingsCategoryCard.kt`, and `SettingsJsonHelpers.kt`.
- **CI Workflow Sync**: Configured `gradle-version: '9.3.1'` in `.github/workflows/build-apk.yml` using `gradle` instead of `./gradlew`.
 

