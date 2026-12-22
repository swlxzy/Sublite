# 5.1.1 — Liquid Glass Control Fix, 3×3 ASS Alignment & Hybrid Canvas Timeline 

## Bug Fixes
- **Liquid Glass Bottom Bar Overlap (`VideoPreviewTab` & `MainActivity`):** Fixed a critical layout collision where the video transport controls (seek slider, play/pause, `-5s`/`+5s`, audio/subtitle track & sync button, external player, and video picker) sat directly behind the floating Vitro Liquid Glass navigation bar, blocking taps and preventing users from switching tabs or opening Settings. When Liquid Glass is active, the control panel surface now extends smoothly under the floating capsule while keeping all controls cleanly elevated above it (`navigationBarsPadding() + 86.dp`). Non-Liquid Glass themes remain unchanged.

## New Features
- **3×3 ASS Alignment Picker (`\an1`–`\an9`) in Cue Editor (`SubtitleEditorTab`):** Added a collapsible numpad-style 3×3 alignment grid directly below the subtitle text field inside `EditCueDialog` (`↖ 7`, `↑ 8`, `↗ 9` / `← 4`, `• 5`, `→ 6` / `↙ 1`, `↓ 2`, `↘ 3`). Tapping any cell inserts `{\anX}` at the start of the line, merges into an existing leading override block, or replaces the current `\an` tag using safe literal replacement (`Regex.escapeReplacement`). Tapping the currently active alignment removes it.
- **Quick ASS Override Tag Chips (`SubtitleEditorTab`):** Added a horizontally scrollable row of one-tap override chips in `EditCueDialog` (`Bold \b1`, `Italic \i1`, `Line Break \N`, `Fade \fad(300,300)`, `Pos \pos(960,540)`, `Size \fs48`, `Color \c&HFFFFFF&`, `Blur \blur2`, and `Reset \r`), localized for both Turkish and English interfaces.

## Performance Improvements
- **Binary Search Viewport Culling (`SubtitleTimeline`):** Replaced the linear `O(N)` cue scan with a pre-sorted index and `prefixMaxEnds` array using binary search (`O(log N)`), keeping overlapping and long-duration cues fully accurate even on large ASS subtitle files.
- **Dual-Mode Hybrid Canvas Timeline (`SubtitleTimeline`):**
  - **Overview Mode (`>60` visible cues or `<10 dp/s`):** Renders all visible subtitle bars inside a single Compose `Canvas` using `drawRoundRect` (fill + conditional stroke, active/modified color states, square/rounded corner matching) instead of instantiating individual composable boxes, keeping zoom and pan smooth on dense files.
  - **Interactive Edit Mode (zoomed in):** Preserves per-cue interactive `Box` elements with short-tap seek and long-press haptic drag-to-shift timing.

## Technical Details
- **Version Bump:** Updated `versionCode` to `30` and `versionName` to `"5.1.1"` (`app/build.gradle.kts`).
- **Build Stack:** Unchanged from v5.1.0 (AGP `9.1.1`, Gradle `9.3.1`, `compileSdk = 37`, Compose BOM `2026.08.00`, Vitro `0.1.0`, LibVLC `3.6.0`).
