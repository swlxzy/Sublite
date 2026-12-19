# 4.0.3

# FIX
- Fixed grey screen and color corruption on seeking (especially 10-bit HEVC/x265) with improved LibVLC caching and an optional Software Video Decoder toggle in Settings
- Fixed video hanging or failing to start when switching back from the Subtitle tab to the Video tab (kept player surface alive across tab switches and fixed initial pause-before-ready race)
- Fixed seeking jumping forward, then back, then forward with a 1-2s delay (guarded stale TimeChanged events during active seeks and used fast keyframe seeks)
- AI translation now caches translated lines in memory/disk to reduce API requests, persists progress after every chunk, resumes from where it stopped using the last 75 translated dialogues as read-only context, and always checks the previous 10 dialogue lines as context
- AI translation progress dialog now displays live pacing, retry countdown, cache reuse, and resume status messages
