package com.sublite.app.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.derivedStateOf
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
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Computes non-overlapping horizontal lanes for cues so simultaneous/overlapping
 * subtitles stack cleanly vertically instead of covering each other.
 * Returns Pair(laneByIndex, totalLaneCount).
 */
private fun packCueLanes(cues: List<SubtitleCue>): Pair<IntArray, Int> {
    val n = cues.size
    if (n == 0) return IntArray(0) to 1
    val lanes = IntArray(n)
    val order = cues.indices.sortedWith(compareBy<Int>({ cues[it].startMs }, { cues[it].endMs }))
    val laneEnds = ArrayList<Long>()
    // Add a tiny gap so touching blocks are clearly separated into readable rows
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
 * Interactive, crash-safe, multi-lane horizontal subtitle timeline placed below the video preview.
 * - Simultaneous subtitles automatically stack into separate non-overlapping vertical lanes.
 * - Vertical scrolling allows unlimited lanes below without crowding the video stage.
 * - Short tap on a block seeks to that cue's start; long-press + drag shifts its timing safely.
 * - Ruler labels are drawn directly on Canvas for smooth 60fps performance even on long 30m+ videos.
 * - Safe two-finger pinch-to-zoom and zoom slider adjust time scale without modifying subtitle data.
 * - Fully customizable block and playhead colors via hex overrides.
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

    val minDpPerSec = 24f
    val maxDpPerSec = 220f
    var dpPerSecond by remember { mutableFloatStateOf(72f) }
    val pxPerSecond = with(density) { dpPerSecond.dp.toPx() }
    val pxPerMs = (pxPerSecond / 1000f).coerceAtLeast(0.005f)

    val maxCueEndMs = remember(cues) { cues.maxOfOrNull { it.endMs } ?: 0L }
    val totalTimelineMs = remember(durationMs, maxCueEndMs) {
        max(max(durationMs, maxCueEndMs + 5_000L), 30_000L)
    }
    // Cap raw pixel width defensively to prevent Compose layout overflow on very long videos + max zoom
    val totalWidthPx = (totalTimelineMs.toDouble() * pxPerMs.toDouble())
        .coerceIn(360.0, 260_000.0)
        .toFloat()
    val effectivePxPerMs = (totalWidthPx / totalTimelineMs.toFloat()).coerceAtLeast(0.001f)
    val totalWidthDp = with(density) { totalWidthPx.toDp() }

    val (cueLanes, totalLaneCount) = remember(cues) { packCueLanes(cues) }
    val laneHeightDp = 32.dp
    val laneSpacingDp = 5.dp
    val rulerHeightDp = 22.dp
    val laneHeightPx = with(density) { laneHeightDp.toPx() }
    val laneSpacingPx = with(density) { laneSpacingDp.toPx() }
    val laneStepPx = laneHeightPx + laneSpacingPx

    // Viewport shows ~2 lanes cleanly and scrolls vertically when 3+ cues overlap
    val contentLanesHeightDp = (laneHeightDp + laneSpacingDp) * totalLaneCount.coerceAtLeast(1) + 8.dp
    val totalCanvasHeightDp = rulerHeightDp + contentLanesHeightDp
    val viewportHeightDp = when {
        totalLaneCount <= 1 -> 66.dp
        totalLaneCount == 2 -> 94.dp
        else -> 112.dp
    }

    val hScrollState = rememberScrollState()
    val vScrollState = rememberScrollState()
    var draggingCueIdx by remember { mutableStateOf<Int?>(null) }
    var dragDeltaMs by remember { mutableStateOf(0L) }
    val activeSet = remember(activeCueIndices) { activeCueIndices.toSet() }

    // Auto-follow playhead horizontally while playing (never interrupts dragging or manual scroll)
    LaunchedEffect(currentPositionMs, isPlaying, draggingCueIdx, effectivePxPerMs) {
        if (isPlaying && draggingCueIdx == null && !hScrollState.isScrollInProgress) {
            val headPx = (currentPositionMs * effectivePxPerMs).roundToInt()
            val viewMax = hScrollState.maxValue
            if (viewMax > 0) {
                val targetScroll = (headPx - 200).coerceIn(0, viewMax)
                if (abs(hScrollState.value - targetScroll) > 130) {
                    hScrollState.scrollTo(targetScroll)
                }
            }
        }
    }

    // Dynamic tick interval based on current zoom scale
    val tickStepMs = when {
        dpPerSecond >= 140f -> 1_000L
        dpPerSecond >= 80f -> 2_000L
        dpPerSecond >= 44f -> 5_000L
        else -> 10_000L
    }

    // Compute visible cue indices via derivedStateOf so horizontal scroll stays ultra-light
    val visibleCueIndices by remember(cues, effectivePxPerMs, totalTimelineMs) {
        derivedStateOf {
            val startPx = (hScrollState.value - 260).coerceAtLeast(0).toFloat()
            val endPx = (hScrollState.value + 1650).toFloat()
            val out = ArrayList<Int>(24)
            for (i in cues.indices) {
                val c = cues[i]
                val s = c.startMs * effectivePxPerMs
                val e = max(c.endMs * effectivePxPerMs, s + 28f)
                if (e >= startPx && s <= endPx) {
                    out.add(i)
                }
            }
            out
        }
    }

    val rulerTextPaint = remember(onSurfaceVariant, density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = onSurfaceVariant.copy(alpha = 0.8f).toArgb()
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
        // Compact header with zoom controls and live drag status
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
                        totalLaneCount > 1 -> "$zoomLabel ${(dpPerSecond / 72f * 100).roundToInt()}% • ${totalLaneCount}L"
                        else -> "$zoomLabel ${(dpPerSecond / 72f * 100).roundToInt()}% • $longPressHint"
                    },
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
                    .width(92.dp)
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

        val trackShape = when (cardStyle) {
            CardStyleTheme.SQUARE -> RoundedCornerShape(0.dp)
            CardStyleTheme.LIQUID_GLASS -> RoundedCornerShape(14.dp)
            else -> RoundedCornerShape(10.dp)
        }

        // Scrollable viewport: horizontal scroll for time, vertical scroll for unlimited overlapping lanes,
        // and safe 2-finger-only pinch-to-zoom that never fights 1-finger scrolling.
        Box(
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
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount >= 2) {
                                val zoom = event.calculateZoom()
                                if (zoom.isFinite() && abs(zoom - 1f) > 0.01f) {
                                    dpPerSecond = (dpPerSecond * zoom).coerceIn(minDpPerSec, maxDpPerSec)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
                .horizontalScroll(hScrollState, enabled = draggingCueIdx == null)
                .verticalScroll(vScrollState)
        ) {
            val blockShape = shapeForCardStyle(cardStyle, compact = true)

            Box(
                modifier = Modifier
                    .width(totalWidthDp)
                    .height(totalCanvasHeightDp)
                    .pointerInput(effectivePxPerMs, totalTimelineMs) {
                        detectTapGestures { offset ->
                            val tappedMs = (offset.x / effectivePxPerMs).toLong().coerceIn(0L, totalTimelineMs)
                            onSeekTo(tappedMs)
                        }
                    }
            ) {
                // Single lightweight Canvas for ruler ticks & timestamps (zero Text-node bloat, crash-free)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rulerHeightDp)
                        .align(Alignment.TopStart)
                ) {
                    val lineColor = onSurfaceVariant.copy(alpha = 0.48f)
                    val minorColor = onSurfaceVariant.copy(alpha = 0.22f)
                    val visStartMs = ((hScrollState.value - 200).coerceAtLeast(0) / effectivePxPerMs).toLong()
                    val visEndMs = ((hScrollState.value + 1650) / effectivePxPerMs).toLong().coerceAtMost(totalTimelineMs)
                    val firstTick = (visStartMs / tickStepMs) * tickStepMs
                    val labelBaselineY = size.height * 0.56f

                    var t = firstTick
                    while (t <= visEndMs) {
                        val x = t * effectivePxPerMs
                        if (x in 0f..size.width) {
                            drawLine(
                                color = lineColor,
                                start = Offset(x, size.height - 8f),
                                end = Offset(x, size.height),
                                strokeWidth = 1.5f
                            )
                            val totalSec = (t / 1000L).toInt()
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
                        val halfX = (t + tickStepMs / 2L) * effectivePxPerMs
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
                    // Subtle divider line separating ruler from cue lanes
                    drawLine(
                        color = onSurfaceVariant.copy(alpha = 0.22f),
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = 1f
                    )
                }

                // Non-overlapping subtitle cue blocks arranged by lane
                val rulerHeightPx = with(density) { rulerHeightDp.toPx() }
                visibleCueIndices.forEach { idx ->
                    val cue = cues.getOrNull(idx) ?: return@forEach
                    val lane = cueLanes.getOrElse(idx) { 0 }
                    val isDragging = draggingCueIdx == idx
                    val isActive = idx in activeSet
                    val cueDurationMs = (cue.endMs - cue.startMs).coerceAtLeast(100L)
                    val offsetMs = if (isDragging) dragDeltaMs else 0L
                    val effectiveStartMs = (cue.startMs + offsetMs).coerceAtLeast(0L)
                    val blockXPx = effectiveStartMs * effectivePxPerMs
                    val blockYPx = rulerHeightPx + 4f + (lane * laneStepPx)
                    val blockWidthPx = (cueDurationMs * effectivePxPerMs).coerceAtLeast(with(density) { 30.dp.toPx() })
                    val blockWidthDp = with(density) { blockWidthPx.toDp() }

                    val bgColor = when {
                        isDragging -> playheadColor.copy(alpha = 0.55f)
                        isActive -> blockBaseColor.copy(alpha = 0.48f)
                        cue.isModified -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.30f)
                        else -> blockBaseColor.copy(alpha = 0.24f)
                    }
                    val borderColor = when {
                        isDragging -> playheadColor
                        isActive -> blockBaseColor
                        else -> blockBaseColor.copy(alpha = 0.62f)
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
                            // Short tap seeks to cue start
                            .pointerInput(cue.id, idx) {
                                detectTapGestures {
                                    onSeekTo(cue.startMs)
                                }
                            }
                            // Long-press + drag shifts timing cleanly without interfering with normal scroll
                            .pointerInput(cue.id, idx, effectivePxPerMs) {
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
                                        val deltaMs = (dragAmount.x / effectivePxPerMs).toLong()
                                        val clamped = (dragDeltaMs + deltaMs).coerceAtLeast(-cue.startMs)
                                        dragDeltaMs = clamped
                                    }
                                )
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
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

                // Live Playhead line spanning across all lanes
                val headXPx = (currentPositionMs.coerceIn(0L, totalTimelineMs) * effectivePxPerMs)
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
