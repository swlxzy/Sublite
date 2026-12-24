# SubLite v6.0.1 (Redesign)

## Bug Fixes & Improvements
- **Ambient Background Fix**: Fixed Ambient mode drawing over the previously selected Solid background color; it now uses a clean dark/light base.
- **ASS Top Alignment in Live Editor**: Live preview visual editor now respects ASS style `alignment` (1–9) and margins (`MarginV`/`MarginL`/`MarginR`) instead of dropping non-`\pos` top subtitles to the bottom.
- **Liquid Glass Stability**: Moved shared `SubLiteAmbientBackground` outside `AnimatedContent` so `contentGlassBackdrop` is never attached to two nodes during tab transitions, and added an Android 13+ (API 33+) guard for AGSL effects.
- **Original Text Mapping Fix**: Cue edit dialog now matches `originalCues` by timestamp proximity first so manually inserting a new line no longer shifts original text references.
- **Custom Theme Editor Fixes**: Prevented silent ID overwrites when adding a new custom theme, reset validation errors when switching JSON input, and added support for pasting JSON arrays.
- **Video Playback & First-Frame Fix**: Reduced local LibVLC file caching (`1500ms` → `450ms`, SW `1800ms` → `700ms`) for faster resume and added `Vout`/available-frame checks to prevent white/stuck frames after force-kill.
- **FFmpeg Export Studio Tone**: Polished Turkish hardware-encoder warning wording to be neutral and clear.
- **Build Fix**: Removed invalid `metadata.title` reference in `ImportExportTab.kt`.
