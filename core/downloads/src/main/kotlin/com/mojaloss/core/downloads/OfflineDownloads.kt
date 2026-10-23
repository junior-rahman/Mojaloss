@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.mojaloss.core.downloads

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadIndex
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.scheduler.Requirements
import androidx.media3.exoplayer.scheduler.Scheduler
import com.mojaloss.core.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException
import java.util.concurrent.Executor

interface DownloadRuntimeProvider { val offlineDownloads: OfflineDownloads }

/** One process singleton. Durable state uses a private, non-evicting, no-backup cache. */
@UnstableApi
class OfflineDownloads internal constructor(
    context: Context,
    appScope: CoroutineScope,
    private val authorization: suspend (String) -> DownloadAuthorization?,
    private val environment: DownloadRuntimeEnvironment,
) {
    constructor(context: Context, appScope: CoroutineScope, authorization: suspend (String) -> DownloadAuthorization?) :
        this(context, appScope, authorization, DownloadRuntimeEnvironment())
    private val appScope = CoroutineScope(appScope.coroutineContext + SupervisorJob(appScope.coroutineContext[Job]) +
        CoroutineExceptionHandler { _, failure ->
            if (failure !is CancellationException) {
                initializationFailure = "Downloads paused unexpectedly. Reopen Downloads to retry."
                _library.value = _library.value.copy(message = initializationFailure)
            }
        })
    private val context = context.applicationContext
    private val directory = File(this.context.noBackupFilesDir, "offline-media")
    private val store = DownloadStore(directory)
    private val space = DownloadSpace(this.context, directory)
    private val retryAttempts = mutableMapOf<String, Int>()
    private val retryJobs = mutableMapOf<String, Job>()
    private val lock = Any()
    private val rows = linkedMapOf<String, StoredDownload>()
    private val submittedIds = mutableSetOf<String>()
    private val mutationMutex = Mutex()
    private val blockedOwners = mutableSetOf<String>()
    @Volatile private var owner: SessionScope? = null
    @Volatile private var transferScope: SessionScope? = null
    @Volatile private var settings = DownloadSettings()
    @Volatile private var cache: SimpleCache? = null
    @Volatile private var manager: DownloadManager? = null
    @Volatile private var index: DownloadIndex? = null
    @Volatile private var initialized = false
    @Volatile private var initializationFailure: String? = null
    private var database: StandaloneDatabaseProvider? = null
    private var visible = false
    private val refreshGeneration = java.util.concurrent.atomic.AtomicLong()
    private val lastObservationSave = mutableMapOf<String, Long>()
    private var pollJob: Job? = null
    private var ownerAuthorizationJob: Job? = null
    private val _library = MutableStateFlow(DownloadLibrary())
    val library: StateFlow<DownloadLibrary> = _library
    private val connectivity = this.context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = networkChanged()
        override fun onLost(network: Network) = networkChanged()
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) = networkChanged()
    }

    suspend fun initialize() {
        try {
            withContext(Dispatchers.IO) { prepareStorage() }
            withContext(Dispatchers.Main.immediate) { createManager(); initializationFailure = null; refresh() }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (failure: Exception) {
            initializationFailure = DownloadErrors.opening((failure as? DownloadOpenFailure)?.stage
                ?: DownloadOpenStage.INDEX, directory.exists() && space.allocatableBytes() < DownloadPolicy.DISK_RESERVE_BYTES)
            _library.value = _library.value.copy(initialized = true, ownerKey = owner?.let(::downloadOwnerKey),
                settings = settings, message = initializationFailure)
        }
    }
    @Synchronized private fun prepareStorage() {
        if (cache != null) return
        if (!directory.exists() && !directory.mkdirs()) throw DownloadOpenFailure(DownloadOpenStage.STORAGE, IOException("Storage unavailable"))
        val (saved, savedSettings) = try { store.read() }
            catch (failure: Exception) { throw DownloadOpenFailure(DownloadOpenStage.METADATA, failure) }
        val blocked = try { store.readBlockedOwners() }
            catch (failure: Exception) { throw DownloadOpenFailure(DownloadOpenStage.METADATA, failure) }
        synchronized(lock) { rows.clear(); saved.forEach { rows[it.id] = it }; blockedOwners.clear(); blockedOwners += blocked }
        settings = savedSettings
        val provider = StandaloneDatabaseProvider(context)
        val mediaCache = try { SimpleCache(File(directory, "media"), NoOpCacheEvictor(), provider) }
            catch (failure: Exception) { provider.close(); throw DownloadOpenFailure(DownloadOpenStage.INDEX, failure) }
        try { mediaCache.checkInitialization() }
        catch (failure: Exception) {
            runCatching { mediaCache.release() }; provider.close()
            throw DownloadOpenFailure(DownloadOpenStage.INDEX, failure)
        }
        database = provider
        cache = mediaCache
        val known = synchronized(lock) { rows.keys.toSet() }
        mediaCache.keys.filter { it !in known }.forEach(mediaCache::removeResource)
    }
    private fun createManager(): DownloadManager {
        manager?.let { return it }
        val mediaCache = cache ?: throw IOException("Download storage unavailable")
        val provider = database ?: throw IOException("Download index unavailable")
        val created = DownloadManager(context, provider, mediaCache,
            DataSource.Factory { environment.httpClient?.let { GuardedDownloadDataSource(this, it) }
                ?: GuardedDownloadDataSource(this) }, Executor(Runnable::run))
        manager = created
        index = created.downloadIndex
        created.maxParallelDownloads = 1
        created.minRetryCount = 3 // Media3's in-transfer retries; DownloadRetryPolicy handles the rest.
        created.requirements = Requirements(Requirements.NETWORK)
        created.pauseDownloads() // Account restoration must finish before any network transfer.
        created.addListener(object : DownloadManager.Listener {
            override fun onInitialized(downloadManager: DownloadManager) {
                appScope.launch(Dispatchers.IO) {
                    val orphaned = mutableListOf<String>()
                    index?.getDownloads()?.use { cursor ->
                        while (cursor.moveToNext()) {
                            val id = cursor.download.request.id
                            if (synchronized(lock) { id !in rows }) orphaned += id
                        }
                    }
                    withContext(Dispatchers.Main.immediate) {
                        orphaned.forEach(downloadManager::removeDownload); applyPolicy(); refresh()
                        synchronized(lock) { blockedOwners.toList() }.forEach { key -> appScope.launch { clearOwner(key) } }
                    }
                }
            }
            override fun onDownloadChanged(downloadManager: DownloadManager, download: Download, finalException: Exception?) {
                if (download.state == Download.STATE_FAILED) {
                    val causes = generateSequence(finalException as Throwable?) { it.cause }.take(12).toList()
                    val code = causes.filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()?.responseCode
                    val blocked = causes.filterIsInstance<TransferBlocked>().firstOrNull()?.message
                    val usable = hasUsableNetwork()
                    val id = download.request.id
                    val attempt = synchronized(lock) { (retryAttempts[id] ?: 0) + 1 }
                    val retrying = DownloadRetryPolicy.isTransient(code, blocked, usable) && DownloadRetryPolicy.shouldRetry(attempt)
                    val problem = if (retrying) DownloadRetryPolicy.message(attempt) else DownloadErrors.message(usable, code, blocked)
                    synchronized(lock) {
                        rows[id]?.let { rows[it.id] = it.copy(problem = problem) }
                        if (retrying) retryAttempts[id] = attempt else retryAttempts -= id
                    }
                    persistAsync()
                    if (retrying) scheduleAutomaticRetry(id, attempt)
                } else if (download.state == Download.STATE_COMPLETED) {
                    synchronized(lock) { retryAttempts -= download.request.id; retryJobs.remove(download.request.id)?.cancel() }
                    space.invalidate()
                }
                // addDownload updates currentDownloads asynchronously. The enqueue call can
                // see an empty queue, so attach the foreground service when Media3 accepts it.
                refresh(); startPolling(); startService()
            }
            override fun onDownloadRemoved(downloadManager: DownloadManager, download: Download) { refresh() }
            override fun onIdle(downloadManager: DownloadManager) { refresh(); startPolling() }
        })
        if (!initialized) {
            connectivity.registerNetworkCallback(NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(), networkCallback)
        }
        initialized = true
        applyPolicy()
        startPolling()
        return created
    }
    internal fun managerForService(): DownloadManager {
        // DownloadService may be cold-started. Disk initialization is contained and runs on IO.
        runBlocking(Dispatchers.IO) { prepareStorage() }
        return createManager()
    }
    @Synchronized fun setOwner(scope: SessionScope?) {
        if (owner == scope && (scope == null || transferScope == scope || ownerAuthorizationJob?.isActive == true)) return
        if (owner != scope) {
            ownerAuthorizationJob?.cancel()
            owner = scope // Invalidate transfer reads immediately, before asynchronous policy changes.
            transferScope = null
        }
        ownerAuthorizationJob = appScope.launch {
            withContext(Dispatchers.Main.immediate) { manager?.let { applyPolicy(); refresh() } }
            val auth = scope?.let { authorization(downloadOwnerKey(it)) }
            if (owner == scope && auth?.scope == scope) transferScope = scope
            withContext(Dispatchers.Main.immediate) { manager?.let { applyPolicy(); refresh(); startService(); resumeNetworkWaits() } }
        }
    }
    fun setVisible(value: Boolean) {
        visible = value
        appScope.launch(Dispatchers.Main.immediate) { if (value) refresh(); startPolling() }
    }
    suspend fun enqueue(source: DownloadSource): OperationResult<Unit> = mutationMutex.withLock {
        try { enqueueLocked(source) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { OperationResult.Failure(DownloadErrors.starting()) }
    }
    private suspend fun enqueueLocked(source: DownloadSource): OperationResult<Unit> {
        if (synchronized(lock) { source.ownerKey in blockedOwners })
            return OperationResult.Failure("Finishing removal of this account's downloads. Try again shortly")
        if (source.title.kind == MediaKind.SERIES || !source.title.isPlayable)
            return OperationResult.Failure("Choose an episode to download")
        val expectedBytes = source.expectedBytes
        if (expectedBytes != null && expectedBytes <= 0)
            return OperationResult.Failure("The server did not provide a valid original file size. Reopen the title and try again")
        if (owner != source.sessionScope || !DownloadPolicy.isSafeOriginal(source.sessionScope.serverUrl, source.url, source.title.id))
            return OperationResult.Failure("Connect to this account before downloading", denied = true)
        initialize()
        val active = manager ?: return OperationResult.Failure(initializationFailure ?: "Downloads are unavailable")
        val auth = authorization(source.ownerKey)
        if (auth?.scope != source.sessionScope || owner != source.sessionScope)
            return OperationResult.Failure("Sign in again to download this title", denied = true)
        transferScope = auth.scope
        val sourceId = source.mediaSourceId ?: source.title.id
        val id = DownloadPolicy.id(source.ownerKey, source.title.id, sourceId)
        val item = StoredDownload(id, source.ownerKey, source.sessionScope.serverUrl, source.sessionScope.accountId,
            source.title.copy(artworkHeaders = emptyMap(), posterUrl = null, backdropUrl = null, cast = emptyList(),
                synopsis = "", ratings = emptyList(), trailerVideoId = null),
            source.url, sourceId, source.mimeType, source.expectedBytes,
            DownloadPolicy.fingerprint(source.url, sourceId, source.expectedBytes), System.currentTimeMillis())
        val previous = synchronized(lock) { rows[id] }
        if (synchronized(lock) { rows.values.any { it.owner == item.owner && it.title.id == item.title.id && it.id != id } })
            return OperationResult.Failure("This title already has a downloaded or queued copy. Open Downloads to manage it")
        if (previous != null && (previous.url != item.url || previous.sourceId != item.sourceId ||
            (source.expectedBytes != null && previous.expectedBytes != source.expectedBytes)))
            return OperationResult.Failure("The original changed. Remove the old download before downloading again")
        if (previous != null) {
            val existing = withContext(Dispatchers.IO) { index?.getDownload(id) }
            if (isReady(previous, existing) || !previous.userPaused && previous.problem == null &&
                (existing?.state in setOf(Download.STATE_QUEUED, Download.STATE_DOWNLOADING, Download.STATE_STOPPED) ||
                    existing == null && synchronized(lock) { id in submittedIds }))
                return OperationResult.Success(Unit)
        }
        var recorded = false
        try {
            withContext(Dispatchers.IO) {
                synchronized(lock) {
                    val next = previous?.copy(userPaused = false, problem = null) ?: item
                    checkReservedCapacity(next)
                    replaceDownloadRow(rows, id, next, ::persistLocked)
                    recorded = true
                }
                discardUnvalidatedPartial(id)
            }
            withContext(Dispatchers.Main.immediate) {
                if (owner != source.sessionScope) throw TransferBlocked("The account changed")
                val request = DownloadRequest.Builder(id, android.net.Uri.parse(item.url))
                    .setCustomCacheKey(id).setMimeType(item.mimeType).build()
                environment.submit(active, request, stopReason(item))
                synchronized(lock) { submittedIds += id }
                applyPolicy(); refresh(); startService()
            }
            return OperationResult.Success(Unit)
        } catch (cancelled: CancellationException) {
            if (recorded) withContext(NonCancellable) { rememberRetryFailure(item, "Download preparation stopped. Tap Retry to continue.") }
            throw cancelled
        } catch (failure: Exception) {
            val problem = DownloadErrors.starting((failure as? TransferBlocked)?.message)
            if (recorded) rememberRetryFailure(item, problem)
            return OperationResult.Failure(problem)
        }
    }
    fun pause(id: String) { cancelAutomaticRetry(id); updateRow(id) { it.copy(userPaused = true, problem = null) } }
    fun resume(id: String) { cancelAutomaticRetry(id); resumeOrRetry(id) }
    fun retry(id: String) { cancelAutomaticRetry(id); resumeOrRetry(id) }
    private fun cancelAutomaticRetry(id: String) = synchronized(lock) { retryAttempts -= id; retryJobs.remove(id)?.cancel() }
    private fun scheduleAutomaticRetry(id: String, attempt: Int) {
        val job = appScope.launch {
            delay(DownloadRetryPolicy.delayMs(attempt))
            val row = synchronized(lock) { rows[id] } ?: return@launch
            if (row.userPaused || row.owner != owner?.let(::downloadOwnerKey)) return@launch
            resumeOrRetry(id)
        }
        synchronized(lock) { retryJobs.put(id, job)?.cancel() }
    }
    private fun resumeOrRetry(id: String) {
        appScope.launch { mutationMutex.withLock {
            var row = synchronized(lock) { rows[id] } ?: return@withLock
            if (row.owner != owner?.let(::downloadOwnerKey) || synchronized(lock) { row.owner in blockedOwners }) return@withLock
            try {
                initialize()
                val active = manager ?: throw IOException("Download index unavailable")
                val auth = authorization(row.owner) ?: throw TransferBlocked("Sign in again")
                if (!authorizationMatches(row, auth)) throw TransferBlocked("The account changed")
                transferScope = auth.scope
                if (withContext(Dispatchers.IO) { isReady(row, index?.getDownload(id)) }) return@withLock
                withContext(Dispatchers.IO) {
                    discardUnvalidatedPartial(id)
                    synchronized(lock) {
                        row = rows[id] ?: throw TransferBlocked("Download removed")
                        val next = row.copy(userPaused = false, problem = null)
                        checkReservedCapacity(next)
                        replaceDownloadRow(rows, id, next, ::persistLocked)
                    }
                }
                withContext(Dispatchers.Main.immediate) {
                    if (!authorizationMatches(row, auth)) throw TransferBlocked("The account changed")
                    environment.submit(active, DownloadRequest.Builder(id, android.net.Uri.parse(row.url))
                        .setCustomCacheKey(id).setMimeType(row.mimeType).build(), stopReason(row.copy(userPaused = false)))
                    synchronized(lock) { submittedIds += id }
                    applyPolicy(); refresh(); startService()
                }
            } catch (cancelled: CancellationException) {
                withContext(NonCancellable) { rememberRetryFailure(row, "Download preparation stopped. Tap Retry to continue.") }
                throw cancelled
            } catch (failure: Exception) {
                rememberRetryFailure(row, DownloadErrors.starting((failure as? TransferBlocked)?.message))
            }
        } }
    }
    private suspend fun rememberRetryFailure(row: StoredDownload, problem: String) {
        withContext(Dispatchers.IO) { synchronized(lock) {
            if (rows[row.id]?.owner == row.owner) {
                // Keep the accepted identity and all verified cached bytes. A failed retry must
                // remain visible and paused rather than silently losing a saved video.
                rows[row.id]?.let { rows[row.id] = it.copy(userPaused = true, problem = problem) }
                runCatching { persistLocked() }
            }
        } }
        withContext(Dispatchers.Main.immediate) { applyPolicy(); refresh() }
    }
    fun remove(id: String) {
        cancelAutomaticRetry(id)
        appScope.launch { mutationMutex.withLock {
            val row = synchronized(lock) { rows[id] } ?: return@withLock
            if (row.owner != owner?.let(::downloadOwnerKey)) return@withLock
            try {
                withContext(Dispatchers.Main.immediate) {
                    val active = manager ?: throw IOException("Download index unavailable")
                    active.removeDownload(id)
                }
                withContext(Dispatchers.IO) { synchronized(lock) {
                    replaceDownloadRow(rows, id, null, ::persistLocked); submittedIds -= id
                } }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { rememberRetryFailure(row, "This download could not be removed. Tap Remove again to retry.") }
            withContext(Dispatchers.Main.immediate) { refresh() }
        } }
    }
    suspend fun clearOwner(ownerKey: String) = mutationMutex.withLock {
        // A late sign-out cleanup cannot erase a newly reconnected account's fresh queue.
        if (owner?.let(::downloadOwnerKey) == ownerKey && synchronized(lock) { ownerKey !in blockedOwners }) return@withLock
        synchronized(lock) { blockedOwners += ownerKey }
        try {
            initialize()
            val ids = withContext(Dispatchers.IO) { synchronized(lock) {
                blockedOwners += ownerKey
                persistLocked() // Tombstone prevents a cold restart from reopening this namespace.
                rows.values.filter { it.owner == ownerKey }.map { it.id }
            } }
            withContext(Dispatchers.Main.immediate) {
                ids.forEach { manager?.setStopReason(it, ACCOUNT_PAUSE); manager?.removeDownload(it) }
            }
            val removed = withContext(Dispatchers.IO) {
                var attempts = 0
                while (attempts++ < 60 && ids.any { index?.getDownload(it) != null }) delay(100)
                if (cache == null || index == null || ids.any { index?.getDownload(it) != null }) false
                else { ids.forEach { cache?.removeResource(it) }; true }
            }
            withContext(Dispatchers.IO) { synchronized(lock) {
                if (removed) { ids.forEach(rows::remove); blockedOwners -= ownerKey }
                else rows.replaceAll { _, row -> if (row.owner == ownerKey) row.copy(
                    problem = "Download removal is still finishing. Reopen the app to retry.") else row }
                persistLocked()
            } }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) {
            // Keep the tombstone on failures. New writes are refused instead of racing pending removal.
            initializationFailure = "Download removal could not finish. Reopen the app to retry."
            withContext(Dispatchers.IO) { runCatching { synchronized(lock) { persistLocked() } } }
        }
        withContext(Dispatchers.Main.immediate) { applyPolicy(); refresh() }
    }
    fun updateSettings(value: DownloadSettings) {
        appScope.launch { mutationMutex.withLock {
            withContext(Dispatchers.IO) { synchronized(lock) {
                val previous = settings
                settings = value.copy(storageLimitBytes = DownloadStorageBudget.normalize(value.storageLimitBytes))
                try { persistLocked(); initializationFailure = null }
                catch (_: Exception) { settings = previous; initializationFailure = "Download settings could not be saved. Reopen settings and try again." }
            } }
            withContext(Dispatchers.Main.immediate) { applyPolicy(); refresh(); startService() }
        } }
    }
    suspend fun prepareOfflinePlayback(id: String, scope: SessionScope): OperationResult<PlaybackDescriptor> {
        initialize()
        return withContext(Dispatchers.IO) {
            val row = synchronized(lock) { rows[id] }
                ?: return@withContext OperationResult.Failure("This download is no longer available")
            if (owner != scope || row.owner != downloadOwnerKey(scope) || synchronized(lock) { row.owner in blockedOwners })
                return@withContext OperationResult.Failure("Open the account that downloaded this title", denied = true)
            val download = index?.getDownload(id)
            if (!isReady(row, download)) return@withContext OperationResult.Failure("Finish downloading this title before watching offline")
            OperationResult.Success(PlaybackDescriptor(title = row.title.copy(confirmedResumeMs = row.positionMs),
                streamUrl = row.url, sessionScope = scope, mediaSourceId = row.sourceId,
                resumeMs = row.positionMs, offlineCacheKey = row.id))
        }
    }
    fun cacheOnlyDataSourceFactory(): DataSource.Factory {
        val mediaCache = cache ?: throw IllegalStateException("Downloads are not initialized")
        val cacheFactory = cacheOnlyFactory(mediaCache)
        return DataSource.Factory { OwnerBoundOfflineDataSource(this, cacheFactory.createDataSource()) }
    }
    fun recordObservation(id: String, observation: PlaybackObservation) {
        if (!observation.observed || observation.positionMs <= 0) return
        if (!observation.advancing && !observation.paused && !observation.stopped && !observation.ended) return
        val currentOwner = owner ?: return
        if (observation.scope != currentOwner) return
        appScope.launch(Dispatchers.IO) {
            synchronized(lock) {
                val row = rows[id] ?: return@synchronized
                if (row.owner != downloadOwnerKey(currentOwner) || row.title.id != observation.mediaId || owner != currentOwner) return@synchronized
                val now = android.os.SystemClock.elapsedRealtime()
                val terminal = observation.paused || observation.stopped || observation.ended
                if (!terminal && now - (lastObservationSave[id] ?: 0) < 10_000) return@synchronized
                runCatching {
                    replaceDownloadRow(rows, id, row.copy(positionMs = (if (observation.ended) 0 else observation.positionMs)
                        .coerceAtMost(row.title.runtimeMs.takeIf { it > 0 } ?: Long.MAX_VALUE)), ::persistLocked)
                    lastObservationSave[id] = now
                }
            }
        }
    }
    internal suspend fun release() {
        appScope.cancel()
        runCatching { connectivity.unregisterNetworkCallback(networkCallback) }
        withContext(Dispatchers.Main.immediate) { manager?.release(); manager = null; index = null }
        withContext(Dispatchers.IO) { cache?.release(); cache = null; database?.close(); database = null }
        initialized = false
        synchronized(lock) { submittedIds.clear() }
    }
    internal suspend fun authorize(key: String) = authorization(key)
    internal fun authorizationHeaders(value: DownloadAuthorization) = value.headers
    internal fun authorizationMatches(row: StoredDownload, value: DownloadAuthorization) =
        owner == value.scope && row.owner == downloadOwnerKey(value.scope)
    internal fun rowForTransfer(key: String?, uri: String) = synchronized(lock) {
        rows[key]?.takeIf { it.url == uri && DownloadPolicy.isSafeOriginal(it.server, uri, it.title.id) }
    }
    internal fun ownerMatches(scope: SessionScope) = owner == scope
    internal fun canReadOffline(id: String, key: String) = owner?.let(::downloadOwnerKey) == key &&
        synchronized(lock) { key !in blockedOwners && rows[id]?.owner == key }
    internal fun checkTransferAllowed(row: StoredDownload) {
        if (owner?.let(::downloadOwnerKey) != row.owner || synchronized(lock) { row.owner in blockedOwners || rows[row.id]?.userPaused != false })
            throw TransferBlocked("This download is paused")
        if (!hasUsableNetwork()) throw TransferBlocked(if (settings.wifiOnly) "Waiting for Wi-Fi" else "Waiting for connection")
    }
    internal fun checkCapacity(bytes: Long, next: Long) {
        if (!DownloadPolicy.canWrite(bytes, space.allocatableBytes(), next, settings.storageLimitBytes))
            throw TransferBlocked("Not enough download storage")
    }
    /** Predictable queue storage is reserved before accepting another title or body bytes. */
    private fun checkReservedCapacity(replacement: StoredDownload) {
        val candidates = rows.values.filter { it.id != replacement.id } + replacement
        val remaining = candidates.mapNotNull { candidate ->
            val expected = candidate.expectedBytes ?: return@mapNotNull null
            val downloaded = cache?.getCachedBytes(candidate.id, 0, expected) ?: 0
            (expected - downloaded).coerceAtLeast(0)
        }
        if (!DownloadPolicy.canReserve(cachedBytes(), space.allocatableBytes(), remaining, settings.storageLimitBytes))
            throw TransferBlocked("Not enough download storage")
    }
    internal fun cachedBytes() = cache?.cacheSpace ?: 0L
    internal fun rememberResponse(id: String, validator: String?, total: Long?) {
        synchronized(lock) {
            val row = rows[id] ?: throw TransferBlocked("Download removed")
            val size = row.expectedBytes ?: total
            if (size == null || size <= 0) throw TransferBlocked("The server did not provide a complete original size")
            val updated = row.copy(validator = validator, expectedBytes = size,
                fingerprint = DownloadPolicy.fingerprint(row.url, row.sourceId, size))
            checkReservedCapacity(updated)
            replaceDownloadRow(rows, id, updated, ::persistLocked)
        }
    }
    internal fun pauseForServiceTimeout() {
        val activeIds = manager?.currentDownloads?.map { it.request.id }?.toSet().orEmpty()
        synchronized(lock) { rows.replaceAll { id, row -> if (id in activeIds && !row.userPaused) row.copy(userPaused = true,
            problem = DownloadErrors.SERVICE_TIMEOUT) else row } }
        // Android 15 limits dataSync foreground services to 6 hours per 24h. Persist off the main thread.
        persistAsync()
        manager?.pauseDownloads()
        applyPolicy(); refresh()
    }
    /** Backfill a legacy episode row's series name (metadata only; never touches transfer state). */
    fun updateSeriesTitle(id: String, seriesTitle: String) {
        val clean = seriesTitle.trim().take(200).takeIf { it.isNotEmpty() } ?: return
        updateRow(id) { row -> if (row.title.seriesTitle == null) row.copy(title = row.title.copy(seriesTitle = clean)) else row }
    }
    private fun updateRow(id: String, transform: (StoredDownload) -> StoredDownload) {
        appScope.launch { mutationMutex.withLock {
            withContext(Dispatchers.IO) { synchronized(lock) {
                val row = rows[id] ?: return@synchronized
                if (row.owner == owner?.let(::downloadOwnerKey)) {
                    try { replaceDownloadRow(rows, id, transform(row), ::persistLocked) }
                    catch (_: Exception) { initializationFailure = "The download change could not be saved. Try again." }
                }
            } }
            withContext(Dispatchers.Main.immediate) { applyPolicy(); refresh() }
        } }
    }
    private fun persistLocked() = store.write(rows.values, settings, blockedOwners)
    private fun persistAsync() { appScope.launch(Dispatchers.IO) { runCatching { synchronized(lock) { persistLocked() } } } }
    private fun discardUnvalidatedPartial(id: String) {
        val row = synchronized(lock) { rows[id] } ?: return
        val download = index?.getDownload(id)
        if (download?.state != Download.STATE_COMPLETED && row.validator == null) cache?.removeResource(id)
    }
    private fun stopReason(row: StoredDownload) = when {
        synchronized(lock) { row.owner in blockedOwners } -> ACCOUNT_PAUSE
        row.userPaused -> USER_PAUSE
        row.owner != owner?.let(::downloadOwnerKey) || transferScope != owner -> ACCOUNT_PAUSE
        !hasUsableNetwork() && (environment.networkUsable != null || frameworkRequirements().checkRequirements(context)) -> NETWORK_PAUSE
        else -> Download.STOP_REASON_NONE
    }
    private fun hasUsableNetwork(): Boolean {
        environment.networkUsable?.let { return it() }
        val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return false
        if (!capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ||
            !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return false
        return !settings.wifiOnly || (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED))
    }
    private fun applyPolicy() {
        val active = manager ?: return
        active.requirements = frameworkRequirements()
        synchronized(lock) { rows.values.toList() }.forEach { active.setStopReason(it.id, stopReason(it)) }
        if (owner == null || transferScope != owner) active.pauseDownloads() else active.resumeDownloads()
        val networkWaiting = synchronized(lock) { rows.values.any {
            !it.userPaused && it.owner == owner?.let(::downloadOwnerKey) && it.owner !in blockedOwners &&
                (it.expectedBytes == null || cache?.isCached(it.id, 0, it.expectedBytes) != true)
        } } && !hasUsableNetwork()
        if (networkWaiting) runCatching { scheduler().schedule(frameworkRequirements(), context.packageName,
            "androidx.media3.exoplayer.downloadService.action.RESTART") }
        else runCatching { scheduler().cancel() }
    }
    private fun frameworkRequirements() = Requirements(Requirements.NETWORK or
        if (settings.wifiOnly) Requirements.NETWORK_UNMETERED else 0)
    internal fun scheduler(): Scheduler = WifiDownloadScheduler(context, settings.wifiOnly)
    private fun networkChanged() { appScope.launch(Dispatchers.Main.immediate) { applyPolicy(); refresh(); startService(); resumeNetworkWaits() } }
    private fun resumeNetworkWaits() {
        if (!hasUsableNetwork() || owner == null || transferScope != owner) return
        val selected = owner?.let(::downloadOwnerKey)
        val waiting = synchronized(lock) { rows.values.filter {
            it.owner == selected && it.problem == NETWORK_WAIT && !it.userPaused && it.owner !in blockedOwners
        }.map(StoredDownload::id) }
        waiting.forEach(::resumeOrRetry)
    }
    private fun startService() {
        if (manager?.currentDownloads?.any { it.state == Download.STATE_DOWNLOADING || it.state == Download.STATE_QUEUED } != true) return
        runCatching { androidx.media3.exoplayer.offline.DownloadService.sendResumeDownloads(
            context, OfflineDownloadService::class.java, true) }.onFailure {
            manager?.pauseDownloads()
            synchronized(lock) { rows.replaceAll { _, row -> if (row.owner == owner?.let(::downloadOwnerKey))
                row.copy(userPaused = true, problem = "Open the app and tap Resume to continue downloading") else row } }
            persistAsync(); refresh()
        }
    }
    private fun startPolling() {
        pollJob?.cancel()
        if (!visible && manager?.currentDownloads?.any { it.state == Download.STATE_DOWNLOADING } != true) return
        pollJob = appScope.launch(Dispatchers.Main.immediate) {
            while (isActive) {
                delay(1_000); refresh()
                if (!visible && manager?.currentDownloads?.none { it.state == Download.STATE_DOWNLOADING } != false) break
            }
        }
    }
    private fun refresh() {
        val generation = refreshGeneration.incrementAndGet()
        val selected = owner?.let(::downloadOwnerKey)
        val copy = synchronized(lock) { rows.values.filter { it.owner == selected }.sortedByDescending { it.addedAt } }
        appScope.launch(Dispatchers.IO) {
            val items = copy.map { row ->
                val download = runCatching { index?.getDownload(row.id) }.getOrNull()
                val ready = isReady(row, download)
                val status = when {
                    ready -> DownloadStatus.READY
                    download?.state == Download.STATE_REMOVING -> DownloadStatus.REMOVING
                    row.problem != null && row.problem != NETWORK_WAIT -> DownloadStatus.ERROR
                    row.userPaused -> DownloadStatus.PAUSED
                    !hasUsableNetwork() -> DownloadStatus.WAITING_FOR_WIFI
                    download?.state == Download.STATE_DOWNLOADING -> DownloadStatus.DOWNLOADING
                    row.problem != null || download?.state == Download.STATE_FAILED || download?.state == Download.STATE_COMPLETED -> DownloadStatus.ERROR
                    else -> DownloadStatus.QUEUED
                }
                DownloadItem(row.id, row.owner, row.title, status,
                    bytesDownloaded = if (ready) row.expectedBytes ?: download?.contentLength ?: 0 else download?.bytesDownloaded ?: 0, totalBytes = row.expectedBytes ?: download?.contentLength?.takeIf { it > 0 },
                    message = when (status) {
                        DownloadStatus.WAITING_FOR_WIFI -> if (settings.wifiOnly) "Waiting for Wi-Fi" else "Waiting for connection"
                        DownloadStatus.ERROR -> row.problem ?: "This copy is incomplete. Retry to download it again."
                        else -> row.problem?.takeUnless { it == NETWORK_WAIT }
                    }, offlineResumeMs = row.positionMs)
            }
            if (refreshGeneration.get() == generation && owner?.let(::downloadOwnerKey) == selected) _library.value = DownloadLibrary(items, settings,
                initialized = initialized, ownerKey = selected, usedBytes = cachedBytes(), freeBytes = space.allocatableBytes(),
                message = initializationFailure)
        }
    }
    private fun isReady(row: StoredDownload, download: Download?): Boolean =
        cache?.let { isFullyCached(row, download, it) } ?: false
    companion object { private const val NETWORK_WAIT = "Waiting for connection"; private const val USER_PAUSE = 1001; private const val NETWORK_PAUSE = 1002; private const val ACCOUNT_PAUSE = 1003 }
}

/** Runtime dependencies are explicit so local fixtures can exercise the real queue without HTTP. */
@UnstableApi
internal class DownloadRuntimeEnvironment(
    val networkUsable: (() -> Boolean)? = null,
    val submit: (DownloadManager, DownloadRequest, Int) -> Unit = { manager, request, reason -> manager.addDownload(request, reason) },
    val httpClient: okhttp3.OkHttpClient? = null,
)
