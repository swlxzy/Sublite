package com.sublite.app.util

import com.sublite.app.model.SubtitleCue
import kotlin.math.ceil

enum class TimingIssueType {
    OVERLAP,
    TOO_LONG,
    HIGH_CPS,
    INVALID_TIME
}

data class TimingChangeItem(
    val cueIndex: Int,
    val lineNumber: Int,
    val issues: List<TimingIssueType>,
    val oldStartMs: Long,
    val oldEndMs: Long,
    val newStartMs: Long,
    val newEndMs: Long,
    val oldCps: Double,
    val newCps: Double,
    val isResolved: Boolean,
    val reason: String,
    val textPreview: String
)

data class TimingAnalysisReport(
    val items: List<TimingChangeItem>,
    val proposedCues: List<SubtitleCue>,
    val overlapCount: Int,
    val tooLongCount: Int,
    val highCpsCount: Int,
    val invalidTimeCount: Int,
    val skippedSignCount: Int,
    val fixableCount: Int,
    val unresolvedCount: Int
)

data class TimingOptimizerConfig(
    val warningCps: Float = 17f,
    val criticalCps: Float = 21f,
    val targetMaxCps: Float = 16.5f,
    val minDurationMs: Long = 800L,
    val maxDurationMs: Long = 7_000L,
    val lowCpsThreshold: Double = 5.0,
    val lowCpsMinDurationMs: Long = 4_000L,
    val minGapMs: Long = 50L,
    val skipPositionedAssLines: Boolean = true
)

object TimingAnalyzer {

    private val signTagRegex = Regex("\\\\(?:pos|move|i?clip|p[1-9])(?:\\(|\\d|\\b)", RegexOption.IGNORE_CASE)

    fun isPositionedOrSignLine(rawText: String): Boolean {
        return signTagRegex.containsMatchIn(rawText)
    }

