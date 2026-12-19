# SubLite v3.1

## What's New
- **AI Batch Translation v2:** Increased chunk size from 20 to 50 with a 4.2s pacing delay between chunks to stay safely within Gemini Free Tier rate limits (preventing stops around ~256–258 lines). Each chunk is now saved immediately as a checkpoint, includes sliding-window context (previous 6 translated lines and next 3 upcoming lines), and retries `429`/`503` responses with a live countdown.
- **Original Reference Text & Side-by-Side Timestamps:** In the line editor dialog, **Start** and **End** time fields now sit side by side to save vertical space. The unmodified original subtitle line is displayed as a read-only reference box, with a Settings toggle to show it **above or below** the editable text field.
- **Persistent Undo History:** Undo snapshots are now saved to disk (`undo_snapshot.sub`) per project, so you can still undo your latest changes after swiping the app away from recents and reopening it.
- **Per-Project Glossary:** Added a **Glossary** (`glossary.txt`) editor in Settings for character names, honorifics, and tone rules. Entries are automatically injected into both single-line and batch Gemini translation prompts.
- **Broader Subtitle Encoding Support:** Expanded file decoding to detect `UTF-8`, `UTF-16LE`, and `UTF-16BE` BOMs, strict `UTF-8`, and fallback decoders for `windows-1254` (Turkish), `Shift_JIS` (Japanese), `windows-1251` (Cyrillic), and `GB18030` (Chinese).

## Bug Fixes & Improvements
- **Custom Theme Crash Fixed:** Hardened custom theme ID generation (unique hash suffix + `.distinctBy { it.id }`), added `Locale.US` hex formatting and `#RGB`/`#RRGGBB`/`#AARRGGBB` parsing, and switched saving/deleting custom themes to a single atomic state update.
- **ASS Newline Normalization:** Line edits in ASS/SSA projects now normalize `\r\n`/`\n` to `\N` immediately on save (in addition to export-time conversion in `writeAss`).
- **Build Bump:** Updated `versionCode` to `12` and `versionName` to `3.1`.
