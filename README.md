> **Latest release:** See [Release Notes](RELEASE_NOTES.md) or download the latest APK from [GitHub Releases](https://github.com/swlxzy/Sublite/releases).

# SubLite

A lightweight, **lossless** `.ass` / `.ssa` / `.srt` subtitle editor for Android built with **Kotlin**, **Jetpack Compose**, **LibVLC**, and **Vitro AGSL Liquid Glass**.

## Highlights (v5.2.0 Redesign)
- **Lossless Subtitle Editing:** Preserves `.ass` / `.ssa` headers, style definitions, custom column order, `Comment` lines, and untouched lines byte-for-byte. Supports UTF-8 `.srt` files (including BOM, CRLF, and numberless blocks).
- **Video Preview & Timeline (LibVLC):** Hardware-accelerated playback with optional software decode fallback, pure black backdrop, embedded MKV audio/subtitle track selection, independent audio/subtitle delay (ms), and a zoomable horizontal + vertically scrollable **Subtitle Timeline**. Includes one-tap **Open in External Player** (`mpv` / `VLC`).
- **Side-by-Side Compare Tab:** Compare two subtitle files line by line, spot timing offsets, and copy raw or plain text cleanly.
- **Modern Theming & Card Styles:**
  - Built-in & custom JSON themes with adjustable accent color, border width, border color, and **border opacity**.
  - Four card styles applied consistently across all tabs: **Soft Rounded**, **Full Square**, **Wavy Box** (all 4 edges wavy with adjustable height & spacing), and **Liquid Glass** (iOS-style AGSL shader via Vitro with per-tab opt-in/out).
  - **Custom Glass Parameters:** Manual blur, refraction height/amount, dispersion, dimming, magnification, saturation, brightness, light angle, highlight intensity, and shadow controls — with JSON **Copy / Import** and Reset Defaults.
  - **Harmonious Animated Bottom Bar:** Sliding capsule pill with theme-matched accent color and adjustable brightness/opacity.
- **iOS-Style Settings:** Collapsible category cards that expand smoothly on tap and **pin to the top** on long-press.
- **Settings & Theme Backup (JSON):** Export/copy and import general preferences (language, CPS, AI config, theme, card style, Liquid Glass, Wavy Box, custom toggles) as JSON — excluding default export folder URI, ASS styles, and glossary.
- **Multi-Provider AI Translation:** Bring your own API key and custom prompt for **Google Gemini**, **DeepSeek**, **Z.ai (GLM)**, **OpenAI**, **OpenRouter**, **Groq**, or any **OpenAI-compatible custom endpoint**. ASS override tags `{...}` and `\N`/`\n`/`\h` tokens are masked before translation and restored afterward.
- **CPS & Timing/Overlap Analyzer:** Toggleable CPS badges, customizable warning/critical thresholds, and dry-run **Timing/CPS Check** protecting positioned ASS signs (`\pos`, `\move`, `\clip`, `\p1–9`) with before/after preview and Undo.
- **Project Management & Export:** Multi-project folders, atomic debounced autosave, JSON backup/restore, optional default export folder, and manual export picker.
- **4 Languages:** Turkish (`tr`), English (`en`), French (`fr`), and German (`de`).

## ASS Tag Support Matrix

| Tag | In-App Preview (`AssRenderer` / `AssTagParser`) | Preserved on Save |
| --- | :---: | :---: |
| `\an1–9`, `\pos`, `\move`, `\fad` | ✅ | ✅ |
| `\b`, `\i`, `\u`, `\s`, `\r` | ✅ | ✅ |
| `\c` / `\1c`, `\alpha` / `\1a`, `\fs`, `\fscx`, `\fscy`, `\frz` | ✅ | ✅ |
| `\bord`, `\shad`, `\blur` / `\be`, `BorderStyle=3` | ✅ | ✅ |
| `\clip`, `\iclip`, `\t(...)` | Partial / parsed | ✅ |
| `\p1` / `\p2` (vector drawings) | Parsed | ✅ |
| `\fn`, `\fe` | ❌ (`ƒ` badge) | ✅ |

## Build & Automated Releases

GitHub Actions (`.github/workflows/build-apk.yml`) runs on the `redesign` branch using **Gradle 9.3.1** (AGP `9.1.1`, `compileSdk = 37`, `minSdk = 26`, `targetSdk = 35`) and signs the release APK when the following repository secrets are configured under **Settings → Secrets and variables → Actions** (otherwise it builds a debug APK):

| Secret Name | Value |
| --- | --- |
| `KEYSTORE_BASE64` | Output of `base64 -w 0 release.keystore` |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Key alias name |
| `KEY_PASSWORD` | Key password |

**Trigger Rules:**
- Builds run only when `app/build.gradle.kts`, `RELEASE_NOTES.md`, Gradle files, or `.github/workflows/build-apk.yml` change.
- Updating **`README.md` does NOT trigger a new build.**
- A GitHub Release is created or updated (`--clobber`) on `push` when `versionName` or `RELEASE_NOTES.md` changes.

## License

- **SubLite source code:** [MIT License](LICENSE)
- **LibVLC (`org.videolan.android:libvlc-all`):** GNU LGPLv2.1+ — see [LICENSE-LGPL](LICENSE-LGPL) and the [VideoLAN vlc-android repository](https://code.videolan.org/videolan/vlc-android).
- LibVLC native libraries (`libvlc.so`, `libvlcjni.so`, `libc++_shared.so`) are packaged per ABI (`arm64-v8a`, `armeabi-v7a`) and remain replaceable under the terms of the LGPL.
