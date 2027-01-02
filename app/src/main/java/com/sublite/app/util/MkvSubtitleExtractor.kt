package com.sublite.app.util

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets

data class EmbeddedSubtitleTrack(
    val trackNumber: Long,
    val codecId: String,
    val language: String,
    val name: String,
    val codecPrivate: ByteArray = ByteArray(0)
) {
    val extension: String
        get() = when {
            codecId.equals("S_TEXT/ASS", ignoreCase = true) -> "ass"
            codecId.equals("S_TEXT/SSA", ignoreCase = true) -> "ssa"
            else -> "srt"
        }

    val mimeType: String
        get() = when (extension) {
            "ass", "ssa" -> "text/plain"
            else -> "application/x-subrip"
        }

    val displayLabel: String
        get() {
            val parts = mutableListOf<String>()
            if (name.isNotBlank()) parts.add(name)
            if (language.isNotBlank()) parts.add(language.uppercase())
            parts.add(extension.uppercase())
            return parts.joinToString(" • ").ifBlank { "Track #$trackNumber (${extension.uppercase()})" }
        }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EmbeddedSubtitleTrack) return false
        return trackNumber == other.trackNumber &&
            codecId == other.codecId &&
            language == other.language &&
            name == other.name
    }

    override fun hashCode(): Int {
        var result = trackNumber.hashCode()
        result = 31 * result + codecId.hashCode()
        result = 31 * result + language.hashCode()
        result = 31 * result + name.hashCode()
        return result
    }
}

/**
 * Pure Kotlin streaming Matroska (MKV/WebM) embedded text subtitle extractor.
 * Supports S_TEXT/UTF8 (SRT), S_TEXT/ASS, and S_TEXT/SSA tracks from content:// URIs.
 */
object MkvSubtitleExtractor {

    private const val ID_EBML = 0x1A45DFA3L
    private const val ID_SEGMENT = 0x18538067L
    private const val ID_INFO = 0x1549A966L
    private const val ID_TIMESTAMP_SCALE = 0x2AD7B1L
    private const val ID_TRACKS = 0x1654AE6BL
    private const val ID_TRACK_ENTRY = 0xAEL
    private const val ID_TRACK_NUMBER = 0xD7L
    private const val ID_TRACK_TYPE = 0x83L
    private const val ID_LANGUAGE = 0x22B59CL
    private const val ID_LANGUAGE_BCP47 = 0x22B59DL
    private const val ID_NAME = 0x536EL
    private const val ID_CODEC_ID = 0x86L
    private const val ID_CODEC_PRIVATE = 0x63A2L
    private const val ID_CLUSTER = 0x1F43B675L
    private const val ID_CLUSTER_TIMESTAMP = 0xE7L
    private const val ID_SIMPLE_BLOCK = 0xA3L
    private const val ID_BLOCK_GROUP = 0xA0L
    private const val ID_BLOCK = 0xA1L
    private const val ID_BLOCK_DURATION = 0x9BL

    private const val TRACK_TYPE_SUBTITLE = 0x11L
    private const val UNKNOWN_SIZE = -1L

    fun listTracks(context: Context, videoUri: Uri): Result<List<EmbeddedSubtitleTrack>> = runCatching {
        context.contentResolver.openInputStream(videoUri)?.use { raw ->
            val input = BufferedInputStream(raw, 64 * 1024)
            val ebmlHeader = readElementHeader(input)
                ?: throw IllegalStateException("Dosya okunamadı veya boş")
            if (ebmlHeader.id != ID_EBML) {
                throw IllegalStateException("Sadece MKV/WebM (Matroska) dosyalarından doğrudan ayıklama desteklenir")
            }
            if (ebmlHeader.size >= 0) skipFully(input, ebmlHeader.size)

            val tracks = mutableListOf<EmbeddedSubtitleTrack>()
            while (true) {
                val segHeader = readElementHeader(input) ?: break
                if (segHeader.id == ID_SEGMENT) {
                    val segEnd = if (segHeader.size >= 0) segHeader.size else Long.MAX_VALUE
                    var consumed = 0L
                    while (consumed < segEnd) {
                        val el = readElementHeader(input) ?: break
                        consumed += el.headerBytes
                        if (el.id == ID_TRACKS) {
                            if (el.size >= 0) {
                                tracks.addAll(parseTracks(input, el.size))
                                consumed += el.size
                            }
                            break
                        } else if (el.id == ID_CLUSTER) {
                            // Tracks usually appear before clusters; stop scanning if reached
                            break
                        } else {
                            if (el.size >= 0) {
                                skipFully(input, el.size)
                                consumed += el.size
                            } else {
                                break
                            }
                        }
                    }
                    break
                } else {
                    if (segHeader.size >= 0) skipFully(input, segHeader.size) else break
                }
            }
            tracks
        } ?: throw IllegalStateException("Video dosyası açılamadı")
    }

