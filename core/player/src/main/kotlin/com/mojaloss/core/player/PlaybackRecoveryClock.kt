package com.mojaloss.core.player

import com.mojaloss.core.model.PlaybackRecoveryPolicy

/** Decoder preparation and its track grace do not spend the initial playback stall budget. */
internal class PlaybackRecoveryClock {
    private var preparationStartedAt: Long? = null
    private var stalledSince: Long? = null
    private var trackPreparationUntil = 0L

    val isPreparing: Boolean get() = preparationStartedAt != null

    fun startPreparation(nowMs: Long) {
        preparationStartedAt = nowMs
        stalledSince = null
        trackPreparationUntil = nowMs
    }

    fun onReady(nowMs: Long) {
        if (!isPreparing) return
        preparationStartedAt = null
        restartStallTimer(nowMs)
    }

    fun prepareTracks(nowMs: Long) {
        // Automatic track notifications are not observed motion. Only initial
        // READY, real advancement or an explicit operation restarts the budget.
        val graceUntil = nowMs + 2_000
        val stallDeadline = stalledSince?.takeUnless { isPreparing }
            ?.let { it + PlaybackRecoveryPolicy.STALL_TIMEOUT_MS }
        trackPreparationUntil = stallDeadline?.let { graceUntil.coerceAtMost(it) } ?: graceUntil
    }

    fun beginTrackSelection(nowMs: Long) {
        // A user selection owns a new operation budget, independent of the old
        // automatic-notification cap, including the complete track grace.
        trackPreparationUntil = nowMs + 2_000
        restartStallTimer(nowMs)
    }

    fun isPreparingTracks(nowMs: Long) = nowMs < trackPreparationUntil

    fun restartStallTimer(nowMs: Long) {
        stalledSince = nowMs.coerceAtLeast(trackPreparationUntil)
    }

    fun preparationTimedOut(nowMs: Long) = preparationStartedAt?.let { nowMs - it >= 20_000 } == true

    fun stalledForMs(nowMs: Long) = stalledSince?.let { (nowMs - it).coerceAtLeast(0) } ?: 0L
}
