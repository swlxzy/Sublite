package com.sublite.app.model

import com.sublite.app.util.CodecHardwareStatus
import org.json.JSONArray
import org.json.JSONObject

enum class FfmpegVideoCodec(val id: String, val label: String) {
    COPY("copy", "Copy (Hızlı)"),
    H264("h264", "H.264"),
    HEVC("hevc", "HEVC / H.265"),
    AV1("av1", "AV1")
}

data class FfmpegScriptPreset(
    val id: String,
    val name: String,
    val description: String,
    val container: String = "mkv",
    val videoCodec: FfmpegVideoCodec = FfmpegVideoCodec.COPY,
    val audioCodec: String = "copy",
    val commandTemplate: String,
    val isCustom: Boolean = false
)

val BuiltInFfmpegPresets: List<FfmpegScriptPreset> = listOf(
    FfmpegScriptPreset(
        id = "softsub_copy",
        name = "Softsub Remux (-c copy)",
        description = "Sıfır encode, kayıpsız ve çok hızlı MKV çıktı.",
        container = "mkv",
        videoCodec = FfmpegVideoCodec.COPY,
        audioCodec = "copy",
        commandTemplate = "ffmpeg -y -i \"{INPUT}\" -i \"{SUB}\" -map 0:v:0 -map 0:a? -map 1:0 -c copy -metadata:s:s:0 language={LANG} -disposition:s:0 default \"{OUTPUT}\""
    ),
    FfmpegScriptPreset(
        id = "hardsub_h264",
        name = "Hardsub H.264",
        description = "Donanım öncelikli H.264 burn-in (yoksa libx264).",
        container = "mp4",
        videoCodec = FfmpegVideoCodec.H264,
        audioCodec = "aac",
        commandTemplate = "ffmpeg -y -i \"{INPUT}\" -vf \"ass='{SUB}':fontsdir='{FONTS}'\" -c:v {VCODEC} -b:v {VBITRATE} -maxrate {VBITRATE} -bufsize {VBUFSIZE} -c:a {ACODEC} -b:a {ABITRATE} -movflags +faststart \"{OUTPUT}\""
    ),
    FfmpegScriptPreset(
        id = "hardsub_hevc",
        name = "Hardsub HEVC (H.265)",
        description = "Arşiv için düşük boyut / yüksek kalite H.265.",
        container = "mkv",
        videoCodec = FfmpegVideoCodec.HEVC,
        audioCodec = "copy",
        commandTemplate = "ffmpeg -y -i \"{INPUT}\" -vf \"ass='{SUB}':fontsdir='{FONTS}'\" -c:v {VCODEC} -b:v {VBITRATE} -maxrate {VBITRATE} -bufsize {VBUFSIZE} -c:a {ACODEC} \"{OUTPUT}\""
    ),
    FfmpegScriptPreset(
        id = "hardsub_av1",
        name = "Hardsub AV1 (Gelişmiş)",
        description = "Yüksek sıkıştırma. HW encoder yoksa çok yavaştır.",
        container = "mkv",
        videoCodec = FfmpegVideoCodec.AV1,
        audioCodec = "copy",
        commandTemplate = "ffmpeg -y -i \"{INPUT}\" -vf \"ass='{SUB}':fontsdir='{FONTS}'\" -c:v {VCODEC} -b:v {VBITRATE} -maxrate {VBITRATE} -bufsize {VBUFSIZE} -c:a {ACODEC} \"{OUTPUT}\""
    ),
    FfmpegScriptPreset(
        id = "fansub_archive_mkv",
        name = "Fansub Archive MKV",
        description = "Softsub + font ekleri + ses kopyalama.",
        container = "mkv",
        videoCodec = FfmpegVideoCodec.COPY,
        audioCodec = "copy",
        commandTemplate = "ffmpeg -y -i \"{INPUT}\" -i \"{SUB}\" -map 0:v:0 -map 0:a? -map 1:0 -c copy -metadata:s:s:0 language={LANG} -disposition:s:0 default \"{OUTPUT}\""
    ),
    FfmpegScriptPreset(
        id = "x264_crf_quality",
        name = "Hardsub x264 (CRF + Cap)",
        description = "Yazılımsal CRF kalite modu + kaynak bitrate tavanı.",
        container = "mkv",
        videoCodec = FfmpegVideoCodec.H264,
        audioCodec = "copy",
        commandTemplate = "ffmpeg -y -i \"{INPUT}\" -vf \"ass='{SUB}':fontsdir='{FONTS}'\" -c:v {VCODEC} -preset veryfast -crf {CRF} -maxrate {VBITRATE} -bufsize {VBUFSIZE} -c:a {ACODEC} \"{OUTPUT}\""
    )
)

