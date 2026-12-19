# 4.1.0

# NEW
- Global theme support: selected theme colors, Material 3 surface containers, card borders, and system status/navigation bar icon colors now apply across all tabs (Preview, Subtitles, Compare, Projects, and Settings)
- Independent Android SAF folder memory: video picker and subtitle import/export pickers now remember their last used folders separately
- Optional auto-export filename suffix in the Projects tab (e.g. `_tr` turns `0.1.ass` into `0.1_tr.ass` with live preview and duplicate prevention)

# FIX
- Fixed ASS/SSA exports being saved as `.txt` by switching SAF export MIME type to `application/octet-stream`
- Manual subtitle/backup exports now open streams with `wt` (truncate) mode to prevent trailing stale bytes when overwriting shorter files
- Fixed stale project state bleeding into restored backups or after deleting the last project (undo/redo stacks, glossary, original cues, search filter, and AI cache are now cleanly reset)
- Fixed potential stale project name overwrite when a rename occurs concurrently with autosave
- Added 25 MB safety guard when importing subtitles to prevent out-of-memory crashes on accidentally selected large files

# OPTIMIZATION
- Optimized AI translation context collection from O(N) scan per chunk to O(contextCount) bounded loop
- Moved undo snapshot equality comparison off the main thread onto `Dispatchers.IO`
