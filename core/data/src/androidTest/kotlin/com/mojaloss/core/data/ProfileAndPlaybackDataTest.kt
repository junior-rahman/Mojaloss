package com.mojaloss.core.data

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mojaloss.core.model.*
import kotlinx.coroutines.*
import okhttp3.Request
import okio.Buffer
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/** Fixture-backed SDK integration, never a result from an actual customer account. */
@RunWith(AndroidJUnit4::class)
class ProfileAndPlaybackDataTest {
    @Test fun profileUsesRealOptionalFieldsCachesWithinScopeAndForceBypassesCache() = runBlocking(Dispatchers.IO) {
        Fixture().use { f ->
            f.connect()
            f.user = user("Actual fixture name").put("PrimaryImageTag", "actual-tag")
                .put("LastLoginDate", "2026-10-16T04:00:00Z")
            val profile = success(f.repository.serverProfile())
            assertEquals("Actual fixture name", profile.displayName)
            assertEquals(USER, profile.accountId)
            assertNotNull(profile.lastLoginAtEpochMs)
            assertNull(profile.lastActiveAtEpochMs)
            assertNull(profile.isAdministrator)
            assertTrue(profile.imageUrl!!.startsWith(INPUT))
            assertEquals(mapOf("Authorization" to "MediaBrowser Token=\"fixture-token\""), profile.artworkHeaders)
            val reads = f.userReads()
            f.user = user("Changed fixture name")
            assertEquals(profile, success(f.repository.serverProfile()))
            assertEquals(reads, f.userReads())
            val refreshed = success(f.repository.serverProfile(force = true))
            assertEquals("Changed fixture name", refreshed.displayName)
            assertNull(refreshed.imageUrl); assertTrue(refreshed.artworkHeaders.isEmpty())
            f.connect()
            val afterConnect = f.userReads()
            success(f.repository.serverProfile())
            assertEquals(afterConnect + 1, f.userReads())
            f.repository.signOut()
            assertTrue(f.repository.serverProfile() is OperationResult.Failure)
        }
    }

    @Test fun mismatchedProfileCannotReplaceVerifiedAccountCache() = runBlocking(Dispatchers.IO) {
        Fixture().use { f ->
            f.connect()
            val verified = success(f.repository.serverProfile())
            f.user = user("Another account").put("Id", OTHER)
            assertTrue(f.repository.serverProfile(force = true) is OperationResult.Failure)
            assertEquals(verified, success(f.repository.serverProfile()))
        }
    }

    @Test fun observedReportsAreStartProgressReadbackThenStopReadbackAndResumeRemainsServerOwned() = runBlocking(Dispatchers.IO) {
        Fixture().use { f ->
            f.connect()
            assertTrue(success(f.repository.homeResume()).isEmpty())
            val descriptor = success(f.repository.preparePlayback(ITEM, fromStart = false))
            assertNull(f.repository.confirmedProgress(ITEM))
            f.events.clear()
            f.repository.reportPlayback(observation(descriptor, 60_000, advancing = true))
            f.repository.reportPlayback(observation(descriptor, 90_000, advancing = false, stopped = true))
            assertEquals(listOf("Start", "Progress", "Readback", "Stop", "Readback"), f.events.toList())
            assertEquals(90_000L, f.repository.confirmedProgress(ITEM))
            assertEquals(listOf(ITEM), success(f.repository.homeResume()).map { it.id })
            assertEquals(90_000L, success(f.repository.homeResume()).single().confirmedResumeMs)
            assertEquals(0, f.transport.dnsAttempts.get())
        }
    }

    @Test fun mismatchedAndUnobservedSessionsNeverPublishWatchedProgress() = runBlocking(Dispatchers.IO) {
        Fixture().use { f ->
            f.connect()
            val descriptor = success(f.repository.preparePlayback(ITEM, fromStart = true))
            f.events.clear()
            f.repository.reportPlayback(observation(descriptor, 120_000, advancing = true).copy(playSessionId = "wrong-session"))
            f.repository.reportPlayback(observation(descriptor, 120_000, advancing = true).copy(scope = descriptor.sessionScope.copy(generation = 1000)))
            assertTrue(f.events.isEmpty())
            f.repository.reportPlayback(observation(descriptor, 120_000, advancing = false, stopped = true).copy(observed = false))
            assertEquals(listOf("Cleanup"), f.events.toList())
            assertEquals(0L, f.position.get())
            assertNull(f.repository.confirmedProgress(ITEM))
            assertTrue(success(f.repository.homeResume(force = true)).isEmpty())
        }
    }

    @Test fun homeRefreshWaitsForDelayedFinalReportAndItsServerReadback() = runBlocking(Dispatchers.IO) {
        Fixture().use { f ->
            f.connect()
            val descriptor = success(f.repository.preparePlayback(ITEM, fromStart = true))
            f.repository.reportPlayback(observation(descriptor, 60_000, advancing = true))
            f.stopEntered = CountDownLatch(1); f.stopRelease = CountDownLatch(1)
            val stop = async { f.repository.reportPlayback(observation(descriptor, 90_000, advancing = false, stopped = true)) }
            try {
                assertTrue(f.stopEntered!!.await(10, TimeUnit.SECONDS))
                val before = f.resumeReads()
                val resume = async { f.repository.homeResume(force = true) }
                yield()
                assertEquals(before, f.resumeReads())
                f.stopRelease!!.countDown()
                withTimeout(10_000) { stop.await() }
                val titles = success(withTimeout(10_000) { resume.await() })
                assertEquals(90_000L, titles.single().confirmedResumeMs)
            } finally { f.stopRelease!!.countDown() }
        }
    }

