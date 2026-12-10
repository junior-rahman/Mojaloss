package com.mojaloss.core.data

import com.mojaloss.core.model.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebsitePlatformsTest {
    // Shape and values taken from the live /wp-json/wp/v2/categories response (2026-10-23).
    private val categories = """[
      {"id":21523,"count":2153,"name":"Netflix","slug":"netflix","parent":0},
      {"id":21525,"count":1638,"name":"Prime","slug":"prime","parent":0},
      {"id":21524,"count":153,"name":"Apple TV+","slug":"apple","parent":0},
      {"id":21527,"count":500,"name":"Disney+","slug":"disney","parent":0},
      {"id":21541,"count":0,"name":"Showtime","slug":"showtime","parent":0},
      {"id":1470,"count":2266,"name":"TV Shows","slug":"tv-shows","parent":0},
      {"id":1222,"count":1403,"name":"Hindi Movies","slug":"hindi","parent":0},
      {"id":9999,"count":4,"name":"Netflix","slug":"netflix","parent":1470}
    ]"""

    @Test fun mapsOnlyTopLevelPlatformCategoriesWithItems() {
        val dir = WebsitePlatforms.directory(WebsitePlatforms.parseCategories(categories))!!
        assertEquals(1470L, dir.tvShowsId)
        assertEquals(listOf("Netflix", "Prime", "Disney+", "Apple TV+"), dir.platforms.map { it.name })
        assertTrue(dir.platforms.none { it.slug == "showtime" }) // empty platform hidden
        assertTrue(dir.platforms.none { it.slug == "hindi" })    // language category is not a platform
        assertEquals(2153, dir.platforms.first().count)
    }

    @Test fun platformsWithZeroLibraryMatchesAreHidden() {
        val dir = WebsitePlatforms.directory(WebsitePlatforms.parseCategories(categories))!!
        val shown = WebsitePlatforms.visiblePlatforms(dir.platforms, mapOf(21523L to 1, 21525L to 0, 21527L to 3))
        assertEquals(listOf("Netflix", "Disney+"), shown.map { it.name })
        assertTrue(WebsitePlatforms.visiblePlatforms(dir.platforms, emptyMap()).isEmpty())
    }

    @Test fun emptyOrUnrecognizedDirectoryShowsNoRow() {
        assertTrue(WebsitePlatforms.directory(WebsitePlatforms.parseCategories(
            """[{"id":1470,"count":1,"name":"TV Shows","slug":"tv-shows","parent":0}]"""))!!.platforms.isEmpty())
        assertNull(WebsitePlatforms.directory(emptyList()))
    }

    @Test fun movieAndSeriesQueriesSplitOnTvShowsCategory() {
        val movies = WebsitePlatforms.postsUrl(21523, 1470, MediaKind.MOVIE, 1)
        val series = WebsitePlatforms.postsUrl(21523, 1470, MediaKind.SERIES, 2)
        assertTrue(movies.contains("categories=21523&categories_exclude=1470"))
        assertTrue(series.contains("categories%5Bterms%5D=21523%2C1470&categories%5Boperator%5D=AND"))
        assertTrue(series.contains("page=2"))
        assertTrue(movies.startsWith("https://www.mojaloss.stream/wp-json/wp/v2/posts?"))
    }

    @Test fun postTitlesParseNameAndYear() {
        val page = WebsitePlatforms.parsePosts("""[
          {"id":1,"title":{"rendered":"Nobody Wants This (2024-)"}},
          {"id":2,"title":{"rendered":"Gifted Hands The Ben Carson Story (2009)"}},
          {"id":3,"title":{"rendered":"Tom &#038; Jerry"}}]""", 3, 1)
        assertEquals(WebsitePost("Nobody Wants This", 2024), page.posts[0])
        assertEquals(WebsitePost("Gifted Hands The Ben Carson Story", 2009), page.posts[1])
        assertEquals(WebsitePost("Tom & Jerry", null), page.posts[2])
        assertNull(WebsitePlatforms.post("  "))
    }
}
