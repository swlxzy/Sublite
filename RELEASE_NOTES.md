# 4.0.4

# FIX
- Fixed +5s/-5s seeking jumping backwards on MKV/HEVC files (switched back to accurate seek with pending-seek guard and accumulating rapid taps)
- Fixed Subtitle Editor resetting to line 1 when switching tabs (scroll position is now preserved)
- Video Preview drawer now displays ALL overlapping/simultaneous active subtitles so every one of them can be edited, visually positioned, or tapped to jump directly to that line in the Subtitle Editor
- Stabilized MediaSession RPC publisher (accurate elapsedRealtime position + metadata deduplication) and added alwaysRetainTaskState to reduce Android task resets
- Improved AI translation prompt and temperature for more natural, idiomatic subtitle dialogue instead of literal word-for-word translation
