package com.sublite.app

import com.sublite.app.util.CpsCalculator
import com.sublite.app.util.CpsLevel
import org.junit.Assert.*
import org.junit.Test

class CpsAndAssTagTest {

    @Test
    fun testCpsIgnoresAssTagsAndLineBreaks() {
        val raw = "{\\an8\\pos(640,50)}Merhaba\\NDünya!"
        val visible = CpsCalculator.stripTagsForCounting(raw)
        assertEquals("MerhabaDünya!", visible)

        val metrics = CpsCalculator.calculate(raw, startMs = 0L, endMs = 1_000L, warningThreshold = 12f, criticalThreshold = 18f)
        assertEquals(13, metrics.charCount)
        assertEquals(13.0, metrics.cps, 0.01)
        assertEquals(CpsLevel.WARNING, metrics.level)
    }

    @Test
    fun testCpsCriticalAndInvalidDuration() {
        val fast = CpsCalculator.calculate("Bu çok uzun ve hızlı bir altyazı satırıdır.", 0L, 1_000L)
        assertEquals(CpsLevel.CRITICAL, fast.level)

        val invalid = CpsCalculator.calculate("Metin", 2_000L, 2_000L)
        assertEquals(CpsLevel.INVALID, invalid.level)
    }

    @Test
    fun testAssTagMaskingRoundTrip() {
        val original = "{\\an7\\pos(100,50)}Hello\\N{\\i1}world{\\i0}!"
        val (masked, mappings) = CpsCalculator.maskAssTags(original)
        assertFalse(masked.contains("{\\an7"))
        assertFalse(masked.contains("\\N"))
        val restored = CpsCalculator.unmaskAssTags(masked, mappings)
        assertEquals(original, restored)
    }

    @Test
    fun testAssTagCountIntegrity() {
        assertEquals(2, CpsCalculator.countAssTagBlocks("{\\an8}Test {\\i1}line"))
        assertEquals(0, CpsCalculator.countAssTagBlocks("Plain SRT subtitle"))
    }
}
