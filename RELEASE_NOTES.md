# Orisub v6.1.5

### What's New
- **Rebranded to Orisub:** Updated the app name across all languages, menus, exports, and metadata.
- **Persistent Project Folder State:** Switching tabs no longer exits the currently open project folder in the Projects tab.
- **Delete Items Inside Folders:** Added delete buttons to remove individual videos and subtitles directly from project folders.
- **MKV Embedded Subtitle Extractor:** Added a built-in extractor in Video Preview (Tracks & Sync) to list and extract text-based MKV/WebM subtitles (`SRT`, `ASS`, `SSA`) directly to the selected folder or the video's folder.
- **New Experimental Options:**
  - **Prevent Duplicate Subtitles** toggle (on by default) to avoid adding the same subtitle repeatedly.
  - **Extracted Subtitle Folder** picker with reset to default (video's folder).

### Fixes
- **Persistent Glossary:** Added a global glossary fallback (`global_glossary.txt`) so terminology is no longer wiped when switching projects, importing a new subtitle, restoring a backup, or deleting a project.
- **Cleanup:** Fixed a folder deletion state reference in `ImportExportTab`.
