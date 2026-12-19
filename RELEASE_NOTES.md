# BIG UPDATE 


-
# SubLite v4.0

### What's New
- **Optional Visual Positioning & 3D Perspective Editor:** Added a toggleable visual editor button in the video preview drawer (off by default to keep the normal preview clean). When enabled on an active subtitle line, you can:
  - Drag the line directly on the video frame to set **`\pos(x,y)`** in exact `PlayResX × PlayResY` coordinates.
  - Adjust **Size (`\fs`)**, **Z-Rotation (`\frz`)**, and **3D Perspective (`\frx` / `\fry`)** with live sliders.
  - Tap **Save** to write only those tags back into the first `{...}` override block (preserving all other ASS tags losslessly, with full Undo support), or **Reset** to revert.
- **3D Perspective Preview Rendering:** `AssRenderer` now parses and renders `\frx` and `\fry` tags natively using Compose `graphicsLayer` with `cameraDistance`.

### Bug Fixes & Improvements
- **Accurate Subtitle Font Scaling (`px → sp`):** Fixed double-scaling in `AssRenderer` where pixel font heights were passed directly as `.sp`. Font sizes are now converted using `density * fontScale` so preview proportions match real video playback in both portrait and landscape.
- **Compare Tab Timestamp Separator:** Switched the timestamp arrow in `SubtitleCompareTab` to ASCII `->` to prevent glyph/encoding glitches (`´n`) on certain device fonts.
- **Locale-Safe Border Width Label:** Formatted card border width with `Locale.US` (`0.0 dp`) for consistency across device locales.
- **Build Bump:** Updated `versionCode` to `13` and `versionName` to `4.0`.
