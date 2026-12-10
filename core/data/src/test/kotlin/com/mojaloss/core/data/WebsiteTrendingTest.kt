package com.mojaloss.core.data

import com.mojaloss.core.model.MediaKind
import org.junit.Assert.*
import org.junit.Test

class WebsiteTrendingTest {
    private fun row(rank: Int, title: String, badge: String = "tv", url: String = "/a/") =
        """<div class="list-item"><div class="list-rank">$rank</div><div class="list-title"><a href="$url">$title</a></div><span class="badge $badge"></span></div>"""
    private fun page(vararg rows: String) = "<div id='listView'>${rows.joinToString("")}</div>"
    @Test fun readsRankTypeAndYearAndDecodesEntities() {
        val result = WebsiteTrending.parse(page(row(2,"A &amp; B (2022-)"), row(1,"Example (2026)", "movie")))
        assertEquals(listOf(1,2), result.map { it.rank })
        assertEquals("A & B", result[1].name)
        assertEquals(2022, result[1].year)
        assertEquals(MediaKind.SERIES, result[1].kind)
        assertEquals(MediaKind.MOVIE, result[0].kind)
    }
    @Test fun rejectsWrongOriginMissingMarkupAndDuplicateRanks() {
        for (html in listOf(page(row(1,"A",url="https://other.example/a")), page(row(1,"A"),row(1,"B")), "<html>Sign in</html>")) {
            assertTrue(runCatching { WebsiteTrending.parse(html) }.isFailure)
        }
    }
    @Test fun onlyUsesTheKnownProviderAndPreservesNameWords() {
        assertTrue(WebsiteTrending.supported("https://www.mojaloss.stream/jelly/"))
        assertFalse(WebsiteTrending.supported("https://www.mojaloss.stream.evil.example/"))
        assertEquals(WebsiteTrending.name("Spider-Man: Example"), WebsiteTrending.name("Spider Man Example"))
        assertNotEquals(WebsiteTrending.name("Example 2"), WebsiteTrending.name("Example"))
    }
}
