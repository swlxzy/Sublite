# SubLite v6.0.0 (Subbing Branch)

## What's New
- **FFmpeg Export Studio (v6)**: Added a dedicated FFmpeg studio dialog inside **Projects & Export** with unrestricted raw `ffmpeg` script editing, smart placeholders (`{INPUT}`, `{SUB}`, `{OUTPUT}`, `{FONTS}`, `{VCODEC}`, `{VBITRATE}`, `{ACODEC}`, `{CRF}`, `{LANG}`), Copy Command, and Termux `.sh` script export.
- **Hardware Encoder Detection & Warnings**: Detects real Android `MediaCodecList` hardware encoders for **H.264**, **HEVC (H.265)**, and **AV1**. Clearly warns when a codec lacks hardware encoding on your device and falls back to software encoding safely.
- **Source-Bitrate Aware Capping**: Reads source video bitrate via `MediaMetadataRetriever` so target video bitrate stays capped at or below the source.
- **Separate FFmpegKitNext AAR Workflow**: Added `.github/workflows/build-ffmpeg-aar.yml` (`workflow_dispatch`, `arm64-v8a` only) so normal SubLite APK builds stay fast and lightweight.