    fun extractTrack(
        context: Context,
        videoUri: Uri,
        targetTrack: EmbeddedSubtitleTrack,
        output: OutputStream
    ): Result<Int> = runCatching {
        val entries = mutableListOf<SubtitleBlock>()
        var timestampScaleNs = 1_000_000L // default 1ms
        var codecPrivateBytes = targetTrack.codecPrivate

        context.contentResolver.openInputStream(videoUri)?.use { raw ->
            val input = BufferedInputStream(raw, 128 * 1024)
            val ebmlHeader = readElementHeader(input)
                ?: throw IllegalStateException("Dosya okunamadı")
            if (ebmlHeader.id != ID_EBML) {
                throw IllegalStateException("Desteklenmeyen video formatı (MKV/WebM gerekli)")
            }
            if (ebmlHeader.size >= 0) skipFully(input, ebmlHeader.size)

            while (true) {
                val segHeader = readElementHeader(input) ?: break
                if (segHeader.id == ID_SEGMENT) {
                    val segEnd = if (segHeader.size >= 0) segHeader.size else Long.MAX_VALUE
                    var consumed = 0L
                    while (consumed < segEnd) {
                        val el = readElementHeader(input) ?: break
                        consumed += el.headerBytes
                        when (el.id) {
                            ID_INFO -> {
                                if (el.size >= 0) {
                                    timestampScaleNs = parseInfoTimestampScale(input, el.size)
                                    consumed += el.size
                                } else {
                                    break
                                }
                            }
                            ID_TRACKS -> {
                                if (el.size >= 0) {
                                    val found = parseTracks(input, el.size)
                                    val matched = found.firstOrNull { it.trackNumber == targetTrack.trackNumber }
                                    if (matched != null && matched.codecPrivate.isNotEmpty()) {
                                        codecPrivateBytes = matched.codecPrivate
                                    }
                                    consumed += el.size
                                } else {
                                    break
                                }
                            }
                            ID_CLUSTER -> {
                                val clusterRead = parseCluster(
                                    input = input,
                                    clusterSize = el.size,
                                    targetTrackNumber = targetTrack.trackNumber,
                                    timestampScaleNs = timestampScaleNs,
                                    out = entries
                                )
                                if (el.size >= 0) {
                                    consumed += el.size
                                } else {
                                    consumed += clusterRead
                                }
                            }
                            else -> {
                                if (el.size >= 0) {
                                    skipFully(input, el.size)
                                    consumed += el.size
                                } else {
                                    break
                                }
                            }
                        }
                    }
                    break
                } else {
                    if (segHeader.size >= 0) skipFully(input, segHeader.size) else break
                }
            }
        } ?: throw IllegalStateException("Video dosyası açılamadı")

        val sorted = entries.sortedBy { it.startMs }
        when (targetTrack.extension) {
            "ass", "ssa" -> writeAss(output, codecPrivateBytes, sorted, isSsa = targetTrack.extension == "ssa")
            else -> writeSrt(output, sorted)
        }
        sorted.size
    }

    private data class SubtitleBlock(
        val startMs: Long,
        val endMs: Long,
        val payload: String
    )

    private fun parseInfoTimestampScale(input: InputStream, size: Long): Long {
        var scale = 1_000_000L
        var read = 0L
        while (read < size) {
            val el = readElementHeader(input) ?: break
            read += el.headerBytes
            if (el.size < 0 || read + el.size > size) break
            if (el.id == ID_TIMESTAMP_SCALE) {
                scale = readUnsignedInt(input, el.size.toInt())
            } else {
                skipFully(input, el.size)
            }
            read += el.size
        }
        if (read < size) skipFully(input, size - read)
        return if (scale > 0L) scale else 1_000_000L
    }

