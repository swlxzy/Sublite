package com.sublite.app.ui

import kotlinx.coroutines.launch

import android.content.Intent
import android.graphics.SurfaceTexture
import android.net.Uri
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.activity.compose.rememberLauncherForActivityResult
import com.sublite.app.util.OpenDocumentArgs
import com.sublite.app.util.EmbeddedSubtitleTrack
import com.sublite.app.util.MkvSubtitleExtractor
import com.sublite.app.util.OpenDocumentWithInitialUri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusWeak
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.sublite.app.i18n.LocalStrings
import com.sublite.app.model.AppSettings
import com.sublite.app.model.SubtitleCue
import com.sublite.app.model.SubtitleDocumentMetadata
import com.sublite.app.model.TrackOption
import com.sublite.app.parser.SubtitleParser
import com.sublite.app.util.CpsCalculator
import com.sublite.app.util.CpsLevel
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout
import kotlin.math.roundToInt

@Composable
fun VideoPreviewTab(
    mediaPlayer: MediaPlayer,
    videoUri: Uri?,
    videoTitle: String = "",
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
    settings: AppSettings,
    audioTracks: List<TrackOption>,
    selectedAudioTrackId: Int,
    spuTracks: List<TrackOption>,
    selectedSpuTrackId: Int,
    audioDelayMs: Long,
    subtitleDelayMs: Long,
    onSelectAudioTrack: (Int) -> Unit,
    onSelectSpuTrack: (Int) -> Unit,
    onChangeAudioDelay: (Long) -> Unit,
    onChangeSubtitleDelay: (Long) -> Unit,
    onRefreshTracks: () -> Unit,
    onVideoPicked: (Uri) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit = {},
    onJumpToSubtitleLine: (Int) -> Unit = {},
    onRetryPlayback: () -> Unit,
    onEditCue: (Int) -> Unit,
    onSaveCueText: (Int, String) -> Unit = { _, _ -> },
    onUpdateCueTiming: (Int, Long, Long) -> Unit = { _, _, _ -> },
    floatingBottomBar: Boolean = false,
    hasFirstFrame: Boolean = true,
    onFirstFrameRendered: () -> Unit = {},
    onExtractEmbeddedSubtitle: (EmbeddedSubtitleTrack, (Result<String>) -> Unit) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val density = LocalDensity.current

    val videoPicker = rememberLauncherForActivityResult(
        contract = OpenDocumentWithInitialUri()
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
    var showTracksDialog by remember { mutableStateOf(false) }
    var visualEditEnabled by remember { mutableStateOf(false) }
    var visualOverride by remember { mutableStateOf<AssVisualOverride?>(null) }

    var selectedActiveCueIdx by remember { mutableStateOf<Int?>(null) }
    val primaryActiveIdx = if (selectedActiveCueIdx != null && selectedActiveCueIdx in activeCueIndices) {
        selectedActiveCueIdx
    } else {
        activeCueIndices.firstOrNull()
    }
    val primaryActiveCue = primaryActiveIdx?.let { cues.getOrNull(it) }

    LaunchedEffect(visualEditEnabled, primaryActiveCue?.id) {
        if (!visualEditEnabled || primaryActiveCue == null) {
            visualOverride = null
        } else if (visualOverride?.cueId != primaryActiveCue.id) {
            val baseStyle = metadata.styles[primaryActiveCue.style] ?: metadata.styles["Default"] ?: com.sublite.app.model.AssStyle()
            val parsed = parseAssCueForRender(primaryActiveCue.text, baseStyle, 1f, 1f)
            val resW = metadata.scriptInfo.playResX.coerceAtLeast(1f)
            val resH = metadata.scriptInfo.playResY.coerceAtLeast(1f)
            val marginV = (primaryActiveCue.marginV.toIntOrNull()?.takeIf { it > 0 } ?: baseStyle.marginV).toFloat().coerceIn(0f, resH * 0.45f)
            val marginL = (primaryActiveCue.marginL.toIntOrNull()?.takeIf { it > 0 } ?: baseStyle.marginL).toFloat().coerceIn(0f, resW * 0.45f)
            val marginR = (primaryActiveCue.marginR.toIntOrNull()?.takeIf { it > 0 } ?: baseStyle.marginR).toFloat().coerceIn(0f, resW * 0.45f)
            val defaultX = when (parsed.alignment) {
                1, 4, 7 -> marginL
                3, 6, 9 -> resW - marginR
                else -> resW / 2f
            }
            val defaultY = when (parsed.alignment) {
                7, 8, 9 -> marginV.coerceAtLeast(resH * 0.06f)
                4, 5, 6 -> resH / 2f
                else -> (resH - marginV).coerceAtMost(resH * 0.94f)
            }
            visualOverride = AssVisualOverride(
                cueId = primaryActiveCue.id,
                posX = parsed.posX ?: defaultX,
                posY = parsed.posY ?: defaultY,
                fontSize = parsed.rawFontSize,
                rotZ = -parsed.rotZ,
                rotX = parsed.rotX,
                rotY = parsed.rotY
            )
        }
    }

    // Fixed drawer height default = sized cleanly for 2 lines + handle + metadata bar
    val defaultDrawerHeightPx = with(density) { 116.dp.toPx() }
    val minDrawerHeightPx = with(density) { 86.dp.toPx() }

    var drawerHeightPx by remember { mutableFloatStateOf(defaultDrawerHeightPx) }
    var videoUserOffsetY by remember { mutableFloatStateOf(0f) }

    // Effective position passed to ASS renderer respects independent subtitle delay
    val effectiveSubtitlePosMs = currentPositionMs - subtitleDelayMs

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Pure black stage containing the independently draggable video + fixed draggable subtitle drawer
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(0.dp))
                .background(Color.Black)
        ) {
            val stageWidthPx = with(density) { maxWidth.toPx() }
            val stageHeightPx = with(density) { maxHeight.toPx() }

            val maxDrawerHeightPx = (stageHeightPx * 0.68f).coerceAtLeast(defaultDrawerHeightPx)
            val clampedDrawerHeightPx = drawerHeightPx.coerceIn(minDrawerHeightPx, maxDrawerHeightPx)

            // Video aspect ratio (defaults to 16:9 until metadata/vout reports actual dimensions)
            val videoAspect = if (videoWidth > 0 && videoHeight > 0) {
                videoWidth.toFloat() / videoHeight.toFloat()
            } else {
                16f / 9f
            }

            // Fit video cleanly inside stage width & height
            val rawVideoHeightPx = if (videoAspect > 0f) stageWidthPx / videoAspect else stageHeightPx
            val videoBoxHeightPx = rawVideoHeightPx.coerceAtMost(stageHeightPx).coerceAtLeast(1f)
            val defaultVideoTopPx = ((stageHeightPx - videoBoxHeightPx) / 2f).coerceAtLeast(0f)

            val maxUserOffsetDown = (stageHeightPx - videoBoxHeightPx - defaultVideoTopPx).coerceAtLeast(0f)
            val maxUserOffsetUp = -defaultVideoTopPx
            val clampedUserOffsetY = videoUserOffsetY.coerceIn(maxUserOffsetUp, maxUserOffsetDown)

            val baseVideoTopPx = defaultVideoTopPx + clampedUserOffsetY
            val baseVideoBottomPx = baseVideoTopPx + videoBoxHeightPx
            val drawerTopPx = stageHeightPx - clampedDrawerHeightPx

            // Core requested physics:
            // - Video stays centered (or at user's drag offset) while drawer is below it.
            // - Once the drawer reaches the video's bottom edge and keeps moving up,
            //   the video moves up ATTACHED to the drawer!
            val effectiveVideoTopPx = if (drawerTopPx < baseVideoBottomPx) {
                drawerTopPx - videoBoxHeightPx
            } else {
                baseVideoTopPx
            }

            // Subtle pure-black non-intrusive backdrop so dragging never exposes other UI colors
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            )

            if (videoUri == null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(bottom = with(density) { (clampedDrawerHeightPx * 0.5f).toDp() }),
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
                        text = strings.pickVideoPrompt,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Button(
                        onClick = {
                            videoPicker.launch(
                                OpenDocumentArgs(
                                    mimeTypes = arrayOf("video/*", "*/*"),
                                    initialUri = settings.lastVideoPickerUri
                                )
                            )
                        }
                    ) {
                        Icon(Icons.Default.VideoFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.pickVideo)
                    }
                }
            } else {
                // Independently vertically draggable video container + locked ASS overlay
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(with(density) { videoBoxHeightPx.toDp() })
                        .offset { IntOffset(0, effectiveVideoTopPx.roundToInt()) }
                        .background(Color.Black)
                        .pointerInput(stageHeightPx, videoBoxHeightPx) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                videoUserOffsetY = (videoUserOffsetY + dragAmount.y)
                                    .coerceIn(maxUserOffsetUp, maxUserOffsetDown)
                            }
                        }
                ) {
                    val currentOnFirstFrame by rememberUpdatedState(onFirstFrameRendered)
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            VLCVideoLayout(ctx).apply {
                                keepScreenOn = true
                                setBackgroundColor(android.graphics.Color.BLACK)
                                mediaPlayer.attachViews(this, null, false, true)
                                // Hook into the child TextureView created by LibVLC without replacing its listener,
                                // so we can drop the black curtain the exact instant a real video frame is painted.
                                post {
                                    findFirstTextureView(this)?.let { tv ->
                                        tv.isOpaque = false
                                        val existing = tv.surfaceTextureListener
                                        var notified = false
                                        if (tv.isAvailable && (tv.surfaceTexture?.timestamp ?: 0L) > 0L) {
                                            notified = true
                                            currentOnFirstFrame()
                                        }
                                        tv.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                                existing?.onSurfaceTextureAvailable(st, w, h)
                                            }
                                            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                                                existing?.onSurfaceTextureSizeChanged(st, w, h)
                                            }
                                            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                                return existing?.onSurfaceTextureDestroyed(st) ?: true
                                            }
                                            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {
                                                existing?.onSurfaceTextureUpdated(st)
                                                if (!notified && st.timestamp > 0L) {
                                                    notified = true
                                                    currentOnFirstFrame()
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        update = {
                            // Do NOT call updateVideoSurfaces() on every recomposition;
                            // doing so tears down/flushes the active surface while playing/seeking.
                        },
                        onRelease = {
                            mediaPlayer.detachViews()
                        }
                    )

                    // Pure black curtain over TextureView until LibVLC draws the first real frame
                    // (prevents Android's opaque white initial TextureView buffer flash on load/start).
                    val curtainAlpha by animateFloatAsState(
                        targetValue = if (hasFirstFrame) 0f else 1f,
                        animationSpec = tween(durationMillis = if (hasFirstFrame) 200 else 0),
                        label = "videoFirstFrameCurtain"
                    )
                    if (curtainAlpha > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = curtainAlpha))
                        )
                    }

                    AssOverlayLayer(
                        lightweightPreview = settings.lightweightAssPreview,
                        maxAssPreviewLayers = settings.maxAssPreviewLayers,
                        activeCues = activeCues,
                        styles = metadata.styles,
                        scriptInfo = metadata.scriptInfo,
                        currentPositionMs = effectiveSubtitlePosMs,
                        videoWidth = videoWidth,
                        videoHeight = videoHeight,
                        visualEditEnabled = visualEditEnabled && primaryActiveCue != null,
                        visualOverride = visualOverride,
                        onVisualDragPlayRes = { dxRes, dyRes ->
                            val cur = visualOverride ?: return@AssOverlayLayer
                            visualOverride = cur.copy(
                                posX = ((cur.posX ?: (metadata.scriptInfo.playResX / 2f)) + dxRes)
                                    .coerceIn(0f, metadata.scriptInfo.playResX.coerceAtLeast(1f)),
                                posY = ((cur.posY ?: (metadata.scriptInfo.playResY * 0.85f)) + dyRes)
                                    .coerceIn(0f, metadata.scriptInfo.playResY.coerceAtLeast(1f))
                            )
                        }
                    )

                    if (isBuffering) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(32.dp))
                                Text(
                                    text = "${strings.videoLoading} %$bufferPercent",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }

                    if (playerError != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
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
                                    Text(strings.retry)
                                }
                            }
                        }
                    }
                }
            }

            // VLC-style video title placed ABOVE the video frame inside the black letterbox stage
            if (videoUri != null && videoTitle.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.85f),
                                    Color.Black.copy(alpha = 0.35f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = videoTitle,
                        color = Color.White.copy(alpha = 0.82f),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Fixed, draggable subtitle drawer panel anchored at bottom of stage.
            // Its height NEVER changes when subtitles appear/disappear.
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(with(density) { clampedDrawerHeightPx.toDp() })
                    .align(Alignment.BottomCenter),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
                tonalElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Drag handle strip
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .pointerInput(maxDrawerHeightPx) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    // Dragging up (negative delta.y) increases drawer height
                                    drawerHeightPx = (drawerHeightPx - dragAmount.y)
                                        .coerceIn(minDrawerHeightPx, maxDrawerHeightPx)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(48.dp)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    MaterialTheme.colorScheme.onSurface.copy(
                                        alpha = settings.drawerHandleOpacity.coerceIn(0.25f, 1.0f)
                                    )
                                )
                        )
                    }

                    // Active cue header + CPS + Edit button
                    val firstIdx = activeCueIndices.firstOrNull()
                    val activeCue = firstIdx?.let { cues.getOrNull(it) }
                    val cpsMetrics = if (settings.cpsEnabled) activeCue?.let {
                        CpsCalculator.calculate(
                            it.text,
                            it.startMs,
                            it.endMs,
                            settings.cpsWarningThreshold,
                            settings.cpsCriticalThreshold
                        )
                    } else null

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    cues.isEmpty() -> strings.noSubtitle
                                    firstIdx != null -> strings.activeLineBadge(firstIdx + 1, activeCueIndices.size)
                                    else -> strings.totalLines(cues.size)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (firstIdx != null) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (cpsMetrics != null) {
                                val badgeColor = when (cpsMetrics.level) {
                                    CpsLevel.NORMAL -> Color(0xFF4CAF50)
                                    CpsLevel.WARNING -> Color(0xFFFFB300)
                                    CpsLevel.CRITICAL, CpsLevel.INVALID -> Color(0xFFEF5350)
                                }
                                Text(
                                    text = strings.cpsBadge(cpsMetrics.formattedCps()),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor,
                                    modifier = Modifier
                                        .background(badgeColor.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (videoUserOffsetY != 0f || drawerHeightPx != defaultDrawerHeightPx) {
                                IconButton(
                                    onClick = {
                                        videoUserOffsetY = 0f
                                        drawerHeightPx = defaultDrawerHeightPx
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CenterFocusWeak,
                                        contentDescription = strings.resetLayout,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (primaryActiveIdx != null) {
                                IconButton(
                                    onClick = { visualEditEnabled = !visualEditEnabled },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.OpenWith,
                                        contentDescription = strings.visualEditorMode,
                                        modifier = Modifier.size(17.dp),
                                        tint = if (visualEditEnabled) MaterialTheme.colorScheme.secondary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onEditCue(primaryActiveIdx) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = strings.editLine,
                                        modifier = Modifier.size(17.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    // Fixed-height scrollable body showing ALL simultaneous/overlapping active cues.
                    // Tap any line to jump directly to it in the Subtitle Editor; each cue has its own Edit & Visual buttons.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (activeCueIndices.isEmpty()) {
                            Text(
                                text = if (cues.isEmpty()) strings.noSubtitle else strings.noActiveSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        } else if (activeCueIndices.size == 1 && activeCue != null) {
                            Text(
                                text = activeCue.text.replace("\\N", "\n").replace("\\n", "\n"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = if (clampedDrawerHeightPx <= defaultDrawerHeightPx + 12f) 2 else Int.MAX_VALUE,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onJumpToSubtitleLine(activeCueIndices.first()) }
                                    .padding(vertical = 2.dp)
                            )
                        } else {
                            activeCueIndices.forEach { idx ->
                                val cueItem = cues.getOrNull(idx) ?: return@forEach
                                val isSelectedForVisual = idx == primaryActiveIdx
                                val itemBg = if (isSelectedForVisual) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(itemBg)
                                        .clickable {
                                            selectedActiveCueIdx = idx
                                            onJumpToSubtitleLine(idx)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "#${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = cueItem.text.replace("\\N", " ").replace("\\n", " "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            selectedActiveCueIdx = idx
                                            visualEditEnabled = true
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.OpenWith,
                                            contentDescription = strings.visualEditorMode,
                                            modifier = Modifier.size(14.dp),
                                            tint = if (visualEditEnabled && isSelectedForVisual) MaterialTheme.colorScheme.secondary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            selectedActiveCueIdx = idx
                                            onEditCue(idx)
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = strings.editLine,
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Optional Visual Positioning & 3D Perspective Panel (off by default)
        if (visualEditEnabled) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp
            ) {
                val vo = visualOverride
                val pIdx = primaryActiveIdx
                val pCue = primaryActiveCue
                if (vo == null || pIdx == null || pCue == null) {
                    Text(
                        text = strings.visualNoActiveCue,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "\\pos(${(vo.posX ?: 0f).toInt()}, ${(vo.posY ?: 0f).toInt()})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(
                                    onClick = {
                                        val baseStyle = metadata.styles[pCue.style] ?: metadata.styles["Default"] ?: com.sublite.app.model.AssStyle()
                                        val parsed = parseAssCueForRender(pCue.text, baseStyle, 1f, 1f)
                                        visualOverride = AssVisualOverride(
                                            cueId = pCue.id,
                                            posX = parsed.posX ?: (metadata.scriptInfo.playResX / 2f),
                                            posY = parsed.posY ?: (metadata.scriptInfo.playResY * 0.85f),
                                            fontSize = parsed.rawFontSize,
                                            rotZ = -parsed.rotZ,
                                            rotX = parsed.rotX,
                                            rotY = parsed.rotY
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp)
                                ) { Text(strings.reset, style = MaterialTheme.typography.labelSmall) }
                                Button(
                                    onClick = {
                                        val updatedText = updateAssVisualTags(
                                            rawText = pCue.text,
                                            posX = vo.posX,
                                            posY = vo.posY,
                                            fontSize = vo.fontSize,
                                            rotZ = vo.rotZ,
                                            rotX = vo.rotX,
                                            rotY = vo.rotY
                                        )
                                        onSaveCueText(pIdx, updatedText)
                                        visualEditEnabled = false
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp)
                                ) { Text(strings.save, style = MaterialTheme.typography.labelSmall) }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("${strings.visualSizeLabel} ${(vo.fontSize ?: 54f).toInt()}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(68.dp))
                            Slider(
                                value = (vo.fontSize ?: 54f).coerceIn(12f, 180f),
                                onValueChange = { visualOverride = vo.copy(fontSize = it) },
                                valueRange = 12f..180f,
                                modifier = Modifier.weight(1f).height(24.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("${strings.visualRotZLabel} ${(vo.rotZ ?: 0f).toInt()}°", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(68.dp))
                            Slider(
                                value = (vo.rotZ ?: 0f).coerceIn(-180f, 180f),
                                onValueChange = { visualOverride = vo.copy(rotZ = it) },
                                valueRange = -180f..180f,
                                modifier = Modifier.weight(1f).height(24.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                Text("${strings.visualRotXLabel} ${(vo.rotX ?: 0f).toInt()}°", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(48.dp))
                                Slider(
                                    value = (vo.rotX ?: 0f).coerceIn(-75f, 75f),
                                    onValueChange = { visualOverride = vo.copy(rotX = it) },
                                    valueRange = -75f..75f,
                                    modifier = Modifier.weight(1f).height(24.dp)
                                )
                            }
                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                Text("${strings.visualRotYLabel} ${(vo.rotY ?: 0f).toInt()}°", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(48.dp))
                                Slider(
                                    value = (vo.rotY ?: 0f).coerceIn(-75f, 75f),
                                    onValueChange = { visualOverride = vo.copy(rotY = it) },
                                    valueRange = -75f..75f,
                                    modifier = Modifier.weight(1f).height(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Interactive horizontal subtitle timeline below the video preview
        if (settings.showTimelineInPreview) {
            SubtitleTimeline(
                cues = cues,
                activeCueIndices = activeCueIndices,
                currentPositionMs = if (isScrubbing) scrubPosMs else currentPositionMs,
                durationMs = durationMs,
                isPlaying = isPlaying,
                zoomLabel = strings.timelineZoomLabel,
                hintText = strings.timelineHint,
                longPressHint = strings.timelineLongPressHint,
                customBlockColorHex = settings.timelineBlockColorHex,
                customPlayheadColorHex = settings.timelinePlayheadColorHex,
                onSeekTo = { ms -> onSeekTo(ms) },
                onUpdateCueTiming = onUpdateCueTiming
            )
        }

        // Compact fixed transport controls bar below the stage
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .then(
                        if (floatingBottomBar) {
                            Modifier
                                .navigationBarsPadding()
                                .padding(bottom = 86.dp)
                        } else {
                            Modifier
                        }
                    ),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (videoUri != null && durationMs > 0L) {
                    val displayedPos = if (isScrubbing) scrubPosMs else currentPositionMs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = SubtitleParser.formatSrtTime(displayedPos).substringBefore(','),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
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
                            modifier = Modifier
                                .weight(1f)
                                .height(28.dp)
                        )
                        Text(
                            text = SubtitleParser.formatSrtTime(durationMs).substringBefore(','),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledIconButton(
                        onClick = onTogglePlayPause,
                        enabled = videoUri != null,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) strings.pause else strings.play
                        )
                    }
                    OutlinedButton(
                        onClick = { onSeekBy(-5_000L) },
                        enabled = videoUri != null,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                    ) {
                        Icon(Icons.Default.FastRewind, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("-5s", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { onSeekBy(5_000L) },
                        enabled = videoUri != null,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                    ) {
                        Text("+5s", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.width(2.dp))
                        Icon(Icons.Default.FastForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    FilledTonalIconButton(
                        onClick = {
                            onRefreshTracks()
                            showTracksDialog = true
                        },
                        enabled = videoUri != null,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = strings.tracksAndSync)
                    }
                    FilledTonalIconButton(
                        onClick = {
                            val uri = videoUri ?: return@FilledTonalIconButton
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, "video/*")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(intent, strings.openExternalPlayer))
                            }
                        },
                        enabled = videoUri != null,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = strings.openExternalPlayer, modifier = Modifier.size(18.dp))
                    }
                    FilledTonalButton(
                        onClick = {
                            videoPicker.launch(
                                OpenDocumentArgs(
                                    mimeTypes = arrayOf("video/*", "*/*"),
                                    initialUri = settings.lastVideoPickerUri
                                )
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(Icons.Default.VideoFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }

    if (showTracksDialog) {
        TracksAndSyncDialog(
            audioTracks = audioTracks,
            selectedAudioTrackId = selectedAudioTrackId,
            spuTracks = spuTracks,
            selectedSpuTrackId = selectedSpuTrackId,
            audioDelayMs = audioDelayMs,
            subtitleDelayMs = subtitleDelayMs,
            onSelectAudioTrack = onSelectAudioTrack,
            onSelectSpuTrack = onSelectSpuTrack,
            onChangeAudioDelay = onChangeAudioDelay,
            onChangeSubtitleDelay = onChangeSubtitleDelay,
            videoUri = videoUri,
            isEn = settings.languageCode == "en",
            onExtractEmbeddedSubtitle = onExtractEmbeddedSubtitle,
            onDismiss = { showTracksDialog = false }
        )
    }
}

@Composable
private fun TracksAndSyncDialog(
    audioTracks: List<TrackOption>,
    selectedAudioTrackId: Int,
    spuTracks: List<TrackOption>,
    selectedSpuTrackId: Int,
    audioDelayMs: Long,
    subtitleDelayMs: Long,
    onSelectAudioTrack: (Int) -> Unit,
    onSelectSpuTrack: (Int) -> Unit,
    onChangeAudioDelay: (Long) -> Unit,
    onChangeSubtitleDelay: (Long) -> Unit,
    videoUri: Uri? = null,
    isEn: Boolean = false,
    onExtractEmbeddedSubtitle: (EmbeddedSubtitleTrack, (Result<String>) -> Unit) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var embeddedTracks by remember(videoUri) { mutableStateOf<List<EmbeddedSubtitleTrack>?>(null) }
    var isScanningTracks by remember(videoUri) { mutableStateOf(false) }
    var extractingTrackNum by remember(videoUri) { mutableStateOf<Long?>(null) }
    var extractStatusText by remember(videoUri) { mutableStateOf<String?>(null) }

    val formatTrackLabel: (TrackOption) -> String = { track ->
        if (track.id == -1 || track.name.equals("Disable", ignoreCase = true) || track.name.equals("Disabled", ignoreCase = true)) {
            strings.off
        } else {
            track.name
        }
    }

    MiuiXModalSheet(
        title = strings.tracksAndSync,
        onDismiss = onDismiss,
        footer = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text(strings.close) }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Audio Track Selection (MIUIX style, localized Off/Kapalı)
            Text(
                text = strings.audioTracksTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            if (audioTracks.isEmpty()) {
                Text(
                    text = strings.noAudioTracks,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (track in audioTracks) {
                        MiuiXPickerRow(
                            title = formatTrackLabel(track),
                            selected = track.id == selectedAudioTrackId,
                            onClick = { onSelectAudioTrack(track.id) }
                        )
                    }
                }
            }

            // Embedded Subtitle Track Selection (MIUIX style, localized Off/Kapalı)
            Text(
                text = strings.subtitleTracksTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            if (spuTracks.isEmpty()) {
                Text(
                    text = strings.noEmbeddedSubtitles,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (track in spuTracks) {
                        MiuiXPickerRow(
                            title = formatTrackLabel(track),
                            selected = track.id == selectedSpuTrackId,
                            onClick = { onSelectSpuTrack(track.id) }
                        )
                    }
                }
            }

            if (videoUri != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Text(
                    text = if (isEn) "Extract Embedded Subtitles" else "Gömülü Altyazıları Ayıkla",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedButton(
                    onClick = {
                        isScanningTracks = true
                        extractStatusText = null
                        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                            val res = MkvSubtitleExtractor.listTracks(context, videoUri)
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                isScanningTracks = false
                                res.onSuccess { list ->
                                    embeddedTracks = list
                                    if (list.isEmpty()) {
                                        extractStatusText = if (isEn) "No extractable text subtitle tracks found" else "Ayıklanabilir metin altyazı izi bulunamadı"
                                    }
                                }.onFailure { err ->
                                    embeddedTracks = emptyList()
                                    extractStatusText = err.localizedMessage ?: (if (isEn) "Scan failed" else "Tarama başarısız")
                                }
                            }
                        }
                    },
                    enabled = !isScanningTracks && extractingTrackNum == null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isScanningTracks) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (isEn) "List Subtitles (MKV)" else "Altyazıları Listele (MKV)")
                }
                val foundList = embeddedTracks
                if (!foundList.isNullOrEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (emb in foundList) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = emb.displayLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    modifier = Modifier.weight(1f)
                                )
                                FilledTonalButton(
                                    onClick = {
                                        extractingTrackNum = emb.trackNumber
                                        extractStatusText = null
                                        onExtractEmbeddedSubtitle(emb) { res ->
                                            extractingTrackNum = null
                                            extractStatusText = res.getOrElse { it.localizedMessage ?: "Hata" }
                                        }
                                    },
                                    enabled = extractingTrackNum == null,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    if (extractingTrackNum == emb.trackNumber) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text(if (isEn) "Extract" else "Ayıkla", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
                if (!extractStatusText.isNullOrBlank()) {
                    Text(
                        text = extractStatusText.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            // Independent Audio Sync
            SyncOffsetControl(
                label = strings.audioSyncLabel,
                valueMs = audioDelayMs,
                onChange = onChangeAudioDelay
            )

            // Independent Subtitle Sync
            SyncOffsetControl(
                label = strings.subtitleSyncLabel,
                valueMs = subtitleDelayMs,
                onChange = onChangeSubtitleDelay
            )
            Text(
                text = strings.syncNote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SyncOffsetControl(
    label: String,
    valueMs: Long,
    onChange: (Long) -> Unit
) {
    val strings = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text(
                text = if (valueMs > 0) "+${valueMs} ms" else "${valueMs} ms",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (step in listOf(-1000L, -250L, -50L, 50L, 250L, 1000L)) {
                OutlinedButton(
                    onClick = { onChange(valueMs + step) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text(if (step > 0) "+$step" else "$step", style = MaterialTheme.typography.labelSmall)
                }
            }
            TextButton(
                onClick = { onChange(0L) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Text(strings.reset, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun findFirstTextureView(view: View): TextureView? {
    if (view is TextureView) return view
    if (view is ViewGroup) {
        for (i in 0 until view.childCount) {
            val found = findFirstTextureView(view.getChildAt(i))
            if (found != null) return found
        }
    }
    return null
}
