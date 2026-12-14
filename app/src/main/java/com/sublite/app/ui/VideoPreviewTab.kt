package com.sublite.app.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.sublite.app.model.SubtitleCue
import com.sublite.app.model.SubtitleDocumentMetadata
import com.sublite.app.parser.SubtitleParser
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

@Composable
fun VideoPreviewTab(
    mediaPlayer: MediaPlayer,
    videoUri: Uri?,
    videoWidth: Int,
    videoHeight: Int,
    isPlaying: Boolean,
    isBuffering: Boolean,
    bufferPercent: Int,
    durationMs: Long,
    playerError: String?,
    cues: List<SubtitleCue>,
    metadata: SubtitleDocumentMetadata,
    activeCueIndices: List<Int>,
    currentPositionMs: Long,
    onVideoPicked: (Uri) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onRetryPlayback: () -> Unit,
    onEditCue: (Int) -> Unit
) {
    val context = LocalContext.current

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            onVideoPicked(uri)
        }
    }

    val activeCues = remember(activeCueIndices, cues) {
        activeCueIndices.mapNotNull { idx -> cues.getOrNull(idx) }
    }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPosMs by remember { mutableLongStateOf(0L) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color.Black, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (videoUri == null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Movie,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Önizleme için bir video seçin",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Button(onClick = { videoPicker.launch(arrayOf("video/*", "*/*")) }) {
                        Icon(Icons.Default.VideoFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Video Seç")
                    }
                }
            } else {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        VLCVideoLayout(ctx).apply {
                            keepScreenOn = true
                            mediaPlayer.attachViews(this, null, false, false)
                        }
                    },
                    onRelease = {
                        mediaPlayer.detachViews()
                    }
                )

                AssOverlayLayer(
                    activeCues = activeCues,
                    styles = metadata.styles,
                    scriptInfo = metadata.scriptInfo,
                    currentPositionMs = currentPositionMs,
                    videoWidth = videoWidth,
                    videoHeight = videoHeight
                )

                if (isBuffering) {
                    Box(
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(36.dp))
                            Text(
                                text = "Video yükleniyor... %$bufferPercent",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                if (playerError != null) {
                    Box(
                        modifier = Modifier
                            .padding(16.dp)
                            .background(Color(0xCC2B1215), RoundedCornerShape(12.dp))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = playerError,
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall
                            )
                            FilledTonalButton(onClick = onRetryPlayback) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Yeniden Dene")
                            }
                        }
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (videoUri != null && durationMs > 0L) {
                    val displayedPos = if (isScrubbing) scrubPosMs else currentPositionMs
                    Slider(
                        value = displayedPos.coerceIn(0L, durationMs).toFloat(),
                        onValueChange = { value ->
                            isScrubbing = true
                            scrubPosMs = value.toLong()
                        },
                        onValueChangeFinished = {
                            isScrubbing = false
                            onSeekTo(scrubPosMs)
                        },
                        valueRange = 0f..durationMs.toFloat(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val timeLabel = if (durationMs > 0L) {
                        "${SubtitleParser.formatSrtTime(currentPositionMs)} / ${SubtitleParser.formatSrtTime(durationMs)}"
                    } else {
                        SubtitleParser.formatSrtTime(currentPositionMs)
                    }
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (cues.isEmpty()) {
                            "Altyazı yok"
                        } else if (activeCueIndices.isNotEmpty()) {
                            "Satır #${activeCueIndices.first() + 1} (${activeCueIndices.size} aktif)"
                        } else {
                            "Toplam ${cues.size} satır"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (activeCueIndices.isNotEmpty()) {
                    val firstIdx = activeCueIndices.first()
                    val cue = cues[firstIdx]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = cue.text,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2
                        )
                        IconButton(onClick = { onEditCue(firstIdx) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Satırı Düzenle")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledIconButton(
                        onClick = onTogglePlayPause,
                        enabled = videoUri != null
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Duraklat" else "Oynat"
                        )
                    }
                    OutlinedButton(
                        onClick = { onSeekTo((currentPositionMs - 5_000L).coerceAtLeast(0L)) },
                        enabled = videoUri != null,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Default.FastRewind, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("-5s")
                    }
                    OutlinedButton(
                        onClick = { onSeekTo(currentPositionMs + 5_000L) },
                        enabled = videoUri != null,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text("+5s")
                        Spacer(Modifier.width(2.dp))
                        Icon(Icons.Default.FastForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    FilledTonalButton(
                        onClick = { videoPicker.launch(arrayOf("video/*", "*/*")) },
                        modifier = Modifier.weight(1.3f),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text("Video Seç")
                    }
                }
            }
        }
    }
}
