package com.sublite.app.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sublite.app.model.CardStyleTheme
import com.sublite.app.model.SubtitleCue
import com.sublite.app.parser.SubtitleParser
import com.sublite.app.ui.theme.LocalCardStyle
import com.sublite.app.ui.theme.LocalTabIndicatorColor
import com.sublite.app.ui.theme.parseHexColorOrNull
import com.sublite.app.ui.theme.shapeForCardStyle
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Computes non-overlapping horizontal lanes so simultaneous/overlapping subtitles
 * stack cleanly vertically instead of covering each other.
 */
private fun packCueLanes(cues: List<SubtitleCue>): Pair<IntArray, Int> {
    val n = cues.size
    if (n == 0) return IntArray(0) to 1
    val lanes = IntArray(n)
    val order = cues.indices.sortedWith(compareBy<Int>({ cues[it].startMs }, { cues[it].endMs }))
    val laneEnds = ArrayList<Long>()
    val gapMs = 40L
    for (idx in order) {
        val c = cues[idx]
        val start = c.startMs.coerceAtLeast(0L)
        val end = max(c.endMs, start + 150L)
        var assigned = -1
        for (l in laneEnds.indices) {
            if (laneEnds[l] + gapMs <= start) {
                assigned = l
                laneEnds[l] = end
                break
            }
        }
        if (assigned == -1) {
            assigned = laneEnds.size
            laneEnds.add(end)
        }
        lanes[idx] = assigned
    }
    return lanes to max(1, laneEnds.size)
}

/**
 * Virtual-viewport, crash-proof, multi-lane horizontal subtitle timeline.
 *
 * Why virtual viewport?
 * Compose layout Constraints cap a single child's width at 262,143 px. On a 28-minute
 * video, high zoom with `Modifier.width(totalWidthDp)` crashes immediately with
 * IllegalArgumentException when tapping `+`. Keeping the viewport fixed to screen width
 * and mapping timestamps through `viewStartMs` eliminates that crash completely at any
 * video length or zoom level.
 *
 * Interaction model:
 * - 1-finger drag on empty area scrolls horizontally through time.
 * - Vertical scroll handles unlimited overlapping subtitle lanes below.
 * - Short tap on a subtitle block jumps video playback to that cue's start.
 * - Long-press (with haptic buzz) + drag on a subtitle block shifts its timing safely.
 * - 2-finger pinch or `-` / slider / `+` zooms around the current center timestamp.
 */
