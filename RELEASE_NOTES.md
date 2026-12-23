# SubLite v5.2.1 (Redesign)

## Fixes & Improvements
- **Fixed Duplicated About Card in Settings**: Resolved the misplaced closing brace so the About & GitHub card renders once at the bottom of Settings instead of repeating between every category.
- **Fixed 4-Edge Wavy Box Proportions**: `WavyBoxShape` now computes a consistent physical wavelength across top, right, bottom, and left edges so side waves stay equally crisp at any card aspect ratio.
- **File-Based Settings Export / Import (`.json`)**: General settings Export and Import now open the system file saver/picker (`sublite-settings.json`) instead of clipboard text dialogs.
- **Crisper Liquid Glass Card Chrome**: Added specular white-to-primary rim borders and frosted translucent fills across Subtitles, Compare, Projects, and Settings cards when Liquid Glass is active.
- **Reorder Feedback**: Added haptic feedback when moving rows in Settings → Customization reorder lists.
- **CI Release Guard Fix**: `Check Latest Branch Commit` now checks against the latest commit touching build/release files so pushing `README.md` during a build never skips publishing a GitHub Release.
