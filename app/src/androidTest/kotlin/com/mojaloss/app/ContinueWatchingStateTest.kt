package com.mojaloss.app

import androidx.lifecycle.ViewModelStore
import androidx.media3.common.util.UnstableApi
import androidx.test.platform.app.InstrumentationRegistry
import com.mojaloss.core.data.DemoMediaRepository
import com.mojaloss.core.model.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Test

/** Deliberate callback/HTTP scheduling races using local repository fixtures only. */
@UnstableApi
class ContinueWatchingStateTest {
    @Test fun orderedReportsFinishReadbackBeforeHomeCanRequestResume() = fixture { model, repo, main ->
        val gate = CompletableDeferred<Unit>()
        repo.reportHandler = { observation ->
            if (observation.positionMs == 1_000L) gate.await()
            repo.confirmed = observation.positionMs
            if (observation.stopped) repo.resumeItems = listOf(TITLE.copy(confirmedResumeMs = observation.positionMs))
        }
        try {
            main {
                model.rememberTitle(TITLE)
                model.setHomeFeedActive(true)
                model.reportPlaybackObservation(observation(1_000))
                model.reportPlaybackObservation(observation(2_000))
                model.reportPlaybackObservation(observation(3_000, stopped = true))
                model.loadHomeResume()
            }
            assertEquals(listOf("report-start:1000"), repo.events)
            assertEquals(0, repo.resumeCalls)
            main { gate.complete(Unit) }
            assertEquals(listOf("report-start:1000", "report-end:1000", "report-start:2000",
                "report-end:2000", "report-start:3000", "report-end:3000", "resume:true"), repo.events)
            assertEquals(3_000L, model.knownTitle(TITLE.id)?.confirmedResumeMs)
            assertEquals(listOf(TITLE.copy(confirmedResumeMs = 3_000)), model.homeResume.value.titles)
            assertEquals(ContentStatus.READY, model.homeResume.value.status)
        } finally { main { gate.complete(Unit) } }
    }

    @Test fun lateHomeResponseStartedBeforeFinalReportCannotReplaceNewServerMembership() = fixture { model, repo, main ->
        val gate = CompletableDeferred<Unit>()
        val stale = TITLE.copy(confirmedResumeMs = 500)
        val confirmed = TITLE.copy(confirmedResumeMs = 9_000)
        repo.resumeHandler = { if (repo.resumeCalls == 1) withContext(NonCancellable) {
            gate.await(); OperationResult.Success(listOf(stale))
        } else OperationResult.Success(repo.resumeItems) }
        repo.reportHandler = { repo.confirmed = 9_000; repo.resumeItems = listOf(confirmed) }
        try {
            main { model.setHomeFeedActive(true); model.loadHomeResume() }
            assertEquals(1, repo.resumeCalls)
            main { model.reportPlaybackObservation(observation(9_000, stopped = true)) }
            assertEquals(2, repo.resumeCalls)
            assertEquals(listOf(confirmed), model.homeResume.value.titles)
            main { gate.complete(Unit) }
            assertEquals(listOf(confirmed), model.homeResume.value.titles)
            assertEquals(2, repo.resumeCalls)
        } finally { main { gate.complete(Unit) } }
    }

    @Test fun hiddenHomeWaitsUntilReturnAndKeepsActualEmptyResumeMembership() = fixture { model, repo, main ->
        repo.reportHandler = { repo.confirmed = 60_000; repo.resumeItems = emptyList() }
        main {
            model.rememberTitle(TITLE)
            model.reportPlaybackObservation(observation(60_000, stopped = true))
        }
        assertEquals(0, repo.resumeCalls)
        assertEquals(60_000L, model.knownTitle(TITLE.id)?.confirmedResumeMs)
        main { model.setHomeFeedActive(true) }
        assertEquals(1, repo.resumeCalls)
        assertEquals(listOf(true), repo.resumeForces)
        assertTrue(model.homeResume.value.titles.isEmpty())
        assertEquals(ContentStatus.READY, model.homeResume.value.status)
    }

    @Test fun cleanupWithoutObservedMovementDoesNotReadOrInventProgress() = fixture { model, repo, main ->
        repo.confirmed = 99_000
        main {
            model.rememberTitle(TITLE)
            model.setHomeFeedActive(true)
            model.reportPlaybackObservation(observation(0, stopped = true).copy(observed = false))
        }
        assertEquals(1, repo.reportCalls.size) // Service-session cleanup is still delivered.
        assertEquals(0, repo.confirmedReads)
        assertEquals(0, repo.resumeCalls)
        assertEquals(0L, model.knownTitle(TITLE.id)?.confirmedResumeMs)
    }

    @Test fun sameTitleReplayNegotiationWaitsForPreviousStopAndReadback() = fixture { model, repo, main ->
        val gate = CompletableDeferred<Unit>()
        repo.reportHandler = { gate.await(); repo.confirmed = it.positionMs }
        try {
            main {
                model.rememberTitle(TITLE)
                model.reportPlaybackObservation(observation(4_000, stopped = true))
                model.play(TITLE.id, fromStart = true)
            }
            assertTrue(model.preparing.value)
            assertTrue(repo.preparations.isEmpty())
            main { gate.complete(Unit) }
            assertEquals(listOf(TITLE.id to true), repo.preparations)
            assertEquals(listOf("report-start:4000", "report-end:4000", "prepare:true"), repo.events)
            assertFalse(model.preparing.value)
        } finally { main { gate.complete(Unit) } }
    }

