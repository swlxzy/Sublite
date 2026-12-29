package com.sublite.app.ui

import com.sublite.app.model.SubtitleCue
import kotlin.math.max

/**
 * Pure lane-packing and ruler-step math helpers extracted from SubtitleTimeline.kt.
 */
internal fun packCueLanes(cues: List<SubtitleCue>): Pair<IntArray, Int> {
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
