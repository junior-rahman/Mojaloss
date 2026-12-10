package com.mojaloss.app.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.mojaloss.app.feature.ui.DownloadsScreen
import com.mojaloss.app.feature.ui.HomeScreen
import com.mojaloss.app.feature.ui.SettingsScreen
import com.mojaloss.app.feature.ui.TitleScreen
import com.mojaloss.app.feature.ui.ConnectScreen
import com.mojaloss.app.feature.ui.SearchScreen
import com.mojaloss.app.feature.ui.SearchRecents
import com.mojaloss.app.feature.ui.ApproveDeviceContent
import com.mojaloss.core.model.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** REAL app composables (0.1.24) with SAMPLE data, for side-by-side comparison with v4-NN renders. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class RealApp0124DesignPreviewTest : HomePreviewBase() {
    private val shows = listOf("Ted Lasso", "Fargo", "Reacher", "Elsbeth", "Outlander: Blood of My Blood", "Severance").mapIndexed { i, n -> MediaTitle("t$i", n, MediaKind.SERIES, year = 2020 + i % 6, genre = "Drama") }
    private val site = SiteTodayState(ContentStatus.READY, shows.take(4).mapIndexed { i, t -> SiteTodayEntry(t, "S${i + 1}E${i + 2}", true, i == 1) })

    @Composable private fun home() = HomeScreen(CatalogSnapshot(ContentStatus.READY, shows), {}, {},
        resumeState = HomeResumeState(ContentStatus.READY, shows.take(3).map { it.copy(runtimeMs = 3_000_000, confirmedResumeMs = 1_200_000) }),
        streamingPlatforms = StreamingPlatformsState(ContentStatus.READY, listOf("netflix" to "Netflix", "prime" to "Prime", "hbo" to "HBO", "hulu" to "Hulu").mapIndexed { i, (s, n) -> StreamingPlatform(i.toLong(), n, s, 10) }),
        onMyList = {}, onDownloads = {}, onSeeAll = {}, siteToday = site)

    private fun ep(id: String, name: String, s: String, e: Int, st: DownloadStatus = DownloadStatus.READY, done: Long = 340) =
        DownloadItem(id, "sample", MediaTitle(id, name, MediaKind.EPISODE, seriesId = s.lowercase(), seriesTitle = s, seasonNumber = 1, episodeNumber = e), st, done * 1_000_000, 340_000_000)

    @Test fun homeDark() = render("0124-home-dark.png", true) { home() }
    @Test fun homeLight() = render("0124-home-light.png", false) { home() }
    @Test fun homeFont13() = render("0124-home-fontscale-1.3.png", true) {
        val d = LocalDensity.current; CompositionLocalProvider(LocalDensity provides Density(d.density, 1.3f)) { home() } }
    @Test fun detail() = render("0124-detail-dark.png", true) {
        TitleScreen(MediaTitle("m1", "Zombieland", MediaKind.MOVIE, year = 2009, genre = "Comedy", isPlayable = true),
            FavoriteState(), emptyList(), {}, {}, {}, {}, {}) }
    @Test fun downloads() = render("0124-downloads-dark.png", true) {
        DownloadsScreen(DownloadLibrary(listOf(ep("e1", "Pilot", "Sample Series A", 1), ep("e2", "Theseus", "Sample Series A", 2), ep("e3", "No Strings", "No Strings", 1, DownloadStatus.DOWNLOADING, 130)),
            initialized = true, ownerKey = "sample", usedBytes = 2_870_000_000, freeBytes = 41_200_000_000), {}, {}, {}, {}, {}, {}, {}) }
    @Test fun settings() = render("0124-settings-dark.png", true) {
        SettingsScreen(AppPreferences(), "Juel", {}, {}, {}, onCheckUpdates = {}, appVersion = "0.1.24", onApproveDevice = {}) }
    @Test fun signIn() = render("0124-sign-in.png", true) { ConnectScreen(SessionState.SignedOut, {}, { _, _, _ -> }, {}, initialServerUrl = "https://www.mojaloss.stream/jelly", onCheckUpdates = {}) }
    @Test fun joinCode() = render("0124-join-code.png", true) { ConnectScreen(SessionState.Waiting("482913", System.currentTimeMillis() + 240_000), {}, { _, _, _ -> }, {}, initialServerUrl = "https://www.mojaloss.stream/jelly") }
    @Test fun approveDevice() = render("0124-approve-device.png", true) { ApproveDeviceContent("4829", {}, false, null, false, {}, {}, {}) }
    @Test fun searchEmpty() = render("0124-search-empty.png", true) { SearchRecents.items.clear(); SearchRecents.add("ted lasso"); SearchRecents.add("batman"); SearchScreen(CatalogSnapshot(ContentStatus.READY, shows, isDemo = true), "", {}, {}, onClose = {}) }
    @Test fun searchResults() = render("0124-search-results.png", true) { SearchScreen(CatalogSnapshot(ContentStatus.READY, shows, isDemo = true), "e", {}, {}, onClose = {}) }
}
