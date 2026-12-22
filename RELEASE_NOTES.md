# 5.0.1 — Redesign Polish & Timeline Fixes

# FIX & IMPROVEMENT
- **Non-Overlapping Multi-Lane Timeline**: Overlapping/simultaneous subtitles now stack cleanly into separate vertical lanes with unlimited vertical scrolling — blocks never cover each other.
- **Long-Press Drag on Timeline**: Subtitle blocks now require a long-press (with haptic feedback) before dragging left/right, so normal horizontal scrolling never accidentally shifts timings. Short tap still jumps straight to the cue start.
- **Timeline Crash Fix & 60fps Ruler**: Replaced hundreds of Compose timestamp `Text` nodes with a single viewport-culled `Canvas` ruler and added a safe 2-finger-only pinch gesture handler so long 30m+ videos never crash when zooming/scrolling.
- **Custom Color Controls**: Added hex color pickers with live swatch previews in Settings for **Active Tab Indicator Color**, **Timeline Block Color**, and **Timeline Playhead Color**.
- **True Instant Reduced Motion**: Removed remaining crossfade/scale motion when switching tabs with Reduced Motion enabled.
- **Theme Copy & Edit + Live Preview**: Added Copy JSON and Edit buttons to the theme picker, plus a live color preview strip inside the Add/Edit Custom Theme dialog.
- **Fixed WavyBoxShape Compile Issue**: Kept organic wavy shapes on cards, bottom bar, and timeline blocks while using CornerBasedShape for Material3 `Shapes`.
