# 4.3.1

# FIX & IMPROVEMENT
- Fixed silent 1-line index shift during batch AI translation by adding strict JSON length and index (`0..N-1`, no duplicates, no blank dropped lines) validation in `GeminiTranslator` with automatic recursive split-and-retry (falling back to single-line translation when needed)
- Reduced resume previous-context window from `75` to `20` dialogue lines to improve stability and reduce token usage
- Added configurable AI Chunk Size (`10`–`60`, default `25`) in Settings with a compact `?` info dialog explaining accuracy vs. API quota trade-offs
- Added configurable Request Pacing Delay (`2`–`30` seconds, default `4s`, minimum enforced at `2s`) in Settings to help prevent 429 rate-limit errors
