# 5.0.0 — Redesign 

# NEW FEATURES
- **Interactive Horizontal Subtitle Timeline (Video Preview)**: Displays every subtitle as a proportional horizontal block under the video preview with a live moving playhead and auto-follow playback.
  - Tap any subtitle block to jump the video directly to its start time
  - Drag a block left or right to shift its start/end timing while preserving duration
  - Pinch-to-zoom with two fingers or use the zoom slider / `-` `+` buttons to stretch or compress the timeline scale without modifying data
  - Can be toggled on or off from Settings
- **Card & Surface Style Themes**: Added 4 selectable visual styles across the app:
  - **Soft Rounded** (classic subtle corner radius)
  - **Full Square** (sharp 0dp corners)
  - **Wavy Box** (custom organic sinusoidal wavy edges)
  - **Liquid Glass** (translucent frosted glass surfaces with specular borders)
- **Animated Bottom Navigation Bar**: Sliding indicator pill in a contrasting accent color distinct from the active theme, overshoot "slide & settle" bounce physics, and subtle icon pop/shrink animations on tab switches.
- **Tab & List Animations**: Theme-aware slide + fade + scale transitions between tabs, plus staggered "pyramid grow & settle" reveal animations for stacked subtitle rows and settings cards.
- **Reduced Motion**: Added a Reduced Motion toggle in Settings to turn off tab bounce, pyramid list reveals, and transition animations whenever preferred.

# FIX & IMPROVEMENT
- **Fixed Video Pause/Resume Audio Cutoff & Seek Stalls**: Tuned LibVLC decoding/caching options, switched seeks to fast responsive seeking with a shorter stale-event deadline, and ensured audio volume and delay are cleanly maintained after pause/resume.