    private fun parseTracks(input: InputStream, size: Long): List<EmbeddedSubtitleTrack> {
        val result = mutableListOf<EmbeddedSubtitleTrack>()
        var read = 0L
        while (read < size) {
            val el = readElementHeader(input) ?: break
            read += el.headerBytes
            if (el.size < 0 || read + el.size > size) break
            if (el.id == ID_TRACK_ENTRY) {
                parseTrackEntry(input, el.size)?.let { result.add(it) }
            } else {
                skipFully(input, el.size)
            }
            read += el.size
        }
        if (read < size) skipFully(input, size - read)
        return result
    }

    private fun parseTrackEntry(input: InputStream, size: Long): EmbeddedSubtitleTrack? {
        var trackNumber = -1L
        var trackType = -1L
        var codecId = ""
        var language = ""
        var languageBcp47 = ""
        var name = ""
        var codecPrivate = ByteArray(0)

        var read = 0L
        while (read < size) {
            val el = readElementHeader(input) ?: break
            read += el.headerBytes
            if (el.size < 0 || read + el.size > size) break
            when (el.id) {
                ID_TRACK_NUMBER -> trackNumber = readUnsignedInt(input, el.size.toInt())
                ID_TRACK_TYPE -> trackType = readUnsignedInt(input, el.size.toInt())
                ID_CODEC_ID -> codecId = readString(input, el.size.toInt())
                ID_LANGUAGE -> language = readString(input, el.size.toInt())
                ID_LANGUAGE_BCP47 -> languageBcp47 = readString(input, el.size.toInt())
                ID_NAME -> name = readString(input, el.size.toInt())
                ID_CODEC_PRIVATE -> codecPrivate = if (el.size <= 512 * 1024) readBytes(input, el.size.toInt()) else {
                    skipFully(input, el.size)
                    ByteArray(0)
                }
                else -> skipFully(input, el.size)
            }
            read += el.size
        }
        if (read < size) skipFully(input, size - read)

        if (trackType != TRACK_TYPE_SUBTITLE || trackNumber <= 0L) return null
        val supported = codecId.equals("S_TEXT/UTF8", ignoreCase = true) ||
            codecId.equals("S_TEXT/ASS", ignoreCase = true) ||
            codecId.equals("S_TEXT/SSA", ignoreCase = true)
        if (!supported) return null

        val finalLang = languageBcp47.ifBlank { language }.let { if (it == "und") "" else it }
        return EmbeddedSubtitleTrack(
            trackNumber = trackNumber,
            codecId = codecId,
            language = finalLang,
            name = name,
            codecPrivate = codecPrivate
        )
    }

    private fun parseCluster(
        input: InputStream,
        clusterSize: Long,
        targetTrackNumber: Long,
        timestampScaleNs: Long,
        out: MutableList<SubtitleBlock>
    ): Long {
        var clusterTimecode = 0L
        var read = 0L
        val limit = if (clusterSize >= 0) clusterSize else Long.MAX_VALUE
        while (read < limit) {
            val el = readElementHeader(input) ?: break
            read += el.headerBytes
            if (el.size < 0) break
            if (clusterSize >= 0 && read + el.size > limit) {
                skipFully(input, (limit - read).coerceAtLeast(0L))
                read = limit
                break
            }
            when (el.id) {
                ID_CLUSTER_TIMESTAMP -> {
                    clusterTimecode = readUnsignedInt(input, el.size.toInt())
                }
                ID_SIMPLE_BLOCK -> {
                    val data = readBytes(input, el.size.toInt())
                    decodeBlock(data, clusterTimecode, 0L, targetTrackNumber, timestampScaleNs)?.let(out::add)
                }
                ID_BLOCK_GROUP -> {
                    parseBlockGroup(input, el.size, clusterTimecode, targetTrackNumber, timestampScaleNs)?.let(out::add)
                }
                else -> {
                    skipFully(input, el.size)
                }
            }
            read += el.size
        }
        return read
    }

