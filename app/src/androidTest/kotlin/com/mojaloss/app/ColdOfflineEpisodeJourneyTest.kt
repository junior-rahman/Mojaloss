@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")

package com.mojaloss.app

import android.content.Context
import android.content.ContextWrapper
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.ContentMetadataMutations
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.offline.DefaultDownloadIndex
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.ui.PlayerView
import androidx.test.espresso.Espresso
import androidx.test.platform.graphics.HardwareRendererCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.mojaloss.core.data.DemoMediaRepository
import com.mojaloss.core.downloads.DownloadPolicy
import com.mojaloss.core.downloads.DownloadRuntimeEnvironment
import com.mojaloss.core.downloads.DownloadStore
import com.mojaloss.core.downloads.OfflineDownloads
import com.mojaloss.core.downloads.StoredDownload
import com.mojaloss.core.model.*
import com.mojaloss.core.player.Media3MainPlayerController
import com.mojaloss.core.ui.MojaLossTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import java.util.IdentityHashMap
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

/**
 * Actual root -> Downloads -> saved episode -> title poster using a generated MP4,
 * durable metadata/index and the real owner-bound cache-only engine. The account is
 * Restoring and every synthetic transport is disabled; no actual server is contacted.
 */
@UnstableApi
class ColdOfflineEpisodeJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    @Test fun coldOfflineEpisodeWithoutParentMetadataStillHasVisibleInlinePlayback() =
        offlineEpisodeJourney(parentMetadataSaved = false)

    @Test fun coldOfflineEpisodeRetainsItsSavedParentSeriesHostWhenAvailable() =
        offlineEpisodeJourney(parentMetadataSaved = true)

    private fun offlineEpisodeJourney(parentMetadataSaved: Boolean) {
        val fixtureContext = PrivateFixtureContext(context, File(context.noBackupFilesDir,
            "cold-offline-episode-${UUID.randomUUID()}"))
        val directory = File(fixtureContext.noBackupFilesDir, "offline-media")
        val expectedDownloadId = seedCompleteEpisode(fixtureContext, directory)
        val runtimeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val submissions = AtomicInteger()
        val authorizationCalls = AtomicInteger()
        val runtime = OfflineDownloads(fixtureContext, runtimeScope, { authorizationCalls.incrementAndGet(); null },
            DownloadRuntimeEnvironment(networkUsable = { false }, submit = { _, _, _ ->
                submissions.incrementAndGet(); error("A completed offline fixture must not submit a transfer")
            }))
        val repository = OfflineRepository(parentMetadataSaved)
        val mounted = mutableStateOf(true)
        var rootMounted = false
        var model: AppViewModel? = null
        val trace = BoundedPlaybackTrace("saved-parent=$parentMetadataSaved", runtimeScope)
        try {
            runBlocking {
                runtime.setOwner(SCOPE)
                runtime.initialize()
                withTimeout(10_000) { runtime.library.first { library -> library.items.singleOrNull()?.ready == true } }
            }
            val application = context.applicationContext as MojaLossApplication
            compose.setContent {
                MojaLossTheme {
                    if (mounted.value) MojaLossRoot(application, repositoryOverride = repository,
                        offlineDownloadsOverride = runtime)
                }
            }
            rootMounted = true
            compose.onNodeWithTag("home-catalog").assertIsDisplayed()
            compose.runOnIdle {
                model = ViewModelProvider(compose.activity, object : ViewModelProvider.Factory {
                    override fun <T : ViewModel> create(modelClass: Class<T>): T = error("Root must already own its ViewModel")
                }).get("live", AppViewModel::class.java)
                trace.observe(checkNotNull(model), compose.activity)
                assertEquals(if (parentMetadataSaved) SERIES else null, model!!.knownTitle(SERIES.id))
            }
            compose.onNodeWithContentDescription("Downloads").performClick()
            compose.onNodeWithTag("downloads-screen").assertIsDisplayed()
            compose.onNodeWithTag("downloads-list").performScrollToNode(hasText(EPISODE.title) and hasClickAction())
            compose.onNode(hasText(EPISODE.title) and hasClickAction()).assertIsDisplayed().performClick()
            compose.onNodeWithTag("details-title").assertTextEquals(if (parentMetadataSaved) SERIES.title else EPISODE.title)
            compose.onNodeWithTag("details-inline-player").assertIsDisplayed()
            await("The root must host and advance the fully cached episode", 15_000,
                diagnostics = { trace.failureDiagnostics(model) }) {
                val controller = model?.player?.value
                controller != null && controller.exoPlayer.playbackState == Player.STATE_READY &&
                    controller.exoPlayer.videoFormat != null && controller.snapshot.value.lastAdvancingPositionMs > 1_300
            }
            compose.runOnIdle {
                val controller = checkNotNull(model!!.player.value)
                assertEquals(EPISODE.id, controller.snapshot.value.mediaId)
                assertEquals(expectedDownloadId, runtime.library.value.items.single().id)
                assertEquals(DownloadPolicy.ownerKey(SCOPE.serverUrl, SCOPE.accountId), runtime.library.value.items.single().ownerKey)
                assertEquals(expectedDownloadId, controller.exoPlayer.currentMediaItem?.localConfiguration?.customCacheKey)
                assertEquals(SERIES.id, model!!.activePlaybackTitle.value?.seriesId)
                assertEquals(EPISODE.id, model!!.activePlaybackTitle.value?.id)
                // The generated fixture is video-only. This checks preference admission,
                // not an actual switch between Bengali audio or subtitle tracks.
                assertEquals(listOf("bn"), controller.exoPlayer.trackSelectionParameters.preferredAudioLanguages.toList())
                assertTrue(controller.exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT))
                assertEquals(0, repository.prepareCalls)
                assertEquals(0, repository.reportCalls)
                assertEquals(0, repository.detailCalls)
                assertEquals(0, submissions.get())
                controller.pause()
            }
            val callsBeforeCacheOnlyReplay = authorizationCalls.get()
            Espresso.pressBack()
            compose.onNodeWithTag("downloads-screen").assertIsDisplayed()
            compose.runOnIdle { assertNull(model!!.player.value) }
            compose.onNode(hasText(EPISODE.title) and hasClickAction()).performClick()
            await("The same completed episode must reopen offline", 10_000,
                diagnostics = { trace.failureDiagnostics(model) }) { model?.player?.value?.exoPlayer?.playbackState == Player.STATE_READY }
            compose.onNodeWithTag("details-inline-player").assertIsDisplayed()
            compose.runOnIdle {
                val controller = checkNotNull(model!!.player.value)
                assertEquals(listOf("bn"), controller.exoPlayer.trackSelectionParameters.preferredAudioLanguages.toList())
                assertTrue(controller.exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT))
                assertEquals(callsBeforeCacheOnlyReplay, authorizationCalls.get())
                assertEquals(0, submissions.get())
                assertEquals(0, repository.prepareCalls)
                assertEquals(0, repository.reportCalls)
            }
        } finally {
            if (rootMounted) {
                compose.runOnIdle { model?.closePlayer(); mounted.value = false }
                compose.waitForIdle()
            }
            runBlocking { runtime.release() }
            runtimeScope.cancel()
            fixtureContext.root.deleteRecursively()
        }
    }

    private fun seedCompleteEpisode(fixture: Context, directory: File): String {
        val bytes = instrumentation.context.assets.open("offline-player-fixture.mp4").use { it.readBytes() }
        assertEquals("44fcb06fe298749d12629ca690b6791a34ca1f44c7ea227042ec49a4a70d75a8",
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) })
        val owner = downloadOwnerKey(SCOPE)
        val url = "${SCOPE.serverUrl}/Items/${EPISODE.id}/Download?mediaSourceId=local-source"
        val id = DownloadPolicy.id(owner, EPISODE.id, "local-source")
        val row = StoredDownload(id, owner, SCOPE.serverUrl, SCOPE.accountId, EPISODE,
            url, "local-source", "video/mp4", bytes.size.toLong(),
            DownloadPolicy.fingerprint(url, "local-source", bytes.size.toLong()), 1, positionMs = 1_000)
        DownloadStore(directory).write(listOf(row), DownloadSettings())
        val database = StandaloneDatabaseProvider(fixture)
        val cache = SimpleCache(File(directory, "media"), NoOpCacheEvictor(), database)
        try {
            val spec = DataSpec.Builder().setUri(url).setKey(id).setLength(bytes.size.toLong()).build()
            val hole = cache.startReadWrite(id, 0, bytes.size.toLong())
            val sink = CacheDataSink(cache, 2 * 1024 * 1024L)
            try {
                try { sink.open(spec); sink.write(bytes, 0, bytes.size) }
                finally { sink.close() }
            } finally { cache.releaseHoleSpan(hole) }
            cache.applyContentMetadataMutations(id, ContentMetadataMutations().also {
                ContentMetadataMutations.setContentLength(it, bytes.size.toLong())
            })
            val request = DownloadRequest.Builder(id, Uri.parse(url)).setMimeType("video/mp4").setCustomCacheKey(id).build()
            DefaultDownloadIndex(database).putDownload(Download(request, Download.STATE_COMPLETED,
                1, 1, bytes.size.toLong(), 0, 0))
        } finally { cache.release(); database.close() }
        return id
    }

    private fun playbackDiagnostics(controller: Media3MainPlayerController?, activity: ComponentActivity?): String {
        val player = controller?.exoPlayer
        val snapshot = controller?.snapshot?.value
        return "rootActivityLifecycle=${activity?.lifecycle?.currentState}; " +
            "playbackState=${player?.playbackState}; playWhenReady=${player?.playWhenReady}; " +
            "isPlaying=${player?.isPlaying}; currentPosition=${player?.currentPosition}; " +
            "videoFormat=${player?.videoFormat}; snapshotPhase=${snapshot?.phase}; " +
            "lastAdvancingPosition=${snapshot?.lastAdvancingPositionMs}; " +
            "elapsedRealtimeMs=${SystemClock.elapsedRealtime()}; " +
            "controllerIdentity=${controller?.let { System.identityHashCode(it) }}; " +
            "playerIdentity=${player?.let { System.identityHashCode(it) }}; " +
            "mediaId=${player?.currentMediaItem?.mediaId}; " +
            "mediaUri=${player?.currentMediaItem?.localConfiguration?.uri}; " +
            "customCacheKey=${player?.currentMediaItem?.localConfiguration?.customCacheKey}; " +
            "durationMs=${player?.duration}; repeatMode=${player?.repeatMode}; " +
            "suppressionReason=${player?.playbackSuppressionReason}; snapshotError=${snapshot?.error}; " +
            "playerErrorCode=${player?.playerError?.errorCode}; " +
            "playerErrorClass=${player?.playerError?.javaClass?.name}"
    }

    /** Observes actual root controller publications; never constructs or controls a player. */
    private inner class BoundedPlaybackTrace(private val label: String, private val scope: CoroutineScope) {
        private val entries = mutableListOf<String>()
        private val attached = IdentityHashMap<Media3MainPlayerController, Boolean>()
        private var omitted = 0
        private var activity: ComponentActivity? = null

        fun observe(model: AppViewModel, activity: ComponentActivity) {
            this.activity = activity
            // Collect the actual player flow on Main.immediate before either click,
            // without waiting for a post-click Compose idle or changing its factory.
            scope.launch(Dispatchers.Main.immediate, start = CoroutineStart.UNDISPATCHED) {
                model.player.collect { controller ->
                    if (controller != null && attached.put(controller, true) == null) attach(controller)
                }
            }
        }

        private fun attach(controller: Media3MainPlayerController) {
            runCatching {
                controller.exoPlayer.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        record(controller, "playback-state=$playbackState")
                    }
                    override fun onEvents(player: Player, events: Player.Events) {
                        record(controller, "player-events=${List(events.size()) { events[it] }}; callbackPlayerIdentity=${identity(player)}")
                    }
                    override fun onRenderedFirstFrame() { record(controller, "rendered-first-frame") }
                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                        record(controller, "player-error code=${error.errorCode} type=${error.javaClass.name}")
                    }
                    override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                        record(controller, "position-discontinuity reason=$reason oldMs=${oldPosition.positionMs} newMs=${newPosition.positionMs}")
                    }
                })
                record(controller, "listener-attached")
            }.onFailure { record(controller, "listener-attach-unavailable=${it.javaClass.simpleName}") }
        }

        private fun record(controller: Media3MainPlayerController, event: String) {
            // One shared cap covers both initial playback and reopen in this method.
            runCatching {
                if (entries.size >= 64) { omitted++; return }
                val capturedAt = SystemClock.elapsedRealtimeNanos()
                val state = runCatching { playbackDiagnostics(controller, activity) }
                    .getOrElse { "Diagnostics unavailable: ${it.javaClass.simpleName}" }
                val entry = "captureElapsedRealtimeNanos=$capturedAt; fixture=$label; $event; $state".take(4096)
                entries += entry
                Log.i("ColdOfflinePlayerTrace", entry)
            }
        }

        fun failureDiagnostics(model: AppViewModel?): String = runCatching {
            // await invokes this on the UI thread before cleanup, with no new idle wait.
            "failureCaptureElapsedRealtimeNanos=${SystemClock.elapsedRealtimeNanos()}; " +
                playbackDiagnostics(model?.player?.value, activity) + "\n" +
                nativeOutputDiagnostics(activity) + "\nomittedTraceEvents=$omitted\ntrace:\n${entries.joinToString("\n")}"
        }.getOrElse { "Diagnostics unavailable: ${it.javaClass.simpleName}" }
    }

    /** Public getters only; Java view/surface identities are not native codec handles. */
    private fun nativeOutputDiagnostics(activity: ComponentActivity?): String = runCatching {
        if (Looper.myLooper() != Looper.getMainLooper()) return@runCatching "native-output unavailable: not on UI thread"
        val capturedAt = SystemClock.elapsedRealtimeNanos()
        val drawing = runCatching { HardwareRendererCompat.isDrawingEnabled() }
            .fold({ it.toString() }, { "unavailable:${it.javaClass.simpleName}" })
        val root = activity?.window?.decorView
            ?: return@runCatching "native-output captureElapsedRealtimeNanos=$capturedAt; drawingEnabled=$drawing; activityRoot=null"
        val lines = mutableListOf("native-output captureElapsedRealtimeNanos=$capturedAt; drawingEnabled=$drawing; activityRootIdentity=${identity(root)}")
        val pending = ArrayDeque<Pair<View, PlayerView?>>()
        pending.add(root to null)
        var visited = 0
        var targets = 0
        while (pending.isNotEmpty() && visited < 256 && targets < 16) {
            val (view, inheritedOwner) = pending.removeFirst()
            visited++
            val owner = if (view is PlayerView) view else inheritedOwner
            if (view is PlayerView || view is TextureView || view is SurfaceView) {
                targets++
                val details = runCatching {
                    "viewClass=${view.javaClass.name}; viewIdentity=${identity(view)}; parentIdentity=${identity(view.parent)}; " +
                        "ownerPlayerViewIdentity=${identity(owner)}; assignedPlayerIdentity=${identity(owner?.player)}; " +
                        "attached=${view.isAttachedToWindow}; shown=${view.isShown}; size=${view.width}x${view.height}; " +
                        when (view) {
                            is PlayerView -> "videoSurfaceViewIdentity=${identity(view.videoSurfaceView)}"
                            is TextureView -> "textureAvailable=${view.isAvailable}; surfaceTextureIdentity=${identity(view.surfaceTexture)}"
                            is SurfaceView -> "surfaceIdentity=${identity(view.holder.surface)}; surfaceValid=${view.holder.surface.isValid}"
                            else -> ""
                        }
                }.getOrElse { "viewIdentity=${identity(view)}; unavailable=${it.javaClass.simpleName}" }
                lines += details
            }
            if (view is ViewGroup) for (index in 0 until view.childCount) pending.add(view.getChildAt(index) to owner)
        }
        lines += "visitedViews=$visited; outputViews=$targets; pendingViews=${pending.size}"
        val output = lines.joinToString("\n")
        output.take(4000) + "\noutputCharsTruncated=${output.length > 4000}"
    }.getOrElse { "native-output unavailable: ${it.javaClass.simpleName}" }

    private fun identity(value: Any?): Int? = value?.let(System::identityHashCode)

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

    private class OfflineRepository(parentMetadataSaved: Boolean) : MediaRepository by DemoMediaRepository() {
        override val session = MutableStateFlow<SessionState>(SessionState.Restoring(Account(SCOPE.accountId, "Local offline fixture"), SCOPE))
        override val catalog = MutableStateFlow(CatalogSnapshot(ContentStatus.OFFLINE,
            titles = if (parentMetadataSaved) listOf(SERIES) else emptyList(), isCached = true, isConnectionVerified = false))
        override val preferences = MutableStateFlow(AppPreferences(reducedMotion = true, haptics = false,
            audioLanguage = "Bengali", subtitleLanguage = "Off"))
        var prepareCalls = 0
        var reportCalls = 0
        var detailCalls = 0
        override suspend fun initialize() = Unit
        override suspend fun showCatalog(query: CatalogQuery) = Unit
        override suspend fun refreshIfStale() = Unit
        override suspend fun homeResume(kind: MediaKind?, force: Boolean) = OperationResult.Success(emptyList<MediaTitle>())
        override suspend fun preparePlayback(id: String, fromStart: Boolean): OperationResult<PlaybackDescriptor> {
            prepareCalls++; return OperationResult.Failure("No streaming transport in this fixture")
        }
        override suspend fun reportPlayback(observation: PlaybackObservation) { reportCalls++ }
        override suspend fun details(id: String): OperationResult<MediaTitle> {
            detailCalls++; return OperationResult.Failure("No metadata transport in this fixture")
        }
    }

    private class PrivateFixtureContext(base: Context, val root: File) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this
        override fun getNoBackupFilesDir(): File = root.apply { mkdirs() }
        override fun getDatabasePath(name: String): File = File(root, "databases/$name").apply { parentFile?.mkdirs() }
        override fun openOrCreateDatabase(name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?): SQLiteDatabase =
            SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name), factory)
        override fun openOrCreateDatabase(name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?, errorHandler: DatabaseErrorHandler?): SQLiteDatabase =
            SQLiteDatabase.openDatabase(getDatabasePath(name).path, factory, SQLiteDatabase.CREATE_IF_NECESSARY, errorHandler)
    }

    private companion object {
        val SCOPE = SessionScope("https://never-contact.example.test/jelly", "cold-offline-fixture", 1)
        val SERIES = MediaTitle("offline-series", "Saved parent series", kind = MediaKind.SERIES)
        val EPISODE = MediaTitle("offline-episode", "Saved episode one", kind = MediaKind.EPISODE,
            seriesId = SERIES.id, seasonNumber = 1, episodeNumber = 1, runtimeMs = 8_000, isPlayable = true)
    }
}
