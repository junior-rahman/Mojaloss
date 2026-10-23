package com.mojaloss.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlatformFilterTest {
    private fun t(id: String, kind: MediaKind, year: Int?, day: Long? = null, genre: String = "", rating: Float? = null) =
        MediaTitle(id, id, kind, year = year, releaseEpochDay = day, genre = genre, communityRating = rating)
    // Website post order (recently added first).
    private val state = StreamingPlatformTitlesState(1, ContentStatus.READY,
        movies = listOf(t("Old", MediaKind.MOVIE, 2009, genre = "Drama"), t("New", MediaKind.MOVIE, 2026, 20_400, "Action / Drama", 7.1f), t("Undated", MediaKind.MOVIE, null)),
        series = listOf(t("Doc", MediaKind.SERIES, 2025, 20_100, "Drama", 8.2f)))

    @Test fun defaultSortIsLatestReleaseWithUndatedLast() =
        assertEquals(listOf("New", "Doc", "Old", "Undated"), applyPlatformFilter(state, PlatformFilter()).map { it.id })

    @Test fun typeSplitAndRecentlyAddedKeepsSiteOrder() {
        assertEquals(listOf("Old", "New", "Undated"), applyPlatformFilter(state, PlatformFilter(MediaKind.MOVIE, sort = PlatformSort.RECENTLY_ADDED)).map { it.id })
        assertEquals(listOf("Doc"), applyPlatformFilter(state, PlatformFilter(MediaKind.SERIES)).map { it.id })
    }

    @Test fun genreYearTitleAndRating() {
        assertEquals(listOf("New"), applyPlatformFilter(state, PlatformFilter(genre = "Action")).map { it.id })
        assertEquals(listOf("New", "Doc"), applyPlatformFilter(state, PlatformFilter(yearFrom = 2020, yearTo = 2026)).map { it.id })
        assertEquals(listOf("Doc", "New", "Old", "Undated"), applyPlatformFilter(state, PlatformFilter(sort = PlatformSort.TITLE)).map { it.id })
        assertEquals(listOf("Doc", "New"), applyPlatformFilter(state, PlatformFilter(sort = PlatformSort.RATING)).map { it.id }.take(2))
        assertEquals(listOf("Action", "Drama"), platformGenres(state.movies + state.series))
        assertTrue(hasRatings(state.movies)); assertFalse(hasRatings(listOf(t("x", MediaKind.MOVIE, 1))))
    }
}