    @Test fun accountChangeCancelsQueuedOldReportsAndDropsLateReadback() = fixture { model, repo, main ->
        val gate = CompletableDeferred<Unit>()
        repo.reportHandler = { withContext(NonCancellable) { gate.await(); repo.confirmed = 8_000 } }
        try {
            main {
                model.rememberTitle(TITLE)
                model.reportPlaybackObservation(observation(1_000))
                model.reportPlaybackObservation(observation(8_000, stopped = true))
            }
            main { repo.session.value = CONNECTED.copy(scope = CONNECTED.scope.copy(
                serverUrl = "https://another-fixture.invalid/jelly/", generation = 2)) }
            assertNull(model.knownTitle(TITLE.id))
            main { gate.complete(Unit) }
            assertEquals(1, repo.reportCalls.size)
            assertEquals(0, repo.confirmedReads)
            assertTrue(model.homeResume.value.titles.isEmpty())
            assertNull(model.notice.value)
            main { model.reportPlaybackObservation(observation(9_000, stopped = true)) }
            assertEquals(1, repo.reportCalls.size)
        } finally { main { gate.complete(Unit) } }
    }

    @Test fun failedReportDoesNotPoisonLaterStopOrExposeItsException() = fixture { model, repo, main ->
        repo.reportHandler = { if (!it.stopped) error("fixture secret must not be displayed")
            else { repo.confirmed = it.positionMs; repo.resumeItems = listOf(TITLE.copy(confirmedResumeMs = it.positionMs)) } }
        main {
            model.setHomeFeedActive(true)
            model.reportPlaybackObservation(observation(1_000))
            model.reportPlaybackObservation(observation(2_000, stopped = true))
        }
        assertEquals(2, repo.reportCalls.size)
        assertFalse(model.notice.value?.text.orEmpty().contains("secret"))
        assertEquals(listOf(TITLE.copy(confirmedResumeMs = 2_000)), model.homeResume.value.titles)
        assertEquals(ContentStatus.READY, model.homeResume.value.status)
    }

    private fun fixture(block: (AppViewModel, FixtureRepository, (() -> Unit) -> Unit) -> Unit) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val repository = FixtureRepository()
        val store = ViewModelStore()
        lateinit var model: AppViewModel
        fun main(action: () -> Unit) {
            instrumentation.runOnMainSync(action)
            instrumentation.waitForIdleSync()
        }
        try {
            main { model = AppViewModel(repository, instrumentation.targetContext.applicationContext); store.put("resume-pipeline", model) }
            block(model, repository, ::main)
        } finally { main { store.clear() } }
    }

    private class FixtureRepository : MediaRepository by DemoMediaRepository() {
        override val session = MutableStateFlow<SessionState>(CONNECTED)
        override val catalog = MutableStateFlow(CatalogSnapshot(ContentStatus.READY))
        val events = mutableListOf<String>()
        val reportCalls = mutableListOf<PlaybackObservation>()
        val preparations = mutableListOf<Pair<String, Boolean>>()
        val resumeForces = mutableListOf<Boolean>()
        var resumeCalls = 0
        var confirmedReads = 0
        var confirmed: Long? = null
        var resumeItems = emptyList<MediaTitle>()
        var reportHandler: suspend (PlaybackObservation) -> Unit = {}
        var resumeHandler: suspend () -> OperationResult<List<MediaTitle>> = { OperationResult.Success(resumeItems) }
        override suspend fun initialize() = Unit
        override suspend fun reportPlayback(observation: PlaybackObservation) {
            reportCalls += observation
            events += "report-start:${observation.positionMs}"
            reportHandler(observation)
            events += "report-end:${observation.positionMs}"
        }
        override fun confirmedProgress(id: String): Long? { confirmedReads++; return confirmed }
        override suspend fun homeResume(kind: MediaKind?, force: Boolean): OperationResult<List<MediaTitle>> {
            resumeCalls++; resumeForces += force; events += "resume:$force"
            return resumeHandler()
        }
        override suspend fun preparePlayback(id: String, fromStart: Boolean): OperationResult<PlaybackDescriptor> {
            preparations += id to fromStart; events += "prepare:$fromStart"
            return OperationResult.Failure("Fixture contains no real stream")
        }
    }

    private fun observation(position: Long, stopped: Boolean = false) = PlaybackObservation(
        CONNECTED.scope, TITLE.id, position, advancing = !stopped, paused = stopped,
        stopped = stopped, playSessionId = "fixture-play-session", mediaSourceId = "fixture-source")

    private companion object {
        val CONNECTED = SessionState.Connected(Account("fixture-user", "Fixture account"),
            SessionScope("https://fixture.invalid/jelly/", "fixture-user", 1))
        val TITLE = MediaTitle("fixture-movie", "Fixture movie", isPlayable = true, runtimeMs = 120_000)
    }
}
