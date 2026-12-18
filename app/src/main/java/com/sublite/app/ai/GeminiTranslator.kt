package com.sublite.app.ai

import com.sublite.app.util.CpsCalculator
import kotlinx.coroutines.Dispatchers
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

    suspend fun testConnection(apiKey: String, model: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotEmpty()) { "API key is empty" }
            val cleanModel = model.trim().ifEmpty { "gemini-2.5-flash" }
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
        customPrompt: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val (masked, mappings) = CpsCalculator.maskAssTags(text)
            if (masked.isBlank()) return@runCatching text

            val sys = buildSystemInstruction(targetLanguage, customPrompt)
            val prompt = "Translate the following subtitle line into $targetLanguage. Return ONLY the translated text without quotes or commentary:\n$masked"
            val rawReply = callGemini(
                apiKey = apiKey.trim(),
                model = model.trim().ifEmpty { "gemini-2.5-flash" },
                systemInstruction = sys,
                userPrompt = prompt
            ).trim()
            CpsCalculator.unmaskAssTags(rawReply, mappings)
        }
    }

    /**
     * Translates a chunk of subtitle lines in a single Gemini request using JSON array format.
     * ASS tags are masked before sending and restored after receiving.
     */
    suspend fun translateBatch(
        texts: List<String>,
        apiKey: String,
        model: String,
        targetLanguage: String,
        customPrompt: String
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

            val sys = buildSystemInstruction(targetLanguage, customPrompt) +
                "\nReturn ONLY a valid JSON array with objects matching {\"i\": index, \"t\": \"translated text\"}. Do not wrap in markdown fences."
            val prompt = "Translate each subtitle item's \"t\" field into $targetLanguage. Keep the exact \"i\" indices and every placeholder token like [[T0]] untouched:\n${inputArray}"

            val rawReply = callGemini(
                apiKey = apiKey.trim(),
                model = model.trim().ifEmpty { "gemini-2.5-flash" },
                systemInstruction = sys,
                userPrompt = prompt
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

    private fun buildSystemInstruction(targetLanguage: String, customPrompt: String): String {
        val base = StringBuilder()
        base.append("You are an expert subtitle translator translating into ").append(targetLanguage).append(". ")
        base.append("Keep lines concise and readable for subtitle CPS limits. ")
        base.append("CRITICAL: Preserve every placeholder token formatted like [[T0]], [[T1]], etc. in its exact position and never translate, remove, or alter them.")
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

    private fun callGemini(
        apiKey: String,
        model: String,
        systemInstruction: String,
        userPrompt: String
    ): String {
        val endpoint = "$BASE_URL/$model:generateContent?key=$apiKey"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 60_000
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
                    put("temperature", 0.3)
                }
            )
        }

        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            if (code !in 200..299) {
                val errMsg = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrDefault("")
                throw IllegalStateException("Gemini API HTTP $code: ${errMsg.ifBlank { body.take(180) }}")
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
}
