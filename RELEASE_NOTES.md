# SubLite v5.3.2 (Redesign)

## What's New
- **True Unified Liquid Glass Across All Tabs**: Shared the exact Vitro `Glass` shader/blur configuration (`blur`, `refraction`, `dispersion`, `magnification`, `saturation`, `brightness`, `lightAngle`, `highlightIntensity`, `shadow`, `tint`) between the floating bottom bar and cards across Subtitles, Compare, Projects, and Settings (respecting the per-tab exclusion toggle).
- **Living Ambient Mode**: Removed the hardcoded purple tint (`#9D4EDD`), added smooth HSV hue drift derived from your active theme/accent colors, widened the orbital motion path, and tuned speed presets (`Slow 16s / Normal 9s / Fast 4.5s`) so movement and color shifts are clearly visible behind glass cards.
- **Zero White Flash on Video Start**: Added a pure black curtain over the LibVLC `TextureView` until the very first real frame is rendered (`onSurfaceTextureUpdated` / playback fallback), eliminating the 2–3 second white screen on load and start.


