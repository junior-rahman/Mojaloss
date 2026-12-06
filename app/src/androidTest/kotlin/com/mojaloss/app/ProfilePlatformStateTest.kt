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

/** Real ViewModel ownership with local delayed results; no service or account credentials. */
@UnstableApi
class ProfilePlatformStateTest {
    @Test fun profileIsDemandLoadedCoalescedAndForcedRefreshRejectsAnOlderResult() = fixture { model, repo, main ->
        assertTrue(repo.profileCalls.isEmpty())
        val gate = CompletableDeferred<Unit>()
        repo.profileHandler = { force -> if (!force) withContext(NonCancellable) {
            gate.await(); OperationResult.Success(PROFILE.copy(displayName = "Older response"))
        } else OperationResult.Success(PROFILE) }
        try {
            main { model.loadProfile(); model.loadProfile() }
            assertEquals(listOf(false), repo.profileCalls)
            assertEquals(ContentStatus.LOADING, model.profile.value.status)
            main { model.loadProfile(force = true) }
            assertEquals(listOf(false, true), repo.profileCalls)
            assertEquals(PROFILE, model.profile.value.profile)
            main { gate.complete(Unit) }
            assertEquals(PROFILE, model.profile.value.profile)
            main { model.loadProfile() }
            assertEquals(2, repo.profileCalls.size)
        } finally { main { gate.complete(Unit) } }
    }

    @Test fun profileRefreshFailureKeepsConfirmedInformationAndRetryBypassesCache() = fixture { model, repo, main ->
        main { model.loadProfile() }
        val gate = CompletableDeferred<Unit>()
        repo.profileHandler = { gate.await(); OperationResult.Failure("Fixture profile unavailable") }
        main { model.loadProfile(force = true) }
        assertEquals(PROFILE, model.profile.value.profile)
        assertTrue(model.profile.value.isRefreshing)
        main { gate.complete(Unit) }
        assertEquals(ContentStatus.ERROR, model.profile.value.status)
        assertEquals(PROFILE, model.profile.value.profile)
        assertFalse(model.profile.value.isRefreshing)
        assertNull(model.notice.value)
        repo.profileHandler = { OperationResult.Success(PROFILE.copy(displayName = "Updated fixture profile")) }
        main { model.loadProfile(force = true) }
        assertEquals("Updated fixture profile", model.profile.value.profile?.displayName)
        assertEquals(listOf(false, true, true), repo.profileCalls)
    }

    @Test fun sameAccountIdOnAnotherServerClearsProfileAndDropsLateOldServerData() = fixture { model, repo, main ->
        val gate = CompletableDeferred<Unit>()
        repo.profileHandler = { withContext(NonCancellable) { gate.await(); OperationResult.Success(PROFILE) } }
        try {
            main { model.loadProfile() }
            main { repo.session.value = CONNECTED.copy(scope = CONNECTED.scope.copy(
                serverUrl = "https://second-fixture.invalid/jelly/", generation = 2)) }
            assertNull(model.profile.value.profile)
            repo.profileHandler = { OperationResult.Success(PROFILE.copy(displayName = "Second server")) }
            main { model.loadProfile() }
            assertEquals("Second server", model.profile.value.profile?.displayName)
            main { gate.complete(Unit) }
            assertEquals("Second server", model.profile.value.profile?.displayName)
        } finally { main { gate.complete(Unit) } }
    }

    @Test fun wrongAccountProfileNeverBecomesVisible() = fixture { model, repo, main ->
        repo.profileHandler = { OperationResult.Success(PROFILE.copy(accountId = "wrong-account")) }
        main { model.loadProfile() }
        assertEquals(ContentStatus.ERROR, model.profile.value.status)
        assertNull(model.profile.value.profile)
    }

    @Test fun platformMetadataDoesNotFetchTitlesAndOnlyAdmittedSourceIdsCanPreview() = fixture { model, repo, main ->
        main { model.loadPlatforms() }
        assertEquals(listOf(NETFLIX_MOVIES, NETFLIX_SERIES, PRIME), model.platforms.value.collections)
        assertTrue(repo.previewCalls.isEmpty())
        main { model.loadPlatformPreview("Netflix"); model.loadPlatformPreview("unknown-id") }
        assertTrue(repo.previewCalls.isEmpty())
        main { model.loadPlatformPreview(NETFLIX_MOVIES.id); model.loadPlatformPreview(NETFLIX_MOVIES.id) }
        assertEquals(listOf(NETFLIX_MOVIES.id to false), repo.previewCalls)
        assertEquals(TITLE_A, model.knownTitle(TITLE_A.id))
        assertTrue(repo.catalogCalls.isEmpty())
    }

