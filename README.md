> **Latest updates & downloads:** See [Release Notes](RELEASE_NOTES.md) or grab the latest APK from [GitHub Releases](https://github.com/swlxzy/Sublite/releases).

# SubLite

A lightweight, **lossless** `.ass` / `.ssa` / `.srt` subtitle editor for Android built with **Kotlin**, **Jetpack Compose**, and **LibVLC**.

SubLite is designed for translators, editors, and viewers who want to open, edit, compare, time, and AI-translate subtitle files directly on a phone or tablet—without corrupting formatting, styles, or override tags.

## Features
- **Lossless Editing:** Preserves `.ass` / `.ssa` headers, style sections, custom column order, `Comment` lines, and untouched lines byte-for-byte. Supports UTF-8 `.srt` files (including BOM, CRLF, and numberless blocks).
- **Video Preview & Timeline:** Built-in LibVLC playback with optional software decoding, embedded MKV audio/subtitle track selection, independent audio/subtitle delay (ms), and a zoomable, scrollable subtitle timeline. Includes one-tap **Open in External Player** (`mpv` / `VLC`).
- **Side-by-Side Comparison:** Compare two subtitle files line by line, spot timing offsets, and copy raw or plain text.
- **CPS & Timing Analyzer:** Toggleable CPS badges, customizable thresholds, and a dry-run **Timing/CPS Check** that flags high CPS, lingering lines, and overlaps while protecting positioned ASS signs (`\pos`, `\move`, `\clip`, `\p1–9`).
- **Multi-Provider AI Translation:** Bring your own API key and custom prompt for **Google Gemini**, **DeepSeek**, **Z.ai (GLM)**, **OpenAI**, **OpenRouter**, **Groq**, or any **OpenAI-compatible endpoint**. ASS override tags `{...}` and `\N`/`\n`/`\h` tokens are masked before translation and restored afterward.
- **Customizable UI & Themes:** Built-in and custom JSON themes, four card styles (**Soft Rounded**, **Full Square**, **Wavy Box**, and **Liquid Glass** with adjustable shader parameters and per-tab toggles), collapsible and pinnable settings categories, and JSON export/import for general preferences.
- **Project Management:** Multi-project folders, automatic local saving, JSON backup/restore, optional default export folder, and manual export picker.
- **Localization:** Turkish (`tr`), English (`en`), French (`fr`), and German (`de`).

## How to Use
1. **Open a Project:** Go to the **Projects** tab to load a `.srt`, `.ass`, or `.ssa` file (and optionally link a video file or folder).
2. **Edit & Time:** Use the **Subtitles** tab to search, filter, batch-edit, or run Timing/CPS checks, and switch to **Preview** to check lines against the video and timeline.
3. **Compare or Translate (Optional):** Load a reference file in **Compare**, or configure an AI provider and glossary in **Settings** to translate single lines, selections, or the whole script.
4. **Export:** Save changes back to your default export folder or pick a destination manually. Your work is also autosaved locally inside the app.

## ASS Tag Support Matrix

| Tag | In-App Preview | Preserved on Save |
| --- | :---: | :---: |
| `\an1–9`, `\pos`, `\move`, `\fad` | ✅ | ✅ |
| `\b`, `\i`, `\u`, `\s`, `\r` | ✅ | ✅ |
| `\c` / `\1c`, `\alpha` / `\1a`, `\fs`, `\fscx`, `\fscy`, `\frz` | ✅ | ✅ |
| `\bord`, `\shad`, `\blur` / `\be`, `BorderStyle=3` | ✅ | ✅ |
| `\clip`, `\iclip`, `\t(...)` | Partial / parsed | ✅ |
| `\p1` / `\p2` (vector drawings) | Parsed | ✅ |
| `\fn`, `\fe` | ❌ (`ƒ` badge) | ✅ |

## Build & Automated Releases

GitHub Actions (`.github/workflows/build-apk.yml`) builds a signed release APK when the following secrets are configured under **Settings → Secrets and variables → Actions** (otherwise it builds a debug APK):

| Secret Name | Value |
| --- | --- |
| `KEYSTORE_BASE64` | Output of `base64 -w 0 release.keystore` |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Key alias name |
| `KEY_PASSWORD` | Key password |

- Builds run only when build/version files, `RELEASE_NOTES.md`, or the workflow file change.
- Updating `README.md` does **not** trigger a new build.

## License

- **SubLite source code:** [MIT License](LICENSE)
- **LibVLC (`org.videolan.android:libvlc-all`):** GNU LGPLv2.1+ — see [LICENSE-LGPL](LICENSE-LGPL) and the [VideoLAN vlc-android repository](https://code.videolan.org/videolan/vlc-android).
- LibVLC native libraries (`libvlc.so`, `libvlcjni.so`, `libc++_shared.so`) are packaged per ABI (`arm64-v8a`, `armeabi-v7a`) and remain replaceable under the terms of the LGPL.
