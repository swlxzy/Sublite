## SubLite v2.5

- **New Compare tab (`Karşılaştır` / `Compare`):** Adaptive 50/50 split screen that automatically stacks top/bottom in portrait and side-by-side in landscape across any phone or tablet resolution. Load any two `.ass`/`.ssa`/`.srt` files (or the active project with one tap) with optional timestamp-synced scrolling and drift highlighting.

- **Black video / audio-only playback fix:** Switched LibVLC `AndroidView` to `TextureView` (`useTextureView = true`) with `updateVideoSurfaces()` so video frames render reliably across tab switches, vertical dragging, and clipping.
- **Includes all v2.4 fixes:** End-of-video replay fix, unlocked subtitle drawer push physics, adjustable drawer handle opacity (25%–100%), persistent `lastVideoUri`, inline AI translation errors with `429`/`503` retry/backoff, `gemini-3.5-flash-lite` default model, and strict UTF-8 with `windows-1254` fallback.
