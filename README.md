###  **Latest updates:** See [Release Notes](RELEASE_NOTES.md) or download the latest APK from [GitHub Releases](https://github.com/swlxzy/Sublite/releases).
---

# SubLite

A lightweight, **lossless** `.ass` / `.ssa` / `.srt` subtitle editor for Android built with Kotlin, Jetpack Compose, and LibVLC.

## Features
- **Lossless Editing:** Preserves `.ass` / `.ssa` headers, style sections, custom column ordering, `Comment` lines, and untouched lines byte-for-byte. Supports UTF-8 `.srt` files (including BOM, CRLF, and numberless blocks).
- **Video Preview (LibVLC):** Hardware-accelerated playback with software fallback for 10-bit x265, independently draggable video on a pure black backdrop, and a fixed 2-line draggable subtitle drawer that prevents the video from jumping as cues appear and disappear.
- **MKV Tracks & Independent Sync:** Select embedded MKV audio and subtitle tracks and adjust audio and subtitle delays (ms) independently. Includes a one-tap **Open in External Player** button (`mpv` / `VLC`) for exact `libass` preview verification.
- **CPS & Timing/Overlap Analyzer:** One-tap toggleable CPS badges, customizable thresholds, and a dry-run **Timing/CPS Check** tool. Detects lingering cues, high CPS lines, and overlapping timestamps while protecting positioned ASS sign/effect lines (`\pos`, `\move`, `\clip`, `\p1–9`) by default, with a before/after preview and one-tap Undo.
- **Optional AI Translation (Gemini):** Bring your own Gemini API key, model, and custom system prompt to translate a single line, selected lines, or the entire subtitle file. ASS `{...}` override tags and `\N`/`\n`/`\h` tokens are masked before translation and restored afterward.
- **Project Management & Export:** Multi-project workspace with atomic debounced autosave, JSON backup/restore, optional default export folder (auto-export or quick-save), and manual folder selection on any export.
- **Extensible Localization:** Turkish (`tr`) and English (`en`) UI support via `app/src/main/java/com/sublite/app/i18n/AppLanguage.kt`.

## ASS Tag Support Matrix

SubLite prioritizes **lossless editing**. The table below summarizes which ASS tags are rendered in the in-app preview versus preserved on save:

| Tag | In-App Preview (`AssRenderer`) | Preserved on Save |
| --- | :---: | :---: |
| `\an1–9`, `\pos`, `\move`, `\fad` | ✅ | ✅ |
| `\b`, `\i`, `\u`, `\s`, `\r` | ✅ | ✅ |
| `\c` / `\1c`, `\alpha` / `\1a`, `\fs`, `\fscx`, `\fscy`, `\frz` | ✅ | ✅ |
| `\bord`, `\shad`, `\blur` / `\be`, `BorderStyle=3` | ✅ | ✅ |
| `\clip`, `\iclip`, `\t(...)` | ❌ (`ƒ` badge) | ✅ |
| `\p1` / `\p2` (vector drawings) | ❌ (`ƒ` badge) | ✅ |
| `\fn`, `\fe` | ❌ (`ƒ` badge) | ✅ |

## Signed Builds & Automated Releases

GitHub Actions (`.github/workflows/build-apk.yml`) automatically builds a signed release APK when the following secrets are configured under **Settings → Secrets and variables → Actions** (otherwise it falls back to a debug APK):

| Secret Name | Value |
| --- | --- |
| `KEYSTORE_BASE64` | Output of `base64 -w 0 release.keystore` |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Key alias name |
| `KEY_PASSWORD` | Key password |

**Automated Release Flow:**
- Regular code pushes run unit tests and build the APK as a workflow artifact.
- A GitHub Release is created (or updated for the same `versionName`) **only when `RELEASE_NOTES.md` changes**.

## License

- **SubLite source code:** [MIT License](LICENSE)
- **LibVLC (`org.videolan.android:libvlc-all`):** GNU LGPLv2.1+ — see [LICENSE-LGPL](LICENSE-LGPL) and the [VideoLAN vlc-android repository](https://code.videolan.org/videolan/vlc-android).
- LibVLC native libraries (`libvlc.so`, `libvlcjni.so`, `libc++_shared.so`) are packaged as separate shared libraries per ABI (`arm64-v8a`, `armeabi-v7a`) and remain replaceable under the terms of the LGPL.
