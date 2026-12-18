## SubLite v3.0

### New Features
- **Open Subtitle Files Directly (`ACTION_VIEW`):** Tap `.srt`, `.ass`, or `.ssa` files in your file manager or messaging apps to open them directly in SubLite — and optionally set SubLite as your default app.
- **Move Line to Number (`#N → #M`):** Jump any line to an exact position from `EditCueDialog`, with full Undo support.
- **System Clipboard Copy & Paste:** Copy single or multi-selected lines in valid `ASS` (`Dialogue:`) or `SRT` format (preserving timing, style, and tags) and paste them right back with the new **Paste** button next to **Add Line** (Undo-supported).
- **ASS Style Viewer & Editor:** View and edit active project `[V4+ Styles]` (font, size, outline, shadow, `MarginV`, alignment, bold/italic) from **Settings → ASS Styles** without cluttering the editor tab. Changes save losslessly to the ASS header.
- **Theme Engine & Custom Themes:** Added 5 built-in themes (**Slate Dark**, **AMOLED Black**, **AMOLED Blue**, **Monochrome**, **Light**), a vertical theme picker dialog (no horizontal scrolling), and a persistent JSON custom theme importer.
- **Card Border Customization:** Customize card border width (`0–4 dp`) and border color (`#RRGGBB`, or leave blank for the active theme default) live in Settings.
- **GitHub & Updates Links:** Added quick buttons to the repository and GitHub Releases inside **Settings → About**.

### Improvements
- **Non-Blocking Top Toast Notification:** Replaced the bottom Snackbar that covered playback/editor buttons with a sleek, rounded top capsule that auto-dismisses and can be swiped up to close.
- **Standard Android Localization Resources:** Added `res/values/strings.xml` (Turkish default) and `res/values-en/strings.xml` (English) to make future community translations easier.
