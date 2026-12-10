package com.mojaloss.app

import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.ContentMetadataMutations
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.mojaloss.core.model.*
import com.mojaloss.core.player.Media3MainPlayerController
import com.mojaloss.core.ui.MojaLossTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/**
 * New 0.1.11 reconstruction checks against the actual root/navigation/ViewModel.
 * Synthetic repository values and generated cache-only MP4; no live account, service,
 * network upstream or original-source equivalence is asserted by this class.
 */
@UnstableApi
class RebuildShellJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    @Test fun actualRootTitleCastChildAndBackPreservePersonQueryAndOriginTitle() {
        val repository = JourneyRepository()
        withRoot(repository) {
            compose.onNodeWithContentDescription("Details for ${MOVIE.title}").performClick()
            compose.onNodeWithTag("details-title").assertTextEquals(MOVIE.title)
            compose.onNodeWithTag("title-details").performScrollToNode(hasTestTag("cast-$PERSON_ID"))
            compose.onNodeWithTag("cast-$PERSON_ID").assertIsDisplayed().performClick()
            compose.waitUntil(5_000) { repository.catalog.value.query.personId == PERSON_ID }
            compose.onNode(hasContentDescription(CHILD.title, substring = true) and hasClickAction())
                .assertIsDisplayed().performClick()
            compose.onNodeWithTag("details-title").assertTextEquals(CHILD.title)
            Espresso.pressBack()
            compose.onNodeWithTag("browse-catalog").assertIsDisplayed()
            compose.runOnIdle {
                assertEquals(PERSON_ID, repository.catalog.value.query.personId)
                assertTrue(repository.queries.any { it.personId == PERSON_ID })
            }
            Espresso.pressBack()
            compose.onNodeWithTag("title-details").performScrollToNode(hasTestTag("details-title"))
            compose.onNodeWithTag("details-title").assertTextEquals(MOVIE.title)
            compose.runOnIdle { assertTrue(repository.prepared.isEmpty()) }
        }
    }

    @Test fun actualTitlePosterFullscreenAndSystemBackRetainControllerViewClockAndTrackSelection() {
        withCache { factory ->
            val repository = JourneyRepository()
            withRoot(repository, factory) { model ->
                compose.onNodeWithContentDescription("Details for ${MOVIE.title}").performClick()
                lateinit var controller: Media3MainPlayerController
                lateinit var trace: BoundedPlaybackTrace
                compose.onNodeWithTag("details-primary").performSemanticsAction(SemanticsActions.OnClick) { click ->
                    assertTrue("The real primary playback action must be accepted", click())
                    controller = checkNotNull(model.player.value) {
                        "The immediate local repository fixture must publish its controller inside the playback action"
                    }
                    trace = BoundedPlaybackTrace(controller, "paused-title")
                    trace.attach()
                    trace.record("controller-obtained-before-explicit-pause")
                    val initialState = playbackDiagnostics(controller)
                    assertEquals("The initial pause must precede READY or end: $initialState",
                        Player.STATE_BUFFERING, controller.exoPlayer.playbackState)
                    assertEquals("The finite fixture must not advance before its initial pause",
                        0L, controller.exoPlayer.currentPosition)
                    assertEquals("No observed playback may precede the fixture's initial pause",
                        0L, controller.snapshot.value.lastAdvancingPositionMs)
                    // Keep the paused fixture paused before post-click idle/visibility work
                    // can consume its eight-second clip; never replay or reprepare it.
                    controller.pause()
                    trace.record("after-explicit-pause")
                }
                compose.onNodeWithTag("details-inline-player").assertIsDisplayed()
                await("Root-hosted local MP4 must reach READY", 15_000, diagnostics = { trace.diagnostics() }) {
                    controller.exoPlayer.playbackState == Player.STATE_READY
                }
                compose.runOnIdle {
                    controller.seekTo(1_500)
                    controller.setPlaybackSpeed(1.5f)
                    assertTrue(controller.qualityOptions.value.isNotEmpty())
                    controller.selectQuality(controller.qualityOptions.value.first().id)
                }
                await("Paused local seek must settle", 5_000) { controller.snapshot.value.positionMs in 1_400..1_600 }
                val player = controller.exoPlayer
                var originalView: PlayerView? = null
                var item: androidx.media3.common.MediaItem? = null
                var tracks: androidx.media3.common.TrackSelectionParameters? = null
                compose.runOnIdle {
                    originalView = activePlayerView()
                    assertSame(player, originalView?.player)
                    item = player.currentMediaItem
                    tracks = player.trackSelectionParameters
                    assertTrue(tracks!!.overrides.isNotEmpty())
                }
                compose.onNodeWithContentDescription("Full screen").performClick()
                compose.onNodeWithTag("fullscreen-player-host").assertIsDisplayed()
                compose.onNodeWithTag("player-fullscreen").assertIsDisplayed()
                compose.runOnIdle {
                    assertSame(controller, model.player.value)
                    assertSame(originalView, activePlayerView())
                    assertSame(item, player.currentMediaItem)
                    assertEquals(1_500L, player.currentPosition)
                    assertFalse(player.playWhenReady)
                    assertEquals(1.5f, player.playbackParameters.speed, .001f)
                    assertEquals(tracks, player.trackSelectionParameters)
                    assertEquals(listOf(MOVIE.id), repository.prepared)
                }
                Espresso.pressBack()
                compose.onNodeWithTag("fullscreen-player-host").assertDoesNotExist()
                compose.onNodeWithTag("details-inline-player").assertIsDisplayed()
                compose.onNodeWithTag("details-title").assertTextEquals(MOVIE.title)
                compose.runOnIdle {
                    assertSame(controller, model.player.value)
                    assertSame(originalView, activePlayerView())
                    assertSame(item, player.currentMediaItem)
                    assertEquals(1_500L, player.currentPosition)
                    assertFalse(player.playWhenReady)
                    assertEquals(1.5f, player.playbackParameters.speed, .001f)
                    assertEquals(tracks, player.trackSelectionParameters)
                    assertEquals(listOf(MOVIE.id), repository.prepared)
                    controller.play()
                }
                await("Root-retained clock must advance after fullscreen Back", 8_000) {
                    controller.snapshot.value.lastAdvancingPositionMs > 1_700
                }
                Espresso.pressBack()
                compose.onNodeWithTag("home-catalog").assertIsDisplayed()
                compose.runOnIdle { assertEquals(null, model.player.value) }
            }
        }
    }

    @Test fun homeResumeEpisodePlaysInsideItsParentSeriesDetailsUsingEpisodePlaybackId() {
        withCache { factory ->
            val repository = JourneyRepository(seriesHome = true)
            withRoot(repository, factory) { model ->
                compose.onNodeWithTag("home-catalog").performScrollToNode(hasContentDescription("Resume ${EPISODE.title}"))
                compose.onNodeWithContentDescription("Resume ${EPISODE.title}").performClick()
                compose.onNodeWithTag("details-title").assertTextEquals(SERIES.title)
                compose.onNodeWithTag("details-inline-player").assertIsDisplayed()
                compose.runOnIdle {
                    assertEquals(listOf(EPISODE.id), repository.prepared)
                    assertEquals(EPISODE.id, model.activePlaybackTitle.value?.id)
                    assertEquals(SERIES.id, model.activePlaybackTitle.value?.seriesId)
                    assertEquals(EPISODE.title, model.player.value?.mediaTitle)
                    model.player.value?.pause()
                }
                Espresso.pressBack()
                compose.onNodeWithTag("home-catalog").assertIsDisplayed()
                compose.runOnIdle { assertEquals(null, model.player.value) }
            }
        }
    }

    @Test fun playingRootFullscreenBackRetainsNativeViewAndClosesItsSurfaceOnTitleExit() {
        withCache { factory ->
            val repository = JourneyRepository()
            withRoot(repository, factory) { model ->
                val window = compose.activity.window
                var beforeTest = -1f
                compose.runOnIdle {
                    beforeTest = window.attributes.screenBrightness
                    window.attributes = window.attributes.apply { screenBrightness = .27f }
                }
                try {
                    compose.onNodeWithContentDescription("Details for ${MOVIE.title}").performClick()
                    lateinit var controller: Media3MainPlayerController
                    lateinit var player: ExoPlayer
                    var repeats = 0L
                    val stateTrace = mutableListOf<String>()
                    var omittedStates = 0
                    fun recordState(event: String): String {
                        val state = runCatching { playbackDiagnostics(controller) }
                            .getOrElse { "Diagnostics unavailable: ${it.javaClass.simpleName}" }
                        val entry = "elapsed=${SystemClock.elapsedRealtime()}; $event; repeats=$repeats; $state"
                        if (stateTrace.size < 32) {
                            stateTrace += entry
                            Log.i("RebuildPlayerTrace", entry)
                        } else omittedStates++
                        return entry
                    }
                    var initialState = "Controller not yet obtained"
                    fun stateDiagnostics() = "initial=$initialState\ncurrent=${playbackDiagnostics(controller)}; repeats=$repeats; " +
                        "omittedStates=$omittedStates\ntrace:\n${stateTrace.joinToString("\n")}"
                    compose.onNodeWithTag("details-primary").performSemanticsAction(SemanticsActions.OnClick) { click ->
                        assertTrue("The real primary playback action must be accepted", click())
                        controller = checkNotNull(model.player.value) {
                            "The immediate local repository fixture must publish its controller inside the playback action"
                        }
                        player = controller.exoPlayer
                        initialState = recordState("controller-obtained-before-repeat")
                        assertEquals("Fixture repetition must be configured before READY or end: $initialState",
                            Player.STATE_BUFFERING, player.playbackState)
                        assertEquals("The finite fixture must not advance before repeat setup", 0L, player.currentPosition)
                        assertEquals("No observed playback may precede repeat setup", 0L,
                            controller.snapshot.value.lastAdvancingPositionMs)
                        recordState("before-repeat-install")
                        // Repeat the eight-second generated fixture only to keep it active
                        // before returning to Compose's post-click idle/visibility work.
                        // No replay, new preparation or service negotiation is permitted.
                        player.repeatMode = Player.REPEAT_MODE_ONE
                        player.addListener(object : Player.Listener {
                            override fun onPlaybackStateChanged(playbackState: Int) {
                                recordState("playback-state=$playbackState")
                            }
                            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                                recordState("play-when-ready=$playWhenReady reason=$reason")
                            }
                            override fun onIsPlayingChanged(isPlaying: Boolean) {
                                recordState("is-playing=$isPlaying")
                            }
                            override fun onPositionDiscontinuity(
                                oldPosition: Player.PositionInfo,
                                newPosition: Player.PositionInfo,
                                reason: Int,
                            ) {
                                recordState("discontinuity reason=$reason old=${oldPosition.positionMs} new=${newPosition.positionMs}")
                            }
                            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) repeats++
                                recordState("media-item-transition reason=$reason id=${mediaItem?.mediaId}")
                            }
                        })
                        recordState("after-repeat-listener-install")
                    }
                    compose.onNodeWithTag("details-inline-player").assertIsDisplayed()
                    fun clock() = repeats * player.duration.coerceAtLeast(0) + player.currentPosition
                    await("The root's cache-only video must initially be playing", 15_000, diagnostics = ::stateDiagnostics) {
                        player.isPlaying && controller.snapshot.value.lastAdvancingPositionMs > 0
                    }
                    lateinit var originalView: PlayerView
                    var item: androidx.media3.common.MediaItem? = null
                    var tracks: androidx.media3.common.TrackSelectionParameters? = null
                    var beforeFullscreen = 0L
                    compose.runOnIdle {
                        originalView = activePlayerView()
                        assertSame(player, originalView.player)
                        assertTrue(originalView.keepScreenOn)
                        item = player.currentMediaItem
                        tracks = player.trackSelectionParameters
                        beforeFullscreen = clock()
                        assertEquals(.27f, window.attributes.screenBrightness, .0001f)
                    }
                    compose.onNodeWithContentDescription("Full screen").performClick()
                    compose.onNodeWithTag("player-fullscreen").assertIsDisplayed()
                    compose.runOnIdle {
                        assertSame(controller, model.player.value)
                        assertSame(originalView, activePlayerView())
                        assertSame(item, player.currentMediaItem)
                        assertEquals(tracks, player.trackSelectionParameters)
                        assertTrue("Changing the presentation must not request a pause", player.playWhenReady)
                        assertEquals(listOf(MOVIE.id), repository.prepared)
                    }
                    compose.onNodeWithTag("player-gesture-plane").performTouchInput {
                        down(Offset(width * .15f, height * .35f))
                        moveTo(Offset(width * .15f, height * .15f))
                        up()
                    }
                    var firstBrightness = 0f
                    compose.runOnIdle {
                        firstBrightness = window.attributes.screenBrightness
                        assertTrue("A real fullscreen gesture must change this Activity's brightness", firstBrightness > .32f)
                    }
                    await("The original clock must continue while fullscreen", 8_000, diagnostics = ::stateDiagnostics) {
                        player.isPlaying && clock() > beforeFullscreen + 250
                    }
                    var beforeBack = 0L
                    compose.runOnIdle { beforeBack = clock() }
                    Espresso.pressBack()
                    compose.onNodeWithTag("fullscreen-player-host").assertDoesNotExist()
                    compose.onNodeWithTag("details-inline-player").assertIsDisplayed()
                    compose.runOnIdle {
                        assertSame(controller, model.player.value)
                        assertSame(originalView, activePlayerView())
                        assertSame(item, player.currentMediaItem)
                        assertEquals(tracks, player.trackSelectionParameters)
                        assertTrue("System Back to inline must not request a pause", player.playWhenReady)
                        assertEquals(listOf(MOVIE.id), repository.prepared)
                        assertEquals("Fullscreen disposal must retain the session brightness", firstBrightness,
                            window.attributes.screenBrightness, .0001f)
                    }
                    await("The original clock must continue after fullscreen Back", 8_000, diagnostics = ::stateDiagnostics) {
                        player.isPlaying && clock() > beforeBack + 250
                    }
                    compose.onNodeWithContentDescription("Full screen").performClick()
                    compose.onNodeWithTag("player-fullscreen").assertIsDisplayed()
                    compose.runOnIdle { assertEquals(firstBrightness, window.attributes.screenBrightness, .0001f) }
                    compose.onNodeWithTag("player-gesture-plane").performTouchInput {
                        down(Offset(width * .15f, height * .15f))
                        moveTo(Offset(width * .15f, height * .35f))
                        up()
                    }
                    var secondBrightness = 0f
                    compose.runOnIdle {
                        secondBrightness = window.attributes.screenBrightness
                        assertTrue("The new presentation must read and adjust the retained level", secondBrightness < firstBrightness - .05f)
                    }
                    Espresso.pressBack()
                    compose.onNodeWithTag("details-inline-player").assertIsDisplayed()
                    compose.runOnIdle {
                        assertEquals(secondBrightness, window.attributes.screenBrightness, .0001f)
                        assertSame(controller, model.player.value)
                        assertSame(originalView, activePlayerView())
                        assertSame(item, player.currentMediaItem)
                        assertEquals(tracks, player.trackSelectionParameters)
                        assertTrue(player.playWhenReady)
                    }
                    Espresso.pressBack()
                    compose.onNodeWithTag("home-catalog").assertIsDisplayed()
                    compose.runOnIdle {
                        assertEquals(null, model.player.value)
                        assertEquals(null, originalView.player)
                        assertEquals(null, originalView.parent)
                        assertFalse("Leaving the session must release its screen-awake binding", originalView.keepScreenOn)
                        assertEquals(listOf(MOVIE.id), repository.prepared)
                        assertEquals("Only session exit restores pre-session brightness", .27f,
                            window.attributes.screenBrightness, .0001f)
                    }
                } finally {
                    compose.runOnIdle { model.closePlayer() }
                    compose.waitForIdle()
                    compose.runOnIdle { window.attributes = window.attributes.apply { screenBrightness = beforeTest } }
                }
            }
        }
    }

    @Test fun homeResumeEpisodeWithMissingParentAndFailedDetailsKeepsVisiblePlayback() =
        missingParentEpisodeJourney(parentEventuallyAvailable = false)

    @Test fun homeResumeEpisodeMovesToDelayedParentWithoutReplacingItsPlaybackSession() =
        missingParentEpisodeJourney(parentEventuallyAvailable = true)

    private fun missingParentEpisodeJourney(parentEventuallyAvailable: Boolean) {
        withCache { factory ->
            val parentDetails = CompletableDeferred<OperationResult<MediaTitle>>()
            if (!parentEventuallyAvailable) parentDetails.complete(OperationResult.Failure("Parent metadata unavailable in this fixture"))
            val repository = JourneyRepository(resumeEpisode = true, parentDetails = parentDetails)
            withRoot(repository, factory) { model ->
                compose.runOnIdle { assertEquals(null, model.knownTitle(SERIES.id)) }
                compose.onNodeWithTag("home-catalog").performScrollToNode(hasContentDescription("Resume ${EPISODE.title}"))
                lateinit var controller: Media3MainPlayerController
                lateinit var trace: BoundedPlaybackTrace
                compose.onNodeWithContentDescription("Resume ${EPISODE.title}")
                    .performSemanticsAction(SemanticsActions.OnClick) { click ->
                        assertTrue("The real Home Resume playback action must be accepted", click())
                        controller = checkNotNull(model.player.value) {
                            "The immediate local repository fixture must publish its controller inside the Resume action"
                        }
                        trace = BoundedPlaybackTrace(controller, "missing-parent-$parentEventuallyAvailable")
                        trace.record("controller-obtained-before-repeat")
                        trace.attach()
                        val initialState = playbackDiagnostics(controller)
                        assertEquals("Fixture repetition must precede READY or end: $initialState",
                            Player.STATE_BUFFERING, controller.exoPlayer.playbackState)
                        assertEquals("The finite episode must not advance before repeat setup",
                            0L, controller.exoPlayer.currentPosition)
                        assertEquals("No observed episode playback may precede repeat setup",
                            0L, controller.snapshot.value.lastAdvancingPositionMs)
                        trace.record("before-repeat-install")
                        // Configure the generated source before post-click idle consumes it,
                        // never as recovery for an ENDED controller.
                        controller.exoPlayer.repeatMode = Player.REPEAT_MODE_ONE
                        trace.record("after-repeat-install")
                    }
                compose.onNodeWithTag("details-title").assertTextEquals(EPISODE.title)
                compose.onNodeWithTag("details-inline-player").assertIsDisplayed()
                compose.runOnIdle {
                    assertSame(controller.exoPlayer, activePlayerView().player)
                    assertTrue("The episode must have a visible video target before parent metadata arrives", activePlayerView().isShown)
                }
                await("An episode without parent metadata must visibly advance from its cache-only source", 15_000,
                    diagnostics = { trace.diagnostics() }) {
                    controller.exoPlayer.playbackState == Player.STATE_READY && controller.exoPlayer.videoFormat != null &&
                        controller.snapshot.value.lastAdvancingPositionMs > 1_300
                }
                var item: androidx.media3.common.MediaItem? = null
                var position = 0L
                compose.runOnIdle {
                    controller.pause()
                    item = controller.exoPlayer.currentMediaItem
                    position = controller.exoPlayer.currentPosition
                    assertEquals(listOf(EPISODE.id), repository.prepared)
                    assertEquals(EPISODE.id, model.activePlaybackTitle.value?.id)
                    assertTrue("A parent request must not gate episode playback", SERIES.id in repository.detailRequests)
                }
                if (parentEventuallyAvailable) {
                    parentDetails.complete(OperationResult.Success(SERIES))
                    compose.waitUntil(5_000) { model.details.value[SERIES.id] != null }
                    compose.onNodeWithTag("details-title").assertTextEquals(SERIES.title)
                } else {
                    compose.waitUntil(5_000) { model.detailErrors.value[SERIES.id] != null }
                    compose.onNodeWithTag("details-title").assertTextEquals(EPISODE.title)
                }
                compose.onNodeWithTag("details-inline-player").assertIsDisplayed()
                compose.runOnIdle {
                    assertSame(controller, model.player.value)
                    assertSame(item, controller.exoPlayer.currentMediaItem)
                    assertEquals(position, controller.exoPlayer.currentPosition)
                    assertFalse(controller.exoPlayer.playWhenReady)
                    assertSame(controller.exoPlayer, activePlayerView().player)
                    assertTrue("Metadata completion must retain a visible video target", activePlayerView().isShown)
                    assertEquals(listOf(EPISODE.id), repository.prepared)
                    controller.play()
                }
                await("The retained episode clock must continue after the parent metadata result", 8_000,
                    diagnostics = { trace.diagnostics() }) {
                    controller.snapshot.value.lastAdvancingPositionMs > position + 250
                }
                Espresso.pressBack()
                compose.onNodeWithTag("home-catalog").assertIsDisplayed()
                compose.runOnIdle { assertEquals(null, model.player.value) }
            }
        }
    }

    private fun withRoot(repository: JourneyRepository, factory: DataSource.Factory? = null, body: (AppViewModel) -> Unit) {
        val mounted = mutableStateOf(true)
        val application = context.applicationContext as MojaLossApplication
        compose.setContent {
            MojaLossTheme {
                if (mounted.value) MojaLossRoot(application, repositoryOverride = repository,
                    playbackOfflineDataSourceFactory = factory)
            }
        }
        compose.onNodeWithTag("home-catalog").assertIsDisplayed()
        lateinit var model: AppViewModel
        compose.runOnIdle {
            model = ViewModelProvider(compose.activity, object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T = error("Root should already own its live ViewModel")
            }).get("live", AppViewModel::class.java)
        }
        var primaryFailure: Throwable? = null
        try {
            body(model)
        } catch (failure: Throwable) {
            primaryFailure = failure
            throw failure
        } finally {
            try {
                compose.runOnIdle { model.closePlayer(); mounted.value = false }
                compose.waitForIdle()
            } catch (cleanupFailure: Throwable) {
                val primary = primaryFailure
                if (primary == null) throw cleanupFailure
                if (primary !== cleanupFailure) primary.addSuppressed(cleanupFailure)
            }
        }
    }

    /** Called on the UI thread; the root should have exactly one attached Media3 view. */
    private fun activePlayerView(): PlayerView {
        fun collect(view: View): List<PlayerView> = buildList {
            if (view is PlayerView && view.player != null) add(view)
            if (view is ViewGroup) for (index in 0 until view.childCount) addAll(collect(view.getChildAt(index)))
        }
        val views = collect(compose.activity.window.decorView)
        assertEquals("Root must own one video output target", 1, views.size)
        return views.single()
    }

    @Suppress("DEPRECATION")
    private fun withCache(body: (DataSource.Factory) -> Unit) {
        val directory = File(context.cacheDir, "root-journey-${System.nanoTime()}")
        val cache = SimpleCache(directory, NoOpCacheEvictor())
        try {
            val bytes = instrumentation.context.assets.open("offline-player-fixture.mp4").use { it.readBytes() }
            assertEquals("44fcb06fe298749d12629ca690b6791a34ca1f44c7ea227042ec49a4a70d75a8",
                MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) })
            val hole = checkNotNull(cache.startReadWriteNonBlocking(CACHE_KEY, 0, bytes.size.toLong()))
            try {
                val span = cache.startFile(CACHE_KEY, 0, bytes.size.toLong())
                span.writeBytes(bytes); cache.commitFile(span, bytes.size.toLong())
                cache.applyContentMetadataMutations(CACHE_KEY, ContentMetadataMutations().also {
                    ContentMetadataMutations.setContentLength(it, bytes.size.toLong())
                })
            } finally { cache.releaseHoleSpan(hole) }
            body(CacheDataSource.Factory().setCache(cache).setUpstreamDataSourceFactory(null).setCacheWriteDataSinkFactory(null))
        } finally { cache.release(); SimpleCache.delete(directory, null) }
    }

    private fun playbackDiagnostics(controller: Media3MainPlayerController): String {
        val player = controller.exoPlayer
        val snapshot = controller.snapshot.value
        return "rootActivityLifecycle=${compose.activity.lifecycle.currentState}; " +
            "playbackState=${player.playbackState}; playWhenReady=${player.playWhenReady}; " +
            "isPlaying=${player.isPlaying}; currentPosition=${player.currentPosition}; " +
            "duration=${player.duration}; repeatMode=${player.repeatMode}; " +
            "playbackSuppressionReason=${player.playbackSuppressionReason}; " +
            "videoFormat=${player.videoFormat}; snapshotPhase=${snapshot.phase}; " +
            "lastAdvancingPosition=${snapshot.lastAdvancingPositionMs}; snapshotError=${snapshot.error}; " +
            "playerErrorCode=${player.playerError?.errorCode}; playerErrorClass=${player.playerError?.javaClass?.name}; " +
            "controllerIdentity=${System.identityHashCode(controller)}; playerIdentity=${System.identityHashCode(player)}"
    }

    /** Diagnostic listener only; the root's existing cleanup releases this controller. */
    private inner class BoundedPlaybackTrace(
        private val controller: Media3MainPlayerController,
        private val label: String,
    ) {
        private val entries = mutableListOf<String>()
        private var omitted = 0

        fun record(event: String) {
            if (entries.size >= 64) { omitted++; return }
            val state = runCatching { playbackDiagnostics(controller) }
                .getOrElse { "Diagnostics unavailable: ${it.javaClass.simpleName}" }
            val entry = "elapsed=${SystemClock.elapsedRealtime()}; fixture=$label; $event; $state".take(4096)
            entries += entry
            Log.i("RebuildPlayerTrace", entry)
        }

        fun attach() {
            controller.exoPlayer.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    record("playback-state=$playbackState")
                }
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    record("is-playing=$isPlaying")
                }
                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    record("play-when-ready=$playWhenReady reason=$reason")
                }
                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    record("player-error code=${error.errorCode} type=${error.javaClass.simpleName}")
                }
                override fun onEvents(player: Player, events: Player.Events) {
                    record("player-events")
                }
            })
        }

        fun diagnostics(): String = "elapsed=${SystemClock.elapsedRealtime()}; current=${playbackDiagnostics(controller)}; " +
            "omittedStates=$omitted\ntrace:\n${entries.joinToString("\n")}"
    }

    private fun await(message: String, timeout: Long, diagnostics: (() -> String)? = null, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + timeout
        while (SystemClock.elapsedRealtime() < deadline) {
            var passed = false
            instrumentation.runOnMainSync { passed = condition() }
            if (passed) return
            SystemClock.sleep(25)
        }
        var detail: String? = null
        if (diagnostics != null) instrumentation.runOnMainSync {
            detail = runCatching(diagnostics).getOrElse { "Diagnostics unavailable: ${it.javaClass.simpleName}" }
        }
        throw AssertionError(message + (detail?.let { "\n$it" } ?: ""))
    }

    private class JourneyRepository(
        seriesHome: Boolean = false,
        private val resumeEpisode: Boolean = seriesHome,
        private val parentDetails: CompletableDeferred<OperationResult<MediaTitle>>? = null,
    ) : MediaRepository {
        private val homeTitles = if (seriesHome) listOf(SERIES) else listOf(MOVIE)
        private val allTitles = listOf(MOVIE, CHILD, SERIES, EPISODE).associateBy { it.id }
        private val snapshots = mutableMapOf<CatalogQuery, CatalogSnapshot>()
        override val session = MutableStateFlow<SessionState>(SessionState.Connected(Account(SCOPE.accountId, "Local fixture account"), SCOPE))
        override val catalog = MutableStateFlow(CatalogSnapshot(ContentStatus.READY, homeTitles))
        override val favorites = MutableStateFlow<Map<String, FavoriteState>>(emptyMap())
        override val preferences = MutableStateFlow(AppPreferences(reducedMotion = true, haptics = false))
        val queries = mutableListOf<CatalogQuery>()
        val prepared = mutableListOf<String>()
        val detailRequests = mutableListOf<String>()
        init { snapshots[CatalogQuery()] = catalog.value }
        override suspend fun connectQuickConnect(serverUrl: String) = Unit
        override suspend fun connectPassword(serverUrl: String, username: String, password: String) = Unit
        override fun cancelConnection() = Unit
        override suspend fun signOut() { session.value = SessionState.SignedOut }
        override suspend fun refresh() = Unit
        override suspend fun showCatalog(query: CatalogQuery) {
            queries += query
            val titles = if (query.personId == PERSON_ID) listOf(CHILD) else homeTitles
            catalog.value = CatalogSnapshot(ContentStatus.READY, titles, query = query)
            snapshots[query] = catalog.value
        }
        override fun cachedCatalog(query: CatalogQuery) = snapshots[query]
        override suspend fun homeResume(kind: MediaKind?, force: Boolean) =
            OperationResult.Success(if (resumeEpisode) listOf(EPISODE) else emptyList())
        override suspend fun seriesStart(seriesId: String, force: Boolean) = OperationResult.Success(EPISODE.takeIf { seriesId == SERIES.id })
        override suspend fun seasonPage(seriesId: String, startIndex: Int) = OperationResult.Success(SeasonPage(listOf(SEASON)))
        override suspend fun episodePage(seriesId: String, season: SeasonOption?, startIndex: Int) = OperationResult.Success(EpisodePage(listOf(EPISODE)))
        override suspend fun details(id: String): OperationResult<MediaTitle> {
            detailRequests += id
            if (id == SERIES.id && parentDetails != null) return withTimeout(30_000) { parentDetails.await() }
            return allTitles[id]?.let { OperationResult.Success(it) }
                ?: OperationResult.Failure("Unknown local fixture title")
        }
        override suspend fun episodes(seriesId: String, season: Int?) = OperationResult.Success(listOf(EPISODE))
        override suspend fun setFavorite(id: String, desired: Boolean) = OperationResult.Success(desired)
        override suspend fun preparePlayback(id: String, fromStart: Boolean): OperationResult<PlaybackDescriptor> {
            prepared += id
            val title = allTitles[id] ?: return OperationResult.Failure("Unknown local fixture title")
            return OperationResult.Success(PlaybackDescriptor(title,
                "https://offline.example.test/Items/$id/Download", sessionScope = SCOPE, offlineCacheKey = CACHE_KEY))
        }
        override suspend fun reportPlayback(observation: PlaybackObservation) = Unit
        override suspend fun updatePreferences(preferences: AppPreferences) { this.preferences.value = preferences }
    }

    private companion object {
        const val PERSON_ID = "local-person-a"
        const val CACHE_KEY = "generated-root-journey-mp4"
        val SCOPE = SessionScope("https://offline.example.test", "root-fixture-account", 1)
        val MOVIE = MediaTitle("root-movie", "Root journey movie", synopsis = "Synthetic root route fixture.", year = 2026,
            genre = "Drama", runtimeMs = 8_000, isPlayable = true, cast = listOf(CastMember("Local actor", "Fixture role", id = PERSON_ID)))
        val CHILD = MediaTitle("actor-child", "Actor child title", synopsis = "Synthetic cast result.", year = 2025,
            genre = "Drama", isPlayable = true)
        val SERIES = MediaTitle("root-series", "Root parent series", kind = MediaKind.SERIES, synopsis = "Synthetic parent series.")
        val EPISODE = MediaTitle("root-episode", "Root episode one", kind = MediaKind.EPISODE, seriesId = SERIES.id,
            seasonNumber = 1, episodeNumber = 1, confirmedResumeMs = 1_000, runtimeMs = 8_000, isPlayable = true)
        val SEASON = SeasonOption("root-season-one", 1, "Season 1")
    }
}
