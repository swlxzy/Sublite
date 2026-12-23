# 5.1.2 — Smooth Playback, Pause White-Frame Fix, Accurate ASS Scaling & Per-Tab Liquid Glass
 
## Bug Fixes
- **White Video Frame on Pause (`VideoPreviewTab` & `MainActivity`):** Set an explicit black background on `VLCVideoLayout` and skipped the unnecessary offscreen `graphicsLayer` on the video container when settled on the Preview tab, preventing paused `TextureView` frames from flashing or turning white while subtitles remained visible.
- **Original Reference Line Shift on Manual Insert (`MainActivity`):** `EditCueDialog` previously looked up `originalText` by array index (`originalCues.getOrNull(editIdx)`), causing every subsequent line's reference text to shift when inserting, pasting, deleting, moving, or sorting cues. Original reference lookup now matches by stable cue `id` (`originalTextById[cues[editIdx].id]`).
- **Slightly Oversized ASS Subtitles (`AssRenderer`):** Applied the libass/VSFilter cell-height-to-em metric factor (`0.85f`) when converting ASS `Fontsize` values to Compose `sp` text sizes so rendered subtitles match VLC/mpv/Aegisub proportions instead of appearing slightly too large. Positioning, margins, and vector drawings continue to scale strictly with `PlayRes`.

## Performance Improvements
- **Stutter-Free Video Playback (`MainActivity`):** Removed aggressive `--avcodec-fast`, `--avcodec-skiploopfilter=1`, `--skip-frames`, and `--clock-jitter=0` flags from LibVLC and increased file/network caching (`1500 ms` HW / `1800 ms` SW) to eliminate frame drops and choppy playback.
- **On-Demand Liquid Glass Backdrop (`MainActivity`):** `Modifier.glassBackdrop` is now attached only when the currently active tab has Liquid Glass enabled, avoiding live full-screen video capture overhead whenever glass is disabled on the Video tab.

## New Features
- **Per-Tab Liquid Glass Controls (`SettingsTab`, `SubtitleModels`, `ProjectRepository`):** Added `glassEnabledTabs` (defaulting to all 5 tabs: Preview, Subtitles, Compare, Projects, Settings) with persisted toggle chips inside Liquid Glass settings so users can choose exactly which tabs render Liquid Glass and keep heavier effects off specific tabs.

## Technical Details
- **Version Bump:** Updated `versionCode` to `31` and `versionName` to `"5.1.2"` (`app/build.gradle.kts`).
- **Build Stack:** Unchanged from v5.1.1 (AGP `9.1.1`, Gradle `9.3.1`, `compileSdk = 37`, Compose BOM `2026.08.00`, Vitro `0.1.0`, LibVLC `3.6.0`).
- **Backdrop Fix:** Removed outer bottom padding on tabs 1–4 so content scrolls cleanly behind the floating Liquid Glass bar.
