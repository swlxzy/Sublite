# 4.3.0

# NEW
- Added multi-provider AI translation support via a single MIUIX-style dropdown picker in Settings: Google Gemini, DeepSeek, Z.ai (GLM), OpenAI, OpenRouter (free/paid), Groq (free/fast), and Custom OpenAI-compatible endpoints (e.g. Ollama, LM Studio)
- API keys and model names are stored separately per provider so switching never overwrites previously entered keys
- Added configurable AI Naturalness (`temperature`) slider (`0.00` – `1.50`, default `0.45`) wired to both Gemini and OpenAI-compatible API requests
- Made the read-only Original Text reference box in the Edit Cue dialog selectable/copyable via long-press (`SelectionContainer`)
- Auto-truncated Original Text references longer than 300 characters with a "Show all / Show less" toggle so long vector/clip cues no longer take over the screen
