package com.mojaloss.core.player

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoDisplayAspectRatioTest {
    @Test fun widescreenUsesEncodedPictureHeightInsteadOfAReservedSixteenByNineBox() {
        assertEquals(2.4f, videoDisplayAspectRatio(1920, 800, 1f), .001f)
        assertEquals(16f / 9f, videoDisplayAspectRatio(1920, 1080, 1f), .001f)
    }
    @Test fun anamorphicPixelsAndPortraitVideoKeepTheirDisplayedProportions() {
        assertEquals(16f / 9f, videoDisplayAspectRatio(1440, 1080, 4f / 3f), .001f)
        assertEquals(9f / 16f, videoDisplayAspectRatio(1080, 1920, 1f), .001f)
    }
    @Test fun unknownAndCorruptDimensionsCannotCreateInfiniteOrZeroLayoutBounds() {
        listOf(Triple(0, 0, 1f), Triple(1920, 0, 1f), Triple(-1, 800, 1f),
            Triple(1920, 800, Float.NaN), Triple(1920, 800, Float.POSITIVE_INFINITY),
            Triple(1920, 800, 0f), Triple(Int.MAX_VALUE, 1, Float.MAX_VALUE)).forEach { (w, h, p) ->
            assertEquals(DEFAULT_VIDEO_ASPECT_RATIO, videoDisplayAspectRatio(w, h, p), 0f)
        }
    }
}