fun resolveFfmpegTemplate(
    template: String,
    inputPath: String,
    subPath: String,
    outputPath: String,
    fontsDir: String,
    videoCodec: FfmpegVideoCodec,
    encoderStatusMap: Map<String, CodecHardwareStatus>,
    targetBitrateKbps: Long,
    audioCodec: String,
    audioBitrate: String,
    crf: Int,
    language: String
): String {
    val resolvedVcodec = when (videoCodec) {
        FfmpegVideoCodec.COPY -> "copy"
        FfmpegVideoCodec.H264 -> encoderStatusMap["h264"]?.recommendedFfmpegEncoder ?: "libx264"
        FfmpegVideoCodec.HEVC -> encoderStatusMap["hevc"]?.recommendedFfmpegEncoder ?: "libx265"
        FfmpegVideoCodec.AV1 -> encoderStatusMap["av1"]?.recommendedFfmpegEncoder ?: "libsvtav1"
    }
    val safeBitrate = targetBitrateKbps.coerceAtLeast(300L)
    val bufSize = safeBitrate * 2L
    return template
        .replace("{INPUT}", inputPath)
        .replace("{SUB}", subPath)
        .replace("{OUTPUT}", outputPath)
        .replace("{FONTS}", fontsDir.ifBlank { "/storage/emulated/0/Fonts" })
        .replace("{VCODEC}", resolvedVcodec)
        .replace("{VBITRATE}", "${safeBitrate}k")
        .replace("{VBUFSIZE}", "${bufSize}k")
        .replace("{ACODEC}", audioCodec)
        .replace("{ABITRATE}", audioBitrate)
        .replace("{CRF}", crf.toString())
        .replace("{LANG}", language.ifBlank { "tur" })
}

fun buildShellScript(resolvedCommand: String, presetName: String): String {
    return buildString {
        appendLine("#!/data/data/com.termux/files/usr/bin/bash")
        appendLine("# SubLite v6.0.0 — FFmpeg Export Script")
        appendLine("# Preset: $presetName")
        appendLine("set -e")
        appendLine()
        appendLine(resolvedCommand)
        appendLine()
        appendLine("echo \"Bitti!\"")
    }
}

fun exportFfmpegPresetsToJson(presets: List<FfmpegScriptPreset>): String {
    val arr = JSONArray()
    presets.filter { it.isCustom }.forEach { p ->
        arr.put(
            JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("description", p.description)
                put("container", p.container)
                put("videoCodec", p.videoCodec.id)
                put("audioCodec", p.audioCodec)
                put("commandTemplate", p.commandTemplate)
            }
        )
    }
    return arr.toString(2)
}

fun parseFfmpegPresetsFromJson(rawJson: String): List<FfmpegScriptPreset> {
    if (rawJson.isBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(rawJson)
        val out = mutableListOf<FfmpegScriptPreset>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val template = obj.optString("commandTemplate", "").trim()
            if (template.isEmpty()) continue
            val codecId = obj.optString("videoCodec", "copy")
            val codec = FfmpegVideoCodec.entries.firstOrNull { it.id == codecId } ?: FfmpegVideoCodec.COPY
            out.add(
                FfmpegScriptPreset(
                    id = obj.optString("id", "custom_${System.currentTimeMillis()}_$i"),
                    name = obj.optString("name", "Custom Script").ifBlank { "Custom Script" },
                    description = obj.optString("description", "Özel FFmpeg komutu"),
                    container = obj.optString("container", "mkv"),
                    videoCodec = codec,
                    audioCodec = obj.optString("audioCodec", "copy"),
                    commandTemplate = template,
                    isCustom = true
                )
            )
        }
        out
    }.getOrDefault(emptyList())
}
