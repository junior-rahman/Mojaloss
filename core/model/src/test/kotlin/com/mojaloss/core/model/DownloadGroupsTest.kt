package com.mojaloss.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadGroupsTest {
    private fun ep(id: String, name: String, series: String?, sid: String?, s: Int?, e: Int?, mb: Long) =
        DownloadItem(id, "o", MediaTitle(id, name, MediaKind.EPISODE, seriesId = sid, seriesTitle = series, seasonNumber = s, episodeNumber = e),
            DownloadStatus.READY, mb * 1_000_000, mb * 1_000_000)
    private val movie = DownloadItem("m", "o", MediaTitle("m", "Matchbox", MediaKind.MOVIE), DownloadStatus.READY, 1, 1)

    @Test fun groupsBySeriesThenSeasonAndSortsEpisodes() {
        val g = groupDownloads(listOf(
            ep("4", "Malware", "Black Mirror", "bm", 1, 4, 336), ep("2", "Theseus", "Black Mirror", "bm", 1, 2, 359),
            ep("x", "Pilot", "Black Mirror", "bm", 2, 1, 100), ep("1", "No Strings", "Alpha", "a", 1, 1, 798), movie))
        assertEquals(listOf("Alpha", "Black Mirror"), g.series.map { it.name })
        val bm = g.series[1]
        assertEquals(listOf(1, 2), bm.seasons.map { it.number })
        assertEquals(listOf("Theseus", "Malware"), bm.seasons[0].episodes.map { it.title.title })
        assertEquals(3, bm.count); assertEquals(795_000_000L, bm.totalBytes)
        assertEquals(listOf("Matchbox"), g.movies.map { it.title.title })
    }

    @Test fun legacyRowsWithoutSeriesNameFallBackGracefully() {
        val g = groupDownloads(listOf(ep("1", "Reboot", null, "s9", 1, 3, 1), ep("2", "Loose", null, null, null, null, 1)))
        assertEquals(listOf("Unknown series", "Unknown series"), g.series.map { it.name })
        assertEquals("S1 · E3 · Reboot", episodeLabel(g.series.first { it.key == "s9" }.episodes.single().title))
        assertEquals("Loose", episodeLabel(g.series.first { it.key == "unknown" }.episodes.single().title))
    }
}
