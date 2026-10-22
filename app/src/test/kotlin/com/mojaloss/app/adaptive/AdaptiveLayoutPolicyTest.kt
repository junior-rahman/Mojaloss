package com.mojaloss.app.adaptive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AdaptiveLayoutPolicyTest {
    @Test fun phoneUsesBottomBar() = assertEquals(NavigationChrome.BOTTOM_BAR, navigationChrome(411f))
    @Test fun foldInnerDisplayUsesRail() = assertEquals(NavigationChrome.RAIL, navigationChrome(673f))
    @Test fun mediumBoundaryIsInclusive() = assertEquals(NavigationChrome.RAIL, navigationChrome(600f))
    @Test fun expandedUsesWideRail() = assertEquals(NavigationChrome.WIDE_RAIL, navigationChrome(840f))

    private val stack = listOf("shell", "title")
    private val isList = { k: String -> k == "shell" }
    private val isDetail = { k: String -> k == "title" }

    @Test fun listDetailOnlyWithSupportingPane() {
        assertEquals(0 to 1, listDetailPair(stack, true, isList, isDetail))
        assertNull(listDetailPair(stack, false, isList, isDetail))
    }
    @Test fun noPairWhenTopIsNotDetail() = assertNull(listDetailPair(listOf("shell", "player"), true, isList, isDetail))
    @Test fun noPairWhenDetailNotAboveList() = assertNull(listDetailPair(listOf("shell", "settings", "title"), true, isList, isDetail))
    @Test fun singleEntryIsNotPaired() = assertNull(listDetailPair(listOf("shell"), true, isList, isDetail))
    @Test fun foldInnerDisplaySupportsSupportingPane() =
        assertEquals(true, AdaptiveWindowInfo(673f, 841f).supportsSupportingPane && AdaptiveWindowInfo(673f, 841f).medium)
}
