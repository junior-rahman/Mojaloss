package com.mojaloss.app.design

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class V5DesignPreviewTest : HomePreviewBase() {
    @Before fun on() { V5 = true } ; @After fun off() { V5 = false }
    @Test fun s01() = render("v5-01-sign-in-quick-connect.png", true) { V4SignIn() }
    @Test fun s02() = render("v5-02-home.png", true) { HomeV5(false) }
    @Test fun s03() = render("v5-03-search-empty.png", true) { V4SearchEmpty() }
    @Test fun s04() = render("v5-04-search-results.png", true) { V4SearchResults() }
    @Test fun s05() = render("v5-05-browse-library.png", true) { V4Browse() }
    @Test fun s06() = render("v5-06-platform.png", true) { V4Platform() }
    @Test fun s07() = render("v5-07-platform-filters-sort.png", true) { V4PlatformFilters() }
    @Test fun s08() = render("v5-08-new-today.png", true) { V4NewToday() }
    @Test fun s09() = render("v5-09-collections.png", true) { V4Collections() }
    @Test fun s10() = render("v5-10-collection-imdb-top-250.png", true) { V4Collection() }
    @Test fun s11() = render("v5-11-coming-soon.png", true) { V4Coming() }
    @Test fun s12() = render("v5-12-series-detail.png", true) { SeriesDetailV4() }
    @Test fun s13() = render("v5-13-movie-detail.png", true) { V4MovieDetail() }
    @Test fun s14() = render("v5-14-player-controls.png", true) { PlayerV5() }
    @Test fun s15() = render("v5-15-player-buffering-offline-slow.png", true) { PlayerV5Buffering() }
    @Test fun s16() = render("v5-16-player-subtitles.png", true) { PlayerV5Subtitles() }
    @Test fun s17() = render("v5-17-downloads.png", true) { DownloadsV5() }
    @Test fun s18() = render("v5-18-my-list.png", true) { V4MyList() }
    @Test fun s19() = render("v5-19-request-report.png", true) { V4Request() }
    @Test fun s20() = render("v5-20-settings-updates.png", true) { V4Settings() }
    @Test fun light() = render("v5-home-light.png", false) { HomeV5(false) }
}

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [35], qualifiers = "w841dp-h673dp-land-xxhdpi")
class V5FoldDesignPreviewTest : HomePreviewBase() {
    @Before fun on() { V5 = true } ; @After fun off() { V5 = false }
    @Test fun fold() = render("v5-home-fold.png", true) { HomeV5(true) }
}
