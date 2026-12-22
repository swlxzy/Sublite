# 5.0.2 — Virtual Timeline & Contrast Controls

# FIX & IMPROVEMENT
- **Fixed Zoom Crash Permanently**: Rebuilt `SubtitleTimeline` around a fixed-size **virtual viewport** (`viewStartMs`). Previously, tapping `+` on long 28m+ videos pushed the timeline width past Compose's 262,143 px layout limit and crashed the app. Now any video length and zoom level runs smoothly with zero crashes.
- **Center-Anchored Zoom & Clean Pan vs Long-Press Drag**: Zooming with `+`, `-`, the slider, or 2-finger pinch keeps the current center timestamp in view. 1-finger drag on the timeline pans horizontally; short tap seeks to a subtitle's start; long-press (with haptic feedback) + drag shifts a subtitle's timing.
- **Subtitle Text Contrast Setting**: Added a new **Subtitle text contrast** slider in Settings (`45% – 140%`) applied to both timestamps and cue text in the Subtitles tab.
- **Non-Overlapping Multi-Lane Timeline**: Simultaneous subtitles continue to stack cleanly into separate vertical lanes with unlimited vertical scrolling.

