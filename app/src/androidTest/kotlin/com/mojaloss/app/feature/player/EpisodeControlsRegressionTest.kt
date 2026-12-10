package com.mojaloss.app.feature.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import com.mojaloss.core.model.*
import com.mojaloss.core.ui.MojaLossTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Fixture UI only. Execute on Android separately; compilation is not a runtime pass. */
class EpisodeControlsRegressionTest {
    @get:Rule val compose = createComposeRule()
    private val previous = MediaTitle("one", "Episode 1", MediaKind.EPISODE, isPlayable = true, seriesId = "series")
    private val next = previous.copy(id = "three", title = "Episode 3")
    @Test fun inlineVideoUsesTheWholeBoxWithNoReservedBlackControlsPane() {
        compose.setContent { MojaLossTheme {
            Box(Modifier.size(360.dp, 202.5.dp)) {
                MainPlayerContent("Episode 2", PlaybackSnapshot(mediaId = "two", phase = PlaybackPhase.PAUSED),
                    onBack = {}, onPlayPause = {}, onSeek = {}, onRetry = {}, fold = null,
                    fullscreen = false, accessibilityEnabled = true, onFullscreenChanged = {},
                    video = { Box(Modifier.fillMaxSize()) })
            }
        } }
        val container = compose.onNodeWithTag("player-inline").fetchSemanticsNode().boundsInRoot
        val picture = compose.onNodeWithTag("main-video").fetchSemanticsNode().boundsInRoot
        val gestures = compose.onNodeWithTag("player-gesture-plane", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(container, picture)
        assertEquals(container, gestures)
        compose.onNodeWithContentDescription("Close video").assertIsDisplayed()
        compose.onNodeWithContentDescription("Full screen").assertIsDisplayed()
    }
    @Test fun previousAndNextInvokeCorrectActionsAndInlineBackClosesPlayback() {
        var previousClicks = 0; var nextClicks = 0; var closed = 0
        compose.setContent {
            MojaLossTheme {
                Box(Modifier.size(360.dp, 240.dp)) {
                    MainPlayerContent("Episode 2", PlaybackSnapshot(mediaId = "two", phase = PlaybackPhase.PAUSED),
                        onBack = { closed++ }, onPlayPause = {}, onSeek = {}, onRetry = {}, fold = null,
                        fullscreen = false, accessibilityEnabled = true,
                        episodeNavigation = EpisodeNavigationState("two", previous, next),
                        onPreviousEpisode = { previousClicks++ }, onNextEpisode = { nextClicks++ },
                        video = { Box(Modifier.fillMaxSize()) })
                }
            }
        }
        compose.onNodeWithContentDescription("Previous episode").assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription("Next episode").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, previousClicks); assertEquals(1, nextClicks) }
        Espresso.pressBack()
        compose.runOnIdle { assertEquals(1, closed) }
    }
    @Test fun firstEpisodeDisablesPreviousAndSwitchingDisablesNext() {
        compose.setContent {
            MojaLossTheme {
                Box(Modifier.size(360.dp, 240.dp)) {
                    MainPlayerContent("Episode 1", PlaybackSnapshot(mediaId = "one", phase = PlaybackPhase.PAUSED),
                        onBack = {}, onPlayPause = {}, onSeek = {}, onRetry = {}, fold = null,
                        fullscreen = false, accessibilityEnabled = true, episodeSwitching = true,
                        episodeNavigation = EpisodeNavigationState("one", next = next),
                        video = { Box(Modifier.fillMaxSize()) })
                }
            }
        }
        compose.onNodeWithContentDescription("Previous episode").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Next episode").assertIsNotEnabled()
    }

    @Test fun cinemaAspectInlineStillExposesBothEpisodeButtons() {
        var nextClicks = 0
        compose.setContent { MojaLossTheme {
            Box(Modifier.size(320.dp, 133.dp)) {
                MainPlayerContent("Episode 2", PlaybackSnapshot(mediaId = "two", phase = PlaybackPhase.PAUSED),
                    onBack = {}, onPlayPause = {}, onSeek = {}, onRetry = {}, fold = null,
                    fullscreen = false, accessibilityEnabled = true,
                    episodeNavigation = EpisodeNavigationState("two", previous, next),
                    onNextEpisode = { nextClicks++ }, video = { Box(Modifier.fillMaxSize()) })
            }
        } }
        compose.onNodeWithContentDescription("Previous episode").assertIsDisplayed()
        compose.onNodeWithContentDescription("Next episode").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, nextClicks) }
    }
}
