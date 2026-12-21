# 4.4.0 

# NEW FEATURES
- **Project Folders**: Create named project folders in the Projects tab to group multiple videos and multiple subtitles together (either individual files or linked SAF directories)
- **Persistent Per-Video Track Settings**: Selected audio and subtitle tracks (including Off/Kapalı) are saved per video in app files and survive restarts and cache clears
- **MIUIX Selection UI**: Unified rounded bottom sheets and selector rows across Tracks & Sync, AI Provider, Language, and Theme pickers
- **VLC-Style Video Title Overlay**: Semi-transparent video filename displayed cleanly at the top of the preview player
- **Subtitle List Font Size**: Configurable font size slider (10–22 sp) in Settings so you can fit more lines on screen or increase readability
- **Multi-Active Simultaneous Subtitles**: Subtitles tab now displays and lets you navigate to all simultaneously active cues instead of only the first one
- **Interactive Effect Tags**: Leading ASS effect blocks in the line editor are now clickable, expandable, and editable (with one-tap reset) while keeping lossless preservation of \bord, \blur, \fscx, \fscy, \pos, \frz, etc.
- **Compare Tab Upgrades**: Long-press actions menu (copy text, copy raw ASS, inspect effects) and compact FX badge when ASS effect tags are present

# FIX & IMPROVEMENT
- Fixed top notification capsule getting stuck permanently because `LaunchedEffect(statusMessage)` cancelled itself on `clearStatus()`
- Fixed Turkish localization showing `Disable` instead of `Kapalı` on audio track selection
- Fixed CPS slider scale mismatch by sharing `5..60 CPS` range across both Warning and Critical sliders, plus added a proportional color-zone ruler bar
- Changed default AI Target Language to `English` without overwriting existing user preferences
- Lowered original text preview truncation threshold in the editor dialog to 80 chars with a prominent "Show all / Tümünü göster" toggle
- Improved 10-bit software decoding flags (`:no-avcodec-hurry-up`, larger `:file-caching=1200`) to reduce grey/corrupted frames when seeking

