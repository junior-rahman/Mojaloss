package com.mojaloss.app.feature.player

import android.app.Activity
import android.os.SystemClock
import android.view.Window
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.ContentMetadataMutations
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.mojaloss.core.model.MediaTitle
import com.mojaloss.core.model.PlaybackDescriptor
import com.mojaloss.core.model.PlaybackPhase
import com.mojaloss.core.model.PlaybackSnapshot
import com.mojaloss.core.model.SessionScope
import com.mojaloss.core.player.Media3MainPlayerController
import com.mojaloss.core.ui.MojaLossTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/** Local generated MP4/cache + native view/Compose input. No service or upstream exists. */
@UnstableApi
class InlinePlayerRegressionTest {
    @get:Rule val compose = createComposeRule()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    @Test fun outgoingEpisodeTransportCallbacksAreHarmlessAfterRelease() {
        withCachedController { controller -> onMain {
            controller.prepare(descriptor(), autoPlay = false)
            val latePause = controller::pause
            val lateSeek = controller::seekTo
            controller.release()
            val snapshot = controller.snapshot.value
            latePause(); lateSeek(1_000)
            controller.play(); controller.retry(); controller.setPlaybackSpeed(1.5f)
            controller.selectAudio(null); controller.selectSubtitle(null); controller.selectQuality(null)
            controller.setAppActive(false); controller.setLifecycleRestoring(true)
            assertEquals(snapshot, controller.snapshot.value)
            assertFalse(controller.canRetry)
        } }
    }

    @Test fun inlineFullscreenAndBackRetainActualMediaClockTracksSpeedAndPausedState() {
        withCachedController { controller ->
            val fullscreen = mutableStateOf(false)
            val mounted = mutableStateOf(true)
            var closed = 0
            onMain {
                controller.prepare(descriptor(), autoPlay = false)
            }
            await("Generated MP4 must be ready", 15_000) { controller.exoPlayer.playbackState == Player.STATE_READY }
            onMain {
                controller.seekTo(1_500)
                controller.setPlaybackSpeed(1.5f)
                // The inherited generated MP4 contains one H.264 video track and no
                // audio/subtitles. Select the real video track rather than pretending
                // a missing audio stream proves track selection continuity.
                assertTrue(controller.qualityOptions.value.isNotEmpty())
                controller.selectQuality(controller.qualityOptions.value.first().id)
            }
            await("Local seek must settle", 5_000) { controller.snapshot.value.positionMs in 1_400..1_600 }
            val exo = controller.exoPlayer
            var item: androidx.media3.common.MediaItem? = null
            var qualityId: String? = null
            var selections: androidx.media3.common.TrackSelectionParameters? = null
            onMain {
                item = exo.currentMediaItem; qualityId = controller.selectedQualityId.value
                selections = exo.trackSelectionParameters
                assertTrue(selections!!.overrides.isNotEmpty())
            }
            compose.setContent {
                MojaLossTheme {
                    Box(Modifier.fillMaxSize()) {
                        if (mounted.value) Box(if (fullscreen.value) Modifier.fillMaxSize() else Modifier.size(360.dp, 220.dp)) {
                            MainPlayerScreen(controller, onBack = { closed++ }, onReplay = {},
                                fullscreen = fullscreen.value, onFullscreenChanged = { fullscreen.value = it })
                        }
                    }
                }
            }
            compose.onNodeWithTag("player-inline").assertIsDisplayed()
            compose.onNodeWithContentDescription("Full screen").performClick()
            compose.onNodeWithTag("player-fullscreen").assertIsDisplayed()
            onMain {
                assertSame(exo, controller.exoPlayer)
                assertSame(item, exo.currentMediaItem)
                assertFalse(exo.playWhenReady)
                assertEquals(1_500L, exo.currentPosition)
                assertEquals(1.5f, exo.playbackParameters.speed, .001f)
                assertEquals(qualityId, controller.selectedQualityId.value)
                assertEquals(selections, exo.trackSelectionParameters)
            }
            Espresso.pressBack()
            compose.onNodeWithTag("player-inline").assertIsDisplayed()
            onMain {
                assertSame(item, exo.currentMediaItem)
                assertEquals(1_500L, exo.currentPosition)
                assertEquals(1.5f, exo.playbackParameters.speed, .001f)
                assertEquals(qualityId, controller.selectedQualityId.value)
                assertEquals(selections, exo.trackSelectionParameters)
                assertEquals(0, closed)
                controller.play()
            }
            await("Retained local MP4 clock must still advance after returning inline", 8_000) {
                controller.snapshot.value.positionMs > 1_900 && controller.snapshot.value.lastAdvancingPositionMs > 1_500
            }
            compose.runOnIdle { controller.pause(); mounted.value = false }
            compose.waitForIdle()
        }
    }

