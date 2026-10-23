package com.mojaloss.app

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.C
import com.mojaloss.core.model.*
import com.mojaloss.core.player.Media3MainPlayerController
import com.mojaloss.core.downloads.OfflineDownloads
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.util.Locale

@UnstableApi
class AppViewModel(
    val repository: MediaRepository,
    private val applicationContext: Context,
    private val offlineDownloads: OfflineDownloads? = null,
    private val playbackOfflineDataSourceFactory: androidx.media3.datasource.DataSource.Factory? = null,
    /**
     * Playback reports outlive this ViewModel: the final "stopped" sample is sent while the
     * ViewModel is being cleared, when viewModelScope is already cancelled.
     */
    private val reportingScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : ViewModel() {
    val downloadLibrary: StateFlow<DownloadLibrary> = offlineDownloads?.library
        ?: MutableStateFlow(DownloadLibrary(initialized = true, message = "Downloads are unavailable in this preview."))
    private val _downloadPreparing = MutableStateFlow<Set<String>>(emptySet())
    val downloadPreparing = _downloadPreparing.asStateFlow()
    data class DownloadFailure(val title: MediaTitle, val message: String)
    private val _downloadFailure = MutableStateFlow<DownloadFailure?>(null)
    val downloadFailure = _downloadFailure.asStateFlow()
    fun dismissDownloadFailure() { _downloadFailure.value = null }
    private fun reportDownloadFailure(title: MediaTitle, message: String) {
        _downloadFailure.value = DownloadFailure(title, message)
    }
    private val _downloadingSeason = MutableStateFlow<Set<String>>(emptySet())
    val downloadingSeason = _downloadingSeason.asStateFlow()
    private var downloadInitialization: Job? = null
    private val enqueueJobs = mutableMapOf<String, Job>()
    private val seasonDownloadJobs = mutableMapOf<String, Job>()
    private data class SeasonDownloadProgress(val scope: SessionScope, val season: SeasonOption,
        var nextStart: Int = 0, val seen: MutableSet<String> = linkedSetOf(),
        var pending: List<MediaTitle> = emptyList(), var pendingNext: Int? = null, var complete: Boolean = false)
    private val seasonDownloadProgress = linkedMapOf<String, SeasonDownloadProgress>()
    private var downloadsVisible = false
    private var activeDownloadId: String? = null
    private var activePlaybackId: String? = null
    private val _activePlaybackTitle = MutableStateFlow<MediaTitle?>(null)
    /** The admitted media identity; episodes retain their parent series for inline hosting. */
    val activePlaybackTitle = _activePlaybackTitle.asStateFlow()
    private val _episodeNavigation = MutableStateFlow(EpisodeNavigationState())
    val episodeNavigation = _episodeNavigation.asStateFlow()
    private var episodeNavigationJob: Job? = null
    private var playbackReportTail: Job? = null
    private val playbackReportJobs = mutableSetOf<Job>()
    private var playbackReportEpoch = 0L
    private var homeResumeDirty = false
    private val _homeRecentUploads = MutableStateFlow(HomeResumeState())
    val homeRecentUploads = _homeRecentUploads.asStateFlow()
    private var recentUploadsJob: Job? = null
    private var recentUploadsVersion = 0L
    private var recentUploadsLoadedAt: Long? = null
    private var recentUploadsVerified = false
    private val failedSeasonAppends = mutableSetOf<String>()
    private val _details = MutableStateFlow<Map<String, MediaTitle>>(emptyMap())
    val details = _details.asStateFlow()
    private val _detailErrors = MutableStateFlow<Map<String, String>>(emptyMap())
    val detailErrors = _detailErrors.asStateFlow()
    private val _episodes = MutableStateFlow<Map<String, List<MediaTitle>>>(emptyMap())
    val episodes = _episodes.asStateFlow()
    private val _episodeSections = MutableStateFlow<Map<String, EpisodeSectionState>>(emptyMap())
    val episodeSections = _episodeSections.asStateFlow()
    private val episodeJobs = mutableMapOf<String, Job>()
    private val seasonJobs = mutableMapOf<String, Job>()
    private val episodeCursors = mutableMapOf<String, Int?>()
    private val seasonCursors = mutableMapOf<String, Int?>()
    private val episodeVersions = mutableMapOf<String, Long>()
    private val _homeResume = MutableStateFlow(HomeResumeState())
    val homeResume = _homeResume.asStateFlow()
    private val _platforms = MutableStateFlow(PlatformCollectionsState())
    val platforms = _platforms.asStateFlow()
    private val _streamingPlatforms = MutableStateFlow(StreamingPlatformsState())
    val streamingPlatforms = _streamingPlatforms.asStateFlow()
    private val _platformTitles = MutableStateFlow(StreamingPlatformTitlesState())
    val platformTitles = _platformTitles.asStateFlow()
    private var streamingPlatformsJob: Job? = null
    private var platformTitlesJob: Job? = null
    private val _platformPreview = MutableStateFlow(PlatformPreviewState())
    val platformPreview = _platformPreview.asStateFlow()
    private var platformVersion = 0L
    private var platformPreviewJob: Job? = null
    private var platformPreviewVersion = 0L
    private var platformPreviewLoadedAt: Long? = null
    private val _profile = MutableStateFlow(ServerProfileState())
    val profile = _profile.asStateFlow()
    private var profileJob: Job? = null
    private var profileVersion = 0L
    private var profileLoadedAt: Long? = null
    private val _homeShelves = MutableStateFlow<Map<HomeShelfKind, HomeShelfState>>(emptyMap())
    val homeShelves = _homeShelves.asStateFlow()
    private val shelfJobs = mutableMapOf<HomeShelfKind, Job>()
    private val shelfVersions = mutableMapOf<HomeShelfKind, Long>()
    private val shelfCursors = mutableMapOf<HomeShelfKind, Int?>()
    private val shelfLoadedAt = mutableMapOf<HomeShelfKind, Long>()
    private val failedShelfAppends = mutableSetOf<HomeShelfKind>()
    private var homeFeedActive = false
    private val _seriesStarts = MutableStateFlow<Map<String, SeriesStartState>>(emptyMap())
    val seriesStarts = _seriesStarts.asStateFlow()
    private val seriesStartJobs = mutableMapOf<String, Job>()
    private val seriesStartVersions = mutableMapOf<String, Long>()
    private val seriesStartLoadedAt = mutableMapOf<String, Long>()
    private val manualSeriesSeasons = mutableSetOf<String>()
    private val _genres = MutableStateFlow(GenreOptionsState())
    val genres = _genres.asStateFlow()
    private var resumeJob: Job? = null
    private var resumeKind: MediaKind? = null
    private var resumeVerified = false
    private var resumeVersion = 0L
    private var platformJob: Job? = null
    private var genreJob: Job? = null
    private var genreVersion = 0L
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    data class Notice(val id: Long, val text: String, val canUndo: Boolean = false)
    private var noticeSequence = 0L
    private val _notice = MutableStateFlow<Notice?>(null)
    val notice = _notice.asStateFlow()
    private data class Removal(val id: String, val scope: SessionScope, val sequence: Long)
    private var removal: Removal? = null
    private val favoriteSequences = mutableMapOf<String, Long>()
    private var favoriteSequenceCounter = 0L
    private val _canUndoRemoval = MutableStateFlow(false)
    val canUndoRemoval = _canUndoRemoval.asStateFlow()
    private val _preparing = MutableStateFlow(false)
    val preparing = _preparing.asStateFlow()
    private val _preparingTitleId = MutableStateFlow<String?>(null)
    val preparingTitleId = _preparingTitleId.asStateFlow()
    private val _player = MutableStateFlow<Media3MainPlayerController?>(null)
    val player = _player.asStateFlow()
    private var preparation: Job? = null
    private var playbackGeneration = 0L
    private var appActive = false
    private val detailJobs = mutableMapOf<String, Job>()
    private val detailLoadedAt = mutableMapOf<String, Long>()
    private val detailVisits = linkedSetOf<String>()
    private val knownTitles = linkedMapOf<String, MediaTitle>()
    private var catalogSelection: Job? = null
    private var selectedQuery: CatalogQuery? = null
    private var pageDemand: Job? = null
    private var refreshDemand: Job? = null

    init {
        viewModelScope.launch { repository.initialize() }
        initializeDownloads()
        viewModelScope.launch {
            var previous: SessionScope? = null
            repository.session.collect { session ->
                val current = when (session) {
                    is SessionState.Connected -> session.scope
                    is SessionState.Restoring -> session.scope
                    else -> null
                }
                // Identity is invalidated synchronously; download transport rechecks it on reads.
                offlineDownloads?.setOwner(current)
                if (previous != current) {
                    // Invalidate before release emits terminal cleanup for the old account.
                    playbackReportEpoch++
                    playbackReportJobs.toList().forEach { it.cancel() }; playbackReportJobs.clear()
                    playbackReportTail = null; homeResumeDirty = false
                    cancelDownloadRequests()
                    recentUploadsJob?.cancel(); recentUploadsVersion++; recentUploadsLoadedAt = null
                    _homeRecentUploads.value = HomeResumeState()
                    detailJobs.values.toList().forEach { it.cancel() }
                    detailJobs.clear()
                    detailLoadedAt.clear()
                    detailVisits.clear()
                    knownTitles.clear()
                    episodeJobs.values.toList().forEach { it.cancel() }; episodeJobs.clear()
                    seasonJobs.values.toList().forEach { it.cancel() }; seasonJobs.clear()
                    episodeCursors.clear(); seasonCursors.clear(); episodeVersions.clear(); failedSeasonAppends.clear()
                    resumeJob?.cancel(); resumeVersion++
                    platformJob?.cancel(); platformVersion++
                    platformPreviewJob?.cancel(); platformPreviewVersion++; platformPreviewLoadedAt = null
                    profileJob?.cancel(); profileVersion++; profileLoadedAt = null
                    genreJob?.cancel(); genreVersion++
                    refreshDemand?.cancel()
                    catalogSelection?.cancel()
                    catalogSelection = null
                    selectedQuery = null
                    pageDemand?.cancel()
                    pageDemand = null
                    closePlayer()
                    _details.value = emptyMap()
                    _detailErrors.value = emptyMap()
                    _episodes.value = emptyMap()
                    _episodeSections.value = emptyMap()
                    _homeResume.value = HomeResumeState()
                    _platforms.value = PlatformCollectionsState()
                    _platformPreview.value = PlatformPreviewState()
                    _profile.value = ServerProfileState()
                    cancelHomeShelfRequests()
                    _homeShelves.value = emptyMap()
                    shelfCursors.clear(); shelfLoadedAt.clear(); failedShelfAppends.clear()
                    seriesStartJobs.values.toList().forEach { it.cancel() }; seriesStartJobs.clear()
                    seriesStartVersions.clear(); seriesStartLoadedAt.clear(); manualSeriesSeasons.clear()
                    _seriesStarts.value = emptyMap()
                    _genres.value = GenreOptionsState()
                    _message.value = null
                    _notice.value = null
                    removal = null
                    _canUndoRemoval.value = false
                    favoriteSequences.clear()
                    favoriteSequenceCounter = 0L
                    previous = current
                }
            }
        }
    }

    fun loadTitle(id: String) {
        if (repository.session.value !is SessionState.Connected || !repository.catalog.value.isConnectionVerified) {
            return
        }
        detailVisits.remove(id)
        detailVisits.add(id)
        trimDetails()
        if (detailJobs[id]?.isActive == true) return
        val loadedAt = detailLoadedAt[id]
        if (_details.value.containsKey(id) && loadedAt != null &&
            System.currentTimeMillis() - loadedAt in 0 until DETAIL_TTL_MS) {
            if (_details.value[id]?.kind == MediaKind.SERIES) loadSeriesStart(id)
            return
        }
        val initialScope = (repository.session.value as? SessionState.Connected)?.scope
        lateinit var request: Job
        request = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
            _detailErrors.value = _detailErrors.value - id
            when (val result = repository.details(id)) {
                is OperationResult.Success -> {
                    if (!request.isActive || detailJobs[id] !== request ||
                        initialScope != (repository.session.value as? SessionState.Connected)?.scope) return@launch
                    _details.value = _details.value + (id to result.value)
                    detailLoadedAt[id] = System.currentTimeMillis()
                    if (result.value.kind == MediaKind.SERIES) loadSeriesStart(id)
                    val section = _episodeSections.value[id]
                    if (result.value.kind == MediaKind.SERIES && (section == null ||
                        section.seasons.isEmpty() && section.seasonStatus == ContentStatus.ERROR)) loadSeasons(id)
                }
                is OperationResult.Failure -> if (request.isActive && detailJobs[id] === request &&
                    initialScope == (repository.session.value as? SessionState.Connected)?.scope) {
                    _detailErrors.value = _detailErrors.value + (id to result.message)
                    if (knownTitle(id)?.kind == MediaKind.SERIES && !_episodeSections.value.containsKey(id)) {
                        _episodeSections.value = _episodeSections.value + (id to EpisodeSectionState(
                            status = ContentStatus.ERROR, message = result.message,
                            seasonStatus = ContentStatus.ERROR, seasonMessage = result.message))
                    }
                }
            }
            } finally { if (detailJobs[id] === request) detailJobs.remove(id) }
        }
        detailJobs[id] = request
        request.start()
    }

    private fun trimDetails() {
        while (detailVisits.size > MAX_DETAIL_ENTRIES) {
            val evicted = detailVisits.first()
            detailVisits.remove(evicted)
            detailJobs.remove(evicted)?.cancel()
            detailLoadedAt.remove(evicted)
            _details.value = _details.value - evicted
            _detailErrors.value = _detailErrors.value - evicted
            _episodes.value = _episodes.value - evicted
            _episodeSections.value = _episodeSections.value - evicted
            episodeJobs.remove(evicted)?.cancel(); seasonJobs.remove(evicted)?.cancel()
            episodeCursors.remove(evicted); seasonCursors.remove(evicted); episodeVersions.remove(evicted); failedSeasonAppends.remove(evicted)
        }
    }

    fun setFavorite(id: String, desired: Boolean) {
        if (repository.catalog.value.isDemo) { postNotice("Sample preview does not change your account."); return }
        if (!repository.catalog.value.canUseLibrary) return
        if (repository.favorites.value[id]?.pending == true) return
        val initialScope = (repository.session.value as? SessionState.Connected)?.scope ?: return
        val sequence = ++favoriteSequenceCounter
        favoriteSequences[id] = sequence
        if (favoriteSequences.size > 64) favoriteSequences.keys.firstOrNull { it != id }?.let { favoriteSequences.remove(it) }
        removal = null
        _canUndoRemoval.value = false
        if (_notice.value?.canUndo == true) { _notice.value = null; _message.value = null }
        viewModelScope.launch {
            val result = repository.setFavorite(id, desired)
            if (initialScope != (repository.session.value as? SessionState.Connected)?.scope || favoriteSequences[id] != sequence) return@launch
            when (result) {
                is OperationResult.Success -> {
                    if (!result.value) {
                        removal = Removal(id, initialScope, sequence)
                        _canUndoRemoval.value = true
                    }
                    postNotice(if (result.value) "Saved to My List" else "Removed from My List", canUndo = !result.value)
                }
                is OperationResult.Failure -> Unit // The account-scoped favorite state keeps the local error.
            }
        }
    }

    fun play(id: String, fromStart: Boolean = false) {
        if (_preparing.value) return
        if (repository.session.value !is SessionState.Connected || !repository.catalog.value.canUseLibrary) {
            postNotice("Connect to stream this title."); return
        }
        val initialScope = (repository.session.value as? SessionState.Connected)?.scope ?: return
        val known = knownTitle(id)
        if (known == null || known.kind == MediaKind.SERIES || !known.isPlayable) {
            postNotice(if (known?.kind == MediaKind.SERIES) "Choose an episode to play." else "This title is not available to play.")
            return
        }
        // Release the previous session before negotiating another stream for the same item.
        releaseCurrentPlayer()
        _activePlaybackTitle.value = null
        activeDownloadId = null; activePlaybackId = id
        val reportsBeforePreparation = playbackReportTail
        val operation = ++playbackGeneration
        _preparing.value = true
        _preparingTitleId.value = id
        preparation = viewModelScope.launch {
            try {
                // In particular, a same-title replay must not race the previous Stop/read-back.
                reportsBeforePreparation?.join()
                ensureActive()
                if (operation != playbackGeneration || currentScope() != initialScope) return@launch
                when (val result = repository.preparePlayback(id, fromStart)) {
                    is OperationResult.Success -> {
                        if (operation != playbackGeneration || initialScope !=
                            (repository.session.value as? SessionState.Connected)?.scope) return@launch
                        if (result.value.sessionScope != initialScope || result.value.title.id != id ||
                            result.value.title.kind == MediaKind.SERIES) {
                            postNotice("This account changed. Reopen the title to play it.")
                            return@launch
                        }
                        val controller = Media3MainPlayerController(applicationContext, viewModelScope,
                            offlineDataSourceFactory = playbackOfflineDataSourceFactory,
                            compatibleSource = { failed ->
                                // This device could not decode the original file: ask once for a converted stream.
                                when (val compatible = repository.prepareCompatiblePlayback(failed.title.id, fromStart)) {
                                    is OperationResult.Success -> compatible.value.takeIf {
                                        operation == playbackGeneration && it.sessionScope == initialScope &&
                                            currentScope() == initialScope
                                    }
                                    is OperationResult.Failure -> null
                                }
                            },
                            onObservation = ::reportPlaybackObservation)
                        applySavedPlaybackPreferences(controller)
                        _player.value = controller
                        _activePlaybackTitle.value = result.value.title
                        controller.setAppActive(appActive)
                        controller.prepare(result.value, autoPlay = appActive)
                        loadEpisodeNavigation(result.value.title)
                    }
                    is OperationResult.Failure -> if (operation == playbackGeneration && currentScope() == initialScope)
                        postNotice(result.message)
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                if (operation == playbackGeneration && currentScope() == initialScope) {
                    releaseCurrentPlayer(); _activePlaybackTitle.value = null
                    postNotice("Could not prepare this video. Reopen the title and try again.")
                }
            } finally { if (operation == playbackGeneration) { _preparing.value = false; _preparingTitleId.value = null } }
        }
    }

    fun cancelPreparation() {
        playbackGeneration++
        preparation?.cancel()
        _preparing.value = false
        _preparingTitleId.value = null
    }
    fun closePlayer() {
        episodeNavigationJob?.cancel()
        _episodeNavigation.value = EpisodeNavigationState()
        cancelPreparation()
        releaseCurrentPlayer()
        _activePlaybackTitle.value = null
        activeDownloadId = null; activePlaybackId = null
    }

    private fun releaseCurrentPlayer() {
        val outgoing = _player.value
        // Revoke ownership before release emits progress and triggers other observers.
        _player.value = null
        outgoing?.release()
    }

    fun pausePlayerIfHidden(expected: Media3MainPlayerController, hostId: String?) {
        // UI collects player/title separately. Ignore a stale effect during episode replacement.
        if (_player.value !== expected) return
        val media = _activePlaybackTitle.value ?: return
        if (hostId != media.id && hostId != media.seriesId) expected.pause()
    }

    /**
     * Capture the predecessor before launching: independent callback launches can otherwise
     * send Stop before Progress and let Home cache an answer before final read-back completes.
     * The repository owns service admission, report payloads and confirmed Resume membership.
     */
    internal fun reportPlaybackObservation(observation: PlaybackObservation) {
        if ((repository.session.value as? SessionState.Connected)?.scope != observation.scope) return
        val epoch = playbackReportEpoch
        val predecessor = playbackReportTail
        lateinit var request: Job
        request = reportingScope.launch(start = CoroutineStart.LAZY) {
            try {
                predecessor?.join()
                ensureActive()
                if (epoch != playbackReportEpoch || connectedScope() != observation.scope) return@launch
                val completed = withTimeoutOrNull(PLAYBACK_REPORT_TIMEOUT_MS) {
                    repository.reportPlayback(observation)
                    true
                } ?: false
                if (!request.isActive || epoch != playbackReportEpoch || connectedScope() != observation.scope) return@launch
                if (!completed) postNotice("Playback progress could not be confirmed. Reconnect and refresh Continue Watching.")
                if (completed && observation.observed) {
                    val local = repository.localProgress(observation.mediaId)
                    updateConfirmedProgress(observation.mediaId, repository.confirmedProgress(observation.mediaId), local)
                }
                if (observation.observed && (observation.stopped || observation.ended)) invalidateHomeResume()
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                if (epoch == playbackReportEpoch && connectedScope() == observation.scope) {
                    postNotice("Playback progress could not be confirmed. Reconnect and refresh Continue Watching.")
                    if (observation.observed && (observation.stopped || observation.ended)) invalidateHomeResume()
                }
            } finally { playbackReportJobs.remove(request) }
        }
        playbackReportTail = request
        playbackReportJobs += request
        request.start()
    }

    private fun invalidateHomeResume() {
        resumeVersion++
        resumeJob?.cancel()
        homeResumeDirty = true
        if (homeFeedActive) loadHomeResume(resumeKind, force = true)
    }
    fun undoRemoval(noticeId: Long? = null) {
        if (noticeId != null && _notice.value?.id != noticeId) return
        val candidate = removal ?: run { dismissMessage(noticeId); return }
        if (candidate.scope == (repository.session.value as? SessionState.Connected)?.scope && favoriteSequences[candidate.id] == candidate.sequence) {
            _notice.value = null; _message.value = null
            setFavorite(candidate.id, true)
        }
        else dismissMessage()
    }
    fun dismissMessage(noticeId: Long? = null) {
        if (noticeId != null && _notice.value?.id != noticeId) return
        _message.value = null; _notice.value = null; removal = null; _canUndoRemoval.value = false
    }
    private fun postNotice(text: String, canUndo: Boolean = false) {
        if (!canUndo) { removal = null; _canUndoRemoval.value = false }
        _message.value = text
        _notice.value = Notice(++noticeSequence, text, canUndo)
    }
    fun refresh() {
        if (refreshDemand?.isActive == true || catalogSelection?.isActive == true) return
        refreshDemand = viewModelScope.launch { repository.refresh() }
    }
    fun reconnect() {
        if (refreshDemand?.isActive == true) return
        refreshDemand = viewModelScope.launch { repository.refresh() }
    }
    fun refreshVisibleIfStale(query: CatalogQuery) {
        if (selectedQuery != query || refreshDemand?.isActive == true) return
        val scope = currentScope()
        refreshDemand = viewModelScope.launch {
            catalogSelection?.join()
            if (selectedQuery == query && currentScope() == scope) repository.refreshIfStale()
        }
    }
    fun showCatalog(query: CatalogQuery) {
        if (selectedQuery == query && catalogSelection?.isActive == true) return
        catalogSelection?.cancel()
        pageDemand?.cancel()
        refreshDemand?.cancel()
        selectedQuery = query
        catalogSelection = viewModelScope.launch { repository.showCatalog(query) }
    }
    fun loadMore() {
        if (pageDemand?.isActive == true || catalogSelection?.isActive == true) return
        pageDemand = viewModelScope.launch { repository.loadMore() }
    }
    private fun currentScope(): SessionScope? = when (val session = repository.session.value) {
        is SessionState.Connected -> session.scope
        is SessionState.Restoring -> session.scope
        else -> null
    }
    private fun connectedScope(): SessionScope? = (repository.session.value as? SessionState.Connected)?.scope
    fun rememberTitle(title: MediaTitle) {
        knownTitles.remove(title.id); knownTitles[title.id] = title
        while (knownTitles.size > 64) knownTitles.remove(knownTitles.keys.first())
    }
    fun knownTitle(id: String): MediaTitle? = _seriesStarts.value.values.firstNotNullOfOrNull { state -> state.episode?.takeIf { it.id == id } }
        ?: _details.value[id]
        ?: repository.catalog.value.titles.firstOrNull { it.id == id }
        ?: _homeResume.value.titles.firstOrNull { it.id == id }
        ?: _homeRecentUploads.value.titles.firstOrNull { it.id == id }
        ?: _platformPreview.value.titles.firstOrNull { it.id == id }
        ?: _homeShelves.value.values.firstNotNullOfOrNull { state -> state.titles.firstOrNull { it.id == id } }
        ?: _episodes.value.values.firstNotNullOfOrNull { list -> list.firstOrNull { it.id == id } }
        ?: knownTitles[id]

    /** The upload-date row is independent of the release-date Home hero and fetches only on visibility. */
    fun loadHomeRecentUploads(force: Boolean = false) {
        val scope = currentScope() ?: return
        if (!homeFeedActive) return
        val verified = repository.session.value is SessionState.Connected
        if (recentUploadsJob?.isActive == true && recentUploadsVerified == verified && !force) return
        if (!force && recentUploadsVerified == verified && _homeRecentUploads.value.status == ContentStatus.READY &&
            recentUploadsLoadedAt?.let { System.currentTimeMillis() - it in 0 until HOME_SHELF_TTL_MS } == true) return
        recentUploadsJob?.cancel(); recentUploadsVerified = verified
        val version = ++recentUploadsVersion
        val retained = _homeRecentUploads.value.titles
        _homeRecentUploads.value = HomeResumeState(ContentStatus.LOADING, retained, isRefreshing = retained.isNotEmpty())
        recentUploadsJob = viewModelScope.launch {
            val result = repository.homeRecentUploads(force)
            if (currentScope() != scope || version != recentUploadsVersion || !homeFeedActive) return@launch
            _homeRecentUploads.value = when (result) {
                is OperationResult.Success -> {
                    recentUploadsLoadedAt = System.currentTimeMillis()
                    HomeResumeState(if (repository.session.value is SessionState.Connected) ContentStatus.READY else ContentStatus.OFFLINE,
                        result.value.take(12), if (verified) null else "Saved titles · reconnect to update")
                }
                is OperationResult.Failure -> HomeResumeState(ContentStatus.ERROR, retained, result.message)
            }
        }
    }

    fun loadHomeResume(kind: MediaKind? = null, force: Boolean = false) {
        val scope = currentScope() ?: return
        val verified = repository.session.value is SessionState.Connected
        val refresh = force || homeResumeDirty
        if (resumeJob?.isActive == true && resumeKind == kind && resumeVerified == verified && !refresh) return
        val retained = if (resumeKind == kind) _homeResume.value.titles else emptyList()
        resumeJob?.cancel(); resumeKind = kind; resumeVerified = verified
        val operation = ++resumeVersion
        val reportsBeforeResume = playbackReportTail
        _homeResume.value = HomeResumeState(ContentStatus.LOADING, retained, isRefreshing = retained.isNotEmpty())
        resumeJob = viewModelScope.launch {
            try {
                reportsBeforeResume?.join()
                ensureActive()
                if (currentScope() != scope || operation != resumeVersion) return@launch
                val result = repository.homeResume(kind, refresh)
                if (currentScope() != scope || operation != resumeVersion) return@launch
                _homeResume.value = when (result) {
                    is OperationResult.Success -> {
                        homeResumeDirty = false
                        HomeResumeState(
                            if (repository.session.value is SessionState.Connected) ContentStatus.READY else ContentStatus.OFFLINE,
                            result.value, if (repository.session.value is SessionState.Connected) null else "Saved progress · reconnect to update")
                    }
                    is OperationResult.Failure -> HomeResumeState(ContentStatus.ERROR, retained, result.message)
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                if (currentScope() == scope && operation == resumeVersion)
                    _homeResume.value = HomeResumeState(ContentStatus.ERROR, retained, "Continue Watching could not refresh. Try again.")
            }
        }
    }
    private val _siteToday = MutableStateFlow(SiteTodayState())
    val siteToday = _siteToday.asStateFlow()
    private var siteTodayJob: Job? = null
    /** Public site feed (New today / 4K); the repository never polls more than once per 15 minutes. */
    fun loadSiteToday(force: Boolean = false) {
        val scope = currentScope() ?: return
        if (siteTodayJob?.isActive == true) return
        if (!force && _siteToday.value.status == ContentStatus.READY) return
        if (_siteToday.value.entries.isEmpty()) _siteToday.value = SiteTodayState(ContentStatus.LOADING)
        siteTodayJob = viewModelScope.launch {
            val result = runCatching { repository.siteToday(force) }.getOrNull()
            if (currentScope() != scope) return@launch
            _siteToday.value = when (result) {
                is OperationResult.Success -> SiteTodayState(ContentStatus.READY, result.value)
                else -> SiteTodayState(ContentStatus.ERROR, _siteToday.value.entries, "The server took too long. Other rows are fine.")
            }
        }
    }

    /** Website platform row; hidden on empty or error (never blocks Home). */
    fun loadStreamingPlatforms(force: Boolean = false) {
        val scope = currentScope() ?: return
        if (streamingPlatformsJob?.isActive == true) return
        if (!force && _streamingPlatforms.value.status == ContentStatus.READY && _streamingPlatforms.value.platforms.isNotEmpty()) return
        streamingPlatformsJob = viewModelScope.launch {
            val result = runCatching { repository.streamingPlatforms(force) }.getOrNull()
            if (currentScope() != scope) return@launch
            _streamingPlatforms.value = when (result) {
                is OperationResult.Success -> StreamingPlatformsState(ContentStatus.READY, result.value)
                else -> StreamingPlatformsState(ContentStatus.ERROR, _streamingPlatforms.value.platforms)
            }
        }
    }

    private val _platformFilters = MutableStateFlow<Map<Long, PlatformFilter>>(emptyMap())
    /** Filter/sort choice per platform, kept for this app session. */
    val platformFilters = _platformFilters.asStateFlow()
    fun setPlatformFilter(platformId: Long, filter: PlatformFilter) { _platformFilters.value = _platformFilters.value + (platformId to filter) }

    /** Loads movies and series pages together (bounded) so All/Movies/Series and filters work client-side. */
    fun loadPlatformTitles(platformId: Long, more: Boolean = false, force: Boolean = false) {
        val scope = currentScope() ?: return
        val current = _platformTitles.value
        val same = current.platformId == platformId
        if (platformTitlesJob?.isActive == true && same && !force) return
        if (!more && !force && same && current.status == ContentStatus.READY) return
        if (more && (!same || (current.moviesNext == null && current.seriesNext == null))) return
        platformTitlesJob?.cancel()
        val base = if (more && same) current else StreamingPlatformTitlesState(platformId)
        _platformTitles.value = if (more) base.copy(loadingMore = true, message = null) else base
        platformTitlesJob = viewModelScope.launch {
            var state = base
            var failure: String? = null
            var rounds = 0
            val before = state.movies.size + state.series.size
            // Matches can be sparse; keep paging (max 3 rounds) until something new arrives.
            while (rounds < 3 && (state.moviesNext != null || state.seriesNext != null) && state.movies.size + state.series.size - before < 12) {
                for (kind in listOf(MediaKind.MOVIE, MediaKind.SERIES)) {
                    val page = (if (kind == MediaKind.MOVIE) state.moviesNext else state.seriesNext) ?: continue
                    when (val r = repository.streamingPlatformTitles(platformId, kind, page)) {
                        is OperationResult.Success -> state = if (kind == MediaKind.MOVIE)
                            state.copy(movies = (state.movies + r.value.titles).distinctBy { it.id }, moviesNext = r.value.nextPage)
                            else state.copy(series = (state.series + r.value.titles).distinctBy { it.id }, seriesNext = r.value.nextPage)
                        is OperationResult.Failure -> failure = r.message
                    }
                }
                if (failure != null) break
                rounds++
            }
            if (currentScope() != scope) return@launch
            val empty = state.movies.isEmpty() && state.series.isEmpty()
            _platformTitles.value = state.copy(status = if (failure != null && empty) ContentStatus.ERROR else ContentStatus.READY,
                loadingMore = false, message = failure)
        }
    }

    fun loadPlatforms(force: Boolean = false) {
        val scope = currentScope() ?: return
        if (platformJob?.isActive == true && !force) return
        platformJob?.cancel()
        val operation = ++platformVersion
        lateinit var request: Job
        request = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
            _platforms.value = _platforms.value.copy(status = ContentStatus.LOADING, message = null)
            val result = repository.platformCollections(force)
            if (!request.isActive || currentScope() != scope || operation != platformVersion) return@launch
            _platforms.value = when (result) {
                is OperationResult.Success -> {
                    if (_platformPreview.value.sourceId?.let { id -> result.value.none { it.id == id } } == true) {
                        platformPreviewJob?.cancel(); platformPreviewVersion++; platformPreviewLoadedAt = null
                        _platformPreview.value = PlatformPreviewState()
                    }
                    PlatformCollectionsState(ContentStatus.READY, result.value)
                }
                is OperationResult.Failure -> _platforms.value.copy(status = ContentStatus.ERROR, message = result.message)
            }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                if (request.isActive && currentScope() == scope && operation == platformVersion)
                    _platforms.value = _platforms.value.copy(status = ContentStatus.ERROR,
                        message = "Platforms could not load. Try again.")
            } finally { if (platformJob === request) platformJob = null }
        }
        platformJob = request; request.start()
    }

    fun loadPlatformPreview(sourceId: String, force: Boolean = false) {
        val scope = currentScope() ?: return
        // A display label or arbitrary route ID never grants a collection request.
        if (sourceId.isBlank() || _platforms.value.collections.none { it.id == sourceId }) return
        val previous = _platformPreview.value
        if (!force && previous.sourceId == sourceId && platformPreviewJob?.isActive == true) return
        if (!force && previous.sourceId == sourceId && previous.status == ContentStatus.READY &&
            platformPreviewLoadedAt?.let { System.currentTimeMillis() - it in 0 until HOME_SHELF_TTL_MS } == true) return
        platformPreviewJob?.cancel()
        val operation = ++platformPreviewVersion
        val retained = previous.titles.takeIf { previous.sourceId == sourceId }.orEmpty()
        _platformPreview.value = PlatformPreviewState(sourceId, ContentStatus.LOADING, retained)
        lateinit var request: Job
        request = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                val result = repository.platformTitles(sourceId, force)
                if (!request.isActive || operation != platformPreviewVersion || currentScope() != scope) return@launch
                _platformPreview.value = when (result) {
                    is OperationResult.Success -> {
                        platformPreviewLoadedAt = System.currentTimeMillis()
                        PlatformPreviewState(sourceId, ContentStatus.READY, result.value.take(12))
                    }
                    is OperationResult.Failure -> PlatformPreviewState(sourceId, ContentStatus.ERROR, retained, result.message)
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                if (request.isActive && operation == platformPreviewVersion && currentScope() == scope)
                    _platformPreview.value = PlatformPreviewState(sourceId, ContentStatus.ERROR, retained,
                        "This platform could not load. Try again.")
            } finally { if (platformPreviewJob === request) platformPreviewJob = null }
        }
        platformPreviewJob = request; request.start()
    }

    fun loadProfile(force: Boolean = false) {
        val scope = (repository.session.value as? SessionState.Connected)?.scope ?: return
        if (profileJob?.isActive == true && !force) return
        if (!force && _profile.value.status == ContentStatus.READY &&
            profileLoadedAt?.let { System.currentTimeMillis() - it in 0 until PROFILE_TTL_MS } == true) return
        profileJob?.cancel()
        val operation = ++profileVersion
        val retained = _profile.value.profile
        _profile.value = ServerProfileState(ContentStatus.LOADING, retained, isRefreshing = retained != null)
        lateinit var request: Job
        request = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                val result = repository.serverProfile(force)
                if (!request.isActive || operation != profileVersion || connectedScope() != scope) return@launch
                _profile.value = when (result) {
                    is OperationResult.Success -> if (result.value.accountId == scope.accountId) {
                        profileLoadedAt = System.currentTimeMillis()
                        ServerProfileState(ContentStatus.READY, result.value)
                    } else ServerProfileState(ContentStatus.ERROR, message = "Profile information belongs to another account. Refresh to try again.")
                    is OperationResult.Failure -> ServerProfileState(ContentStatus.ERROR, retained, result.message)
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                if (request.isActive && operation == profileVersion && connectedScope() == scope)
                    _profile.value = ServerProfileState(ContentStatus.ERROR, retained, "Profile information could not load. Try again.")
            } finally { if (profileJob === request) profileJob = null }
        }
        profileJob = request; request.start()
    }
    fun setHomeFeedActive(active: Boolean) {
        if (homeFeedActive == active) return
        homeFeedActive = active
        if (active && homeResumeDirty) loadHomeResume(resumeKind, force = true)
        if (!active) {
            cancelHomeShelfRequests()
            recentUploadsJob?.cancel(); recentUploadsVersion++
            _homeRecentUploads.value = _homeRecentUploads.value.let { state -> state.copy(
                status = if (state.titles.isNotEmpty()) ContentStatus.READY else ContentStatus.LOADING, isRefreshing = false) }
        }
    }
    private fun cancelHomeShelfRequests() {
        shelfJobs.toList().forEach { (kind, job) ->
            shelfVersions[kind] = (shelfVersions[kind] ?: 0L) + 1
            job.cancel()
        }
        shelfJobs.clear()
        _homeShelves.value = _homeShelves.value.mapValues { (_, state) ->
            if (state.isLoadingMore || state.isRefreshing || state.status == ContentStatus.LOADING)
                state.copy(status = if (state.titles.isNotEmpty() || state.sources.isNotEmpty()) ContentStatus.READY else ContentStatus.LOADING,
                    isLoadingMore = false, isRefreshing = false)
            else state
        }
    }
    fun loadHomeShelf(kind: HomeShelfKind, force: Boolean = false, more: Boolean = false,
        source: PlatformCollection? = null) {
        val scope = (repository.session.value as? SessionState.Connected)?.scope ?: return
        if (!homeFeedActive) return
        val previous = _homeShelves.value[kind] ?: HomeShelfState()
        if (more && previous.previewLimitReached) return
        val changedSource = source != null && source.id != previous.selectedSource?.id
        if (source != null && previous.sources.none { it.id == source.id && it.name == source.name }) return
        // A visibility change after a failed row is not a deliberate retry.
        if (!force && !changedSource && previous.status in setOf(ContentStatus.ERROR, ContentStatus.OFFLINE)) return
        if (shelfJobs[kind]?.isActive == true && !changedSource && !force) return
        if (!force && !more && !changedSource && previous.status == ContentStatus.READY &&
            shelfLoadedAt[kind]?.let { System.currentTimeMillis() - it in 0 until HOME_SHELF_TTL_MS } == true) return
        if (more && previous.status == ContentStatus.ERROR && !force) return
        val append = !changedSource && (more || force && kind in failedShelfAppends)
        val start = if (append) shelfCursors[kind] ?: return else 0
        if (changedSource) { shelfCursors.remove(kind); failedShelfAppends.remove(kind); shelfLoadedAt.remove(kind) }
        val retained = if (changedSource) previous.copy(titles = emptyList(), hasMore = false,
            selectedSource = source) else previous
        shelfJobs[kind]?.cancel()
        val operation = (shelfVersions[kind] ?: 0L) + 1
        shelfVersions[kind] = operation
        _homeShelves.value = _homeShelves.value + (kind to retained.copy(
            status = if (append && retained.titles.isNotEmpty()) ContentStatus.READY else ContentStatus.LOADING,
            message = null, isLoadingMore = append, isRefreshing = !append && retained.titles.isNotEmpty()))
        lateinit var request: Job
        request = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                val result = repository.homeShelf(kind, source?.id ?: retained.selectedSource?.id, start, force)
                if (!request.isActive || shelfJobs[kind] !== request || shelfVersions[kind] != operation ||
                    !homeFeedActive || currentScope() != scope) return@launch
                val state = _homeShelves.value[kind] ?: return@launch
                when (result) {
                    is OperationResult.Success -> {
                        val page = result.value
                        val invalid = page.items.size > HOME_SHELF_PAGE_SIZE ||
                            page.items.map { it.id }.distinct().size != page.items.size ||
                            page.nextStart?.let { it <= start } == true ||
                            append && page.items.any { title -> state.titles.any { it.id == title.id } }
                        if (invalid) {
                            shelfCursors.remove(kind)
                            failedShelfAppends.remove(kind)
                            shelfLoadedAt.remove(kind)
                            _homeShelves.value = _homeShelves.value + (kind to state.copy(
                                status = ContentStatus.ERROR, message = "This section changed. Retry to update it.",
                                hasMore = false, isLoadingMore = false, isRefreshing = false))
                            return@launch
                        }
                        shelfCursors[kind] = page.nextStart
                        failedShelfAppends.remove(kind)
                        shelfLoadedAt[kind] = System.currentTimeMillis()
                        val combined = (if (append) state.titles else emptyList()) + page.items
                        val previewLimitReached = combined.size > MAX_HOME_SHELF_CARDS ||
                            combined.size >= MAX_HOME_SHELF_CARDS && page.nextStart != null
                        _homeShelves.value = _homeShelves.value + (kind to HomeShelfState(
                            status = ContentStatus.READY,
                            titles = combined.take(MAX_HOME_SHELF_CARDS),
                            sources = page.sources, selectedSource = page.selectedSource,
                            hasMore = page.nextStart != null && !previewLimitReached,
                            previewLimitReached = previewLimitReached))
                    }
                    is OperationResult.Failure -> {
                        val resetSource = result.recovery == OperationRecovery.RESET_SOURCE
                        val restart = resetSource || result.recovery == OperationRecovery.RESTART_PAGING
                        if (restart) { shelfCursors.remove(kind); failedShelfAppends.remove(kind); shelfLoadedAt.remove(kind) }
                        else if (append) failedShelfAppends.add(kind)
                        _homeShelves.value = _homeShelves.value + (kind to state.copy(
                            status = ContentStatus.ERROR, message = result.message,
                            sources = if (resetSource) emptyList() else state.sources,
                            selectedSource = if (resetSource) null else state.selectedSource,
                            hasMore = if (restart) false else state.hasMore,
                            isLoadingMore = false, isRefreshing = false))
                    }
                }
            } finally { if (shelfJobs[kind] === request) shelfJobs.remove(kind) }
        }
        shelfJobs[kind] = request
        request.start()
    }
    fun loadSeriesStart(seriesId: String, force: Boolean = false) {
        val scope = (repository.session.value as? SessionState.Connected)?.scope ?: return
        if (seriesStartJobs[seriesId]?.isActive == true && !force) return
        val previous = _seriesStarts.value[seriesId] ?: SeriesStartState()
        if (!force && previous.status == ContentStatus.READY &&
            seriesStartLoadedAt[seriesId]?.let { System.currentTimeMillis() - it in 0 until SERIES_START_TTL_MS } == true) return
        seriesStartJobs[seriesId]?.cancel()
        val operation = (seriesStartVersions[seriesId] ?: 0L) + 1
        seriesStartVersions[seriesId] = operation
        _seriesStarts.value = _seriesStarts.value + (seriesId to previous.copy(status = ContentStatus.LOADING, message = null))
        lateinit var request: Job
        request = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                val result = repository.seriesStart(seriesId, force)
                if (!request.isActive || seriesStartJobs[seriesId] !== request ||
                    seriesStartVersions[seriesId] != operation || currentScope() != scope) return@launch
                when (result) {
                    is OperationResult.Success -> {
                        val episode = result.value
                        if (episode != null && (episode.kind != MediaKind.EPISODE || episode.seriesId != seriesId)) {
                            _seriesStarts.value = _seriesStarts.value + (seriesId to previous.copy(
                                status = ContentStatus.ERROR, message = "Couldn’t identify this series’ episode. Retry."))
                            return@launch
                        }
                        _seriesStarts.value = _seriesStarts.value + (seriesId to SeriesStartState(ContentStatus.READY, episode))
                        seriesStartLoadedAt[seriesId] = System.currentTimeMillis()
                        val section = _episodeSections.value[seriesId]
                        if (episode != null && seriesId !in manualSeriesSeasons) {
                            val season = section?.seasons?.firstOrNull { it.number == episode.seasonNumber }
                            if (season != null && section.selectedSeason?.id != season.id) loadEpisodes(seriesId, season)
                        }
                    }
                    is OperationResult.Failure -> _seriesStarts.value = _seriesStarts.value + (seriesId to previous.copy(
                        status = ContentStatus.ERROR, message = result.message))
                }
            } finally { if (seriesStartJobs[seriesId] === request) seriesStartJobs.remove(seriesId) }
        }
        seriesStartJobs[seriesId] = request
        while (_seriesStarts.value.size > MAX_DETAIL_ENTRIES) {
            val evicted = _seriesStarts.value.keys.first { it != seriesId }
            seriesStartJobs.remove(evicted)?.cancel()
            seriesStartVersions.remove(evicted)
            seriesStartLoadedAt.remove(evicted); manualSeriesSeasons.remove(evicted)
            _seriesStarts.value = _seriesStarts.value - evicted
        }
        request.start()
    }
    fun selectSeriesEpisode(seriesId: String, episode: MediaTitle): Boolean {
        if (repository.session.value !is SessionState.Connected || !repository.catalog.value.canUseLibrary ||
            episode.kind != MediaKind.EPISODE || episode.seriesId != seriesId || !episode.isPlayable) return false
        val known = _seriesStarts.value[seriesId]?.episode?.takeIf { it.id == episode.id }
            ?: _episodeSections.value[seriesId]?.titles?.firstOrNull { it.id == episode.id }
            ?: return false
        if (known.kind != MediaKind.EPISODE || known.seriesId != seriesId || !known.isPlayable) return false
        seriesStartJobs.remove(seriesId)?.cancel()
        seriesStartVersions[seriesId] = (seriesStartVersions[seriesId] ?: 0L) + 1
        seriesStartLoadedAt[seriesId] = System.currentTimeMillis()
        _seriesStarts.value = _seriesStarts.value + (seriesId to SeriesStartState(ContentStatus.READY, known))
        rememberTitle(known)
        return true
    }
    private fun updateConfirmedProgress(id: String, positionMs: Long?, local: LocalPlaybackProgress? = null) {
        if (positionMs != null && positionMs < 0) return
        fun updated(title: MediaTitle) = if (title.id == id) title.copy(
            confirmedResumeMs = positionMs ?: title.confirmedResumeMs,
            watched = repository.confirmedWatched(id) ?: title.watched, localProgress = local) else title
        knownTitles[id]?.let { knownTitles[id] = updated(it) }
        _details.value = _details.value.mapValues { (_, title) -> updated(title) }
        _homeResume.value = _homeResume.value.copy(titles = _homeResume.value.titles.map(::updated))
        _homeRecentUploads.value = _homeRecentUploads.value.copy(titles = _homeRecentUploads.value.titles.map(::updated))
        _platformPreview.value = _platformPreview.value.copy(titles = _platformPreview.value.titles.map(::updated))
        _homeShelves.value = _homeShelves.value.mapValues { (_, state) -> state.copy(titles = state.titles.map(::updated)) }
        _episodes.value = _episodes.value.mapValues { (_, titles) -> titles.map(::updated) }
        _episodeSections.value = _episodeSections.value.mapValues { (_, state) -> state.copy(titles = state.titles.map(::updated)) }
        _seriesStarts.value = _seriesStarts.value.mapValues { (_, state) -> state.copy(episode = state.episode?.let(::updated)) }
    }
    fun loadGenres(kind: MediaKind? = null, search: String = "") {
        val scope = currentScope() ?: return
        genreJob?.cancel()
        val operation = ++genreVersion
        _genres.value = _genres.value.copy(status = ContentStatus.LOADING, message = null)
        genreJob = viewModelScope.launch {
            val result = repository.genres(kind, search.trim())
            if (currentScope() != scope || genreVersion != operation) return@launch
            _genres.value = when (result) {
                is OperationResult.Success -> GenreOptionsState(ContentStatus.READY, result.value)
                is OperationResult.Failure -> _genres.value.copy(status = ContentStatus.ERROR, message = result.message)
            }
        }
    }
    fun loadSeasons(seriesId: String, more: Boolean = false) {
        val scope = (repository.session.value as? SessionState.Connected)?.scope ?: return
        if (seasonJobs[seriesId]?.isActive == true) return
        val previous = _episodeSections.value[seriesId] ?: EpisodeSectionState()
        val start = if (more) seasonCursors[seriesId] ?: return else 0
        _episodeSections.value = _episodeSections.value + (seriesId to previous.copy(
            seasonStatus = if (more) previous.seasonStatus else ContentStatus.LOADING,
            seasonMessage = null, isLoadingMoreSeasons = more))
        lateinit var request: Job
        request = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                val result = repository.seasonPage(seriesId, start)
                if (!request.isActive || seasonJobs[seriesId] !== request || currentScope() != scope) return@launch
                val state = _episodeSections.value[seriesId] ?: return@launch
                when (result) {
                    is OperationResult.Success -> {
                        val repeated = more && result.value.items.isNotEmpty() &&
                            result.value.items.all { item -> state.seasons.any { it.id == item.id } }
                        if (repeated || result.value.nextStart?.let { it <= start } == true) {
                            seasonCursors[seriesId] = null
                            failedSeasonAppends.remove(seriesId)
                            _episodeSections.value = _episodeSections.value + (seriesId to state.copy(
                                seasonStatus = ContentStatus.ERROR, seasonMessage = "Seasons changed. Retry to update them.",
                                hasMoreSeasons = false, isLoadingMoreSeasons = false))
                            return@launch
                        }
                        val options = ((if (more) state.seasons else emptyList()) + result.value.items).distinctBy { it.id }
                        seasonCursors[seriesId] = result.value.nextStart
                        failedSeasonAppends.remove(seriesId)
                        val resume = _seriesStarts.value[seriesId]?.episode
                            ?: _homeResume.value.titles.firstOrNull { it.seriesId == seriesId && it.confirmedResumeMs > 0 }
                        val selected = state.selectedSeason?.takeIf { old -> options.any { it.id == old.id } }
                            ?: options.firstOrNull { resume != null && it.number == resume.seasonNumber }
                            ?: options.firstOrNull { (it.number ?: 0) > 0 } ?: options.firstOrNull()
                        _episodeSections.value = _episodeSections.value + (seriesId to state.copy(
                            seasons = options, selectedSeason = selected, seasonStatus = ContentStatus.READY,
                            seasonMessage = null, hasMoreSeasons = result.value.nextStart != null, isLoadingMoreSeasons = false))
                        if (!more || state.selectedSeason?.id != selected?.id) loadEpisodes(seriesId, selected)
                    }
                    is OperationResult.Failure -> {
                        if (more) failedSeasonAppends.add(seriesId)
                        _episodeSections.value = _episodeSections.value + (seriesId to state.copy(
                            seasonStatus = ContentStatus.ERROR, seasonMessage = result.message, isLoadingMoreSeasons = false,
                            status = if (state.titles.isEmpty()) ContentStatus.ERROR else state.status,
                            message = if (state.titles.isEmpty()) result.message else state.message))
                    }
                }
            } finally { if (seasonJobs[seriesId] === request) seasonJobs.remove(seriesId) }
        }
        seasonJobs[seriesId] = request; request.start()
    }
    fun retrySeasons(seriesId: String) {
        loadSeasons(seriesId, more = seriesId in failedSeasonAppends && seasonCursors[seriesId] != null)
    }
    fun selectSeason(seriesId: String, season: SeasonOption) {
        manualSeriesSeasons.add(seriesId)
        if (_episodeSections.value[seriesId]?.selectedSeason?.id == season.id) return
        loadEpisodes(seriesId, season)
    }
    fun retryEpisodes(seriesId: String) {
        val state = _episodeSections.value[seriesId]
        if (state == null || state.seasonStatus == ContentStatus.ERROR && state.seasons.isEmpty()) loadSeasons(seriesId)
        else loadEpisodes(seriesId, state.selectedSeason,
            more = state.titles.isNotEmpty() && state.hasMore && episodeCursors[seriesId] != null)
    }
    fun loadMoreEpisodes(seriesId: String) {
        val state = _episodeSections.value[seriesId] ?: return
        if (state.hasMore) loadEpisodes(seriesId, state.selectedSeason, more = true)
    }
    private fun loadEpisodes(seriesId: String, season: SeasonOption?, more: Boolean = false) {
        val scope = (repository.session.value as? SessionState.Connected)?.scope ?: return
        val previous = _episodeSections.value[seriesId] ?: EpisodeSectionState()
        val sameSeason = previous.selectedSeason?.id == season?.id
        if (episodeJobs[seriesId]?.isActive == true && sameSeason) return
        episodeJobs.remove(seriesId)?.cancel()
        val start = if (more && sameSeason) episodeCursors[seriesId] ?: return else 0
        val retained = if (sameSeason) previous.titles else emptyList()
        val operation = (episodeVersions[seriesId] ?: 0) + 1
        episodeVersions[seriesId] = operation
        _episodeSections.value = _episodeSections.value + (seriesId to previous.copy(
            selectedSeason = season, status = if (more) ContentStatus.READY else ContentStatus.LOADING,
            titles = retained, message = null, hasMore = if (more) previous.hasMore else false, isLoadingMore = more))
        if (!sameSeason) _episodes.value = _episodes.value - seriesId
        lateinit var request: Job
        request = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                val result = repository.episodePage(seriesId, season, start)
                if (!request.isActive || episodeJobs[seriesId] !== request ||
                    currentScope() != scope || episodeVersions[seriesId] != operation) return@launch
                val state = _episodeSections.value[seriesId] ?: return@launch
                when (result) {
                    is OperationResult.Success -> {
                        val repeated = more && result.value.items.isNotEmpty() &&
                            result.value.items.all { item -> state.titles.any { it.id == item.id } }
                        if (repeated || result.value.nextStart?.let { it <= start } == true) {
                            episodeCursors[seriesId] = null
                            _episodeSections.value = _episodeSections.value + (seriesId to state.copy(
                                status = ContentStatus.ERROR, message = "Episodes changed. Retry to update this season.",
                                hasMore = false, isLoadingMore = false))
                            return@launch
                        }
                        val titles = ((if (more) state.titles else emptyList()) + result.value.items).distinctBy { it.id }
                        episodeCursors[seriesId] = result.value.nextStart
                        _episodes.value = _episodes.value + (seriesId to titles)
                        _episodeSections.value = _episodeSections.value + (seriesId to state.copy(
                            status = ContentStatus.READY, titles = titles, message = null,
                            hasMore = result.value.nextStart != null, isLoadingMore = false))
                    }
                    is OperationResult.Failure -> _episodeSections.value = _episodeSections.value + (seriesId to state.copy(
                        status = ContentStatus.ERROR, message = result.message, isLoadingMore = false))
                }
            } finally { if (episodeJobs[seriesId] === request) episodeJobs.remove(seriesId) }
        }
        episodeJobs[seriesId] = request; request.start()
    }
    fun initializeDownloads() {
        val engine = offlineDownloads ?: return
        if (downloadInitialization?.isActive == true) return
        downloadInitialization = viewModelScope.launch {
            try { engine.initialize() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { postNotice("Downloads could not open. Retry from Downloads; if it continues, reopen the app.") }
        }
    }
    fun setDownloadsVisible(visible: Boolean) {
        downloadsVisible = visible
        offlineDownloads?.setVisible(visible && appActive)
    }
    fun downloadSettings(settings: DownloadSettings) { offlineDownloads?.updateSettings(settings) }
    fun pauseDownload(id: String) { offlineDownloads?.pause(id) }
    fun resumeDownload(id: String) { offlineDownloads?.resume(id) }
    fun retryDownload(id: String) { offlineDownloads?.retry(id) }
    fun removeDownload(id: String) { offlineDownloads?.remove(id) }
    private val seriesBackfillTried = mutableSetOf<String>()
    /** Legacy rows lack a series name; look it up once per series when connected. Failures fall back to "Unknown series". */
    fun backfillDownloadSeriesNames() {
        val engine = offlineDownloads ?: return
        if (repository.session.value !is SessionState.Connected) return
        val missing = engine.library.value.items.filter { it.title.kind == MediaKind.EPISODE && it.title.seriesTitle == null }
            .groupBy { it.title.seriesId ?: "episode:${it.title.id}" }.filterKeys { seriesBackfillTried.add(it) }
        if (missing.isEmpty()) return
        viewModelScope.launch {
            missing.forEach { (key, rows) ->
                val name = runCatching {
                    val lookup = if (key.startsWith("episode:")) repository.details(rows.first().title.id) else repository.details(key)
                    (lookup as? OperationResult.Success)?.value?.let { if (it.kind == MediaKind.SERIES) it.title else it.seriesTitle }
                }.getOrNull()
                if (name.isNullOrBlank()) seriesBackfillTried.remove(key) else rows.forEach { engine.updateSeriesTitle(it.id, name) }
            }
        }
    }

    fun requestDownload(title: MediaTitle) {
        val engine = offlineDownloads ?: run { postNotice("Downloads are not available in this preview."); return }
        val scope = (repository.session.value as? SessionState.Connected)?.scope
        if (!canRequestDownload(title, scope, repository.catalog.value.canUseLibrary)) {
            postNotice(if (title.kind == MediaKind.SERIES) "Choose an episode to download." else "Connect to download this title."); return
        }
        if (engine.library.value.items.any { it.title.id == title.id && scope != null &&
                it.ownerKey == downloadOwnerKey(scope) }) { postNotice("Open Downloads to manage this title."); return }
        if (enqueueJobs[title.id]?.isActive == true || title.id in _downloadPreparing.value) return
        _downloadFailure.value = null
        _downloadPreparing.value += title.id
        lateinit var request: Job
        request = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                val result = repository.prepareDownload(title.id)
                if (!request.isActive || enqueueJobs[title.id] !== request || currentScope() != scope) return@launch
                when (result) {
                    is OperationResult.Success -> {
                        val source = result.value
                        if (scope == null || !isAdmittedDownloadSource(title.id, scope, source) ||
                            !repository.catalog.value.canUseLibrary) {
                            reportDownloadFailure(title, "This account or title changed. Reopen the title to download it.")
                            return@launch
                        }
                        // The user's saved download settings apply directly; admission is not a second confirmation.
                        val queued = engine.enqueue(source)
                        if (!request.isActive || enqueueJobs[title.id] !== request || currentScope() != scope) return@launch
                        when (queued) {
                            is OperationResult.Success -> postNotice("Added to Downloads")
                            is OperationResult.Failure -> reportDownloadFailure(title, queued.message)
                        }
                    }
                    is OperationResult.Failure -> reportDownloadFailure(title, result.message)
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { if (request.isActive && currentScope() == scope)
                reportDownloadFailure(title, "Could not start this download. Retry from Downloads or reopen this title.") }
            finally { if (enqueueJobs[title.id] === request) {
                enqueueJobs.remove(title.id); _downloadPreparing.value -= title.id
            } }
        }
        enqueueJobs[title.id] = request; request.start()
    }

    /** A deliberate season action queues bounded pages, with one transfer at a time in Media3. */
    fun downloadSeason(seriesId: String, season: SeasonOption) {
        val engine = offlineDownloads ?: return
        val scope = (repository.session.value as? SessionState.Connected)?.scope ?: return
        val section = _episodeSections.value[seriesId] ?: return
        if (!repository.catalog.value.canUseLibrary || section.selectedSeason?.id != season.id ||
            section.seasons.none { it.id == season.id }) return
        val key = "$seriesId:${season.id}"
        if (seasonDownloadJobs[key]?.isActive == true) return
        val progress = seasonDownloadProgress[key]?.takeIf { it.scope == scope && it.season == season }
            ?: SeasonDownloadProgress(scope, season).also { seasonDownloadProgress[key] = it }
        if (progress.complete) { postNotice("This season has already been added to Downloads."); return }
        while (seasonDownloadProgress.size > 8) seasonDownloadProgress.keys.firstOrNull {
            it != key && seasonDownloadJobs[it]?.isActive != true
        }?.let(seasonDownloadProgress::remove) ?: break
        _downloadingSeason.value += key
        lateinit var request: Job
        request = viewModelScope.launch(start = CoroutineStart.LAZY) {
            var newlyQueued = 0
            try {
                while (request.isActive && currentScope() == scope && !progress.complete) {
                    if (progress.pending.isEmpty()) {
                        if (progress.seen.size >= 100) {
                            progress.complete = true
                            postNotice("This season action covers the first 100 episodes. Download any remaining episodes individually."); break
                        }
                        val result = repository.episodePage(seriesId, season, progress.nextStart)
                        if (!request.isActive || currentScope() != scope) return@launch
                        val page = when (result) {
                            is OperationResult.Success -> result.value
                            is OperationResult.Failure -> { postNotice(result.message); return@launch }
                        }
                        if (!request.isActive || currentScope() != scope) return@launch
                        when (val valid = validateSeasonDownloadPage(seriesId, season, progress.nextStart, progress.seen, page)) {
                            is OperationResult.Failure -> { seasonDownloadProgress.remove(key); postNotice(valid.message); return@launch }
                            is OperationResult.Success -> {
                                progress.seen += valid.value.map { it.id }
                                progress.pending = valid.value
                                progress.pendingNext = page.nextStart
                            }
                        }
                        if (progress.pending.isEmpty()) { progress.complete = true; break }
                    }
                    while (progress.pending.isNotEmpty()) {
                        ensureActive()
                        if (currentScope() != scope) return@launch
                        val title = progress.pending.first()
                        if (engine.library.value.items.none { it.title.id == title.id }) {
                            // A direct title action may already be admitting this episode.
                            enqueueJobs[title.id]?.join()
                            ensureActive()
                            if (currentScope() != scope) return@launch
                            if (engine.library.value.items.any { it.title.id == title.id }) {
                                progress.pending = progress.pending.drop(1)
                                continue
                            }
                            _downloadPreparing.value += title.id
                            try {
                                val admitted = repository.prepareDownload(title.id)
                                if (!request.isActive || currentScope() != scope) return@launch
                                val source = when (admitted) {
                                    is OperationResult.Success -> admitted.value
                                    is OperationResult.Failure -> { postNotice(admitted.message); return@launch }
                                }
                                if (!isAdmittedDownloadSource(title.id, scope, source)) return@launch
                                val queued = engine.enqueue(source)
                                if (!request.isActive || currentScope() != scope) return@launch
                                when (queued) {
                                    is OperationResult.Success -> newlyQueued++
                                    is OperationResult.Failure -> { postNotice(queued.message); return@launch }
                                }
                            } finally {
                                if (currentScope() == scope && enqueueJobs[title.id]?.isActive != true)
                                    _downloadPreparing.value -= title.id
                            }
                        }
                        progress.pending = progress.pending.drop(1)
                    }
                    val next = progress.pendingNext
                    if (next == null) progress.complete = true else progress.nextStart = next
                }
                if (request.isActive && currentScope() == scope && progress.complete &&
                    (progress.seen.size < 100 || progress.pendingNext == null)) postNotice(when {
                    progress.seen.isEmpty() -> "This season has no episodes to download."
                    newlyQueued == 1 -> "Added 1 episode to Downloads"
                    newlyQueued > 1 -> "Added $newlyQueued episodes to Downloads"
                    else -> "These episodes are already in Downloads."
                })
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { if (currentScope() == scope) postNotice("Season download paused. Tap Download season to continue.") }
            finally { if (seasonDownloadJobs[key] === request) {
                seasonDownloadJobs.remove(key); _downloadingSeason.value -= key
                // Completed membership is not durable: the user can remove an episode later.
                // A new explicit action rechecks bounded pages and skips only actual library items.
                // Failed work retains its pending episode and page cursor for an exact retry.
                if (progress.complete && seasonDownloadProgress[key] === progress) seasonDownloadProgress.remove(key)
            } }
        }
        seasonDownloadJobs[key] = request; request.start()
    }
    private fun cancelDownloadRequests() {
        _downloadFailure.value = null
        enqueueJobs.values.toList().forEach { it.cancel() }; enqueueJobs.clear()
        seasonDownloadJobs.values.toList().forEach { it.cancel() }; seasonDownloadJobs.clear()
        seasonDownloadProgress.clear(); _downloadingSeason.value = emptySet(); _downloadPreparing.value = emptySet()
    }

    fun playDownload(id: String, fromStart: Boolean = false) {
        val engine = offlineDownloads ?: return
        val scope = currentScope() ?: run { postNotice("Open the account that downloaded this title."); return }
        if (_preparing.value) return
        val item = engine.library.value.items.firstOrNull { it.id == id && it.ready && it.ownerKey == downloadOwnerKey(scope) }
            ?: run { postNotice("Finish downloading this title before watching offline."); return }
        releaseCurrentPlayer()
        _activePlaybackTitle.value = null
        activeDownloadId = id; activePlaybackId = item.title.id
        val operation = ++playbackGeneration
        _preparing.value = true; _preparingTitleId.value = item.title.id
        preparation = viewModelScope.launch {
            try {
                when (val result = engine.prepareOfflinePlayback(id, scope)) {
                    is OperationResult.Success -> {
                        if (operation != playbackGeneration || currentScope() != scope) return@launch
                        val controller = Media3MainPlayerController(applicationContext, viewModelScope,
                            offlineDataSourceFactory = engine.cacheOnlyDataSourceFactory()) { observation -> engine.recordObservation(id, observation) }
                        applySavedPlaybackPreferences(controller)
                        _player.value = controller
                        controller.setAppActive(appActive)
                        val descriptor = if (fromStart) result.value.copy(resumeMs = 0,
                            title = result.value.title.copy(confirmedResumeMs = 0)) else result.value
                        _activePlaybackTitle.value = descriptor.title
                        controller.prepare(descriptor, autoPlay = appActive)
                    }
                    is OperationResult.Failure -> if (operation == playbackGeneration) postNotice(result.message)
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { if (operation == playbackGeneration) postNotice("This download could not open. Remove it and download it again.") }
            finally { if (operation == playbackGeneration) { _preparing.value = false; _preparingTitleId.value = null } }
        }
    }
    fun loadEpisodeNavigation(title: MediaTitle? = _activePlaybackTitle.value) {
        episodeNavigationJob?.cancel()
        _episodeNavigation.value = EpisodeNavigationState(currentId = title?.id?.takeIf { title.kind == MediaKind.EPISODE })
        if (title?.kind != MediaKind.EPISODE || title.seriesId == null || activeDownloadId != null) return
        val scope = connectedScope() ?: return
        _episodeNavigation.value = EpisodeNavigationState(currentId = title.id, loading = true)
        episodeNavigationJob = viewModelScope.launch {
            try {
                val result = repository.episodeNeighbours(title)
                if (connectedScope() != scope || _activePlaybackTitle.value?.id != title.id) return@launch
                _episodeNavigation.value = when (result) {
                    is OperationResult.Success -> EpisodeNavigationState(title.id,
                        result.value.previous?.takeIf { it.seriesId == title.seriesId && it.kind == MediaKind.EPISODE },
                        result.value.next?.takeIf { it.seriesId == title.seriesId && it.kind == MediaKind.EPISODE })
                    is OperationResult.Failure -> EpisodeNavigationState(title.id, message = result.message)
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                if (connectedScope() == scope && _activePlaybackTitle.value?.id == title.id)
                    _episodeNavigation.value = EpisodeNavigationState(title.id, message = "Could not load adjacent episodes. Retry.")
            }
        }
    }

    fun playAdjacentEpisode(next: Boolean, expectedMediaId: String? = null) {
        val active = _activePlaybackTitle.value ?: return
        if (expectedMediaId != null && active.id != expectedMediaId) return
        val navigation = _episodeNavigation.value.takeIf { it.currentId == active.id } ?: return
        val target = (if (next) navigation.next else navigation.previous)?.takeIf { it.isPlayable } ?: return
        if (_preparing.value || target.seriesId != active.seriesId) return
        rememberTitle(target)
        target.seriesId?.let { series ->
            _seriesStarts.value = _seriesStarts.value + (series to SeriesStartState(ContentStatus.READY, target))
            _episodeSections.value[series]?.seasons?.firstOrNull { it.number == target.seasonNumber }
                ?.let { selectSeason(series, it) }
        }
        // play releases the old controller and waits for its final progress report before preparing.
        play(target.id)
    }

    fun replayActive() {
        val download = activeDownloadId
        if (download != null) playDownload(download, fromStart = true)
        else activePlaybackId?.let { play(it, fromStart = true) }
    }

    /** Approve another device's Quick Connect code; called only after the user confirms. */
    suspend fun approveDevice(code: String): ApproveResult = if (currentScope() == null) ApproveResult.Failed("Sign in first.") else repository.approveQuickConnect(code)
    fun connectQuick(url: String) { viewModelScope.launch { repository.connectQuickConnect(url) } }
    fun connectPassword(url: String, user: String, password: String) {
        viewModelScope.launch { repository.connectPassword(url, user, password) }
    }
    fun cancelConnection() { repository.cancelConnection() }
    fun setAppActive(active: Boolean) {
        if (appActive == active) return
        appActive = active
        _player.value?.setAppActive(active)
        offlineDownloads?.setVisible(active && downloadsVisible)
        if (!active) setHomeFeedActive(false)
    }
    fun preferences(value: AppPreferences) { viewModelScope.launch { repository.updatePreferences(value) } }
    fun signOut() {
        closePlayer()
        _details.value = emptyMap()
        _episodes.value = emptyMap()
        val owner = currentScope()?.let(::downloadOwnerKey)
        cancelDownloadRequests()
        offlineDownloads?.setOwner(null)
        viewModelScope.launch {
            repository.signOut() // Revoke credentials before touching asynchronous private-cache cleanup.
            if (owner != null && currentScope() == null) withTimeoutOrNull(8_000) {
                runCatching { offlineDownloads?.clearOwner(owner) }
            }
        }
    }
    override fun onCleared() { releaseCurrentPlayer() }

    private fun applySavedPlaybackPreferences(controller: Media3MainPlayerController) {
        val preferences = repository.preferences.value
        controller.exoPlayer.trackSelectionParameters = controller.exoPlayer.trackSelectionParameters.buildUpon()
            .setPreferredAudioLanguage(languageTag(preferences.audioLanguage))
            .setPreferredTextLanguage(languageTag(preferences.subtitleLanguage))
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, preferences.subtitleLanguage == "Off")
            .build()
    }

    private fun languageTag(label: String): String? = when (label) {
        "English" -> "en"
        "Bengali" -> "bn"
        "Hindi" -> "hi"
        "Spanish" -> "es"
        "System" -> Locale.getDefault().toLanguageTag()
        else -> null
    }
    private companion object {
        const val MAX_DETAIL_ENTRIES = 32
        const val DETAIL_TTL_MS = 10 * 60_000L
        const val HOME_SHELF_TTL_MS = 10 * 60_000L
        const val HOME_SHELF_PAGE_SIZE = 12
        const val MAX_HOME_SHELF_CARDS = 72
        const val SERIES_START_TTL_MS = 60_000L
        const val PROFILE_TTL_MS = 60_000L
        const val PLAYBACK_REPORT_TIMEOUT_MS = 15_000L
    }
}

