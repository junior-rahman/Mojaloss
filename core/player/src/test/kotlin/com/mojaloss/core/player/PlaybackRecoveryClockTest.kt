package com.mojaloss.core.player

import com.mojaloss.core.model.PlaybackPhase
import com.mojaloss.core.model.PlaybackRecoveryPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackRecoveryClockTest {
    @Test fun longPreparationDoesNotConsumeTheReadyPlaybackStallBudget() {
        val clock = PlaybackRecoveryClock()
        clock.startPreparation(1_000)
        clock.prepareTracks(17_000)
        clock.onReady(18_000)

        // Native008 reached READY after a long buffer, then was incorrectly paused
        // only 976ms later while the advancing-sample baseline was still settling.
        assertFalse(clock.isPreparing)
        assertFalse(clock.preparationTimedOut(18_976))
        assertEquals(0L, clock.stalledForMs(18_976))
        assertFalse(offer(clock, 18_976))
        assertFalse(offer(clock, 30_999))
        assertTrue(offer(clock, 31_000))
    }

    @Test fun preparationStillTimesOutAtTwentySecondsDespiteTrackGrace() {
        val clock = PlaybackRecoveryClock()
        clock.startPreparation(0)
        clock.prepareTracks(19_999)

        assertTrue(clock.isPreparing)
        assertFalse(clock.preparationTimedOut(19_999))
        assertTrue(clock.preparationTimedOut(20_000))
        assertTrue(clock.isPreparingTracks(20_000))
        assertEquals(0L, clock.stalledForMs(20_000))
    }

    @Test fun repeatedReadyNotificationsDoNotConcealARealPlaybackStall() {
        val clock = PlaybackRecoveryClock()
        clock.startPreparation(0)
        clock.onReady(1_000)
        clock.onReady(2_000)
        clock.onReady(12_999)

        assertFalse(offer(clock, 12_999, phase = PlaybackPhase.BUFFERING))
        clock.onReady(13_000)
        assertTrue(offer(clock, 13_000))
        assertTrue(offer(clock, 13_000, phase = PlaybackPhase.BUFFERING))
    }

    @Test fun confirmedMovementRestartsTheFiniteStallBudget() {
        val clock = PlaybackRecoveryClock()
        val progress = AdvancingProgressTracker()
        clock.startPreparation(0)
        clock.onReady(1_000)
        assertFalse(progress.observe(1_000, 4_500, actuallyPlaying = true))
        assertTrue(progress.observe(1_500, 5_000, actuallyPlaying = true))
        clock.restartStallTimer(5_000)

        assertEquals(1_500L, progress.lastAdvancingPositionMs)
        assertFalse(offer(clock, 16_999))
        assertTrue(offer(clock, 17_000))
    }

    @Test fun automaticTrackGraceDoesNotRenewAGenuineStallWithoutMotion() {
        val clock = PlaybackRecoveryClock()
        clock.startPreparation(0)
        clock.onReady(1_000)
        clock.prepareTracks(12_000)
        clock.prepareTracks(12_500)

        assertTrue(clock.isPreparingTracks(12_999))
        assertFalse(offer(clock, 12_999))
        assertFalse(clock.isPreparingTracks(13_000))
        assertTrue(offer(clock, 13_000))
        clock.prepareTracks(22_000)
        assertTrue(offer(clock, 24_000))
    }

    @Test fun continuousAutomaticTrackCallbacksCannotExcludeTheTwelveSecondStallDeadline() {
        val clock = PlaybackRecoveryClock()
        clock.startPreparation(0)
        clock.onReady(1_000)
        for (now in 1_500L..12_500L step 500) {
            clock.prepareTracks(now)
            assertFalse(offer(clock, now))
        }
        clock.prepareTracks(12_999)
        assertTrue(clock.isPreparingTracks(12_999))
        assertFalse(offer(clock, 12_999))
        clock.prepareTracks(13_000)
        assertFalse(clock.isPreparingTracks(13_000))
        assertEquals(12_000L, clock.stalledForMs(13_000))
        assertTrue(offer(clock, 13_000))
        clock.prepareTracks(13_500)
        assertFalse(clock.isPreparingTracks(13_500))
        assertTrue(offer(clock, 13_500))
    }

    @Test fun explicitTrackSelectionStartsAFreshBudgetAfterItsGrace() {
        val clock = PlaybackRecoveryClock()
        clock.startPreparation(0)
        clock.onReady(1_000)
        clock.beginTrackSelection(12_500)

        assertTrue(clock.isPreparingTracks(14_499))
        assertFalse(clock.isPreparingTracks(14_500))
        assertEquals(0L, clock.stalledForMs(14_500))
        assertFalse(offer(clock, 14_500))
        for (now in 15_000L..26_000L step 500) {
            clock.prepareTracks(now)
            assertFalse(offer(clock, now))
        }
        assertFalse(offer(clock, 26_499))
        clock.prepareTracks(26_500)
        assertTrue(offer(clock, 26_500))
    }

    @Test fun retryStartsFreshPreparationAndDiscardsPreviousTrackGrace() {
        val clock = PlaybackRecoveryClock()
        clock.startPreparation(0)
        clock.onReady(1_000)
        clock.prepareTracks(20_000)
        clock.startPreparation(21_000)

        assertTrue(clock.isPreparing)
        assertFalse(clock.isPreparingTracks(21_000))
        assertEquals(0L, clock.stalledForMs(21_000))
        assertFalse(clock.preparationTimedOut(21_000))
        clock.onReady(22_000)
        assertFalse(clock.preparationTimedOut(22_000))
        assertFalse(offer(clock, 33_999))
        assertTrue(offer(clock, 34_000))
    }

    @Test fun elapsedStallStillExcludesPauseBackgroundAndRestoration() {
        val clock = PlaybackRecoveryClock()
        clock.startPreparation(0)
        clock.onReady(1_000)

        assertTrue(offer(clock, 13_000))
        assertFalse(offer(clock, 13_000, phase = PlaybackPhase.PAUSED))
        assertFalse(offer(clock, 13_000, phase = PlaybackPhase.ENDED))
        assertFalse(offer(clock, 13_000, requestedPlay = false))
        assertFalse(offer(clock, 13_000, appActive = false))
        assertFalse(offer(clock, 13_000, restoring = true))
    }

    private fun offer(
        clock: PlaybackRecoveryClock,
        nowMs: Long,
        phase: PlaybackPhase = PlaybackPhase.PLAYING,
        requestedPlay: Boolean = true,
        appActive: Boolean = true,
        restoring: Boolean = false,
    ) = PlaybackRecoveryPolicy.shouldOfferRecovery(
        phase, requestedPlay, appActive, restoring,
        clock.isPreparingTracks(nowMs), clock.stalledForMs(nowMs),
    )
}