    /**
     * Dry-run analyzer that never mutates the input list.
     * Returns a full before/after diff report + proposed cue list.
     */
    fun analyzeAndPlan(
        cues: List<SubtitleCue>,
        config: TimingOptimizerConfig = TimingOptimizerConfig()
    ): TimingAnalysisReport {
        if (cues.isEmpty()) {
            return TimingAnalysisReport(
                items = emptyList(),
                proposedCues = cues,
                overlapCount = 0,
                tooLongCount = 0,
                highCpsCount = 0,
                invalidTimeCount = 0,
                skippedSignCount = 0,
                fixableCount = 0,
                unresolvedCount = 0
            )
        }

        val proposed = cues.toMutableList()
        val issuesByIdx = HashMap<Int, MutableSet<TimingIssueType>>()
        val reasonsByIdx = HashMap<Int, MutableList<String>>()
        val unresolvedIdx = HashSet<Int>()
        var skippedSigns = 0

        // Only inspect Dialogue cues (and skip positioned signs if enabled)
        val eligibleOrder = ArrayList<Int>(cues.size)
        for (i in cues.indices) {
            val c = cues[i]
            if (!c.isDialogue) continue
            if (config.skipPositionedAssLines && isPositionedOrSignLine(c.text)) {
                skippedSigns++
                continue
            }
            eligibleOrder.add(i)
        }
        eligibleOrder.sortWith(compareBy<Int> { cues[it].startMs }.thenBy { it })

        fun addIssue(idx: Int, type: TimingIssueType, reason: String? = null) {
            issuesByIdx.getOrPut(idx) { LinkedHashSet() }.add(type)
            if (reason != null) {
                reasonsByIdx.getOrPut(idx) { ArrayList() }.add(reason)
            }
        }

        // Step 1: Detect & resolve invalid durations, too-long cues, and high CPS
        for (pos in eligibleOrder.indices) {
            val idx = eligibleOrder[pos]
            val cue = proposed[idx]
            val nextIdx = eligibleOrder.getOrNull(pos + 1)
            val nextStartMs = nextIdx?.let { proposed[it].startMs }
            val visibleLen = CpsCalculator.stripTagsForCounting(cue.text).length

            if (cue.endMs <= cue.startMs) {
                addIssue(idx, TimingIssueType.INVALID_TIME, "end <= start")
                unresolvedIdx.add(idx)
                continue
            }

            val durMs = cue.endMs - cue.startMs
            val metrics = CpsCalculator.calculate(
                cue.text,
                cue.startMs,
                cue.endMs,
                config.warningCps,
                config.criticalCps
            )

            // Too long on screen (hard max duration or very low CPS lingering > 4s)
            val isTooLongHard = durMs > config.maxDurationMs
            val isTooLongLowCps = visibleLen > 0 &&
                durMs > config.lowCpsMinDurationMs &&
                metrics.cps < config.lowCpsThreshold

            if (isTooLongHard || isTooLongLowCps) {
                val idealMs = if (visibleLen == 0) {
                    config.minDurationMs
                } else {
                    val targetSec = visibleLen / 12.0 // comfortable reading speed when trimming lingering cue
                    ceil(targetSec * 1000.0).toLong().coerceAtLeast(config.minDurationMs)
                }
                val newDurMs = idealMs.coerceAtMost(config.maxDurationMs).coerceAtMost(durMs)
                if (newDurMs < durMs) {
                    proposed[idx] = cue.copy(endMs = cue.startMs + newDurMs, isModified = true)
                    addIssue(
                        idx,
                        TimingIssueType.TOO_LONG,
                        "${durMs}ms -> ${newDurMs}ms"
                    )
                } else {
                    addIssue(idx, TimingIssueType.TOO_LONG, "exceeds max duration")
                }
            }

            // High CPS -> gently extend endMs without overlapping next cue
            val curCue = proposed[idx]
            val curMetrics = CpsCalculator.calculate(
                curCue.text,
                curCue.startMs,
                curCue.endMs,
                config.warningCps,
                config.criticalCps
            )
            if (curMetrics.level == CpsLevel.WARNING || curMetrics.level == CpsLevel.CRITICAL) {
                val neededDurMs = ceil((visibleLen / config.targetMaxCps.toDouble()) * 1000.0)
                    .toLong()
                    .coerceAtLeast(config.minDurationMs)
                    .coerceAtMost(config.maxDurationMs)
                val maxAllowedEnd = if (nextStartMs != null) {
                    (nextStartMs - config.minGapMs).coerceAtLeast(curCue.startMs)
                } else {
                    curCue.startMs + config.maxDurationMs
                }
                val desiredEnd = (curCue.startMs + neededDurMs).coerceAtMost(maxAllowedEnd)
                if (desiredEnd > curCue.endMs) {
                    proposed[idx] = curCue.copy(endMs = desiredEnd, isModified = true)
                    val afterCps = CpsCalculator.calculate(
                        curCue.text,
                        curCue.startMs,
                        desiredEnd,
                        config.warningCps,
                        config.criticalCps
                    )
                    addIssue(idx, TimingIssueType.HIGH_CPS, "extended +${desiredEnd - curCue.endMs}ms")
                    if (afterCps.level == CpsLevel.CRITICAL) {
                        unresolvedIdx.add(idx)
                    }
                } else {
                    addIssue(idx, TimingIssueType.HIGH_CPS, "no room to extend")
                    unresolvedIdx.add(idx)
                }
            }
        }

        // Step 2: Detect & safely trim overlaps (never shrink below minDurationMs)
        for (pos in 0 until eligibleOrder.lastIndex) {
            val prevIdx = eligibleOrder[pos]
            val curIdx = eligibleOrder[pos + 1]
            val prev = proposed[prevIdx]
            val cur = proposed[curIdx]

            if (prev.endMs > cur.startMs) {
                val trimmedEnd = cur.startMs - config.minGapMs
                val newDur = trimmedEnd - prev.startMs
                if (newDur >= config.minDurationMs) {
                    proposed[prevIdx] = prev.copy(endMs = trimmedEnd, isModified = true)
                    addIssue(prevIdx, TimingIssueType.OVERLAP, "trimmed before #${curIdx + 1}")
                } else {
                    addIssue(prevIdx, TimingIssueType.OVERLAP, "overlaps #${curIdx + 1} (cannot safely trim)")
                    unresolvedIdx.add(prevIdx)
                }
            }
        }

        // Build final report
        val items = ArrayList<TimingChangeItem>(issuesByIdx.size)
        var overlapCount = 0
        var tooLongCount = 0
        var highCpsCount = 0
        var invalidTimeCount = 0
        var fixableCount = 0
        var unresolvedCount = 0

        for (idx in issuesByIdx.keys.sorted()) {
            val orig = cues[idx]
            val prop = proposed[idx]
            val iss = issuesByIdx[idx]!!.toList()
            if (TimingIssueType.OVERLAP in iss) overlapCount++
            if (TimingIssueType.TOO_LONG in iss) tooLongCount++
            if (TimingIssueType.HIGH_CPS in iss) highCpsCount++
            if (TimingIssueType.INVALID_TIME in iss) invalidTimeCount++

            val changed = orig.startMs != prop.startMs || orig.endMs != prop.endMs
            val isResolved = changed && idx !in unresolvedIdx
            if (changed) fixableCount++
            if (idx in unresolvedIdx) unresolvedCount++

            val oldCps = CpsCalculator.calculate(orig.text, orig.startMs, orig.endMs, config.warningCps, config.criticalCps).cps
            val newCps = CpsCalculator.calculate(prop.text, prop.startMs, prop.endMs, config.warningCps, config.criticalCps).cps

            items.add(
                TimingChangeItem(
                    cueIndex = idx,
                    lineNumber = idx + 1,
                    issues = iss,
                    oldStartMs = orig.startMs,
                    oldEndMs = orig.endMs,
                    newStartMs = prop.startMs,
                    newEndMs = prop.endMs,
                    oldCps = oldCps,
                    newCps = newCps,
                    isResolved = isResolved,
                    reason = reasonsByIdx[idx]?.joinToString(" • ").orEmpty(),
                    textPreview = CpsCalculator.stripTagsForCounting(orig.text).take(60)
                )
            )
        }

        return TimingAnalysisReport(
            items = items,
            proposedCues = proposed,
            overlapCount = overlapCount,
            tooLongCount = tooLongCount,
            highCpsCount = highCpsCount,
            invalidTimeCount = invalidTimeCount,
            skippedSignCount = skippedSigns,
            fixableCount = fixableCount,
            unresolvedCount = unresolvedCount
        )
    }
}
