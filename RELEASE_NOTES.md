# 4.1.1

# FIX
- Fixed instant crash when selecting/loading a video caused by concurrent unsynchronized writes to `app_prefs.json.tmp` (`setVideoUri` and `saveSettings` now run sequentially inside a synchronized lock with error guarding)
- Guarded `EXTRA_INITIAL_URI` in SAF contracts to only pass valid `content://` URIs
- Removed harsh card borders around the video preview transport controls and visual edit panel, and matched their surface color and elevation (`0.dp`) seamlessly with the subtitle drawer panel and active theme
