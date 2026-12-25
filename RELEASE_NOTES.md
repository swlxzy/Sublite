# SubLite v7.0.0 (Full Redesign)

## What's New
- **Studio Skeleton Redesign**: Sleek icon-first expanding bottom dock (`56dp`), full-width subtitle editor rows with left status accent rails and compact header play action, and hairline-grouped uppercase Settings section cards.
- **True Liquid Glass on Subtitles Tab**: Cue cards now use the real Vitro AGSL `subliteGlassSurface` shader (same blur, refraction, dispersion, highlight, and dimming as the floating bottom bar and Settings cards) when Liquid Glass is active on Android 13+.
- **Clean Subtitle List (Lossless FX Hiding)**: Raw ASS override blocks (`{...}`, long `\iclip` vectors) are hidden from the list preview and marked with a clean **FX** badge. All tags remain 100% preserved inside the edit dialog.
- **Smoother Scrolling on Older Devices**: Added `LazyColumn` `contentType` recycling and removed redundant per-row stagger re-animations during fast scrolling. Off-screen rows are never processed in the background.
- **CI Workflow Support**: Added `full-redesign` branch trigger to `.github/workflows/build-apk.yml`.
- **Includes All v6.0.1 / v6.0.2 Fixes**: Settings Liquid Glass cards, removed interactive glow toggle, Ambient clean base background, ASS top alignment in live editor, shared `contentGlassBackdrop` crash fix, timestamp-first `originalCues` matching, custom theme JSON fixes, faster LibVLC resume, neutral FFmpeg studio wording, and `ImportExportTab.kt` build fix.