    private fun parseBlockGroup(
        input: InputStream,
        size: Long,
        clusterTimecode: Long,
        targetTrackNumber: Long,
        timestampScaleNs: Long
    ): SubtitleBlock? {
        var blockData: ByteArray? = null
        var duration = 0L
        var read = 0L
        while (read < size) {
            val el = readElementHeader(input) ?: break
            read += el.headerBytes
            if (el.size < 0 || read + el.size > size) break
            when (el.id) {
                ID_BLOCK -> blockData = readBytes(input, el.size.toInt())
                ID_BLOCK_DURATION -> duration = readUnsignedInt(input, el.size.toInt())
                else -> skipFully(input, el.size)
            }
            read += el.size
        }
        if (read < size) skipFully(input, size - read)
        val data = blockData ?: return null
        return decodeBlock(data, clusterTimecode, duration, targetTrackNumber, timestampScaleNs)
    }

    private fun decodeBlock(
        data: ByteArray,
        clusterTimecode: Long,
        blockDuration: Long,
        targetTrackNumber: Long,
        timestampScaleNs: Long
    ): SubtitleBlock? {
        if (data.size < 4) return null
        val (trackNum, trackLen) = readVintFromArray(data, 0) ?: return null
        if (trackNum != targetTrackNumber) return null
        if (trackLen + 3 > data.size) return null
        val relTime = ((data[trackLen].toInt() shl 8) or (data[trackLen + 1].toInt() and 0xFF)).toShort().toLong()
        val startRaw = (clusterTimecode + relTime).coerceAtLeast(0L)
        val startMs = (startRaw * timestampScaleNs) / 1_000_000L
        val durMs = if (blockDuration > 0L) (blockDuration * timestampScaleNs) / 1_000_000L else 2000L
        val endMs = (startMs + durMs).coerceAtLeast(startMs + 100L)
        val payload = String(data, trackLen + 3, data.size - (trackLen + 3), StandardCharsets.UTF_8)
            .trimEnd('\u0000')
        if (payload.isEmpty()) return null
        return SubtitleBlock(startMs = startMs, endMs = endMs, payload = payload)
    }

    private fun writeSrt(out: OutputStream, blocks: List<SubtitleBlock>) {
        val writer = out.bufferedWriter(StandardCharsets.UTF_8)
        blocks.forEachIndexed { idx, b ->
            writer.write("${idx + 1}\n")
            writer.write("${formatSrtTime(b.startMs)} --> ${formatSrtTime(b.endMs)}\n")
            writer.write(b.payload.replace("\r\n", "\n").trim())
            writer.write("\n\n")
        }
        writer.flush()
    }

    private fun writeAss(out: OutputStream, codecPrivate: ByteArray, blocks: List<SubtitleBlock>, isSsa: Boolean) {
        val writer = out.bufferedWriter(StandardCharsets.UTF_8)
        val header = if (codecPrivate.isNotEmpty()) {
            String(codecPrivate, StandardCharsets.UTF_8).replace("\r\n", "\n").trimEnd()
        } else {
            if (isSsa) {
                """
                [Script Info]
                ScriptType: v4.00
                PlayResX: 1920
                PlayResY: 1080

                [V4 Styles]
                Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, TertiaryColour, BackColour, Bold, Italic, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, AlphaLevel, Encoding
                Style: Default,Arial,48,16777215,16777215,0,0,0,0,1,2,1,2,20,20,20,0,1

                [Events]
                Format: Marked, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
                """.trimIndent()
            } else {
                """
                [Script Info]
                ScriptType: v4.00+
                PlayResX: 1920
                PlayResY: 1080

                [V4+ Styles]
                Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
                Style: Default,Arial,48,&H00FFFFFF,&H000000FF,&H00000000,&H64000000,0,0,0,0,100,100,0,0,1,2,1,2,20,20,20,1

                [Events]
                Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
                """.trimIndent()
            }
        }
        writer.write(header)
        if (!header.contains("[Events]", ignoreCase = true)) {
            writer.write("\n\n[Events]\nFormat: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text")
        }
        writer.write("\n")

        for (b in blocks) {
            // MKV S_TEXT/ASS payload format: ReadOrder,Layer,Style,Name,MarginL,MarginR,MarginV,Effect,Text
            val parts = b.payload.split(",", limit = 9)
            val start = formatAssTime(b.startMs)
            val end = formatAssTime(b.endMs)
            if (parts.size >= 9) {
                val layer = parts[1].ifBlank { "0" }
                val style = parts[2].ifBlank { "Default" }
                val name = parts[3]
                val mL = parts[4].ifBlank { "0" }
                val mR = parts[5].ifBlank { "0" }
                val mV = parts[6].ifBlank { "0" }
                val effect = parts[7]
                val text = parts[8]
                writer.write("Dialogue: $layer,$start,$end,$style,$name,$mL,$mR,$mV,$effect,$text\n")
            } else {
                writer.write("Dialogue: 0,$start,$end,Default,,0,0,0,,${b.payload}\n")
            }
        }
        writer.flush()
    }

