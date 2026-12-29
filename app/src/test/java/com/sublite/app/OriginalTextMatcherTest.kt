package com.sublite.app

import com.sublite.app.model.SubtitleCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OriginalTextMatcherTest {

    @Test
    fun overlappingAssAndDialogueKeepDistinctOriginalTexts() {
        val originalCues = listOf(
            SubtitleCue(
                id = 1L,
                startMs = 1000L,
                endMs = 3000L,
                text = "{\\pos(640,120)\\fad(100,100)}EPISODE TITLE",
                style = "Sign",
                layer = "1"
            ),
            SubtitleCue(
                id = 2L,
                startMs = 1000L,
                endMs = 3000L,
                text = "Hello world!",
                style = "Default",
                layer = "0"
            )
        )
        val translatedCues = listOf(
            SubtitleCue(
                id = 1L,
                startMs = 1000L,
                endMs = 3000L,
                text = "{\\pos(640,120)\\fad(100,100)}BÖLÜM BAŞLIĞI",
                style = "Sign",
                layer = "1"
            ),
            SubtitleCue(
                id = 2L,
                startMs = 1000L,
                endMs = 3000L,
                text = "Merhaba dünya!",
                style = "Default",
                layer = "0"
            )
        )

        assertEquals(
            "{\\pos(640,120)\\fad(100,100)}EPISODE TITLE",
            OriginalTextMatcher.findOriginalText(translatedCues, 0, originalCues)
        )
        assertEquals(
            "Hello world!",
            OriginalTextMatcher.findOriginalText(translatedCues, 1, originalCues)
        )
    }

    @Test
    fun fiveSimultaneousCuesWithSameStyleAndDifferentIdsDoNotDuplicate() {
        val orig = (1..5).map { i ->
            SubtitleCue(
                id = i.toLong(),
                startMs = 1000L,
                endMs = 2000L,
                text = "Original line $i",
                style = "Default",
                layer = "0"
            )
        }
        val edited = (1..5).map { i ->
            SubtitleCue(
                id = i.toLong(),
                startMs = 1000L,
                endMs = 2000L,
                text = "Translated line $i",
                style = "Default",
                layer = "0"
            )
        }

        for (i in 0 until 5) {
            assertEquals(
                "Original line ${i + 1}",
                OriginalTextMatcher.findOriginalText(edited, i, orig)
            )
        }
    }

    @Test
    fun extraCueAtSameTimestampDoesNotCopyPeerOriginalText() {
        val orig = listOf(
            SubtitleCue(id = 1L, startMs = 1000L, endMs = 3000L, text = "Only original", style = "Default")
        )
        val edited = listOf(
            SubtitleCue(id = 1L, startMs = 1000L, endMs = 3000L, text = "Translated", style = "Default"),
            SubtitleCue(id = 99L, startMs = 1000L, endMs = 3000L, text = "{\\pos(10,10)}Extra sign", style = "Sign")
        )

        assertEquals("Only original", OriginalTextMatcher.findOriginalText(edited, 0, orig))
        assertNull(OriginalTextMatcher.findOriginalText(edited, 1, orig))
    }
}
