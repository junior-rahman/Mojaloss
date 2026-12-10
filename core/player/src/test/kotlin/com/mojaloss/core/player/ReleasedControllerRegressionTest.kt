package com.mojaloss.core.player

import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

/** Real Media3/controller construction with a simulated Android main looper; no stream or emulator. */
@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
@LooperMode(LooperMode.Mode.PAUSED)
class ReleasedControllerRegressionTest {
    @Test fun callbacksCapturedByTheOutgoingScreenDoNotCrashAfterEpisodeRelease() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        var observations = 0
        val controller = Media3MainPlayerController(RuntimeEnvironment.getApplication(), scope,
            onObservation = { observations++ })
        try {
            // These references are captured while the old episode still owns the screen.
            val oldPauseEffect = controller::pause
            val oldSeek = controller::seekTo
            controller.release()
            val before = controller.snapshot.value
            oldPauseEffect()
            oldSeek(5_000)
            controller.play(); controller.retry(); controller.setPlaybackSpeed(1.5f)
            controller.selectAudio(null); controller.selectSubtitle(null); controller.selectQuality(null)
            controller.setAppActive(false); controller.setLifecycleRestoring(true)
            controller.release()
            assertEquals(before, controller.snapshot.value)
            assertEquals(0, observations)
            assertFalse(controller.canRetry)
        } finally { controller.release(); scope.cancel() }
    }

    @Test fun releaseShutsDownHttpClientOffMainThread() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val controller = Media3MainPlayerController(RuntimeEnvironment.getApplication(), scope,
            onObservation = {})
        try {
            controller.release()
            val deadline = System.currentTimeMillis() + 5_000L
            while (!controller.httpClientShutdownForTest && System.currentTimeMillis() < deadline) {
                Thread.sleep(10)
            }
            assertTrue(controller.httpClientShutdownForTest)
        } finally { controller.release(); scope.cancel() }
    }
}