    private class Fixture : Closeable {
        val base: Context = ApplicationProvider.getApplicationContext()
        val directory = File(base.cacheDir, "profile-report-${UUID.randomUUID()}").apply { mkdirs() }
        val context = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getNoBackupFilesDir(): File = directory
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val requests = CopyOnWriteArrayList<Request>()
        val events = CopyOnWriteArrayList<String>()
        val position = AtomicLong()
        @Volatile var user = user("Fixture")
        @Volatile var stopEntered: CountDownLatch? = null
        @Volatile var stopRelease: CountDownLatch? = null
        val transport = InterceptedSdkTransport { request ->
            requests += request
            when {
                request.url.encodedPath == "/jelly/System/Info/Public" -> response("""{"Version":"10.11.0","Id":"fixture"}""")
                request.url.encodedPath == "/jelly/Users/AuthenticateByName" -> response(JSONObject().put("User", user).put("AccessToken", "fixture-token").toString())
                request.url.encodedPath == "/jelly/Users/Me" -> response(user.toString())
                request.url.encodedPath == "/jelly/UserItems/Resume" -> response(page(if (position.get() > 0) listOf(item(position.get())) else emptyList()))
                request.url.encodedPath.endsWith("/$ITEM/PlaybackInfo") -> response(JSONObject().put("MediaSources", JSONArray().put(source()))
                    .put("PlaySessionId", "fixture-play-session").toString())
                request.url.encodedPath == "/jelly/Sessions/Playing" -> { events += "Start"; emptyResponse() }
                request.url.encodedPath == "/jelly/Sessions/Playing/Progress" -> {
                    events += "Progress"; position.set(body(request).getLong("PositionTicks") / 10_000); emptyResponse()
                }
                request.url.encodedPath == "/jelly/Sessions/Playing/Stopped" -> {
                    val body = body(request)
                    if (body.optBoolean("Failed")) events += "Cleanup" else {
                        events += "Stop"; stopEntered?.countDown()
                        if (stopRelease?.await(10, TimeUnit.SECONDS) == false) throw IOException("Fixture stop gate timed out")
                        position.set(body.getLong("PositionTicks") / 10_000)
                    }
                    emptyResponse()
                }
                request.url.encodedPath.endsWith("/$ITEM") -> { events += "Readback"; response(item(position.get()).toString()) }
                else -> throw IOException("Unexpected local report fixture endpoint")
            }
        }
        val repository = JellyfinMediaRepository(context, scope,
            apiClientFactory = { url, token -> transport.createApi(context, url, token) },
            catalogLoadOptions = CatalogLoadOptions(24, 20_000, 0, 0))
        suspend fun connect() { repository.connectPassword(INPUT, "fixture", "fixture-password"); assertTrue(repository.session.value is SessionState.Connected) }
        fun userReads() = requests.count { it.url.encodedPath == "/jelly/Users/Me" }
        fun resumeReads() = requests.count { it.url.encodedPath == "/jelly/UserItems/Resume" }
        override fun close() { stopRelease?.countDown(); scope.cancel(); transport.close(); directory.deleteRecursively() }
    }

    private companion object {
        const val INPUT = "https://www.mojaloss.stream/jelly/"
        const val USER = "00000000-0000-0000-0000-000000000042"
        const val ITEM = "00000000-0000-0000-0000-000000000001"
        const val OTHER = "00000000-0000-0000-0000-000000000002"
        fun user(name: String) = JSONObject().put("Id", USER).put("Name", name).put("HasPassword", false)
            .put("HasConfiguredPassword", false).put("HasConfiguredEasyPassword", false)
        fun item(position: Long) = JSONObject().put("Id", ITEM).put("Name", "Observed fixture movie").put("Type", "Movie")
            .put("PlayAccess", "Full").put("RunTimeTicks", 36_000_000_000L).put("UserData", JSONObject()
                .put("PlaybackPositionTicks", position * 10_000).put("PlayCount", 0).put("IsFavorite", false)
                .put("Played", false).put("Key", "fixture").put("ItemId", ITEM))
        fun source(): JSONObject {
            val source = JSONObject().put("Id", "fixture-source").put("Type", "Default")
                .put("Container", "mp4").put("Protocol", "File")
                .put("MediaStreams", JSONArray()).put("TranscodingSubProtocol", "hls")
            "IsRemote ReadAtNativeFramerate IgnoreDts IgnoreIndex GenPtsInput SupportsTranscoding SupportsDirectStream SupportsDirectPlay IsInfiniteStream RequiresOpening RequiresClosing RequiresLooping SupportsProbing HasSegments"
                .split(' ').forEach { source.put(it, false) }
            return source.put("SupportsDirectPlay", true)
        }
        fun page(items: List<JSONObject>) = JSONObject().put("Items", JSONArray(items)).put("TotalRecordCount", items.size).put("StartIndex", 0).toString()
        fun body(request: Request) = Buffer().let { buffer -> request.body!!.writeTo(buffer); JSONObject(buffer.readUtf8()) }
        fun response(body: String) = InterceptedSdkTransport.FixtureResponse(200, body)
        fun emptyResponse() = InterceptedSdkTransport.FixtureResponse(204, "")
        fun observation(descriptor: PlaybackDescriptor, position: Long, advancing: Boolean, stopped: Boolean = false) =
            PlaybackObservation(descriptor.sessionScope, descriptor.title.id, position, advancing, paused = !advancing,
                playSessionId = descriptor.playSessionId, mediaSourceId = descriptor.mediaSourceId, stopped = stopped)
        fun <T> success(result: OperationResult<T>): T = when (result) {
            is OperationResult.Success -> result.value
            is OperationResult.Failure -> throw AssertionError(result.message)
        }
    }
}
