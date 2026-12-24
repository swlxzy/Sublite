package com.sublite.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sublite.app.model.BuiltInFfmpegPresets
import com.sublite.app.model.FfmpegVideoCodec
import com.sublite.app.model.buildShellScript
import com.sublite.app.model.resolveFfmpegTemplate
import com.sublite.app.ui.theme.subliteFilterChipBorder
import com.sublite.app.ui.theme.subliteFilterChipColors
import com.sublite.app.util.HardwareCodecDetector
import com.sublite.app.util.SourceVideoInfo

@Composable
fun FfmpegExportDialog(
    videoUri: Uri?,
    projectName: String,
    subtitleExtension: String = "ass",
    isEn: Boolean = false,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val encoderMap = remember { HardwareCodecDetector.detectAllVideoEncoders() }
    var sourceInfo by remember(videoUri) { mutableStateOf(SourceVideoInfo()) }

    LaunchedEffect(videoUri) {
        if (videoUri != null) {
            sourceInfo = HardwareCodecDetector.probeSourceVideoInfo(context, videoUri)
        }
    }

    var selectedPresetId by remember { mutableStateOf(BuiltInFfmpegPresets.first().id) }
    val selectedPreset = remember(selectedPresetId) {
        BuiltInFfmpegPresets.firstOrNull { it.id == selectedPresetId } ?: BuiltInFfmpegPresets.first()
    }

    var container by remember { mutableStateOf(selectedPreset.container) }
    var videoCodec by remember { mutableStateOf(selectedPreset.videoCodec) }
    var audioCodec by remember { mutableStateOf(selectedPreset.audioCodec) }
    var audioBitrate by remember { mutableStateOf("192k") }
    var crf by remember { mutableIntStateOf(21) }
    var lang by remember { mutableStateOf("tur") }
    var fontsDir by remember { mutableStateOf("/storage/emulated/0/Fonts") }

    val sourceKbps = sourceInfo.bitrateKbps() ?: 4000L
    var targetBitrateKbps by remember(sourceKbps) {
        mutableFloatStateOf(sourceKbps.toFloat().coerceIn(500f, 30000f))
    }

    var rawTemplate by remember { mutableStateOf(selectedPreset.commandTemplate) }

    val cleanBase = remember(projectName) {
        projectName.ifBlank { "output" }.substringBeforeLast('.')
    }
    val inputPath = "/storage/emulated/0/Download/$cleanBase.mkv"
    val subPath = "/storage/emulated/0/Download/$cleanBase.$subtitleExtension"
    val outputPath = "/storage/emulated/0/Download/${cleanBase}_sublite.$container"

    val resolvedCommand = remember(
        rawTemplate, inputPath, subPath, outputPath, fontsDir,
        videoCodec, encoderMap, targetBitrateKbps, audioCodec, audioBitrate, crf, lang
    ) {
        resolveFfmpegTemplate(
            template = rawTemplate,
            inputPath = inputPath,
            subPath = subPath,
            outputPath = outputPath,
            fontsDir = fontsDir,
            videoCodec = videoCodec,
            encoderStatusMap = encoderMap,
            targetBitrateKbps = targetBitrateKbps.toLong().coerceAtMost(sourceKbps),
            audioCodec = audioCodec,
            audioBitrate = audioBitrate,
            crf = crf,
            language = lang
        )
    }

    val saveScriptLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/x-shellscript")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val script = buildShellScript(resolvedCommand, selectedPreset.name)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(script.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                Toast.makeText(
                    context,
                    if (isEn) "Saved .sh script for Termux" else ".sh betiği kaydedildi (Termux hazır)",
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure {
                Toast.makeText(
                    context,
                    if (isEn) "Failed to save script" else "Betik kaydedilemedi",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val selectedHwStatus = when (videoCodec) {
        FfmpegVideoCodec.H264 -> encoderMap["h264"]
        FfmpegVideoCodec.HEVC -> encoderMap["hevc"]
        FfmpegVideoCodec.AV1 -> encoderMap["av1"]
        FfmpegVideoCodec.COPY -> null
    }
    val missingHwEncoder = selectedHwStatus != null && !selectedHwStatus.hasHardwareEncoder

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Terminal,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = if (isEn) "FFmpeg Export Studio (v6)" else "FFmpeg Export Studio (v6)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (videoUri != null) {
                                    "${if (isEn) "Source bitrate" else "Kaynak bitrate"}: ${sourceInfo.formattedBitrate()}"
                                } else {
                                    if (isEn) "No video selected (default 4 Mbps cap)" else "Video seçili değil (varsayılan 4 Mbps tavan)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    TextButton(onClick = onDismiss) {
                        Text(if (isEn) "Close" else "Kapat")
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Hardware encoder live status badges
                    Text(
                        text = if (isEn) "Device Hardware Encoders" else "Cihaz Donanım Kodlayıcıları (Encoder)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        encoderMap.values.forEach { st ->
                            val badgeColor = if (st.hasHardwareEncoder) Color(0xFF22C55E) else Color(0xFFF59E0B)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = badgeColor.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (st.hasHardwareEncoder) Icons.Default.CheckCircle else Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = badgeColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (st.hasHardwareEncoder) {
                                            "${st.label}: HW ✓"
                                        } else {
                                            "${st.label}: HW Yok"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeColor,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    // Preset chips
                    Text(
                        text = if (isEn) "Export Presets" else "Hazır Betik Profilleri",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BuiltInFfmpegPresets.forEach { preset ->
                            val selected = preset.id == selectedPresetId
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedPresetId = preset.id
                                    container = preset.container
                                    videoCodec = preset.videoCodec
                                    audioCodec = preset.audioCodec
                                    rawTemplate = preset.commandTemplate
                                },
                                colors = subliteFilterChipColors(),
                                border = subliteFilterChipBorder(selected),
                                label = { Text(preset.name, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    // Video codec selector
                    Text(
                        text = if (isEn) "Video Codec" else "Video Codec (Donanım Öncelikli)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FfmpegVideoCodec.entries.forEach { codec ->
                            val selected = videoCodec == codec
                            FilterChip(
                                selected = selected,
                                onClick = { videoCodec = codec },
                                colors = subliteFilterChipColors(),
                                border = subliteFilterChipBorder(selected),
                                label = { Text(codec.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    // Clear warning when selected codec lacks HW encoder
                    if (missingHwEncoder && selectedHwStatus != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFF59E0B).copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = Color(0xFFF59E0B),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isEn) {
                                        "No hardware ${selectedHwStatus.label} encoder found on this device. Software encoding (${selectedHwStatus.softwareFallbackEncoder}) can be very slow and warm up your phone."
                                    } else {
                                        "Bu cihazda ${selectedHwStatus.label} donanım kodlayıcısı (encoder) bulunamadı. Yazılımsal kodlama (${selectedHwStatus.softwareFallbackEncoder}) uzun sürebilir ve cihazı ısıtabilir; daha hızlı işlem için H.264 veya Copy seçeneğini kullanabilirsiniz."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // Container & Audio row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isEn) "Container" else "Konteyner", style = MaterialTheme.typography.labelSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("mkv", "mp4").forEach { ext ->
                                    val sel = container == ext
                                    FilterChip(
                                        selected = sel,
                                        onClick = { container = ext },
                                        colors = subliteFilterChipColors(),
                                        border = subliteFilterChipBorder(sel),
                                        label = { Text(ext.uppercase(), style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isEn) "Audio" else "Ses", style = MaterialTheme.typography.labelSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("copy" to "Copy", "aac" to "AAC").forEach { (id, lbl) ->
                                    val sel = audioCodec == id
                                    FilterChip(
                                        selected = sel,
                                        onClick = { audioCodec = id },
                                        colors = subliteFilterChipColors(),
                                        border = subliteFilterChipBorder(sel),
                                        label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }

                    // Bitrate cap slider (never exceeds source video bitrate)
                    if (videoCodec != FfmpegVideoCodec.COPY) {
                        Column {
                            Text(
                                text = "${if (isEn) "Max Video Bitrate (capped at source)" else "Hedef Video Bitrate (kaynak tavanı)"}: ${targetBitrateKbps.toInt()} kbps",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Slider(
                                value = targetBitrateKbps.coerceIn(500f, sourceKbps.toFloat().coerceAtLeast(600f)),
                                onValueChange = { targetBitrateKbps = it },
                                valueRange = 500f..sourceKbps.toFloat().coerceAtLeast(600f)
                            )
                        }
                    }

                    // Raw FFmpeg command editor (unrestricted!)
                    Text(
                        text = if (isEn) "Raw FFmpeg Script (edit freely)" else "Ham FFmpeg Betiği (serbestçe düzenle)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = rawTemplate,
                        onValueChange = { rawTemplate = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 110.dp, max = 180.dp),
                        textStyle = LocalTextStyle.current.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        ),
                        singleLine = false
                    )

                    // Placeholder helper chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("{INPUT}", "{SUB}", "{OUTPUT}", "{FONTS}", "{VCODEC}", "{VBITRATE}", "{ACODEC}", "{CRF}", "{LANG}")
                            .forEach { token ->
                                AssistChip(
                                    onClick = { rawTemplate = "$rawTemplate $token" },
                                    label = { Text(token, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace) }
                                )
                            }
                    }

                    // Resolved preview
                    Text(
                        text = if (isEn) "Resolved Command Preview" else "Hazır Çıktı Komutu Önizlemesi",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0E1117), RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = resolvedCommand,
                            color = Color(0xFF8BE9FD),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("SubLite FFmpeg Command", resolvedCommand))
                            Toast.makeText(
                                context,
                                if (isEn) "FFmpeg command copied" else "FFmpeg komutu kopyalandı",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isEn) "Copy Cmd" else "Kopyala", maxLines = 1)
                    }
                    Button(
                        onClick = { saveScriptLauncher.launch("${cleanBase}_export.sh") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isEn) "Save .sh" else ".sh Kaydet", maxLines = 1)
                    }
                }
            }
        }
    }
}
