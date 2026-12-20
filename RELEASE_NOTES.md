# 4.2.0

# NEW
- Added ASS vector & clipping preview support in `AssRenderer`: `\clip` and `\iclip` (both rectangular and vector path forms) rendered in PlayRes video coordinate space
-  Added animated `\t(...)` transform support for `\clip`, `\iclip`, and alpha overrides (`\alpha`, `\1a`, `\3a`, `\4a`) with acceleration curve support
- Added vector drawing mode (`\p1`–`\p8`, `\p0`) and baseline offset (`\pbo`) rendering with `m`, `n`, `l`, `b` (cubic Bézier), and `c` (close contour) path commands
- Added `\3c`, `\4c`, `\3a`, `\4a`, `\xshad`, and `\yshad` parsing for more accurate outline/shadow rendering
- Added strictly lossless effect-tag separation in the Edit Cue dialog: leading `{...}` effect blocks are shown in a compact collapsible read-only box when the remaining dialogue contains no inline braces, so long vector/clip paths stay out of the editable text and are preserved byte-for-byte on save
- Removed `\clip`, `\iclip`, and `\p1`–`\p4` from unsupported tag warnings in `CpsCalculator`
