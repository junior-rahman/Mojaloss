package com.mojaloss.app.design

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class AllScreensV4DesignPreviewTest : HomePreviewBase() {
    @Test fun s01() = render("v4-01-sign-in-quick-connect.png", true) { V4SignIn() }
    @Test fun s02() = render("v4-02-home.png", true) { HomeV4(false) }
    @Test fun s03() = render("v4-03-search-empty.png", true) { V4SearchEmpty() }
    @Test fun s04() = render("v4-04-search-results.png", true) { V4SearchResults() }
    @Test fun s05() = render("v4-05-browse-library.png", true) { V4Browse() }
    @Test fun s06() = render("v4-06-platform.png", true) { V4Platform() }
    @Test fun s07() = render("v4-07-platform-filters-sort.png", true) { V4PlatformFilters() }
    @Test fun s08() = render("v4-08-new-today.png", true) { V4NewToday() }
    @Test fun s09() = render("v4-09-collections.png", true) { V4Collections() }
    @Test fun s10() = render("v4-10-collection-imdb-top-250.png", true) { V4Collection() }
    @Test fun s11() = render("v4-11-coming-soon.png", true) { V4Coming() }
    @Test fun s12() = render("v4-12-series-detail.png", true) { SeriesDetailV4() }
    @Test fun s13() = render("v4-13-movie-detail.png", true) { V4MovieDetail() }
    @Test fun s14() = render("v4-14-player-controls.png", true) { V4PlayerControls() }
    @Test fun s15() = render("v4-15-player-buffering-offline-slow.png", true) { V4PlayerBuffering() }
    @Test fun s16() = render("v4-16-player-subtitles.png", true) { V4PlayerSubtitles() }
    @Test fun s17() = render("v4-17-downloads.png", true) { V4Downloads() }
    @Test fun s18() = render("v4-18-my-list.png", true) { V4MyList() }
    @Test fun s19() = render("v4-19-request-report.png", true) { V4Request() }
    @Test fun s20() = render("v4-20-settings-updates.png", true) { V4Settings() }
}
