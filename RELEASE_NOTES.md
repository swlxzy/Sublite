# SubLite v2.3

This release introduces a safe, dry-run Timing & CPS Analyzer with automatic overlap fixing, a one-tap CPS toggle, and wider threshold sliders.

## What's New
- **Timing & CPS Analyzer (Dry Run):** Tap **Timing/CPS Check** in the subtitle editor to inspect lingering cues (> 7s or very low CPS), high CPS lines, and overlapping timestamps before applying any changes.
- **Safe Overlap Resolution & ASS Sign Protection:** Trims overlapping endings with a 50 ms gap while never shrinking below 800 ms; unsolvable overlaps are left untouched and flagged for manual review. Positioned ASS lines (`\pos`, `\move`, `\clip`, `\iclip`, `\p1–9`) and `Comment` lines are skipped by default.
- **Before/After Diff & One-Tap Undo:** Review the proposed timing changes in the preview dialog, then apply them as a single undoable snapshot.
- **One-Tap CPS Toggle:** Added a quick **CPS** chip in the editor toolbar and a switch in Settings to hide or show CPS badges and highlights instantly.
- **Wider CPS Thresholds:** Warning threshold now spans `5–40` CPS and critical threshold spans `6–60` CPS.

## Testing & Version
- Added `TimingAnalyzerTest.kt` covering safe overlap trimming, unsolvable overlap flagging, lingering cue trimming, and positioned ASS sign skipping.
- Version bump: `versionCode = 8`, `versionName = "2.3"`.
