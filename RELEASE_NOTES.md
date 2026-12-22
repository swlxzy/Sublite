# 5.0.3 — Live Liquid Glass (Cloudy), Free Timeline Pan & Wide Zoom

## Added
- **Live Liquid Glass backdrop blur (`skydoves/Cloudy 0.6.1`):** When the **Liquid Glass** card style is selected, the floating bottom navigation bar now captures and blurs scrolling content behind it in real time via GPU `RenderEffect` (API 31+, safe fallback on older Android versions).

## Fixed & Improved
- **No more snap-back on timeline pan:** Manually panning away from the playhead now stays exactly where you leave it. A compact recenter button appears in the timeline header whenever you want to jump back to the live playhead.
- **True overview zoom (1%–333%):** Lowered minimum zoom from `18 dp/s` to `0.8 dp/s` with a smooth logarithmic slider so long 28m+ episodes compress into sleek horizontal bars across several minutes.
- **Unified Theme & Appearance card:** Moved Global UI Font Scale, Accent Color (Hex), and Subtitle List Text Color (Hex) into **Tema & Görünüm** alongside card styles, borders, tab indicator, and timeline colors.