    @Test fun replacementPlayerViewSurvivesLateDisposalOfItsPreviousTarget() {
        onMain {
            val player = ExoPlayer.Builder(context).build()
            try {
                val inline = PlayerView(context)
                val fullscreen = PlayerView(context)
                PlayerViewTargets.attach(player, inline)
                assertSame(player, inline.player)
                PlayerViewTargets.attach(player, fullscreen)
                assertEquals(null, inline.player)
                assertSame(player, fullscreen.player)
                PlayerViewTargets.detach(player, inline)
                assertSame(player, fullscreen.player)
                PlayerViewTargets.attach(player, inline)
                PlayerViewTargets.detach(player, fullscreen)
                assertSame(player, inline.player)
                PlayerViewTargets.detach(player, inline)
                assertEquals(null, inline.player)
            } finally { player.release() }
        }
    }

    @Test fun retainedSurfaceKeepsOneNativeViewAndIgnoresLateOutgoingHostUpdatesAndRelease() {
        onMain {
            val player = ExoPlayer.Builder(context).build()
            val surface = RetainedPlayerSurface(context, player)
            val original = surface.view
            val inline = FrameLayout(context)
            val fullscreen = FrameLayout(context)
            val returnedInline = FrameLayout(context)
            try {
                surface.acquire(inline)
                assertSame(original, inline.getChildAt(0))
                assertSame(player, original.player)
                surface.acquire(fullscreen)
                assertEquals(0, inline.childCount)
                assertSame(original, fullscreen.getChildAt(0))
                // An outgoing Compose host can update and release after its replacement.
                surface.acquire(inline)
                surface.release(inline)
                assertSame(fullscreen, original.parent)
                assertSame(player, original.player)
                surface.acquire(returnedInline)
                surface.acquire(fullscreen)
                surface.release(fullscreen)
                assertEquals(0, fullscreen.childCount)
                assertSame(original, returnedInline.getChildAt(0))
                assertSame(player, original.player)
                surface.release(returnedInline)
                assertEquals(null, original.parent)
                assertSame(player, original.player)
                surface.close()
                assertEquals(null, original.player)
                assertFalse(original.keepScreenOn)
                surface.acquire(inline)
                surface.acquire(FrameLayout(context))
                surface.release(returnedInline)
                assertEquals(null, original.parent)
                assertEquals(null, original.player)
            } finally { surface.close(); player.release() }
        }
    }

    @Test fun standaloneAndReplacementSurfacesRestoreTheBrightnessTheyActuallyChanged() {
        withCachedController { controller ->
            val mounted = mutableStateOf(false)
            var window: Window? = null
            var fixtureActivity: Activity? = null
            var beforeTest = -1f
            compose.setContent {
                val activity = LocalContext.current.playerActivity()
                SideEffect { window = activity?.window; fixtureActivity = activity }
                MojaLossTheme {
                    if (mounted.value) MainPlayerScreen(controller, onBack = {}, onReplay = {})
                }
            }
            compose.runOnIdle {
                val actual = checkNotNull(window)
                beforeTest = actual.attributes.screenBrightness
                actual.attributes = actual.attributes.apply { screenBrightness = .31f }
                controller.prepare(descriptor(), autoPlay = false)
                mounted.value = true
            }
            try {
                compose.onNodeWithTag("player-fullscreen").assertIsDisplayed()
                compose.onNodeWithTag("player-gesture-plane").performTouchInput {
                    down(Offset(width * .15f, height * .35f))
                    moveTo(Offset(width * .15f, height * .15f))
                    up()
                }
                compose.runOnIdle {
                    assertTrue(checkNotNull(window).attributes.screenBrightness > .36f)
                    mounted.value = false
                }
                compose.waitForIdle()
                compose.runOnIdle {
                    assertEquals("A locally owned standalone surface restores on screen removal", .31f,
                        checkNotNull(window).attributes.screenBrightness, .0001f)
                    val activity = checkNotNull(fixtureActivity)
                    val previous = RetainedPlayerSurface(activity, controller.exoPlayer)
                    var replacement: RetainedPlayerSurface? = null
                    try {
                        previous.deviceLevels.setBrightness(.67f)
                        replacement = RetainedPlayerSurface(activity, controller.exoPlayer)
                        replacement.acquire(FrameLayout(activity))
                        assertEquals(.67f, checkNotNull(replacement.deviceLevels.brightness()), .0001f)
                        previous.close()
                        assertEquals(.31f, checkNotNull(window).attributes.screenBrightness, .0001f)
                        replacement.deviceLevels.setBrightness(.74f)
                        replacement.close()
                        assertEquals("Replacement construction/read must not capture the old temporary override", .31f,
                            checkNotNull(window).attributes.screenBrightness, .0001f)
                        previous.deviceLevels.setBrightness(.95f)
                        assertEquals("A closed owner cannot change a later session's window", .31f,
                            checkNotNull(window).attributes.screenBrightness, .0001f)
                    } finally { previous.close(); replacement?.close() }
                }
            } finally {
                compose.runOnIdle { mounted.value = false }
                compose.waitForIdle()
                compose.runOnIdle {
                    window?.let { it.attributes = it.attributes.apply { screenBrightness = beforeTest } }
                }
            }
        }
    }

