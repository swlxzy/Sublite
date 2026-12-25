package com.sublite.app.util

import com.sublite.app.model.SubtitleCue
import kotlin.math.abs

/**
 * Matches a working cue back to its original unmodified cue without shifting
 * references when the user manually inserts or removes subtitle lines.
 */
object OriginalTextMatcher {
    fun findOriginalText(
        target: SubtitleCue,
        originalCues: List<SubtitleCue>,
        originalTextById: Map<Long, String>,
        sameLineCount: Boolean
    ): String? {
        val exact = originalCues.filter { it.startMs == target.startMs && it.endMs == target.endMs }
        return when {
            exact.size == 1 -> exact[0].text
            exact.size > 1 -> exact.firstOrNull { it.style == target.style }?.text
                ?: exact.firstOrNull { it.id == target.id }?.text
                ?: exact[0].text
            else -> {
                val near = originalCues
                    .filter { abs(it.startMs - target.startMs) <= 250L && abs(it.endMs - target.endMs) <= 250L }
                    .minByOrNull { abs(it.startMs - target.startMs) + abs(it.endMs - target.endMs) }
                when {
                    near != null -> near.text
                    sameLineCount -> originalTextById[target.id]
                    else -> null
                }
            }
        }
    }
}
