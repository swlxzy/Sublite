package com.sublite.app.util

import android.content.Context
import android.media.MediaCodecList
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build

data class CodecHardwareStatus(
    val mimeType: String,
    val label: String,
    val hasHardwareEncoder: Boolean,
    val encoderName: String?,
    val recommendedFfmpegEncoder: String,
    val softwareFallbackEncoder: String
)

data class SourceVideoInfo(
    val bitrateBps: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val durationMs: Long? = null
) {
    fun bitrateKbps(): Long? = bitrateBps?.takeIf { it > 0L }?.let { (it / 1000L).coerceAtLeast(100L) }
    fun formattedBitrate(): String {
        val bps = bitrateBps ?: return "Bilinmiyor"
        if (bps <= 0L) return "Bilinmiyor"
        val mbps = bps / 1_000_000.0
        return if (mbps >= 1.0) {
            String.format(java.util.Locale.US, "%.2f Mbps", mbps)
        } else {
            "${bps / 1000L} kbps"
        }
    }
}

object HardwareCodecDetector {

    private fun isSoftwareCodecName(name: String): Boolean {
        val lower = name.lowercase()
        return lower.startsWith("omx.google.") ||
            lower.startsWith("c2.android.") ||
            lower.contains(".sw.") ||
            lower.contains("software")
    }

    fun detectEncoder(
        mimeType: String,
        label: String,
        hwFfmpegEncoder: String,
        swFfmpegEncoder: String
    ): CodecHardwareStatus {
        var foundHwName: String? = null
        runCatching {
            val codecList = MediaCodecList(MediaCodecList.ALL_CODECS)
            for (info in codecList.codecInfos) {
                if (!info.isEncoder) continue
                val supportsMime = info.supportedTypes.any { it.equals(mimeType, ignoreCase = true) }
                if (!supportsMime) continue

                val isHardware = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    info.isHardwareAccelerated && !info.isSoftwareOnly
                } else {
                    !isSoftwareCodecName(info.name)
                }

                if (isHardware) {
                    foundHwName = info.name
                    break
                }
            }
        }
        return CodecHardwareStatus(
            mimeType = mimeType,
            label = label,
            hasHardwareEncoder = foundHwName != null,
            encoderName = foundHwName,
            recommendedFfmpegEncoder = if (foundHwName != null) hwFfmpegEncoder else swFfmpegEncoder,
            softwareFallbackEncoder = swFfmpegEncoder
        )
    }

    fun detectAllVideoEncoders(): Map<String, CodecHardwareStatus> = linkedMapOf(
        "h264" to detectEncoder("video/avc", "H.264", "h264_mediacodec", "libx264"),
        "hevc" to detectEncoder("video/hevc", "HEVC / H.265", "hevc_mediacodec", "libx265"),
        "av1" to detectEncoder("video/av01", "AV1", "av1_mediacodec", "libsvtav1")
    )

    fun probeSourceVideoInfo(context: Context, uri: Uri?): SourceVideoInfo {
        if (uri == null) return SourceVideoInfo()
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            SourceVideoInfo(
                bitrateBps = bitrate,
                width = width,
                height = height,
                durationMs = duration
            )
        } catch (_: Exception) {
            SourceVideoInfo()
        } finally {
            runCatching { retriever.release() }
        }
    }
}
