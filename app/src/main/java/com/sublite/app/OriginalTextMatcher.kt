package com.sublite.app

import com.sublite.app.model.SubtitleCue
import kotlin.math.abs

/**
 * Matches an active/edited [SubtitleCue] to its original source text inside [originalCues].
 *
 * Designed specifically to prevent overlapping or simultaneous subtitles (e.g. an ASS
 * typesetting line and a normal dialogue line sharing the exact same start/end timestamp,
 * or 5 cues overlapping inside the same second) from duplicating or swapping original text.
 */
object OriginalTextMatcher {

    private const val NEAR_TOLERANCE_MS = 250L

    fun findOriginalText(
        cues: List<SubtitleCue>,
        targetIndex: Int,
        originalCues: List<SubtitleCue>,
        originalTextById: Map<Long, String> = originalCues.associate { it.id to it.text }
    ): String? {
        val target = cues.getOrNull(targetIndex) ?: return null
        if (originalCues.isEmpty()) return null

        val targetHasAss = hasAssOverrideTags(target.text)

        // 1. Exact timestamp matches
        val exactOrig = originalCues.filter {
            it.startMs == target.startMs && it.endMs == target.endMs
        }
        if (exactOrig.isNotEmpty()) {
            // 1a. Exact ID match inside the same timestamp bucket is authoritative
            exactOrig.firstOrNull { it.id == target.id }?.let { return it.text }

            if (exactOrig.size == 1) {
                val exactPeersCount = cues.count {
                    it.startMs == target.startMs && it.endMs == target.endMs
                }
                if (exactPeersCount == 1) {
                    return exactOrig[0].text
                }
                // Multiple active cues share this timestamp while only one original cue exists:
                // Only match if style/ASS-tag nature aligns (avoid copying dialogue text onto an ASS sign)
                val sole = exactOrig[0]
                if (sole.style == target.style && hasAssOverrideTags(sole.text) == targetHasAss) {
                    return sole.text
                }
                return null
            }

            // Multiple original cues share the exact same timestamp -> match by signature + ordinal rank
            val peerIndices = cues.indices.filter { idx ->
                val c = cues[idx]
                c.startMs == target.startMs && c.endMs == target.endMs
            }

            // 1b. Match by (layer, style, isDialogue, hasAssTags) + ordinal rank
            matchByRank(
                targetIndex = targetIndex,
                cues = cues,
                peerIndices = peerIndices,
                origPeers = exactOrig
            ) { c -> Signature(c.layer, c.style, c.isDialogue, hasAssOverrideTags(c.text)) }?.let {
                return it.text
            }

            // 1c. Match by (layer, style) + ordinal rank
            matchByRank(
                targetIndex = targetIndex,
                cues = cues,
                peerIndices = peerIndices,
                origPeers = exactOrig
            ) { c -> Pair(c.layer, c.style) }?.let {
                return it.text
            }

            // 1d. Match by (style, hasAssTags) + ordinal rank
            matchByRank(
                targetIndex = targetIndex,
                cues = cues,
                peerIndices = peerIndices,
                origPeers = exactOrig
            ) { c -> Pair(c.style, hasAssOverrideTags(c.text)) }?.let {
                return it.text
            }

            // 1e. Match by hasAssTags + ordinal rank (separates ASS signs from normal dialogue)
            matchByRank(
                targetIndex = targetIndex,
                cues = cues,
                peerIndices = peerIndices,
                origPeers = exactOrig
            ) { c -> hasAssOverrideTags(c.text) }?.let {
                return it.text
            }

            // 1f. Match strictly by ordinal position among timestamp peers (no blind exact[0] copy)
            val peerRank = peerIndices.indexOf(targetIndex)
            if (peerRank in exactOrig.indices) {
                return exactOrig[peerRank].text
            }
            return null
        }

        // 2. Near timestamp fallback (±250ms), prioritizing ID / style / layer / ASS signature
        val nearOrig = originalCues.filter {
            abs(it.startMs - target.startMs) <= NEAR_TOLERANCE_MS &&
                abs(it.endMs - target.endMs) <= NEAR_TOLERANCE_MS
        }
        if (nearOrig.isNotEmpty()) {
            nearOrig.firstOrNull { it.id == target.id }?.let { return it.text }

            val best = nearOrig.minByOrNull { cand ->
                val timeDelta = abs(cand.startMs - target.startMs) + abs(cand.endMs - target.endMs)
                var penalty = 0L
                if (hasAssOverrideTags(cand.text) != targetHasAss) penalty += 10000L
                if (cand.style != target.style) penalty += 2000L
                if (cand.layer != target.layer) penalty += 500L
                if (cand.isDialogue != target.isDialogue) penalty += 5000L
                penalty + timeDelta
            }
            if (best != null) return best.text
        }

        // 3. Final fallback when cue count matches 1:1
        return if (cues.size == originalCues.size) {
            originalTextById[target.id]
        } else {
            null
        }
    }

    private data class Signature(
        val layer: String,
        val style: String,
        val isDialogue: Boolean,
        val hasAssTags: Boolean
    )

    private fun <K> matchByRank(
        targetIndex: Int,
        cues: List<SubtitleCue>,
        peerIndices: List<Int>,
        origPeers: List<SubtitleCue>,
        keySelector: (SubtitleCue) -> K
    ): SubtitleCue? {
        val target = cues[targetIndex]
        val targetKey = keySelector(target)
        val matchingPeerIndices = peerIndices.filter { keySelector(cues[it]) == targetKey }
        val matchingOrig = origPeers.filter { keySelector(it) == targetKey }
        if (matchingOrig.isEmpty()) return null
        val rank = matchingPeerIndices.indexOf(targetIndex)
        if (rank in matchingOrig.indices) {
            return matchingOrig[rank]
        }
        return null
    }

    fun hasAssOverrideTags(text: String): Boolean {
        val openIdx = text.indexOf('{')
        if (openIdx < 0) return false
        val closeIdx = text.indexOf('}', openIdx + 1)
        return closeIdx > openIdx
    }
}