    @Test fun switchingPlatformClearsOldCardsAndRejectsTheCanceledSourceResponse() = fixture { model, repo, main ->
        val gate = CompletableDeferred<Unit>()
        repo.previewHandler = { id, _ -> if (id == NETFLIX_MOVIES.id) withContext(NonCancellable) {
            gate.await(); OperationResult.Success(listOf(TITLE_A))
        } else OperationResult.Success(listOf(TITLE_B)) }
        try {
            main { model.loadPlatforms(); model.loadPlatformPreview(NETFLIX_MOVIES.id) }
            main { model.loadPlatformPreview(NETFLIX_SERIES.id) }
            assertEquals(NETFLIX_SERIES.id, model.platformPreview.value.sourceId)
            assertEquals(listOf(TITLE_B), model.platformPreview.value.titles)
            main { gate.complete(Unit) }
            assertEquals(NETFLIX_SERIES.id, model.platformPreview.value.sourceId)
            assertEquals(listOf(TITLE_B), model.platformPreview.value.titles)
            assertNull(model.knownTitle(TITLE_A.id))
            assertTrue(repo.catalogCalls.isEmpty())
        } finally { main { gate.complete(Unit) } }
    }

    @Test fun previewFailureRetriesTheSameSourceAndAccountChangeClearsEveryPlatformIdentity() = fixture { model, repo, main ->
        main { model.loadPlatforms(); model.loadPlatformPreview(PRIME.id) }
        val gate = CompletableDeferred<Unit>()
        repo.previewHandler = { _, _ -> withContext(NonCancellable) {
            gate.await(); OperationResult.Failure("Fixture platform unavailable")
        } }
        try {
            main { model.loadPlatformPreview(PRIME.id, force = true) }
            assertEquals(listOf(TITLE_A), model.platformPreview.value.titles)
            main { repo.session.value = SessionState.SignedOut }
            assertTrue(model.platforms.value.collections.isEmpty())
            assertTrue(model.platformPreview.value.titles.isEmpty())
            assertNull(model.platformPreview.value.sourceId)
            assertNull(model.knownTitle(TITLE_A.id))
            main { gate.complete(Unit) }
            assertTrue(model.platformPreview.value.titles.isEmpty())
            assertNull(model.notice.value)
            assertEquals(listOf(PRIME.id to false, PRIME.id to true), repo.previewCalls)
        } finally { main { gate.complete(Unit) } }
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
            main { model = AppViewModel(repository, instrumentation.targetContext.applicationContext); store.put("profile-platform", model) }
            block(model, repository, ::main)
        } finally { main { store.clear() } }
    }

    private class FixtureRepository : MediaRepository by DemoMediaRepository() {
        override val session = MutableStateFlow<SessionState>(CONNECTED)
        override val catalog = MutableStateFlow(CatalogSnapshot(ContentStatus.READY))
        val profileCalls = mutableListOf<Boolean>()
        val previewCalls = mutableListOf<Pair<String, Boolean>>()
        val catalogCalls = mutableListOf<CatalogQuery>()
        var profileHandler: suspend (Boolean) -> OperationResult<ServerProfile> = { OperationResult.Success(PROFILE) }
        var previewHandler: suspend (String, Boolean) -> OperationResult<List<MediaTitle>> = { _, _ -> OperationResult.Success(listOf(TITLE_A)) }
        override suspend fun initialize() = Unit
        override suspend fun serverProfile(force: Boolean): OperationResult<ServerProfile> {
            profileCalls += force; return profileHandler(force)
        }
        override suspend fun platformCollections(force: Boolean) = OperationResult.Success(listOf(NETFLIX_MOVIES, NETFLIX_SERIES, PRIME))
        override suspend fun platformTitles(sourceId: String, force: Boolean): OperationResult<List<MediaTitle>> {
            previewCalls += sourceId to force; return previewHandler(sourceId, force)
        }
        override suspend fun showCatalog(query: CatalogQuery) { catalogCalls += query }
    }

    private companion object {
        val CONNECTED = SessionState.Connected(Account("fixture-user", "Fixture account"),
            SessionScope("https://fixture.invalid/jelly/", "fixture-user", 1))
        val PROFILE = ServerProfile("fixture-user", "Fixture account", imageUrl = "https://fixture.invalid/avatar")
        val NETFLIX_MOVIES = PlatformCollection("netflix-movies", "Netflix Movies")
        val NETFLIX_SERIES = PlatformCollection("netflix-series", "Netflix Series")
        val PRIME = PlatformCollection("prime", "Prime Video")
        val TITLE_A = MediaTitle("title-a", "First fixture title")
        val TITLE_B = MediaTitle("title-b", "Second fixture title", kind = MediaKind.SERIES)
    }
}
