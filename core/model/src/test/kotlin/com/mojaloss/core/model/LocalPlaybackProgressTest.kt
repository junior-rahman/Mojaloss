package com.mojaloss.core.model

import org.junit.Assert.*
import org.junit.Test

class LocalPlaybackProgressTest {
    @Test fun deviceBookmarkSurvivesZeroServerResumeWithoutClaimingConfirmation() {
        val title = MediaTitle("episode", "Episode", confirmedResumeMs = 0, localProgress = LocalPlaybackProgress(21_000))
        assertEquals(21_000L, title.resumePositionMs)
        assertEquals(0L, title.confirmedResumeMs)
        assertFalse(title.isWatched)
    }
    @Test fun completionIsNotAResumeAndServerWatchedIsIndependentFromPosition() {
        assertEquals(0L, MediaTitle("episode", "Episode", confirmedResumeMs = 8_000,
            localProgress = LocalPlaybackProgress(10_000, ended = true)).resumePositionMs)
        assertTrue(MediaTitle("episode", "Episode", watched = true).isWatched)
        assertTrue(MediaTitle("episode", "Episode", localProgress = LocalPlaybackProgress(10_000, true)).isWatched)
    }
}
