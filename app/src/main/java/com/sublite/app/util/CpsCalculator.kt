package com.sublite.app.util

import java.util.Locale

enum class CpsLevel {
    NORMAL, WARNING, CRITICAL, INVALID
}

data class CpsMetrics(
    val charCount: Int,
    val durationSec: Double,
    val cps: Double,
    val level: CpsLevel
) {
    fun formattedCps(): String = if (level == CpsLevel.INVALID) "!" else String.format(Locale.US, "%.1f", cps)
}

object CpsCalculator {
    private val assTagRegex = Regex("\\{[^}]*\\}")
    private val lineBreakTokenRegex = Regex("\\\\[Nn]")
    private val hardSpaceTokenRegex = Regex("\\\\h")
    private val multiSpaceRegex = Regex("[ \\t]+")

    fun stripTagsForCounting(rawText: String): String {
        return rawText
            .replace(assTagRegex, "")
            .replace(lineBreakTokenRegex, "")
            .replace(hardSpaceTokenRegex, " ")
            .replace("\r", "")
            .replace("\n", "")
            .replace(multiSpaceRegex, " ")
            .trim()
    }

    fun countAssTagBlocks(rawText: String): Int {
        return assTagRegex.findAll(rawText).count()
    }

    private val unsupportedTagMatchers = listOf(
        "\\iclip" to "\\iclip",
        "\\clip" to "\\clip",
        "\\t(" to "\\t(...)",
        "\\p1" to "\\p1",
        "\\p2" to "\\p2",
        "\\p3" to "\\p3",
        "\\p4" to "\\p4",
        "\\fn" to "\\fn",
        "\\fe" to "\\fe"
    )

    /**
     * Returns distinct ASS tags present in this cue that are preserved losslessly
     * on save but only approximately rendered (or skipped) in the in-app preview.
     */
    fun findUnsupportedAssTags(rawText: String): List<String> {
        val found = LinkedHashSet<String>()
        for (block in assTagRegex.findAll(rawText)) {
            val inner = block.groupValues[0]
            for ((needle, label) in unsupportedTagMatchers) {
                if (inner.contains(needle, ignoreCase = true)) {
                    if (label == "\\clip" && "\\iclip" in found) continue
                    found.add(label)
                }
            }
        }
        return found.toList()
    }

    fun calculate(
        text: String,
        startMs: Long,
        endMs: Long,
        warningThreshold: Float = 17f,
        criticalThreshold: Float = 21f
    ): CpsMetrics {
        val visible = stripTagsForCounting(text)
        val charCount = visible.length
        val durationMs = endMs - startMs
        if (durationMs <= 0L) {
            return CpsMetrics(
                charCount = charCount,
                durationSec = 0.0,
                cps = if (charCount == 0) 0.0 else Double.POSITIVE_INFINITY,
                level = if (charCount == 0) CpsLevel.NORMAL else CpsLevel.INVALID
            )
        }
        val durationSec = durationMs / 1000.0
        val cps = charCount / durationSec
        val level = when {
            cps >= criticalThreshold -> CpsLevel.CRITICAL
            cps >= warningThreshold -> CpsLevel.WARNING
            else -> CpsLevel.NORMAL
        }
        return CpsMetrics(
            charCount = charCount,
            durationSec = durationSec,
            cps = cps,
            level = level
        )
    }

    /**
     * Masks ASS override tags (`{...}`) and hard line breaks (`\N`, `\n`, `\h`)
     * into stable placeholders so AI translation cannot corrupt formatting.
     */
    fun maskAssTags(rawText: String): Pair<String, List<Pair<String, String>>> {
        val mappings = ArrayList<Pair<String, String>>()
        var counter = 0

        val sb = StringBuilder()
        var lastIdx = 0
        val tokenRegex = Regex("\\{[^}]*\\}|\\\\[Nnh]")
        for (match in tokenRegex.findAll(rawText)) {
            sb.append(rawText.substring(lastIdx, match.range.first))
            val placeholder = "[[T${counter++}]]"
            mappings.add(placeholder to match.value)
            sb.append(placeholder)
            lastIdx = match.range.last + 1
        }
        sb.append(rawText.substring(lastIdx))
        return sb.toString() to mappings
    }

    fun unmaskAssTags(translated: String, mappings: List<Pair<String, String>>): String {
        var result = translated
        for ((placeholder, original) in mappings) {
            if (result.contains(placeholder)) {
                result = result.replace(placeholder, original)
            }
        }
        // Preserve leading tags if the AI accidentally dropped them
        val missingLeading = StringBuilder()
        for ((placeholder, original) in mappings) {
            if (!translated.contains(placeholder) && original.startsWith("{")) {
                missingLeading.append(original)
            }
        }
        if (missingLeading.isNotEmpty()) {
            result = missingLeading.toString() + result
        }
        return result
    }
}
