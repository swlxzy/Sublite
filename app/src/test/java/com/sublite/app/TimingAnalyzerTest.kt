package com.sublite.app

import com.sublite.app.model.SubtitleCue
import com.sublite.app.util.TimingAnalyzer
import com.sublite.app.util.TimingIssueType
import com.sublite.app.util.TimingOptimizerConfig
import org.junit.Assert.*
import org.junit.Test

class TimingAnalyzerTest {

    @Test
    fun testOverlapTrimmedSafelyWithGap() {
        val cues = listOf(
            SubtitleCue(id = 1, startMs = 1_000L, endMs = 4_000L, text = "Birinci satır"),
            SubtitleCue(id = 2, startMs = 3_000L, endMs = 6_000L, text = "İkinci satır")
        )
        val report = TimingAnalyzer.analyzeAndPlan(cues, TimingOptimizerConfig(minGapMs = 50L))
        assertEquals(1, report.overlapCount)
        assertEquals(2_950L, report.proposedCues[0].endMs)
        assertEquals(3_000L, report.proposedCues[1].startMs)
        assertTrue(report.items.first().isResolved)
    }

    @Test
    fun testUnsolvableOverlapLeftFlagged() {
        val cues = listOf(
            SubtitleCue(id = 1, startMs = 1_000L, endMs = 2_000L, text = "Kısa"),
            SubtitleCue(id = 2, startMs = 1_200L, endMs = 3_000L, text = "Hemen başlayan")
        )
        val report = TimingAnalyzer.analyzeAndPlan(cues, TimingOptimizerConfig(minDurationMs = 800L))
        assertEquals(1, report.overlapCount)
        assertEquals(1, report.unresolvedCount)
        assertEquals(2_000L, report.proposedCues[0].endMs) // unchanged!
    }

    @Test
    fun testTooLongCueTrimmed() {
        val cues = listOf(
            SubtitleCue(id = 1, startMs = 0L, endMs = 10_000L, text = "Evet.")
        )
        val report = TimingAnalyzer.analyzeAndPlan(cues, TimingOptimizerConfig(maxDurationMs = 7_000L))
        assertEquals(1, report.tooLongCount)
        assertTrue(report.proposedCues[0].endMs < 10_000L)
        assertTrue(report.proposedCues[0].endMs >= 800L)
    }

    @Test
    fun testPositionedAssSignsAreSkipped() {
        val cues = listOf(
            SubtitleCue(id = 1, startMs = 0L, endMs = 12_000L, text = "{\\pos(500,300)}Tabela"),
            SubtitleCue(id = 2, startMs = 1_000L, endMs = 5_000L, text = "Normal diyalog")
        )
        val report = TimingAnalyzer.analyzeAndPlan(cues, TimingOptimizerConfig(skipPositionedAssLines = true))
        assertEquals(1, report.skippedSignCount)
        assertEquals(12_000L, report.proposedCues[0].endMs) // sign untouched
        assertTrue(report.items.none { it.cueIndex == 0 && TimingIssueType.TOO_LONG in it.issues })
    }
}
