package com.sublite.app.ai

import com.sublite.app.util.CpsCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object GeminiTranslator {

    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
    const val DEFAULT_MODEL = "gemini-3.5-flash-lite"

    private val retrySecondsRegex = Regex("retry in ([0-9]+(?:\\.[0-9]+)?)s", RegexOption.IGNORE_CASE)

    suspend fun testConnection(apiKey: String, model: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotEmpty()) { "API key is empty" }
            val cleanModel = model.trim().ifEmpty { DEFAULT_MODEL }
            val response = callGemini(
                apiKey = cleanKey,
                model = cleanModel,
                systemInstruction = "Reply with only OK.",
                userPrompt = "Ping"
            )
            response.trim().ifEmpty { "OK" }
        }
    }

    suspend fun translateSingle(
        text: String,
        apiKey: String,
        model: String,
        targetLanguage: String,
        customPrompt: String,
        glossary: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val (masked, mappings) = CpsCalculator.maskAssTags(text)
            if (masked.isBlank()) return@runCatching text

            val sys = buildSystemInstruction(targetLanguage, customPrompt, glossary)
            val prompt = "Translate the following subtitle line into $targetLanguage. Return ONLY the translated text without quotes or commentary:\n$masked"
            val rawReply = callGemini(
                apiKey = apiKey.trim(),
                model = model.trim().ifEmpty { DEFAULT_MODEL },
                systemInstruction = sys,
                userPrompt = prompt
            ).trim()
            CpsCalculator.unmaskAssTags(rawReply, mappings)
        }
    }

    /**
     * Translates a chunk of subtitle lines in a single Gemini request using JSON array format.
     * Supports read-only sliding window context (prevContext/nextContext) and project glossary.
     */
    suspend fun translateBatch(
        texts: List<String>,
        apiKey: String,
        model: String,
        targetLanguage: String,
        customPrompt: String,
        glossary: String = "",
        prevContext: List<String> = emptyList(),
        nextContext: List<String> = emptyList(),
        onRetryWait: (Int) -> Unit = {}
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            if (texts.isEmpty()) return@runCatching emptyList()

            val maskedPairs = texts.map { CpsCalculator.maskAssTags(it) }
            val inputArray = JSONArray()
            maskedPairs.forEachIndexed { idx, (masked, _) ->
                inputArray.put(
                    JSONObject().apply {
                        put("i", idx)
                        put("t", masked)
                    }
                )
            }

            val sys = buildSystemInstruction(targetLanguage, customPrompt, glossary) +
                "\nReturn ONLY a valid JSON array with objects matching {\"i\": index, \"t\": \"translated text\"}. Do not wrap in markdown fences."

            val promptBuilder = StringBuilder()
            if (prevContext.isNotEmpty()) {
                promptBuilder.append("READ-ONLY PREVIOUS CONTEXT (already translated, do NOT include in output):\n")
                prevContext.forEach { promptBuilder.append("- ").append(it).append("\n") }
                promptBuilder.append("\n")
            }
            if (nextContext.isNotEmpty()) {
                promptBuilder.append("READ-ONLY UPCOMING CONTEXT (for split sentences, do NOT include in output):\n")
                nextContext.forEach { promptBuilder.append("- ").append(it).append("\n") }
                promptBuilder.append("\n")
            }
            promptBuilder.append("Translate each item's \"t\" field into $targetLanguage. Keep the exact \"i\" indices and every placeholder token like [[T0]] untouched:\n")
            promptBuilder.append(inputArray.toString())

            val rawReply = callGemini(
                apiKey = apiKey.trim(),
                model = model.trim().ifEmpty { DEFAULT_MODEL },
                systemInstruction = sys,
                userPrompt = promptBuilder.toString(),
                maxAttempts = 3,
                onRetryWait = onRetryWait
            ).trim()

            val cleanedJson = stripMarkdownFences(rawReply)
            val outArr = JSONArray(cleanedJson)
            val resultByIdx = HashMap<Int, String>(texts.size)
            for (k in 0 until outArr.length()) {
                val obj = outArr.getJSONObject(k)
                val idx = obj.getInt("i")
                val translated = obj.optString("t", "")
                resultByIdx[idx] = translated
            }

            texts.mapIndexed { idx, original ->
                val (_, mappings) = maskedPairs[idx]
                val rawTranslated = resultByIdx[idx]
                if (rawTranslated.isNullOrBlank() && original.isNotBlank()) {
                    original
                } else {
                    CpsCalculator.unmaskAssTags(rawTranslated.orEmpty(), mappings)
                }
            }
        }
    }

    private fun buildSystemInstruction(
        targetLanguage: String,
        customPrompt: String,
        glossary: String
    ): String {
        val base = StringBuilder()
        base.append("You are an experienced, natural-sounding subtitle translator translating into ").append(targetLanguage).append(". ")
        base.append("Write idiomatic, spoken-language dialogue that sounds completely natural to a native viewer — avoid stiff, literal word-for-word translation. ")
        base.append("Adapt idioms, slang, and sentence structure smoothly to match the speaker's tone, emotion, and formality (tu/vous, sen/siz, etc.) using the surrounding context lines. ")
        base.append("Keep lines concise and readable for subtitle CPS limits while preserving the exact meaning and split-sentence flow. ")
        base.append("CRITICAL: Preserve every placeholder token formatted like [[T0]], [[T1]], etc. in its exact position and never translate, remove, or alter them.")
        if (glossary.isNotBlank()) {
            base.append("\nTerminology & glossary (keep consistent):\n").append(glossary.trim())
        }
        if (customPrompt.isNotBlank()) {
            base.append("\nAdditional user instructions:\n").append(customPrompt.trim())
        }
        return base.toString()
    }

    private fun stripMarkdownFences(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("```")) {
            val firstNewline = trimmed.indexOf('\n')
            val lastFence = trimmed.lastIndexOf("```")
            if (firstNewline > 0 && lastFence > firstNewline) {
                return trimmed.substring(firstNewline + 1, lastFence).trim()
            }
        }
        val firstBracket = trimmed.indexOf('[')
        val lastBracket = trimmed.lastIndexOf(']')
        if (firstBracket >= 0 && lastBracket > firstBracket) {
            return trimmed.substring(firstBracket, lastBracket + 1)
        }
        return trimmed
    }

    private fun formatReadableError(code: Int, rawBody: String): String {
        val errMsg = runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("").ifBlank { rawBody.take(180) }

        if (code == 429) {
            val waitMatch = retrySecondsRegex.find(errMsg)
            val waitSec = waitMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.toInt()
            return if (waitSec != null && waitSec > 0) {
                "HTTP 429: Rate limit exceeded. Try again in ${waitSec}s."
            } else {
                "HTTP 429: Rate limit exceeded. Wait a moment and try again."
            }
        }
        if (code == 404) {
            val short = errMsg.replace(Regex("\\s+"), " ").trim().take(160)
            return "HTTP 404: $short"
        }
        return "HTTP $code: ${errMsg.replace(Regex("\\s+"), " ").trim().take(160)}"
    }

    private suspend fun callGemini(
        apiKey: String,
        model: String,
        systemInstruction: String,
        userPrompt: String,
        maxAttempts: Int = 2,
        onRetryWait: (Int) -> Unit = {}
    ): String {
        var lastError: Exception? = null

        for (attempt in 1..maxAttempts) {
            val endpoint = "$BASE_URL/$model:generateContent?key=$apiKey"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 90_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }

            val payload = JSONObject().apply {
                put(
                    "system_instruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
                )
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                    )
                )
                put(
                    "generationConfig",
                    JSONObject().apply {
                        put("temperature", 0.45)
                    }
                )
            }

            try {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload.toString())
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = if (stream != null) {
                    BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
                } else {
                    ""
                }

                if (code !in 200..299) {
                    val readable = formatReadableError(code, body)
                    if ((code == 429 || code == 503) && attempt < maxAttempts) {
                        val headerRetryMs = conn.getHeaderField("Retry-After")?.toLongOrNull()?.times(1000L)
                        val bodyRetryMs = retrySecondsRegex.find(body)?.groupValues?.getOrNull(1)
                            ?.toDoubleOrNull()?.times(1000.0)?.toLong()
                        val waitMs = (headerRetryMs ?: bodyRetryMs ?: 12_000L).coerceIn(2_000L, 65_000L)
                        var remainingSec = ((waitMs + 999L) / 1000L).toInt()
                        while (remainingSec > 0) {
                            onRetryWait(remainingSec)
                            delay(1_000L)
                            remainingSec--
                        }
                        lastError = IllegalStateException(readable)
                        continue
                    }
                    throw IllegalStateException(readable)
                }

                val root = JSONObject(body)
                val candidates = root.optJSONArray("candidates")
                    ?: throw IllegalStateException("Gemini API returned no candidates")
                if (candidates.length() == 0) {
                    throw IllegalStateException("Gemini API returned empty candidates")
                }
                val parts = candidates.getJSONObject(0)
                    .optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?: throw IllegalStateException("Gemini API returned empty content")
                val text = StringBuilder()
                for (i in 0 until parts.length()) {
                    text.append(parts.getJSONObject(i).optString("text", ""))
                }
                return text.toString()
            } finally {
                conn.disconnect()
            }
        }
        throw lastError ?: IllegalStateException("Gemini API request failed")
    }
}
