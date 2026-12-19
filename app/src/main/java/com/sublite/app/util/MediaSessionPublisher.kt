package com.sublite.app.util

import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.SystemClock

/**
 * Passive, zero-dependency MediaSession metadata publisher for companion apps
 * (e.g., Kizzy Media RPC). Intentionally requests no audio focus and registers
 * no media button actions so it never steals playback controls from music apps.
 */
object MediaSessionPublisher {

    private var session: MediaSession? = null
    private var lastTitle: String? = null
    private var lastStatus: String? = null
    private var lastFormat: String? = null
    private var lastDurationMs: Long = -1L

    fun update(
        context: Context,
        projectTitle: String,
        subtitleStatus: String,
        formatLabel: String,
        durationMs: Long = 0L,
        positionMs: Long = 0L,
        isPlaying: Boolean = true
    ) {
        runCatching {
            val activeSession = session ?: MediaSession(context.applicationContext, "SubLite").also {
                session = it
                lastTitle = null
                lastStatus = null
                lastFormat = null
                lastDurationMs = -1L
            }

            val safeTitle = projectTitle.ifBlank { "SubLite" }
            if (safeTitle != lastTitle || subtitleStatus != lastStatus ||
                formatLabel != lastFormat || durationMs != lastDurationMs
            ) {
                val metaBuilder = MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, safeTitle)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, subtitleStatus)
                    .putString(MediaMetadata.METADATA_KEY_ALBUM, formatLabel)

                if (durationMs > 0L) {
                    metaBuilder.putLong(MediaMetadata.METADATA_KEY_DURATION, durationMs)
                }
                activeSession.setMetadata(metaBuilder.build())
                lastTitle = safeTitle
                lastStatus = subtitleStatus
                lastFormat = formatLabel
                lastDurationMs = durationMs
            }

            val state = PlaybackState.Builder()
                .setActions(0L)
                .setState(
                    if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    positionMs.coerceAtLeast(0L),
                    if (isPlaying) 1f else 0f,
                    SystemClock.elapsedRealtime()
                )
                .build()
            activeSession.setPlaybackState(state)
            if (!activeSession.isActive) {
                activeSession.isActive = true
            }
        }
    }

    fun release() {
        runCatching {
            session?.isActive = false
            session?.release()
        }
        session = null
        lastTitle = null
        lastStatus = null
        lastFormat = null
        lastDurationMs = -1L
    }
}
