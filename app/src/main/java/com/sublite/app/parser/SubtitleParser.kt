package com.sublite.app.parser

import androidx.compose.ui.graphics.Color
import com.sublite.app.model.AssScriptInfo
import com.sublite.app.model.AssStyle
import com.sublite.app.model.ParseReport
import com.sublite.app.model.SubtitleCue
import com.sublite.app.model.SubtitleDocumentMetadata
import com.sublite.app.model.SubtitleFormat
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.Locale

object SubtitleParser {

    private val srtTimeRegex = Regex(
        "^(\\d{1,2}):(\\d{2}):(\\d{2})[,.](\\d{1,3})\\s*-->\\s*(\\d{1,2}):(\\d{2}):(\\d{2})[,.](\\d{1,3})(?:\\s+.*)?$"
    )
    private val digitsOnlyRegex = Regex("^\\d+$")
    private val fallbackCharsets: List<Charset> = listOfNotNull(
        runCatching { Charset.forName("windows-1254") }.getOrNull(),
        runCatching { Charset.forName("Shift_JIS") }.getOrNull(),
        runCatching { Charset.forName("windows-1251") }.getOrNull(),
        runCatching { Charset.forName("GB18030") }.getOrNull()
    )

    private fun decodeWithFallback(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        // Detect BOMs first
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte()
        ) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        // Strict UTF-8 check
        try {
            val decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            return decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: Exception) {
            // Try common regional encodings strictly before lossy fallback
        }
        for (cs in fallbackCharsets) {
            try {
                val decoder = cs.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                return decoder.decode(ByteBuffer.wrap(bytes)).toString()
            } catch (_: Exception) {
            }
        }
        return String(bytes, fallbackCharsets.firstOrNull() ?: Charsets.ISO_8859_1)
    }

    fun parseAssColor(raw: String, fallback: Color = Color.White): Color {
        val cleaned = raw.trim()
            .removePrefix("&H")
            .removePrefix("&h")
            .removeSuffix("&")
            .trim()
        if (cleaned.isEmpty()) return fallback
        val value = cleaned.toLongOrNull(16) ?: return fallback
        val b = ((value) and 0xFF).toInt()
        val g = ((value shr 8) and 0xFF).toInt()
        val r = ((value shr 16) and 0xFF).toInt()
        val aRaw = if (cleaned.length > 6) ((value shr 24) and 0xFF).toInt() else 0
        val alpha = 255 - aRaw.coerceIn(0, 255)
        return Color(red = r, green = g, blue = b, alpha = alpha)
    }

    fun parse(
        inputStream: InputStream,
        fileName: String
    ): Pair<SubtitleDocumentMetadata, List<SubtitleCue>> {
        val rawBytes = inputStream.readBytes()
        val decodedText = decodeWithFallback(rawBytes)
        val rawLines = BufferedReader(java.io.StringReader(decodedText)).readLines().toMutableList()
        if (rawLines.isNotEmpty() && rawLines[0].startsWith("\uFEFF")) {
            rawLines[0] = rawLines[0].removePrefix("\uFEFF")
        }

        val isSsa = fileName.endsWith(".ssa", ignoreCase = true) ||
            rawLines.any { it.trim().equals("[V4 Styles]", ignoreCase = true) }
        val isAss = isSsa ||
            fileName.endsWith(".ass", ignoreCase = true) ||
            rawLines.any { it.trim().equals("[Events]", ignoreCase = true) }

        return if (isAss) {
            parseAss(rawLines, fileName, if (isSsa) SubtitleFormat.SSA else SubtitleFormat.ASS)
        } else {
            parseSrt(rawLines, fileName)
        }
    }

    private fun parseSrt(
        lines: List<String>,
        fileName: String
    ): Pair<SubtitleDocumentMetadata, List<SubtitleCue>> {
        val cues = ArrayList<SubtitleCue>(1024)
        val warnings = ArrayList<String>()
        var errorCount = 0
        var i = 0
        var nextId = 1L
        val n = lines.size

        while (i < n) {
            while (i < n && lines[i].isBlank()) i++
            if (i >= n) break

            val firstLine = lines[i].trim()
            val timeOnFirst = srtTimeRegex.matchEntire(firstLine)
            val timeMatch = if (timeOnFirst != null) {
                // Numberless SRT block: first line is already the timestamp
                i++
                timeOnFirst
            } else if (digitsOnlyRegex.matches(firstLine)) {
                // Standard numbered SRT block
                i++
                if (i >= n) {
                    errorCount++
                    warnings.add("Satır ${i}: Numara sonrası zaman satırı eksik")
                    break
                }
                val match = srtTimeRegex.matchEntire(lines[i].trim())
                if (match == null) {
                    errorCount++
                    warnings.add("Satır ${i + 1}: Geçersiz SRT zaman damgası '${lines[i].trim()}'")
                    while (i < n && lines[i].isNotBlank()) i++
                    continue
                }
                i++
                match
            } else {
                // Corrupted block header
                errorCount++
                warnings.add("Satır ${i + 1}: Beklenmeyen SRT başlığı '$firstLine'")
                while (i < n && lines[i].isNotBlank()) i++
                continue
            }

            val startMs = parseTimePartsSafe(
                timeMatch.groupValues[1],
                timeMatch.groupValues[2],
                timeMatch.groupValues[3],
                timeMatch.groupValues[4].padEnd(3, '0').take(3)
            )
            val endMs = parseTimePartsSafe(
                timeMatch.groupValues[5],
                timeMatch.groupValues[6],
                timeMatch.groupValues[7],
                timeMatch.groupValues[8].padEnd(3, '0').take(3)
            )

            if (startMs == null || endMs == null) {
                errorCount++
                warnings.add("Satır ${i}: Zaman değeri aralık dışı")
                while (i < n && lines[i].isNotBlank()) i++
                continue
            }

            val textBuilder = StringBuilder()
            while (i < n && lines[i].isNotBlank()) {
                if (textBuilder.isNotEmpty()) textBuilder.append('\n')
                textBuilder.append(lines[i])
                i++
            }

            cues.add(
                SubtitleCue(
                    id = nextId++,
                    startMs = startMs,
                    endMs = endMs,
                    text = textBuilder.toString()
                )
            )
        }

        return SubtitleDocumentMetadata(
            fileName = fileName,
            format = SubtitleFormat.SRT,
            parseReport = ParseReport(
                totalRead = cues.size,
                errorCount = errorCount,
                warnings = warnings.take(20)
            )
        ) to cues
    }

    private fun parseAss(
        lines: List<String>,
        fileName: String,
        format: SubtitleFormat
    ): Pair<SubtitleDocumentMetadata, List<SubtitleCue>> {
        val headerLines = ArrayList<String>()
        var formatCols = if (format == SubtitleFormat.SSA) {
            listOf("Marked", "Start", "End", "Style", "Name", "MarginL", "MarginR", "MarginV", "Effect", "Text")
        } else {
            listOf("Layer", "Start", "End", "Style", "Name", "MarginL", "MarginR", "MarginV", "Effect", "Text")
        }
        var styleCols = listOf(
            "Name", "Fontname", "Fontsize", "PrimaryColour", "SecondaryColour",
            "OutlineColour", "BackColour", "Bold", "Italic", "Underline", "StrikeOut",
            "ScaleX", "ScaleY", "Spacing", "Angle", "BorderStyle", "Outline", "Shadow",
            "Alignment", "MarginL", "MarginR", "MarginV", "Encoding"
        )
        var playResX = 1920f
        var playResY = 1080f
        var wrapStyle = 0
        val stylesMap = HashMap<String, AssStyle>()
        val cues = ArrayList<SubtitleCue>(4096)
        val warnings = ArrayList<String>()
        var errorCount = 0
        var section = ""
        var nextId = 1L

        for ((lineIdx, rawLine) in lines.withIndex()) {
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                section = trimmed.lowercase(Locale.ROOT)
                if (section != "[events]") {
                    headerLines.add(rawLine)
                }
                continue
            }

            if (section != "[events]") {
                headerLines.add(rawLine)
                if (section == "[script info]") {
                    when {
                        trimmed.startsWith("PlayResX:", ignoreCase = true) ->
                            trimmed.substringAfter(":").trim().toFloatOrNull()?.let { if (it > 0f) playResX = it }
                        trimmed.startsWith("PlayResY:", ignoreCase = true) ->
                            trimmed.substringAfter(":").trim().toFloatOrNull()?.let { if (it > 0f) playResY = it }
                        trimmed.startsWith("WrapStyle:", ignoreCase = true) ->
                            trimmed.substringAfter(":").trim().toIntOrNull()?.let { wrapStyle = it }
                    }
                } else if (section.contains("styles")) {
                    if (trimmed.startsWith("Format:", ignoreCase = true)) {
                        styleCols = trimmed.substringAfter(":").split(",").map { it.trim() }
                    } else if (trimmed.startsWith("Style:", ignoreCase = true)) {
                        val parts = trimmed.substringAfter(":").split(",")
                        fun scol(name: String): String {
                            val idx = styleCols.indexOfFirst { it.equals(name, ignoreCase = true) }
                            return if (idx in parts.indices) parts[idx].trim() else ""
                        }
                        val styleName = scol("Name").ifEmpty { "Default" }
                        stylesMap[styleName] = AssStyle(
                            name = styleName,
                            fontName = scol("Fontname").ifEmpty { "Arial" },
                            fontSize = scol("Fontsize").toFloatOrNull() ?: 54f,
                            primaryColor = parseAssColor(scol("PrimaryColour"), Color.White),
                            secondaryColor = parseAssColor(scol("SecondaryColour"), Color.Red),
                            outlineColor = parseAssColor(scol("OutlineColour"), Color.Black),
                            backColor = parseAssColor(scol("BackColour"), Color(0x64000000)),
                            bold = scol("Bold").toIntOrNull()?.let { it != 0 } ?: false,
                            italic = scol("Italic").toIntOrNull()?.let { it != 0 } ?: false,
                            underline = scol("Underline").toIntOrNull()?.let { it != 0 } ?: false,
                            strikeOut = scol("StrikeOut").toIntOrNull()?.let { it != 0 } ?: false,
                            scaleX = scol("ScaleX").toFloatOrNull() ?: 100f,
                            scaleY = scol("ScaleY").toFloatOrNull() ?: 100f,
                            spacing = scol("Spacing").toFloatOrNull() ?: 0f,
                            angle = scol("Angle").toFloatOrNull() ?: 0f,
                            borderStyle = scol("BorderStyle").toIntOrNull() ?: 1,
                            outline = scol("Outline").toFloatOrNull() ?: 2f,
                            shadow = scol("Shadow").toFloatOrNull() ?: 1f,
                            alignment = scol("Alignment").toIntOrNull()?.coerceIn(1, 9) ?: 2,
                            marginL = scol("MarginL").toIntOrNull() ?: 20,
                            marginR = scol("MarginR").toIntOrNull() ?: 20,
                            marginV = scol("MarginV").toIntOrNull() ?: 30
                        )
                    }
                }
                continue
            }

            if (trimmed.isEmpty()) continue
            if (trimmed.startsWith(";")) {
                // Preserve semicolon comment inside [Events] as raw Comment-like entry
                cues.add(
                    SubtitleCue(
                        id = nextId++,
                        startMs = 0L,
                        endMs = 0L,
                        text = rawLine,
                        eventType = ";",
                        rawLine = rawLine
                    )
                )
                continue
            }

            if (trimmed.startsWith("Format:", ignoreCase = true)) {
                val cols = trimmed.substringAfter(":").split(",").map { it.trim() }
                if (cols.isNotEmpty()) formatCols = cols
                continue
            }

            val colonIdx = rawLine.indexOf(':')
            if (colonIdx <= 0) {
                errorCount++
                warnings.add("Satır ${lineIdx + 1}: Geçersiz ASS Event satırı")
                continue
            }

            val eventType = rawLine.substring(0, colonIdx).trim()
            val payload = rawLine.substring(colonIdx + 1).trimStart()
            val parts = splitAssEventFields(payload, formatCols)

            fun col(name: String, default: String = ""): String {
                val idx = formatCols.indexOfFirst { it.equals(name, ignoreCase = true) }
                return if (idx in parts.indices) parts[idx].trim() else default
            }

            val textIdx = formatCols.indexOfFirst { it.equals("Text", ignoreCase = true) }
            val textVal = if (textIdx in parts.indices) parts[textIdx] else parts.lastOrNull().orEmpty()

            val startRaw = col("Start")
            val endRaw = col("End")
            val startMs = parseAssTimeSafe(startRaw)
            val endMs = parseAssTimeSafe(endRaw)

            if (startMs == null || endMs == null) {
                if (eventType.equals("Dialogue", ignoreCase = true)) {
                    errorCount++
                    warnings.add("Satır ${lineIdx + 1}: Geçersiz ASS zamanı ($startRaw -> $endRaw)")
                }
            }

            cues.add(
                SubtitleCue(
                    id = nextId++,
                    startMs = startMs ?: 0L,
                    endMs = endMs ?: 0L,
                    text = textVal,
                    eventType = eventType,
                    layer = col("Layer", col("Marked", "0")),
                    style = col("Style", "Default"),
                    name = col("Name", ""),
                    marginL = col("MarginL", "0"),
                    marginR = col("MarginR", "0"),
                    marginV = col("MarginV", "0"),
                    effect = col("Effect", ""),
                    rawFields = parts,
                    rawLine = rawLine,
                    isModified = false
                )
            )
        }

        // NOTE: Do NOT re-sort ASS cues by startMs! Preserve original line order losslessly.
        return SubtitleDocumentMetadata(
            fileName = fileName,
            format = format,
            assHeaderLines = headerLines,
            assFormatColumns = formatCols,
            scriptInfo = AssScriptInfo(playResX = playResX, playResY = playResY, wrapStyle = wrapStyle),
            styles = stylesMap,
            parseReport = ParseReport(
                totalRead = cues.size,
                errorCount = errorCount,
                warnings = warnings.take(20)
            )
        ) to cues
    }

    /**
     * Safely splits ASS event payload even if `Text` is NOT the last column.
     */
    private fun splitAssEventFields(payload: String, formatCols: List<String>): List<String> {
        val textIdx = formatCols.indexOfFirst { it.equals("Text", ignoreCase = true) }
        if (textIdx == -1 || textIdx == formatCols.lastIndex) {
            return payload.split(",", limit = formatCols.size)
        }
        // Text is in the middle: split left-to-right up to textIdx, and right-to-left for trailing columns
        val trailingCount = formatCols.size - 1 - textIdx
        val result = MutableList(formatCols.size) { "" }
        var start = 0
        for (c in 0 until textIdx) {
            val comma = payload.indexOf(',', start)
            if (comma == -1) {
                result[c] = payload.substring(start)
                return result
            }
            result[c] = payload.substring(start, comma)
            start = comma + 1
        }
        var end = payload.length
        for (c in formatCols.lastIndex downTo (textIdx + 1)) {
            val comma = payload.lastIndexOf(',', end - 1)
            if (comma < start) break
            result[c] = payload.substring(comma + 1, end)
            end = comma
        }
        result[textIdx] = if (end >= start) payload.substring(start, end) else ""
        return result
    }

    fun writeSrt(outputStream: OutputStream, cues: List<SubtitleCue>) {
        BufferedWriter(OutputStreamWriter(outputStream, Charsets.UTF_8)).use { writer ->
            var seq = 1
            for (cue in cues) {
                if (!cue.isDialogue) continue
                writer.write("${seq++}\n")
                writer.write("${formatSrtTime(cue.startMs)} --> ${formatSrtTime(cue.endMs)}\n")
                val normalizedText = cue.text.replace("\\N", "\n").replace("\\n", "\n")
                writer.write("$normalizedText\n\n")
            }
        }
    }

    fun writeAss(
        outputStream: OutputStream,
        cues: List<SubtitleCue>,
        metadata: SubtitleDocumentMetadata,
        fallbackPlayResX: Int = 1920,
        fallbackPlayResY: Int = 1080
    ) {
        BufferedWriter(OutputStreamWriter(outputStream, Charsets.UTF_8)).use { writer ->
            if (metadata.assHeaderLines.isNotEmpty()) {
                metadata.assHeaderLines.forEach { line ->
                    writer.write(line)
                    writer.write("\n")
                }
            } else {
                val resX = if (fallbackPlayResX > 0) fallbackPlayResX else 1920
                val resY = if (fallbackPlayResY > 0) fallbackPlayResY else 1080
                writer.write(
                    DEFAULT_ASS_HEADER
                        .replace("PlayResX: 1920", "PlayResX: $resX")
                        .replace("PlayResY: 1080", "PlayResY: $resY")
                )
                writer.write("\n")
            }

            writer.write("[Events]\n")
            val cols = metadata.assFormatColumns
            writer.write("Format: ${cols.joinToString(", ")}\n")

            for (cue in cues) {
                if (cue.eventType == ";") {
                    writer.write(cue.rawLine ?: cue.text)
                    writer.write("\n")
                    continue
                }
                // If untouched and rawLine exists, write exact original line!
                if (!cue.isModified && cue.rawLine != null) {
                    writer.write(cue.rawLine)
                    writer.write("\n")
                    continue
                }
                val values = cols.mapIndexed { idx, col ->
                    when (col.lowercase(Locale.ROOT)) {
                        "layer", "marked" -> cue.layer
                        "start" -> formatAssTime(cue.startMs)
                        "end" -> formatAssTime(cue.endMs)
                        "style" -> cue.style
                        "name" -> cue.name
                        "marginl" -> cue.marginL
                        "marginr" -> cue.marginR
                        "marginv" -> cue.marginV
                        "effect" -> cue.effect
                        "text" -> cue.text.replace("\n", "\\N")
                        else -> if (idx in cue.rawFields.indices) cue.rawFields[idx] else ""
                    }
                }
                writer.write("${cue.eventType}: ${values.joinToString(",")}\n")
            }
        }
    }

    fun formatSrtTime(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000
        val minutes = (safe % 3_600_000) / 60_000
        val seconds = (safe % 60_000) / 1_000
        val millis = safe % 1_000
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }

    fun formatAssTime(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000
        val minutes = (safe % 3_600_000) / 60_000
        val seconds = (safe % 60_000) / 1_000
        val centis = (safe % 1_000) / 10
        return String.format(Locale.US, "%d:%02d:%02d.%02d", hours, minutes, seconds, centis)
    }

    fun parseFlexibleTime(input: String): Long? {
        val trimmed = input.trim()
        val srt = Regex("^(\\d{1,2}):(\\d{2}):(\\d{2})[,.](\\d{1,3})$").matchEntire(trimmed)
        if (srt != null) {
            val rawFrac = srt.groupValues[4]
            val ms = if (rawFrac.length == 2) {
                // Centisecond (ASS-like) or 2-digit ms: treat 2 digits as centiseconds * 10
                (rawFrac.toLongOrNull() ?: return null) * 10L
            } else {
                rawFrac.padEnd(3, '0').take(3).toLongOrNull() ?: return null
            }
            val h = srt.groupValues[1].toLongOrNull() ?: return null
            val m = srt.groupValues[2].toLongOrNull() ?: return null
            val s = srt.groupValues[3].toLongOrNull() ?: return null
            if (m > 59 || s > 59) return null
            return h * 3_600_000L + m * 60_000L + s * 1_000L + ms
        }
        return null
    }

    private fun parseAssTimeSafe(raw: String): Long? {
        val parts = raw.trim().split(":", ".")
        if (parts.size < 4) return null
        val h = parts[0].toLongOrNull() ?: return null
        val m = parts[1].toLongOrNull() ?: return null
        val s = parts[2].toLongOrNull() ?: return null
        val cs = parts[3].padEnd(2, '0').take(2).toLongOrNull() ?: return null
        if (m !in 0..59 || s !in 0..59) return null
        return h * 3_600_000L + m * 60_000L + s * 1_000L + cs * 10L
    }

    private fun parseTimePartsSafe(h: String, m: String, s: String, ms: String): Long? {
        val hh = h.toLongOrNull() ?: return null
        val mm = m.toLongOrNull() ?: return null
        val ss = s.toLongOrNull() ?: return null
        val mss = ms.toLongOrNull() ?: return null
        if (mm !in 0..59 || ss !in 0..59) return null
        return hh * 3_600_000L + mm * 60_000L + ss * 1_000L + mss
    }

    private const val DEFAULT_ASS_HEADER = """[Script Info]
Title: SubLite Export
ScriptType: v4.00+
WrapStyle: 0
ScaledBorderAndShadow: yes
PlayResX: 1920
PlayResY: 1080

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Default,Arial,54,&H00FFFFFF,&H000000FF,&H00000000,&H64000000,0,0,0,0,100,100,0,0,1,2,1,2,20,20,30,1
"""
}
