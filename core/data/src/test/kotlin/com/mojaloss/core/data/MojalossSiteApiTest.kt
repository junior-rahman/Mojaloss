package com.mojaloss.core.data

import com.mojaloss.core.model.ContentStatus
import com.mojaloss.core.model.MediaKind
import com.mojaloss.core.model.MediaTitle
import com.mojaloss.core.model.SiteTodayEntry
import com.mojaloss.core.model.SiteTodayState
import org.junit.Assert.*
import org.junit.Test

class MojalossSiteApiTest {
    private fun fixture() = checkNotNull(javaClass.classLoader?.getResource("fixtures/site-today.json")).readText()

    @Test fun parsesSavedRealTodayFeed() {
        val posts = MojalossSiteApi.parseToday(fixture())
        assertEquals(20, posts.size)
        val first = posts.first()
        assertEquals("Eternally Yours", first.name); assertEquals(2026, first.year)
        assertEquals(MediaKind.SERIES, first.kind); assertEquals("S1 E1", first.episode); assertTrue(first.isNew)
        assertTrue(posts.filter { it.kind == MediaKind.MOVIE }.all { it.episode == null })
    }

    @Test fun episodeLabelsAreStrict() {
        assertEquals("S2 E6", MojalossSiteApi.episodeLabel("S2E6"))
        assertEquals("S10 E2", MojalossSiteApi.episodeLabel("s10e02"))
        assertNull(MojalossSiteApi.episodeLabel("Season 2")); assertNull(MojalossSiteApi.episodeLabel(null))
    }

    @Test fun malformedFeedsYieldNothing() {
        assertTrue(MojalossSiteApi.parseToday("{}").isEmpty())
        assertTrue(MojalossSiteApi.parseToday("""{"posts":[{"title":"X (2020)","type":"podcast"}]}""").isEmpty())
    }

    @Test fun rowsSplitNewAnd4kAndDedupe() {
        val a = MediaTitle("a", "A", MediaKind.SERIES); val b = MediaTitle("b", "B")
        val s = SiteTodayState(ContentStatus.READY, listOf(SiteTodayEntry(a, "S1 E2", true, false), SiteTodayEntry(a, "S1 E1", true, false), SiteTodayEntry(b, null, false, true)))
        assertEquals(listOf("a"), s.newToday.map { it.title.id })
        assertEquals(listOf("b"), s.upgradedTo4k.map { it.title.id })
        assertEquals("S1 E2", s.badgeFor("a")?.episodeLabel)
    }

    @Test fun pollingFloorIsAtLeastFifteenMinutes() = assertTrue(MojalossSiteApi.MIN_REFRESH_MILLIS >= 15 * 60_000L)
}
