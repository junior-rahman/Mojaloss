package com.mojaloss.app.design

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.mojaloss.app.feature.ui.HomeScreen
import com.mojaloss.core.model.*
import com.mojaloss.core.ui.SageNavigation
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class HomeV3PhoneDesignPreviewTest : HomePreviewBase() {
    @Test fun dark() = render("home-3-phone-dark.png", true) { HomeV3(false) }
    @Test fun light() = render("home-3-phone-light.png", false) { HomeV3(false) }
    @Test fun series() = render("home-3-series-detail-dark.png", true) { SeriesDetailV3() }
    /** Current 0.1.21 Home (real HomeScreen + bottom nav) with sample data, for before/after. */
    @Test fun current() = render("home-3-before-current.png", true) {
        val titles = listOf("Ted Lasso", "Fargo", "Reacher", "Elsbeth").mapIndexed { i, n -> MediaTitle("t$i", n, MediaKind.SERIES, year = 2020) }
        Box(Modifier.fillMaxSize()) {
            HomeScreen(CatalogSnapshot(ContentStatus.READY, titles), {}, {},
                resumeState = HomeResumeState(ContentStatus.READY, titles.take(3)),
                streamingPlatforms = StreamingPlatformsState(ContentStatus.READY, listOf("netflix" to "Netflix", "prime" to "Prime", "hbo" to "HBO", "hulu" to "Hulu", "apple" to "Apple TV+").mapIndexed { i, (s, n) -> StreamingPlatform(i.toLong(), n, s, 10) }),
                onMyList = {}, onDownloads = {})
            SageNavigation(Destination.HOME, {}, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [35], qualifiers = "w411dp-h1900dp-xxhdpi")
class HomeV3FullFeedDesignPreviewTest : HomePreviewBase() {
    @Test fun full() = render("home-3-phone-dark-full.png", true) { HomeV3(false) }
}

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [35], qualifiers = "w841dp-h673dp-land-xxhdpi")
class HomeV3FoldDesignPreviewTest : HomePreviewBase() {
    @Test fun fold() = render("home-3-fold-dark.png", true) { HomeV3(true) }
}