    @Test fun verticalDragOnInlineVideoScrollsTitlePageWithoutChangingDeviceLevelsOrSeeking() {
        val scroll = androidx.compose.foundation.ScrollState(0)
        var seeks = 0
        var levelWrites = 0
        compose.setContent {
            MojaLossTheme {
                Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                    Box(Modifier.size(360.dp, 220.dp)) {
                        MainPlayerContent("Inline scroll fixture", PlaybackSnapshot(mediaId = "inline-scroll",
                            phase = PlaybackPhase.PAUSED, positionMs = 1_000, durationMs = 8_000),
                            canSeek = true, onBack = {}, onPlayPause = {}, onSeek = { seeks++ }, onRetry = {},
                            fullscreen = false, onFullscreenChanged = {}, fold = null,
                            brightness = .5f, onBrightness = { levelWrites++ },
                            volume = .5f, onVolume = { levelWrites++ },
                            video = { Box(Modifier.fillMaxSize().background(Color.Black)) })
                    }
                    Text("Title details")
                    Box(Modifier.height(1_500.dp))
                }
            }
        }
        compose.onNodeWithTag("player-gesture-plane").performTouchInput {
            // Middle of the video avoids transport controls and starts on the video gesture plane.
            swipeUp(startY = height * .7f, endY = height * .3f, durationMillis = 500)
        }
        compose.runOnIdle {
            assertTrue("The page must receive vertical movement originating on inline video", scroll.value > 0)
            assertEquals(0, seeks)
            assertEquals(0, levelWrites)
        }
    }

    @Suppress("DEPRECATION")
    private fun withCachedController(block: (Media3MainPlayerController) -> Unit) {
        val directory = File(context.cacheDir, "inline-player-${System.nanoTime()}")
        val cache = SimpleCache(directory, NoOpCacheEvictor())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        var controller: Media3MainPlayerController? = null
        try {
            val bytes = instrumentation.context.assets.open("offline-player-fixture.mp4").use { it.readBytes() }
            assertEquals("44fcb06fe298749d12629ca690b6791a34ca1f44c7ea227042ec49a4a70d75a8",
                MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) })
            val hole = checkNotNull(cache.startReadWriteNonBlocking(KEY, 0, bytes.size.toLong()))
            try {
                val span = cache.startFile(KEY, 0, bytes.size.toLong())
                span.writeBytes(bytes); cache.commitFile(span, bytes.size.toLong())
                cache.applyContentMetadataMutations(KEY, ContentMetadataMutations().also {
                    ContentMetadataMutations.setContentLength(it, bytes.size.toLong())
                })
            } finally { cache.releaseHoleSpan(hole) }
            onMain {
                controller = Media3MainPlayerController(context, scope,
                    offlineDataSourceFactory = CacheDataSource.Factory().setCache(cache)
                        .setUpstreamDataSourceFactory(null).setCacheWriteDataSinkFactory(null), onObservation = {})
            }
            block(checkNotNull(controller))
        } finally {
            onMain { controller?.release(); scope.cancel() }
            cache.release(); SimpleCache.delete(directory, null)
        }
    }

    private fun descriptor() = PlaybackDescriptor(
        title = MediaTitle("generated-inline-fixture", "Generated inline fixture", runtimeMs = 8_000, isPlayable = true),
        streamUrl = "https://offline.example.test/Items/generated-inline-fixture/Download",
        sessionScope = SessionScope("https://offline.example.test", "fixture-account", 1), offlineCacheKey = KEY)

    private fun onMain(action: () -> Unit) = instrumentation.runOnMainSync { action() }
    private fun await(message: String, timeout: Long, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + timeout
        while (SystemClock.elapsedRealtime() < deadline) {
            var passed = false
            onMain { passed = condition() }
            if (passed) return
            SystemClock.sleep(25)
        }
        throw AssertionError(message)
    }
    private companion object { const val KEY = "generated-inline-mp4" }
}
