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
    fun testCpsEdgeCases() {
        val fast = CpsCalculator.calculate("Bu çok uzun ve hızlı bir altyazı satırıdır.", 0L, 1_000L)
        assertEquals(CpsLevel.CRITICAL, fast.level)

        val zeroDur = CpsCalculator.calculate("Metin", 2_000L, 2_000L)
        assertEquals(CpsLevel.INVALID, zeroDur.level)

        val negDur = CpsCalculator.calculate("Metin", 3_000L, 2_000L)
        assertEquals(CpsLevel.INVALID, negDur.level)

        val tagsOnly = CpsCalculator.calculate("{\\an8\\pos(100,100)}", 0L, 1_000L)
        assertEquals(0, tagsOnly.charCount)
        assertEquals(CpsLevel.NORMAL, tagsOnly.level)

        val lineBreakOnly = CpsCalculator.calculate("\\N\\n", 0L, 1_000L)
        assertEquals(0, lineBreakOnly.charCount)
        assertEquals(CpsLevel.NORMAL, lineBreakOnly.level)

        val hardSpace = CpsCalculator.calculate("a\\hb", 0L, 1_000L)
        assertEquals(3, hardSpace.charCount)
    }

    @Test
    fun testAssTagMaskingRoundTrip() {
        val samples = listOf(
            "{\\an7\\pos(100,50)}Hello\\N{\\i1}world{\\i0}!",
            "{\\clip(0,0,100,100)\\t(0,500,\\alpha&HFF&)}Efektli şğiüöç",
            "{\\fnRoboto\\fe162}Türkçe\\hkarakter\\nTest",
            "{\\p1}m 0 0 l 100 0 100 100 0 100{\\p0}",
            "Düz SRT satırı"
        )
        for (original in samples) {
            val (masked, mappings) = CpsCalculator.maskAssTags(original)
            assertFalse("Tags leaked in $masked", masked.contains("{\\"))
            assertFalse("\\N leaked in $masked", masked.contains("\\N"))
            assertFalse("\\n leaked in $masked", masked.contains("\\n"))
            assertFalse("\\h leaked in $masked", masked.contains("\\h"))
            val restored = CpsCalculator.unmaskAssTags(masked, mappings)
            assertEquals(original, restored)
        }
    }

    @Test
    fun testFindUnsupportedAssTags() {
        val complex = "{\\clip(0,0,50,50)\\t(0,300,\\fscx120)\\fnArial\\fe162\\p1}Test"
        val found = CpsCalculator.findUnsupportedAssTags(complex)
        assertTrue(found.contains("\\clip"))
        assertTrue(found.contains("\\t(...)"))
        assertTrue(found.contains("\\fn"))
        assertTrue(found.contains("\\fe"))
        assertTrue(found.contains("\\p1"))

        val iclipOnly = "{\\iclip(0,0,50,50)}Mask"
        assertEquals(listOf("\\iclip"), CpsCalculator.findUnsupportedAssTags(iclipOnly))

        assertTrue(CpsCalculator.findUnsupportedAssTags("{\\an8\\pos(10,10)}Basit").isEmpty())
    }

    @Test
    fun testAssTagCountIntegrity() {
        assertEquals(2, CpsCalculator.countAssTagBlocks("{\\an8}Test {\\i1}line"))
        assertEquals(0, CpsCalculator.countAssTagBlocks("Plain SRT subtitle"))
    }
}
