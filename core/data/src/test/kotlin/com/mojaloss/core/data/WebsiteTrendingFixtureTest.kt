package com.mojaloss.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Real page saved from https://www.mojaloss.stream/trending/ on 2026-10-22 (public HTML, no account). */
class WebsiteTrendingFixtureTest {
    private val html = requireNotNull(javaClass.getResource("/fixtures/mojaloss-trending-2026-10-22.html")).readText()

    @Test fun parsesTheSavedLivePage() {
        val trends = WebsiteTrending.parse(html)
        assertTrue("expected real rows", trends.isNotEmpty())
        assertEquals((1..trends.size).toList(), trends.map { it.rank }) // ranks come from the page, contiguous, never invented
        assertTrue(trends.all { it.name.isNotBlank() })
    }

    @Test fun truncatedPageIsRejectedNotPartiallyRanked() {
        val cut = html.substring(0, html.indexOf("list-rank") + 20)
        assertTrue(runCatching { WebsiteTrending.parse(cut) }.isFailure)
    }
}
