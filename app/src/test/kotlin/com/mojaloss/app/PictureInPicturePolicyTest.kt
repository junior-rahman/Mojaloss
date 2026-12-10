package com.mojaloss.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PictureInPicturePolicyTest {
    @Test fun onlyWhilePlayingVisibleVideo() {
        assertTrue(PictureInPicturePolicy.eligible(videoVisible = true, playing = true))
        assertFalse(PictureInPicturePolicy.eligible(videoVisible = true, playing = false))
        assertFalse(PictureInPicturePolicy.eligible(videoVisible = false, playing = true))
    }
    @Test fun manualEntryOnlyBeforeAndroid12() {
        assertTrue(PictureInPicturePolicy.shouldEnterOnLeave(30, eligible = true, supported = true))
        assertFalse(PictureInPicturePolicy.shouldEnterOnLeave(31, eligible = true, supported = true))
        assertFalse(PictureInPicturePolicy.shouldEnterOnLeave(30, eligible = true, supported = false))
    }
}
