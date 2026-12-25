# SubLite v6.0.2 (Redesign)

## What's New & Fixed
- **True Liquid Glass on Settings Cards**: Applied the real Vitro AGSL `subliteGlassSurface` shader (same blur, refraction, dispersion, highlight, and dimming as the floating bottom bar) directly to Settings category cards without opaque fallback fills.
- **Unrestricted Glass Params Across Cards**: Removed the artificial dispersion/refraction caps in `subliteGlassSurface` so cards match the bottom bar visually.
- **Removed Unnecessary Interactive Glow Toggle**: Always keeps interactive touch feedback enabled on the Liquid Glass floating bottom bar and cleaned up the Settings toggle list.
- **Includes All v6.0.1 Fixes**: Ambient clean base background, ASS top-alignment preservation in live editor, shared `contentGlassBackdrop` crash fix outside `AnimatedContent`, timestamp-first `originalCues` matching, custom theme JSON improvements, faster local LibVLC resume, neutral FFmpeg studio warning text, and `ImportExportTab.kt` build fix.