    private fun formatSrtTime(ms: Long): String {
        val totalMs = ms.coerceAtLeast(0L)
        val hours = totalMs / 3_600_000L
        val mins = (totalMs % 3_600_000L) / 60_000L
        val secs = (totalMs % 60_000L) / 1_000L
        val millis = totalMs % 1_000L
        return String.format("%02d:%02d:%02d,%03d", hours, mins, secs, millis)
    }

    private fun formatAssTime(ms: Long): String {
        val totalMs = ms.coerceAtLeast(0L)
        val hours = totalMs / 3_600_000L
        val mins = (totalMs % 3_600_000L) / 60_000L
        val secs = (totalMs % 60_000L) / 1_000L
        val centis = (totalMs % 1_000L) / 10L
        return String.format("%d:%02d:%02d.%02d", hours, mins, secs, centis)
    }

    private data class ElementHeader(val id: Long, val size: Long, val headerBytes: Long)

    private fun readElementHeader(input: InputStream): ElementHeader? {
        val idPair = readVint(input, stripMarker = false) ?: return null
        val sizePair = readVint(input, stripMarker = true) ?: return null
        val sizeVal = if (sizePair.second) UNKNOWN_SIZE else sizePair.first
        return ElementHeader(id = idPair.first, size = sizeVal, headerBytes = idPair.third + sizePair.third)
    }

    private data class TripleVint(val first: Long, val second: Boolean, val third: Long)

    private fun readVint(input: InputStream, stripMarker: Boolean): TripleVint? {
        val first = input.read()
        if (first < 0) return null
        var mask = 0x80
        var length = 1
        while (length <= 8 && (first and mask) == 0) {
            mask = mask shr 1
            length++
        }
        if (length > 8) return null
        var value = if (stripMarker) (first and (mask - 1)).toLong() else first.toLong()
        var allOnes = stripMarker && (value == (mask - 1).toLong())
        for (i in 1 until length) {
            val b = input.read()
            if (b < 0) throw EOFException("Unexpected EOF in EBML vint")
            value = (value shl 8) or (b and 0xFF).toLong()
            if (b != 0xFF) allOnes = false
        }
        return TripleVint(value, allOnes, length.toLong())
    }

    private fun readVintFromArray(data: ByteArray, offset: Int): Pair<Long, Int>? {
        if (offset >= data.size) return null
        val first = data[offset].toInt() and 0xFF
        var mask = 0x80
        var length = 1
        while (length <= 8 && (first and mask) == 0) {
            mask = mask shr 1
            length++
        }
        if (length > 8 || offset + length > data.size) return null
        var value = (first and (mask - 1)).toLong()
        for (i in 1 until length) {
            value = (value shl 8) or (data[offset + i].toInt() and 0xFF).toLong()
        }
        return value to length
    }

    private fun readUnsignedInt(input: InputStream, length: Int): Long {
        var value = 0L
        repeat(length) {
            val b = input.read()
            if (b < 0) throw EOFException("Unexpected EOF reading uint")
            value = (value shl 8) or (b and 0xFF).toLong()
        }
        return value
    }

    private fun readString(input: InputStream, length: Int): String {
        val bytes = readBytes(input, length)
        return String(bytes, StandardCharsets.UTF_8).trimEnd('\u0000')
    }

    private fun readBytes(input: InputStream, length: Int): ByteArray {
        val out = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val r = input.read(out, offset, length - offset)
            if (r < 0) throw EOFException("Unexpected EOF reading bytes")
            offset += r
        }
        return out
    }

    private fun skipFully(input: InputStream, bytes: Long) {
        var remaining = bytes
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                if (input.read() < 0) break
                remaining--
            }
        }
    }
}
