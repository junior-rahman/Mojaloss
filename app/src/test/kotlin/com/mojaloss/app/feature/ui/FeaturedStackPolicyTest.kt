package com.mojaloss.app.feature.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeaturedStackPolicyTest {
    @Test fun cardWidthLeavesAnAdjacentPosterVisibleAndCapsFoldableWidths() {
        for (width in listOf(280f, 328f, 400f, 600f, 900f)) {
            val card = featuredCardWidth(width)
            assertTrue(card < width)
            assertTrue(card <= 320f)
        }
        assertEquals(209.92f, featuredCardWidth(328f), .01f)
        assertEquals(160f, featuredCardWidth(160f), 0f)
    }

    @Test fun largeFontCaptionsCannotOverflowTheUniformPortraitHeight() {
        assertEquals(360f, featuredCardHeight(240f, 150f), 0f)
        assertEquals(452f, featuredCardHeight(240f, 340f), 0f)
    }

    @Test fun selectionFollowsIdentityAcrossReorderingAndBoundsRemoval() {
        assertEquals(0, featuredRetainedPage(listOf("b", "a", "c"), "b", 1))
        assertEquals(1, featuredRetainedPage(listOf("a", "b"), "removed", 5))
        assertEquals(0, featuredRetainedPage(emptyList(), "removed", 5))
        assertEquals(0, featuredRetainedPage(listOf("a"), null, -1))
    }

    @Test fun backgroundBlendIsContinuousWhenPagerChangesItsNearestPage() {
        val before = featuredColorPosition(0, .49f, 3)
        val after = featuredColorPosition(1, -.49f, 3)
        assertEquals(0, before.from); assertEquals(1, before.to)
        assertEquals(0, after.from); assertEquals(1, after.to)
        assertEquals(.49f, before.fraction, .001f)
        assertEquals(.51f, after.fraction, .001f)
        assertEquals(featuredColorPosition(1, -.25f, 3), featuredColorPosition(0, .75f, 3))
    }

    @Test fun backgroundIndicesStayInsideTheRealTitlesIncludingTerminalAndEmptyCases() {
        assertEquals(FeaturedColorPosition(2, 2, 0f), featuredColorPosition(3, .2f, 3))
        assertEquals(FeaturedColorPosition(0, 1, 0f), featuredColorPosition(0, -.4f, 3))
        assertEquals(FeaturedColorPosition(0, 0, 0f), featuredColorPosition(8, .3f, 0))
        assertEquals(FeaturedColorPosition(1, 2, 0f), featuredColorPosition(1, Float.NaN, 3))
    }

    @Test fun dominantColorIgnoresLetterboxAndTransparentPixels() {
        val red = 0xffc42d29.toInt()
        val pixels = IntArray(100) { if (it < 60) 0xff000000.toInt() else if (it < 70) 0x0000ff00 else red }
        assertEquals(red, featuredDominantColor(pixels))
        assertNull(featuredDominantColor(intArrayOf(0x00000000, 0x1000ff00)))
        assertNull(featuredDominantColor(intArrayOf()))
    }

    @Test fun aTinySaturatedAccentCannotOverrideTheMainArtworkRegion() {
        val blue = 0xff265591.toInt()
        val pixels = IntArray(100) { if (it < 90) blue else 0xffef3155.toInt() }
        assertEquals(blue, featuredDominantColor(pixels))
    }

    @Test fun grayscaleAndNearlyBlackArtworkRetainTheirOwnAtmosphere() {
        assertEquals(0xff787878.toInt(), featuredDominantColor(IntArray(50) { 0xff787878.toInt() }))
        assertEquals(0xff111111.toInt(), featuredDominantColor(IntArray(50) { 0xff111111.toInt() }))
    }
}