@Composable
fun SubtitleTimeline(
    cues: List<SubtitleCue>,
    activeCueIndices: List<Int>,
    currentPositionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    zoomLabel: String,
    hintText: String,
    longPressHint: String = "Basılı tutup sürükle",
    customBlockColorHex: String = "",
    customPlayheadColorHex: String = "",
    onSeekTo: (Long) -> Unit,
    onUpdateCueTiming: (index: Int, newStartMs: Long, newEndMs: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val cardStyle = LocalCardStyle.current
    val defaultPlayhead = LocalTabIndicatorColor.current
    val playheadColor = remember(customPlayheadColorHex, defaultPlayhead) {
        parseHexColorOrNull(customPlayheadColorHex) ?: defaultPlayhead
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    val blockBaseColor = remember(customBlockColorHex, primaryColor) {
        parseHexColorOrNull(customBlockColorHex) ?: primaryColor
    }
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    val minDpPerSec = 0.8f
    val maxDpPerSec = 240f
    val logMin = remember { ln(minDpPerSec.toDouble()).toFloat() }
    val logMax = remember { ln(maxDpPerSec.toDouble()).toFloat() }
    var dpPerSecond by remember { mutableFloatStateOf(72f) }
    val zoomSliderValue = ((ln(dpPerSecond.coerceIn(minDpPerSec, maxDpPerSec).toDouble()).toFloat() - logMin) / (logMax - logMin)).coerceIn(0f, 1f)
    val pxPerSecond = with(density) { dpPerSecond.dp.toPx() }
    val pxPerMs = (pxPerSecond / 1000f).coerceAtLeast(0.0005f)

    val maxCueEndMs = remember(cues) { cues.maxOfOrNull { it.endMs } ?: 0L }
    val totalTimelineMs = remember(durationMs, maxCueEndMs) {
        max(max(durationMs, maxCueEndMs + 5_000L), 30_000L)
    }

    // Virtual horizontal scroll offset in milliseconds (never creates huge Compose widths!)
    var viewStartMs by remember { mutableFloatStateOf(0f) }

    val (cueLanes, totalLaneCount) = remember(cues) { packCueLanes(cues) }
    val laneHeightDp = 32.dp
    val laneSpacingDp = 5.dp
    val rulerHeightDp = 22.dp
    val laneHeightPx = with(density) { laneHeightDp.toPx() }
    val laneSpacingPx = with(density) { laneSpacingDp.toPx() }
    val laneStepPx = laneHeightPx + laneSpacingPx

    val contentLanesHeightDp = (laneHeightDp + laneSpacingDp) * totalLaneCount.coerceAtLeast(1) + 8.dp
    val totalCanvasHeightDp = rulerHeightDp + contentLanesHeightDp
    val viewportHeightDp = when {
        totalLaneCount <= 1 -> 66.dp
        totalLaneCount == 2 -> 94.dp
        else -> 114.dp
    }

    val vScrollState = rememberScrollState()
    var draggingCueIdx by remember { mutableStateOf<Int?>(null) }
    var dragDeltaMs by remember { mutableStateOf(0L) }
    var isUserScrolling by remember { mutableStateOf(false) }
    // Once the user manually pans away, stay put instead of snapping back to the playhead!
    var followPlayhead by remember { mutableStateOf(true) }
    val activeSet = remember(activeCueIndices) { activeCueIndices.toSet() }

    val tickStepMs = when {
        dpPerSecond >= 140f -> 1_000L
        dpPerSecond >= 80f -> 2_000L
        dpPerSecond >= 35f -> 5_000L
        dpPerSecond >= 16f -> 10_000L
        dpPerSecond >= 7f -> 30_000L
        dpPerSecond >= 2.5f -> 60_000L
        else -> 120_000L
    }

    val rulerTextPaint = remember(onSurfaceVariant, density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = onSurfaceVariant.copy(alpha = 0.85f).toArgb()
            textSize = with(density) { 9.5.sp.toPx() }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Track current viewport width in ms for anchored zoom buttons
        var lastVisibleDurationMs by remember { mutableFloatStateOf(5_000f) }

        fun applyZoom(newDpPerSec: Float) {
            val clamped = newDpPerSec.coerceIn(minDpPerSec, maxDpPerSec)
            val oldCenterMs = viewStartMs + lastVisibleDurationMs / 2f
            val newPxPerMs = (with(density) { clamped.dp.toPx() } / 1000f).coerceAtLeast(0.0005f)
            val oldPxPerMs = pxPerMs
            val approxViewportPx = lastVisibleDurationMs * oldPxPerMs
            val newVisibleDurationMs = if (approxViewportPx > 1f) approxViewportPx / newPxPerMs else lastVisibleDurationMs
            val maxStart = (totalTimelineMs.toFloat() - newVisibleDurationMs).coerceAtLeast(0f)
            dpPerSecond = clamped
            viewStartMs = (oldCenterMs - newVisibleDurationMs / 2f).coerceIn(0f, maxStart)
        }

        // Compact header with zoom controls and live drag feedback
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val dragIdx = draggingCueIdx
            val dragCue = dragIdx?.let { cues.getOrNull(it) }
            if (dragIdx != null && dragCue != null) {
                val duration = (dragCue.endMs - dragCue.startMs).coerceAtLeast(100L)
                val previewStart = (dragCue.startMs + dragDeltaMs).coerceAtLeast(0L)
                val previewEnd = previewStart + duration
                Text(
                    text = "#${dragIdx + 1}: ${SubtitleParser.formatSrtTime(previewStart).substringBefore(',')} → ${SubtitleParser.formatSrtTime(previewEnd).substringBefore(',')}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = playheadColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Text(
                    text = when {
                        cues.isEmpty() -> hintText
                        totalLaneCount > 1 -> "$zoomLabel ${(dpPerSecond / 72f * 100).roundToInt().coerceAtLeast(1)}% • ${totalLaneCount}L"
                        else -> "$zoomLabel ${(dpPerSecond / 72f * 100).roundToInt().coerceAtLeast(1)}% • $longPressHint"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            if (!followPlayhead) {
                IconButton(
                    onClick = {
                        followPlayhead = true
                        val target = (currentPositionMs.toFloat() - lastVisibleDurationMs * 0.35f)
                            .coerceIn(0f, (totalTimelineMs.toFloat() - lastVisibleDurationMs).coerceAtLeast(0f))
                        viewStartMs = target
                    },
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = "Center on playhead",
                        tint = playheadColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            IconButton(
                onClick = { applyZoom(dpPerSecond * 0.68f) },
                modifier = Modifier.size(26.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ZoomOut,
                    contentDescription = "Zoom Out",
                    tint = onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
            Slider(
                value = zoomSliderValue,
                onValueChange = { norm ->
                    val newDp = exp((logMin + norm.coerceIn(0f, 1f) * (logMax - logMin)).toDouble()).toFloat()
                    applyZoom(newDp)
                },
                valueRange = 0f..1f,
                modifier = Modifier
                    .width(114.dp)
                    .height(22.dp)
            )
            IconButton(
                onClick = { applyZoom(dpPerSecond * 1.45f) },
                modifier = Modifier.size(26.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ZoomIn,
                    contentDescription = "Zoom In",
                    tint = onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        val trackShape = when (cardStyle) {
            CardStyleTheme.SQUARE -> RoundedCornerShape(0.dp)
            CardStyleTheme.LIQUID_GLASS -> RoundedCornerShape(14.dp)
            else -> RoundedCornerShape(10.dp)
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(viewportHeightDp)
                .clip(trackShape)
                .background(surfaceVariant.copy(alpha = 0.42f))
                .border(
                    width = 0.75.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    shape = trackShape
                )
                // Safe 2-finger pinch-to-zoom around viewport center
                .pointerInput(totalTimelineMs, pxPerMs) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.count { it.pressed } >= 2) {
                                val zoom = event.calculateZoom()
                                if (zoom.isFinite() && abs(zoom - 1f) > 0.01f) {
                                    applyZoom(dpPerSecond * zoom)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
                .verticalScroll(vScrollState)
        ) {
            val viewportWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val visibleDurationMs = viewportWidthPx / pxPerMs
            lastVisibleDurationMs = visibleDurationMs
            val maxViewStartMs = (totalTimelineMs.toFloat() - visibleDurationMs).coerceAtLeast(0f)
            val safeViewStartMs = viewStartMs.coerceIn(0f, maxViewStartMs)
            val safeViewEndMs = safeViewStartMs + visibleDurationMs

            // Auto-follow playhead ONLY when followPlayhead is active (manual pan disables it until seek/recenter)
            LaunchedEffect(currentPositionMs, isPlaying, draggingCueIdx, isUserScrolling, followPlayhead, visibleDurationMs) {
                if (followPlayhead && !isUserScrolling && draggingCueIdx == null) {
                    val pos = currentPositionMs.toFloat()
                    val outOfView = pos < safeViewStartMs || pos > safeViewEndMs - (visibleDurationMs * 0.15f)
                    if (isPlaying && outOfView) {
                        viewStartMs = (pos - visibleDurationMs * 0.25f).coerceIn(0f, maxViewStartMs)
                    }
                }
            }

            val blockShape = shapeForCardStyle(cardStyle, compact = true)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(totalCanvasHeightDp)
                    // Horizontal 1-finger pan on background
                    .pointerInput(pxPerMs, maxViewStartMs) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                isUserScrolling = true
                                followPlayhead = false
                            },
                            onDragEnd = { isUserScrolling = false },
                            onDragCancel = { isUserScrolling = false },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val deltaMs = dragAmount / pxPerMs
                                viewStartMs = (viewStartMs - deltaMs).coerceIn(0f, maxViewStartMs)
                            }
                        )
                    }
                    // Tap empty area to seek
                    .pointerInput(safeViewStartMs, pxPerMs, totalTimelineMs) {
                        detectTapGestures { offset ->
                            val tappedMs = (safeViewStartMs + offset.x / pxPerMs)
                                .toLong()
                                .coerceIn(0L, totalTimelineMs)
                            followPlayhead = true
                            onSeekTo(tappedMs)
                        }
                    }
            ) {
                // Lightweight Canvas ruler rendered strictly inside the screen viewport
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rulerHeightDp)
                        .align(Alignment.TopStart)
                ) {
                    val lineColor = onSurfaceVariant.copy(alpha = 0.48f)
                    val minorColor = onSurfaceVariant.copy(alpha = 0.22f)
                    val firstTick = ((safeViewStartMs.toLong().coerceAtLeast(0L)) / tickStepMs) * tickStepMs
                    val labelBaselineY = size.height * 0.56f

                    var t = firstTick
                    while (t <= safeViewEndMs.toLong() + tickStepMs) {
                        val x = (t - safeViewStartMs) * pxPerMs
                        if (x in -20f..(size.width + 20f)) {
                            drawLine(
                                color = lineColor,
                                start = Offset(x, size.height - 8f),
                                end = Offset(x, size.height),
                                strokeWidth = 1.5f
                            )
                            val totalSec = (t / 1000L).toInt().coerceAtLeast(0)
                            val mins = totalSec / 60
                            val secs = totalSec % 60
                            val label = if (mins > 0) "%d:%02d".format(mins, secs) else "${secs}s"
                            drawContext.canvas.nativeCanvas.drawText(
                                label,
                                x + 4f,
                                labelBaselineY,
                                rulerTextPaint
                            )
                        }
                        val halfX = (t + tickStepMs / 2L - safeViewStartMs) * pxPerMs
                        if (halfX in 0f..size.width) {
                            drawLine(
                                color = minorColor,
                                start = Offset(halfX, size.height - 4f),
                                end = Offset(halfX, size.height),
                                strokeWidth = 1f
                            )
                        }
                        t += tickStepMs
                    }
                    drawLine(
                        color = onSurfaceVariant.copy(alpha = 0.24f),
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = 1f
                    )
                }

                // Render ONLY cues intersecting the visible viewport
                val rulerHeightPx = with(density) { rulerHeightDp.toPx() }
                val minBlockWidthDp = when {
                    dpPerSecond < 5f -> 3.dp
                    dpPerSecond < 14f -> 6.dp
                    dpPerSecond < 28f -> 12.dp
                    else -> 24.dp
                }
                val minBlockWidthPx = with(density) { minBlockWidthDp.toPx() }
                val textThresholdPx = with(density) { 26.dp.toPx() }
                // Pre-sorted index + prefix max-end array for O(log N) viewport culling (handles overlaps & huge ASS files)
                val cueSearchIndex = remember(cues) {
                    val sorted = cues.indices.sortedBy { cues[it].startMs }
                    val starts = LongArray(sorted.size) { cues[sorted[it]].startMs }
                    val prefixMaxEnds = LongArray(sorted.size)
                    var runningMax = Long.MIN_VALUE
                    for (k in sorted.indices) {
                        val e = cues[sorted[k]].endMs
                        if (e > runningMax) runningMax = e
                        prefixMaxEnds[k] = runningMax
                    }
                    Triple(sorted, starts, prefixMaxEnds)
                }

                val visibleIndices = remember(cues, cueSearchIndex, safeViewStartMs, safeViewEndMs, pxPerMs) {
                    val (sorted, starts, prefixMaxEnds) = cueSearchIndex
                    val out = ArrayList<Int>(32)
                    if (sorted.isEmpty()) return@remember out
                    val marginMs = 600f
                    val minStart = safeViewStartMs - marginMs
                    val maxEnd = safeViewEndMs + marginMs
                    // Binary search for rightmost cue with startMs <= maxEnd
                    var lo = 0
                    var hi = starts.size - 1
                    var rightBound = -1
                    while (lo <= hi) {
                        val mid = (lo + hi) ushr 1
                        if (starts[mid] <= maxEnd) {
                            rightBound = mid
                            lo = mid + 1
                        } else {
                            hi = mid - 1
                        }
                    }
                    var k = rightBound
                    while (k >= 0 && prefixMaxEnds[k] >= minStart) {
                        val origIdx = sorted[k]
                        val c = cues[origIdx]
                        if (c.endMs >= minStart && c.startMs <= maxEnd) {
                            out.add(origIdx)
                        }
                        k--
                    }
                    out.reverse()
                    out
                }

                val useCanvasOverview = visibleIndices.size > 60 || dpPerSecond < 10f
                if (useCanvasOverview) {
                    // Ultra-fast single-Canvas overview mode: renders hundreds/thousands of cues via drawRoundRect (<1 ms)
                    val cornerPx = with(density) {
                        when (cardStyle) {
                            CardStyleTheme.SQUARE -> 0.dp.toPx()
                            else -> 3.dp.toPx()
                        }
                    }
                    val activeFill = blockBaseColor.copy(alpha = 0.72f)
                    val modifiedFill = MaterialTheme.colorScheme.secondary.copy(alpha = 0.50f)
                    val normalFill = blockBaseColor.copy(alpha = 0.34f)
                    val activeStroke = blockBaseColor
                    val normalStroke = blockBaseColor.copy(alpha = 0.70f)
                    val laneHeightPx = with(density) { laneHeightDp.toPx() }
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val radius = CornerRadius(cornerPx, cornerPx)
                        for (i in visibleIndices.indices) {
                            val idx = visibleIndices[i]
                            val cue = cues.getOrNull(idx) ?: continue
                            val lane = cueLanes.getOrElse(idx) { 0 }
                            val isActive = idx in activeSet
                            val cueDurationMs = (cue.endMs - cue.startMs).coerceAtLeast(100L)
                            val rawX = (cue.startMs - safeViewStartMs) * pxPerMs
                            val rawW = (cueDurationMs * pxPerMs).coerceAtLeast(minBlockWidthPx)
                            val left = rawX.coerceIn(-4f, size.width + 4f)
                            val right = (rawX + rawW).coerceIn(-4f, size.width + 4f)
                            val w = (right - left).coerceAtLeast(minBlockWidthPx)
                            val top = rulerHeightPx + 4f + (lane * laneStepPx)
                            val fillColor = when {
                                isActive -> activeFill
                                cue.isModified -> modifiedFill
                                else -> normalFill
                            }
                            drawRoundRect(
                                color = fillColor,
                                topLeft = Offset(left, top),
                                size = Size(w, laneHeightPx),
                                cornerRadius = radius
                            )
                            if (w >= 5f) {
                                drawRoundRect(
                                    color = if (isActive) activeStroke else normalStroke,
                                    topLeft = Offset(left, top),
                                    size = Size(w, laneHeightPx),
                                    cornerRadius = radius,
                                    style = Stroke(width = if (isActive) 2f else 1f)
                                )
                            }
                        }
                    }
                } else {
                    visibleIndices.forEach { idx ->
                    val cue = cues.getOrNull(idx) ?: return@forEach
                    val lane = cueLanes.getOrElse(idx) { 0 }
                    val isDragging = draggingCueIdx == idx
                    val isActive = idx in activeSet
                    val cueDurationMs = (cue.endMs - cue.startMs).coerceAtLeast(100L)
                    val offsetMs = if (isDragging) dragDeltaMs else 0L
                    val effectiveStartMs = (cue.startMs + offsetMs).coerceAtLeast(0L)

                    val rawX = (effectiveStartMs - safeViewStartMs) * pxPerMs
                    val rawW = (cueDurationMs * pxPerMs).coerceAtLeast(minBlockWidthPx)
                    // Clamp rendered width to keep Compose layout safely within viewport bounds
                    val blockXPx = rawX.coerceIn(-viewportWidthPx, viewportWidthPx * 2f)
                    val visibleRightPx = (rawX + rawW).coerceIn(-viewportWidthPx, viewportWidthPx * 2f)
                    val blockWidthPx = (visibleRightPx - blockXPx).coerceAtLeast(minBlockWidthPx)
                    val blockYPx = rulerHeightPx + 4f + (lane * laneStepPx)
                    val blockWidthDp = with(density) { blockWidthPx.toDp() }

                    val bgColor = when {
                        isDragging -> playheadColor.copy(alpha = 0.58f)
                        isActive -> blockBaseColor.copy(alpha = 0.50f)
                        cue.isModified -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.30f)
                        else -> blockBaseColor.copy(alpha = 0.24f)
                    }
                    val borderColor = when {
                        isDragging -> playheadColor
                        isActive -> blockBaseColor
                        else -> blockBaseColor.copy(alpha = 0.65f)
                    }

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(blockXPx.roundToInt(), blockYPx.roundToInt()) }
                            .width(blockWidthDp)
                            .height(laneHeightDp)
                            .clip(blockShape)
                            .background(bgColor)
                            .border(
                                width = if (isDragging || isActive) 1.75.dp else 1.dp,
                                color = borderColor,
                                shape = blockShape
                            )
                            // Short tap seeks directly to cue start
                            .pointerInput(cue.id, idx) {
                                detectTapGestures {
                                    onSeekTo(cue.startMs)
                                }
                            }
                            // Long-press ONLY activates dragging; normal swipes never shift timings
                            .pointerInput(cue.id, idx, pxPerMs) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        draggingCueIdx = idx
                                        dragDeltaMs = 0L
                                    },
                                    onDragCancel = {
                                        draggingCueIdx = null
                                        dragDeltaMs = 0L
                                    },
                                    onDragEnd = {
                                        val finalDelta = dragDeltaMs
                                        draggingCueIdx = null
                                        dragDeltaMs = 0L
                                        if (finalDelta != 0L) {
                                            val newStart = (cue.startMs + finalDelta).coerceAtLeast(0L)
                                            val newEnd = newStart + cueDurationMs
                                            onUpdateCueTiming(idx, newStart, newEnd)
                                        }
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val deltaMs = (dragAmount.x / pxPerMs).toLong()
                                        dragDeltaMs = (dragDeltaMs + deltaMs).coerceAtLeast(-cue.startMs)
                                    }
                                )
                            }
                            .padding(horizontal = if (blockWidthPx >= textThresholdPx) 6.dp else 0.dp, vertical = 2.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (blockWidthPx >= textThresholdPx) {
                            Text(
                                text = "#${idx + 1} ${cue.text.replace("\\N", " ").replace("\\n", " ")}",
                                color = onSurface,
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = if (isActive || isDragging) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                }

                // Live Playhead line drawn only when inside the visible window
                val headXPx = (currentPositionMs.coerceIn(0L, totalTimelineMs) - safeViewStartMs) * pxPerMs
                if (headXPx in -6f..(viewportWidthPx + 6f)) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(headXPx.roundToInt() - 1, 0) }
                            .width(2.5.dp)
                            .fillMaxHeight()
                            .background(playheadColor)
                    )
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(headXPx.roundToInt() - 5, 0) }
                            .size(10.dp)
                            .clip(RoundedCornerShape(bottomStart = 5.dp, bottomEnd = 5.dp))
                            .background(playheadColor)
                    )
                }
            }
        }
    }
}
