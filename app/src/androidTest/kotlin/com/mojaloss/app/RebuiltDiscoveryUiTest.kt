package com.mojaloss.app

import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.platform.graphics.HardwareRendererCompat
import com.mojaloss.app.feature.ui.*
import com.mojaloss.core.model.*
import com.mojaloss.core.ui.MojaLossTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Rebuilt 0.1.11 UI checks use local fixture data only. No server calls. */
class RebuiltDiscoveryUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun filtersKeepMultipleDraftSelectionsUntilApplyAndCancelKeepsAppliedSet() {
        filterTrace("method-start")
        val applied = mutableStateOf(BrowseFilter())
        val commits = mutableListOf<BrowseFilter>()
        filterTrace("fixture-set-content-before")
        compose.setContent { MojaLossTheme {
            BrowseScreen(CatalogSnapshot(ContentStatus.READY, listOf(MOVIE)), applied.value,
                { applied.value = it; commits += it }, {}, genreOptions = listOf("Drama", "Comedy"))
        } }
        filterTrace("fixture-set-content-after")
        filterTrace("open-filters-before")
        compose.onNodeWithText("Filters").performClick()
        filterTrace("open-filters-after")
        filterTrace("first-drama-scroll-before")
        val firstDrama = compose.onNodeWithTag("genre-option-Drama").performScrollTo()
        filterTrace("first-drama-scroll-after")
        firstDrama.performClick()
        filterTrace("first-comedy-scroll-before")
        val firstComedy = compose.onNodeWithTag("genre-option-Comedy").performScrollTo()
        firstComedy.performClick()
        filterTrace("first-comedy-click-after")
        compose.runOnIdle { assertTrue(commits.isEmpty()) }
        filterTrace("apply-scroll-before")
        val apply = compose.onNodeWithText("Apply filters").performScrollTo()
        apply.performClick()
        filterTrace("apply-click-after")
        compose.runOnIdle { assertEquals(setOf("Drama", "Comedy"), commits.single().genres) }
        filterTrace("reopen-filters-before")
        compose.onNodeWithText("Filters · 1").performClick()
        filterTrace("reopen-filters-after")
        filterTrace("second-drama-scroll-before")
        val secondDrama = compose.onNodeWithTag("genre-option-Drama").performScrollTo()
        secondDrama.performClick()
        filterTrace("cancel-scroll-before")
        val cancel = compose.onNodeWithText("Cancel").performScrollTo()
        cancel.performClick()
        filterTrace("cancel-click-after")
        compose.runOnIdle { assertEquals(1, commits.size); assertEquals(setOf("Drama", "Comedy"), applied.value.genres) }
    }

    @Test fun sameNameCastMembersKeepSeparateExactServerIdentities() {
        val opened = mutableListOf<String>()
        val title = MOVIE.copy(cast = listOf(CastMember("Same Name", id = "actor-one"), CastMember("Same Name", id = "actor-two")))
        compose.setContent { MojaLossTheme {
            TitleScreen(title, FavoriteState(), emptyList(), {}, {}, {}, {}, {}, onCast = { opened += it.id.orEmpty() })
        } }
        compose.onNodeWithTag("title-details").performScrollToNode(hasText("Cast"))
        compose.onNodeWithTag("cast-actor-one").performScrollTo().performClick()
        compose.onNodeWithTag("cast-actor-two").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf("actor-one", "actor-two"), opened) }
    }

    @Test fun inlinePlayerOccupiesPosterOpeningAndPendingSaveCannotDuplicateActions() {
        val favorite = mutableStateOf(FavoriteState(pending = true, desired = true))
        var saves = 0
        var plays = 0
        compose.setContent { MojaLossTheme {
            TitleScreen(MOVIE, favorite.value, emptyList(), {}, { saves++ }, { plays++ }, {}, {},
                inlinePlayer = { Text("Local inline player", Modifier.fillMaxWidth().testTag("inline-fixture")) })
        } }
        compose.onNodeWithTag("details-inline-player").assertIsDisplayed()
        compose.onNodeWithTag("inline-fixture").assertIsDisplayed()
        compose.onNodeWithTag("details-artwork-play").assertDoesNotExist()
        compose.onNodeWithTag("details-primary").assertDoesNotExist()
        compose.onNodeWithTag("details-save").assertIsNotEnabled()
        compose.runOnIdle { assertEquals(0, saves); assertEquals(0, plays); favorite.value = FavoriteState(error = "Server could not confirm Save") }
        compose.onNodeWithTag("details-save-retry").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, saves); assertEquals(0, plays) }
    }

    @Test fun profileShowsOnlyReturnedFieldsAndClearsPriorIdentityWhileNewAccountLoads() {
        val profile = mutableStateOf(ServerProfileState(ContentStatus.READY, ServerProfile("account-a", "Juel Hossain")))
        var refreshes = 0
        compose.setContent { MojaLossTheme { ServerProfileSection(profile.value) { refreshes++ } } }
        compose.onNodeWithText("Juel Hossain").assertIsDisplayed()
        compose.onNodeWithText("Administrator").assertDoesNotExist()
        compose.onNodeWithText("Member").assertDoesNotExist()
        compose.onNodeWithText("Last sign-in").assertDoesNotExist()
        compose.onNodeWithTag("server-profile-refresh").performClick()
        compose.runOnIdle { assertEquals(1, refreshes); profile.value = ServerProfileState() }
        compose.onNodeWithText("Juel Hossain").assertDoesNotExist()
        compose.onNodeWithContentDescription("Loading profile").assertIsDisplayed()
        compose.runOnIdle { profile.value = ServerProfileState(ContentStatus.ERROR, message = "Profile is unavailable") }
        compose.onNodeWithTag("server-profile-retry").performClick()
        compose.runOnIdle { assertEquals(2, refreshes) }
    }

    @Test fun trendingFollowsEmptyContinueWatchingAndUsesDistinctCinematicArtwork() {
        val opened = mutableListOf<String>()
        compose.setContent { MojaLossTheme {
            HomeScreen(CatalogSnapshot(ContentStatus.READY, isComplete = false), { opened += it.id }, {},
                resumeState = HomeResumeState(ContentStatus.READY), shelfStates = mapOf(HomeShelfKind.TRENDING to
                    HomeShelfState(ContentStatus.READY, listOf(MOVIE))))
        } }
        compose.onNodeWithTag("continue-empty").assertIsDisplayed()
        compose.onNodeWithText("Trending").assertIsDisplayed()
        val continueBottom = compose.onNodeWithTag("continue-empty").fetchSemanticsNode().boundsInRoot.bottom
        val trendingTop = compose.onNodeWithText("Trending").fetchSemanticsNode().boundsInRoot.top
        assertTrue(trendingTop >= continueBottom)
        val card = compose.onNodeWithTag("trending-card-movie").fetchSemanticsNode().boundsInRoot
        assertEquals(1.5f, card.width / card.height, .02f)
        compose.onNodeWithTag("trending-card-movie").performClick()
        compose.runOnIdle { assertEquals(listOf("movie"), opened) }
    }

    @Test fun platformSelectionNeverRendersTitlesFromPreviousSourceUnderNewBrand() {
        val requested = mutableListOf<Pair<String, Boolean>>()
        val state = mutableStateOf(PlatformPreviewState("netflix", ContentStatus.READY, listOf(MOVIE)))
        val collections = listOf(PlatformCollection("netflix", "Netflix"), PlatformCollection("prime", "Prime Video"))
        compose.setContent { MojaLossTheme {
            Box(Modifier.size(360.dp, 700.dp)) { HomeScreen(CatalogSnapshot(ContentStatus.READY, isComplete = false), {}, {},
                platformState = PlatformCollectionsState(ContentStatus.READY, collections),
                platformPreviewState = state.value, onPlatformPreviewRequested = { source, force -> requested += source.id to force }) }
        } }
        compose.onNodeWithTag("platform-title-movie").assertIsDisplayed()
        compose.onNodeWithTag("platform-PRIME_VIDEO").performClick()
        compose.onNodeWithTag("platform-title-movie").assertDoesNotExist()
        compose.onNodeWithTag("platform-preview-skeletons").assertIsDisplayed()
        compose.runOnIdle {
            assertTrue(requested.contains("prime" to false))
            state.value = PlatformPreviewState("prime", ContentStatus.ERROR, message = "Local failure")
        }
        compose.onNodeWithTag("platform-preview-retry").performClick()
        compose.runOnIdle { assertEquals("prime" to true, requested.last()) }
    }

    private fun filterTrace(step: String) {
        Log.i("RebuiltFilterTrace", "step=$step elapsed_ms=${SystemClock.elapsedRealtime()} drawing_enabled=${HardwareRendererCompat.isDrawingEnabled()}")
    }

    private companion object {
        val MOVIE = MediaTitle("movie", "Local discovery fixture", year = 2026, genre = "Drama", isPlayable = true)
    }
}
