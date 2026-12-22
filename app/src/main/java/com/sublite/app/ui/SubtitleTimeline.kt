package com.sublite.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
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
import com.sublite.app.ui.theme.shapeForCardStyle
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Interactive horizontal subtitle timeline placed below the video preview.
 * - Each subtitle cue is drawn as a horizontal block proportional to its duration.
 * - Live playhead moves with playback and auto-scrolls into view while playing.
 * - Tapping a block seeks the video to that subtitle's start time.
 * - Dragging a block left/right shifts its start and end timing while preserving duration.
 * - Pinch-to-zoom and a compact zoom slider stretch/compress the timeline scale without changing data.
 * - Tapping empty ruler/track space seeks directly to that timestamp.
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
    onSeekTo: (Long) -> Unit,
    onUpdateCueTiming: (index: Int, newStartMs: Long, newEndMs: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val cardStyle = LocalCardStyle.current
    val playheadColor = LocalTabIndicatorColor.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    val minDpPerSec = 24f
    val maxDpPerSec = 240f
    var dpPerSecond by remember { mutableFloatStateOf(72f) }
    val pxPerSecond = with(density) { dpPerSecond.dp.toPx() }
    val pxPerMs = pxPerSecond / 1000f

    val maxCueEndMs = remember(cues) { cues.maxOfOrNull { it.endMs } ?: 0L }
    val totalTimelineMs = remember(durationMs, maxCueEndMs) {
        max(max(durationMs, maxCueEndMs + 5_000L), 30_000L)
    }
    val totalWidthPx = (totalTimelineMs * pxPerMs).coerceAtLeast(360f)
    val totalWidthDp = with(density) { totalWidthPx.toDp() }

    val scrollState = rememberScrollState()
    var draggingCueIdx by remember { mutableStateOf<Int?>(null) }
    var dragDeltaMs by remember { mutableStateOf(0L) }
    val activeSet = remember(activeCueIndices) { activeCueIndices.toSet() }

    // Auto-follow playhead while video is actively playing (and user isn't dragging a cue)
    LaunchedEffect(currentPositionMs, isPlaying, draggingCueIdx, pxPerMs) {
        if (isPlaying && draggingCueIdx == null && !scrollState.isScrollInProgress) {
            val headPx = (currentPositionMs * pxPerMs).roundToInt()
            val viewMax = scrollState.maxValue
            if (viewMax > 0) {
                val targetScroll = (headPx - 180).coerceIn(0, viewMax)
                if (kotlin.math.abs(scrollState.value - targetScroll) > 120) {
                    scrollState.scrollTo(targetScroll)
                }
            }
        }
    }

    // Dynamic tick interval in milliseconds based on current zoom scale
    val tickStepMs = when {
        dpPerSecond >= 150f -> 1_000L
        dpPerSecond >= 85f -> 2_000L
        dpPerSecond >= 45f -> 5_000L
        else -> 10_000L
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Compact zoom bar + live drag timing feedback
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
                    text = if (cues.isEmpty()) hintText else "$zoomLabel ${(dpPerSecond / 72f * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            IconButton(
                onClick = { dpPerSecond = (dpPerSecond * 0.8f).coerceIn(minDpPerSec, maxDpPerSec) },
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
                value = dpPerSecond,
                onValueChange = { dpPerSecond = it.coerceIn(minDpPerSec, maxDpPerSec) },
                valueRange = minDpPerSec..maxDpPerSec,
                modifier = Modifier
                    .width(96.dp)
                    .height(22.dp)
            )
            IconButton(
                onClick = { dpPerSecond = (dpPerSecond * 1.25f).coerceIn(minDpPerSec, maxDpPerSec) },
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

        // Scrollable horizontal timeline viewport with pinch-to-zoom support
        val trackShape = when (cardStyle) {
            CardStyleTheme.SQUARE -> RoundedCornerShape(0.dp)
            CardStyleTheme.LIQUID_GLASS -> RoundedCornerShape(12.dp)
            else -> RoundedCornerShape(8.dp)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(trackShape)
                .background(surfaceVariant.copy(alpha = 0.42f))
                .border(
                    width = 0.75.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    shape = trackShape
                )
                // Two-finger pinch-to-zoom stretches/compresses time scale smoothly
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ ->
                        if (zoom != 1f && zoom.isFinite()) {
                            dpPerSecond = (dpPerSecond * zoom).coerceIn(minDpPerSec, maxDpPerSec)
                        }
                    }
                }
                .horizontalScroll(scrollState)
        ) {
            val blockShape = shapeForCardStyle(cardStyle, compact = true)

            Box(
                modifier = Modifier
                    .width(totalWidthDp)
                    .fillMaxHeight()
                    .pointerInput(pxPerMs, totalTimelineMs) {
                        detectTapGestures { offset ->
                            val tappedMs = (offset.x / pxPerMs).toLong().coerceIn(0L, totalTimelineMs)
                            onSeekTo(tappedMs)
                        }
                    }
            ) {
                // Time ruler ticks along the top edge
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .align(Alignment.TopStart)
                ) {
                    val lineColor = onSurfaceVariant.copy(alpha = 0.45f)
                    val minorColor = onSurfaceVariant.copy(alpha = 0.2f)
                    var t = 0L
                    while (t <= totalTimelineMs) {
                        val x = t * pxPerMs
                        if (x <= size.width) {
                            drawLine(
                                color = lineColor,
                                start = Offset(x, size.height - 9f),
                                end = Offset(x, size.height),
                                strokeWidth = 1.5f
                            )
                            val halfX = (t + tickStepMs / 2L) * pxPerMs
                            if (halfX <= size.width) {
                                drawLine(
                                    color = minorColor,
                                    start = Offset(halfX, size.height - 4f),
                                    end = Offset(halfX, size.height),
                                    strokeWidth = 1f
                                )
                            }
                        }
                        t += tickStepMs
                    }
                }

                // Ruler timestamp labels (sparse enough to stay crisp and readable)
                val labelIndices = remember(totalTimelineMs, tickStepMs) {
                    val count = (totalTimelineMs / tickStepMs).toInt()
                    (0..count).toList()
                }
                labelIndices.forEach { stepIdx ->
                    val tMs = stepIdx * tickStepMs
                    val totalSec = (tMs / 1000L).toInt()
                    val mins = totalSec / 60
                    val secs = totalSec % 60
                    val label = if (mins > 0) "%d:%02d".format(mins, secs) else "${secs}s"
                    val xPx = tMs * pxPerMs
                    Text(
                        text = label,
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        color = onSurfaceVariant.copy(alpha = 0.78f),
                        modifier = Modifier
                            .offset { IntOffset((xPx + 4f).roundToInt(), 1) }
                    )
                }

                // Only compose cues that are near the visible horizontal window for smooth 60fps performance
                val visibleStartPx = (scrollState.value - 240).coerceAtLeast(0).toFloat()
                val visibleEndPx = (scrollState.value + 1600).toFloat()
                val visibleCueIndices = remember(cues, pxPerMs, scrollState.value, totalTimelineMs) {
                    val out = ArrayList<Int>()
                    for (i in cues.indices) {
                        val c = cues[i]
                        val startPx = c.startMs * pxPerMs
                        val endPx = max(c.endMs * pxPerMs, startPx + 22f)
                        if (endPx >= visibleStartPx && startPx <= visibleEndPx) {
                            out.add(i)
                        }
                    }
                    out
                }

                // Subtitle cue blocks
                visibleCueIndices.forEach { idx ->
                    val cue = cues[idx]
                    val isDragging = draggingCueIdx == idx
                    val isActive = idx in activeSet
                    val cueDurationMs = (cue.endMs - cue.startMs).coerceAtLeast(100L)
                    val offsetMs = if (isDragging) dragDeltaMs else 0L
                    val effectiveStartMs = (cue.startMs + offsetMs).coerceAtLeast(0L)
                    val blockXPx = effectiveStartMs * pxPerMs
                    val blockWidthPx = (cueDurationMs * pxPerMs).coerceAtLeast(with(density) { 26.dp.toPx() })
                    val blockWidthDp = with(density) { blockWidthPx.toDp() }

                    val bgColor = when {
                        isDragging -> playheadColor.copy(alpha = 0.48f)
                        isActive -> primaryColor.copy(alpha = 0.44f)
                        cue.isModified -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)
                        else -> primaryColor.copy(alpha = 0.22f)
                    }
                    val borderColor = when {
                        isDragging -> playheadColor
                        isActive -> primaryColor
                        else -> primaryColor.copy(alpha = 0.55f)
                    }

                    Box(
                        modifier = Modifier
                            .offset {
                                val laneY = if (idx % 2 == 0) 20 else 22
                                IntOffset(blockXPx.roundToInt(), with(density) { laneY.dp.roundToPx() })
                            }
                            .width(blockWidthDp)
                            .height(36.dp)
                            .clip(blockShape)
                            .background(bgColor)
                            .border(
                                width = if (isDragging || isActive) 1.5.dp else 1.dp,
                                color = borderColor,
                                shape = blockShape
                            )
                            // Tap jumps video to cue start; drag shifts timing left/right
                            .pointerInput(cue.id, idx, pxPerMs) {
                                detectTapGestures {
                                    onSeekTo(cue.startMs)
                                }
                            }
                            .pointerInput(cue.id, idx, pxPerMs) {
                                detectHorizontalDragGestures(
                                    onDragStart = {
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
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        val deltaMs = (dragAmount / pxPerMs).toLong()
                                        val clamped = (dragDeltaMs + deltaMs).coerceAtLeast(-cue.startMs)
                                        dragDeltaMs = clamped
                                    }
                                )
                            }
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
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

                // Live Playhead indicator line
                val headXPx = (currentPositionMs.coerceIn(0L, totalTimelineMs) * pxPerMs)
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
