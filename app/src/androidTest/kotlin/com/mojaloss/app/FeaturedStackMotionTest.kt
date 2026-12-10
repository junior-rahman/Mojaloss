package com.mojaloss.app

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.mojaloss.app.feature.ui.FeaturedCarousel
import com.mojaloss.app.feature.ui.HomeScreen
import com.mojaloss.core.model.CatalogSnapshot
import com.mojaloss.core.model.ContentStatus
import com.mojaloss.core.model.MediaKind
import com.mojaloss.core.model.MediaTitle
import com.mojaloss.core.ui.MojaLossTheme
import com.mojaloss.core.ui.motion.LocalMotionPolicy
import com.mojaloss.core.ui.motion.MotionPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.rules.RuleChain
import org.junit.Test
import java.io.File
import kotlin.math.abs

/** Horizontal portrait carousel geometry and gestures; local fixtures never call a provider. */
class FeaturedStackMotionTest {
    val compose = createComposeRule()
    private val nativeDrawing = NativeFixtureDrawingRule()
    @get:Rule val rules = RuleChain.outerRule(nativeDrawing).around(compose)

    @Test fun portraitCardsKeepEqualHeightAndShowTheirNeighborWithoutDepthLayers() {
        compose.setContent { AnimatedFixture {
            Box(Modifier.size(360.dp, 720.dp)) { FeaturedCarousel(TITLES, {}, onSeeAll = {}) }
        } }
        val pager = compose.onNodeWithTag("featured-pager").fetchSemanticsNode().boundsInRoot
        val first = card("alpha")
        val second = card("beta")
        assertEquals(first.size, second.size)
        assertTrue("Portrait artwork must be taller than wide", first.size.height > first.size.width)
        assertTrue("The next title must peek into the viewport", second.boundsInRoot.width > 0f)
        assertTrue("The first card must leave room for its neighbor", first.size.width < pager.width)
        assertEquals(first.positionInRoot.y, second.positionInRoot.y, 1f)
        compose.onNodeWithText("Recently released").assertDoesNotExist()
        compose.onNodeWithTag("featured-see-all").assertDoesNotExist()
        compose.onNodeWithTag("featured-page-indicator").assertDoesNotExist()
        compose.onNodeWithTag("featured-under-layer", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("featured-front-layer", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("featured-play-alpha").assertDoesNotExist()
        compose.onNodeWithTag("featured-play-beta").assertDoesNotExist()
        capture("hero-portrait-neighbor-peek-local-fixture")
    }

    @Test fun aDragTranslatesBothCardsTogetherAndPreventsOpeningDuringMotion() {
        val opened = mutableListOf<String>()
        compose.setContent { AnimatedFixture { FeaturedCarousel(TITLES, { opened += it.id }) } }
        val first = card("alpha")
        val second = card("beta")
        val firstPosition = first.positionInRoot
        val secondPosition = second.positionInRoot
        val firstSize = first.size
        val secondSize = second.size
        compose.onNodeWithTag("featured-pager").performTouchInput {
            down(Offset(width * .65f, height * .45f))
            moveTo(Offset(width * .42f, height * .45f), delayMillis = 200)
        }
        compose.onNodeWithContentDescription("Details for Alpha").assertIsNotEnabled()
        val shiftedFirst = card("alpha")
        val shiftedSecond = card("beta")
        assertTrue(shiftedFirst.positionInRoot.x < firstPosition.x)
        assertEquals(shiftedFirst.positionInRoot.x - firstPosition.x,
            shiftedSecond.positionInRoot.x - secondPosition.x, 1.5f)
        assertEquals(firstPosition.y, shiftedFirst.positionInRoot.y, 1f)
        assertEquals(secondPosition.y, shiftedSecond.positionInRoot.y, 1f)
        assertEquals(firstSize, shiftedFirst.size)
        assertEquals(secondSize, shiftedSecond.size)
        compose.runOnIdle { assertTrue(opened.isEmpty()) }
        capture("hero-horizontal-midgesture-local-fixture")
        compose.onNodeWithTag("featured-pager").performTouchInput { cancel() }
    }

    @Test fun leftAdvancesAndRightReturnsWithTheCorrectDetailsTarget() {
        val opened = mutableListOf<String>()
        compose.setContent { AnimatedFixture { FeaturedCarousel(TITLES, { opened += it.id }) } }
        compose.onNodeWithTag("featured-pager").performTouchInput { swipeLeft() }
        assertPosition(2, 3)
        compose.onNodeWithContentDescription("Details for Beta").performClick()
        compose.onNodeWithTag("featured-play-beta").assertDoesNotExist()
        compose.onNodeWithTag("featured-pager").performTouchInput { swipeRight() }
        assertPosition(1, 3)
        compose.onNodeWithContentDescription("Details for Alpha").performClick()
        compose.runOnIdle { assertEquals(listOf("beta", "alpha"), opened) }
    }

    @Test fun shortSlowSwipeRestoresTheSameCard() {
        compose.setContent { AnimatedFixture { FeaturedCarousel(TITLES, {}) } }
        compose.onNodeWithTag("featured-pager").performTouchInput {
            down(Offset(width * .60f, height * .45f))
            moveTo(Offset(width * .56f, height * .45f), delayMillis = 600)
            up()
        }
        assertPosition(1, 3)
        compose.onNodeWithContentDescription("Details for Alpha").assertIsDisplayed()
    }

    @Test fun reducedMotionActionsSwitchWithoutTimedAnimationOrAutoAdvance() {
        compose.setContent { AnimatedFixture {
            CompositionLocalProvider(LocalMotionPolicy provides MotionPolicy(false)) { FeaturedCarousel(TITLES, {}) }
        } }
        compose.mainClock.autoAdvance = false
        val next = action("Next featured card")
        compose.runOnIdle { assertTrue(next.action()) }
        compose.mainClock.advanceTimeBy(32)
        assertPosition(2, 3)
        val previous = action("Previous featured card")
        compose.runOnIdle { assertTrue(previous.action()) }
        compose.mainClock.advanceTimeBy(32)
        assertPosition(1, 3)
        compose.mainClock.advanceTimeBy(30_000)
        assertPosition(1, 3)
        compose.mainClock.autoAdvance = true
    }

    @Test fun verticalHomeGestureScrollsTheFeedWithoutChangingTheFeaturedTitle() {
        compose.setContent { AnimatedFixture {
            Box(Modifier.size(360.dp, 440.dp)) { HomeScreen(CatalogSnapshot(ContentStatus.READY, TITLES +
                (4..20).map { MediaTitle("local-$it", "Local title $it", MediaKind.MOVIE, genre = "Drama") }), {}, {}) }
        } }
        compose.onNodeWithTag("featured-pager").performScrollTo()
        val before = compose.onNodeWithTag("featured-pager").fetchSemanticsNode().boundsInRoot.top
        compose.onNodeWithTag("featured-pager").performTouchInput { swipeUp() }
        val after = compose.onNodeWithTag("featured-pager").fetchSemanticsNode().boundsInRoot.top
        assertTrue(after < before)
        compose.onNodeWithTag("featured-pager").performScrollTo()
        assertPosition(1, 20)
    }

    @Test fun catalogReorderKeepsSelectedIdAndRemovedTitleCannotBeOpened() {
        val titles = mutableStateOf(TITLES)
        val selected = mutableStateOf<String?>("alpha")
        val opened = mutableListOf<String>()
        compose.setContent { AnimatedFixture { FeaturedCarousel(titles.value, { opened += it.id },
            selectedId = selected.value, onSelectedIdChange = { selected.value = it }) } }
        invokeAction("Next featured card")
        compose.runOnIdle { titles.value = listOf(TITLES[2], TITLES[0], TITLES[1]) }
        assertPosition(3, 3)
        compose.onNodeWithContentDescription("Details for Beta").performClick()
        compose.runOnIdle { titles.value = listOf(TITLES[2], TITLES[0]) }
        compose.onNodeWithContentDescription("Details for Beta").assertDoesNotExist()
        compose.runOnIdle { assertTrue(selected.value in setOf("alpha", "gamma")); assertEquals(listOf("beta"), opened) }
    }

    @Test fun oneTitleSupportsTerminalForwardNavigationOnceAndRearmsAfterBack() {
        var explored = 0
        val active = mutableStateOf(true)
        compose.setContent { AnimatedFixture { FeaturedCarousel(TITLES.take(1), {},
            onSeeAll = { explored++; active.value = false }, active = active.value) } }
        compose.onNodeWithTag("featured-page-indicator").assertDoesNotExist()
        compose.onNodeWithTag("featured-pager").performTouchInput { swipeLeft() }
        compose.runOnIdle { assertEquals(1, explored) }
        compose.onNodeWithTag("featured-pager").performTouchInput { swipeLeft() }
        compose.runOnIdle { assertEquals(1, explored); active.value = true }
        compose.waitForIdle()
        assertPosition(1, 1)
        compose.onNodeWithTag("featured-pager").performTouchInput { swipeRight() }
        compose.runOnIdle { assertEquals(1, explored) }
        compose.onNodeWithTag("featured-pager").performTouchInput { swipeLeft() }
        compose.runOnIdle { assertEquals(2, explored) }
    }

    @Test fun terminalLeftSwipeReturnsToLastRealTitleAndPreviousRemainsAvailable() {
        var explored = 0
        val active = mutableStateOf(true)
        compose.setContent { AnimatedFixture { FeaturedCarousel(TITLES, {},
            onSeeAll = { explored++; active.value = false }, active = active.value) } }
        repeat(2) { invokeAction("Next featured card") }
        assertPosition(3, 3)
        compose.onNodeWithTag("featured-pager").performTouchInput { swipeLeft() }
        compose.runOnIdle { assertEquals(1, explored); active.value = true }
        compose.waitForIdle()
        assertPosition(3, 3)
        compose.onNodeWithContentDescription("Details for Gamma").assertIsDisplayed()
        invokeAction("Previous featured card")
        assertPosition(2, 3)
        compose.onNodeWithTag("featured-pager").performTouchInput { swipeRight() }
        assertPosition(1, 3)
        compose.onNodeWithTag("featured-pager").performTouchInput { swipeRight() }
        assertPosition(1, 3)
        compose.runOnIdle { assertEquals(1, explored) }
    }

    @Test fun inactiveHeroBlocksDetailsAndExplorationAndReenablesWhenVisible() {
        var explored = 0
        val active = mutableStateOf(false)
        compose.setContent { AnimatedFixture { FeaturedCarousel(TITLES, {},
            onSeeAll = { explored++ }, active = active.value) } }
        compose.onNodeWithContentDescription("Details for Alpha").assertIsNotEnabled()
        compose.onNodeWithTag("featured-see-all").assertDoesNotExist()
        compose.onNodeWithTag("featured-pager").performTouchInput { swipeLeft() }
        assertPosition(1, 3)
        compose.runOnIdle { assertEquals(0, explored); active.value = true }
        compose.waitForIdle()
        val explore = action("Explore all new releases")
        compose.runOnIdle { assertTrue(explore.action()); assertTrue(!explore.action()); assertEquals(1, explored) }
    }

    @Composable
    private fun AnimatedFixture(content: @Composable () -> Unit) {
        MojaLossTheme {
            CompositionLocalProvider(LocalMotionPolicy provides MotionPolicy(true, transitionDurationMillis = 260)) { content() }
        }
    }

    private fun card(id: String) = compose.onNodeWithTag("featured-card-$id").fetchSemanticsNode()
    private fun assertPosition(page: Int, total: Int) = compose.onNodeWithTag("featured-pager")
        .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "New releases. Featured card $page of $total"))
    private fun action(label: String): CustomAccessibilityAction = compose.onNodeWithTag("featured-pager")
        .fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == label }
    private fun invokeAction(label: String) {
        val navigation = action(label)
        compose.runOnIdle { assertTrue(navigation.action()) }
        compose.waitForIdle()
    }

    private fun capture(label: String) {
        val directory = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir,
            "hero-carousel-${BuildConfig.VERSION_NAME}-native-fixtures").apply { mkdirs() }
        val bitmap = compose.onRoot(useUnmergedTree = true).captureToImage().asAndroidBitmap()
        val sampled = mutableSetOf<Int>()
        for (y in 0 until bitmap.height step (bitmap.height / 64).coerceAtLeast(1))
            for (x in 0 until bitmap.width step (bitmap.width / 64).coerceAtLeast(1)) sampled += bitmap.getPixel(x, y)
        assertTrue("Native Compose fixture capture must contain nonblank pixels", sampled.size >= 8)
        File(directory, "$label.png").outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        File(directory, "$label.txt").writeText("version=${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n" +
            "class=${javaClass.name}\ncapture_method=Compose.onRoot.captureToImage\nstatus=NONBLANK_NATIVE_LOCAL_FIXTURE\n" +
            "sampled_colors=${sampled.size}\nNo real server artwork, provider traffic, physical Fold or video decoding proof.\n")
    }

    private companion object {
        val TITLES = listOf(
            MediaTitle("alpha", "Alpha", MediaKind.MOVIE, genre = "Drama", runtimeMs = 5_400_000, isPlayable = true),
            MediaTitle("beta", "Beta", MediaKind.MOVIE, genre = "Drama", runtimeMs = 5_400_000, isPlayable = true),
            MediaTitle("gamma", "Gamma", MediaKind.MOVIE, genre = "Drama", runtimeMs = 5_400_000, isPlayable = true))
    }
}
