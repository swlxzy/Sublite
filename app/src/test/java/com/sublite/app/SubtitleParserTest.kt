package com.sublite.app

import com.sublite.app.model.AssStyle
import com.sublite.app.model.SubtitleFormat
import com.sublite.app.parser.SubtitleParser
import com.sublite.app.ui.parseAssCueForRender
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream

class SubtitleParserTest {

    @Test
    fun testSrtNumberlessAndTurkishAndCrlfAndBom() {
        val raw = "\uFEFF00:00:01,500 --> 00:00:03,200\r\nMerhaba Dünya!\r\nİkinci satır şğiüöç\r\n\r\n2\r\n00:00:04,000 --> 00:00:05,000\r\nTest son"
        val (meta, cues) = SubtitleParser.parse(raw.byteInputStream(), "test.srt")
        assertEquals(SubtitleFormat.SRT, meta.format)
        assertEquals(2, cues.size)
        assertEquals("Merhaba Dünya!\nİkinci satır şğiüöç", cues[0].text)
        assertEquals(1500L, cues[0].startMs)
        assertEquals("Test son", cues[1].text)
    }

    @Test
    fun testSrtCorruptedTimestampReportedNotZeroed() {
        val raw = "1\n99:99:99,000 --> 00:00:05,000\nBozuk\n\n2\n00:00:06,000 --> 00:00:08,000\nSağlam"
        val (meta, cues) = SubtitleParser.parse(raw.byteInputStream(), "bad.srt")
        assertEquals(1, cues.size)
        assertEquals(1, meta.parseReport.errorCount)
        assertEquals("Sağlam", cues[0].text)
    }

    @Test
    fun test30000LineSrtRoundTripPerformance() {
        val sb = StringBuilder(30_000 * 60)
        for (i in 1..30_000) {
            val s = i * 1000L
            val e = s + 800L
            sb.append(i).append('\n')
            sb.append(SubtitleParser.formatSrtTime(s)).append(" --> ").append(SubtitleParser.formatSrtTime(e)).append('\n')
            sb.append("Satır ").append(i).append(" Türkçe içerik\n\n")
        }
        val (meta, cues) = SubtitleParser.parse(sb.toString().byteInputStream(), "big30k.srt")
        assertEquals(30_000, cues.size)
        assertEquals(0, meta.parseReport.errorCount)

        val out = ByteArrayOutputStream()
        SubtitleParser.writeSrt(out, cues)
        val (_, reParsed) = SubtitleParser.parse(out.toByteArray().inputStream(), "re.srt")
        assertEquals(30_000, reParsed.size)
        assertEquals(cues[29_999].text, reParsed[29_999].text)
    }

    @Test
    fun testAssLosslessRoundTripWithCommentsAndNonStandardColumns() {
        val raw = """[Script Info]
Title: Test
PlayResX: 1280
PlayResY: 720

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, OutlineColour, Bold, Alignment
Style: Default,Arial,48,&H00FFFFFF,&H00000000,0,2

[Events]
Format: Layer, Text, Start, End, CustomCol
Comment: 0,Bu bir yorumdur,0:00:01.00,0:00:02.00,ozel_deger
Dialogue: 1,{\an7\pos(100,50)}Merhaba, Dünya!,0:00:05.00,0:00:08.00,abc
""".trimIndent()

        val (meta, cues) = SubtitleParser.parse(raw.byteInputStream(), "custom.ass")
        assertEquals(2, cues.size)
        assertEquals("Comment", cues[0].eventType)
        assertEquals("Dialogue", cues[1].eventType)
        assertEquals("{\\an7\\pos(100,50)}Merhaba, Dünya!", cues[1].text)
        assertEquals(5000L, cues[1].startMs)

        // Modify only line 1 and export -> line 0 Comment & CustomCol must remain intact
        val modified = cues.toMutableList()
        modified[1] = modified[1].copy(text = "{\\an7}Yeni", isModified = true)
        val out = ByteArrayOutputStream()
        SubtitleParser.writeAss(out, modified, meta)
        val exported = out.toString(Charsets.UTF_8.name())
        assertTrue(exported.contains("Comment: 0,Bu bir yorumdur,0:00:01.00,0:00:02.00,ozel_deger"))
        assertTrue(exported.contains("Dialogue: 1,{\\an7}Yeni,0:00:05.00,0:00:08.00,abc"))
    }

    @Test
    fun testAssTagParsingPosMoveFadAn() {
        val parsed = parseAssCueForRender(
            "{\\an7\\move(10,20,100,200,0,500)\\fad(100,200)\\b1\\fs60}Müzik",
            AssStyle(),
            0.5f
        )
        assertEquals(7, parsed.alignment)
        assertEquals(10f, parsed.moveStartX)
        assertEquals(100f, parsed.moveEndX)
        assertEquals(100L, parsed.fadInMs)
        assertEquals(200L, parsed.fadOutMs)
        assertEquals("Müzik", parsed.annotatedText.text)
    }
}
