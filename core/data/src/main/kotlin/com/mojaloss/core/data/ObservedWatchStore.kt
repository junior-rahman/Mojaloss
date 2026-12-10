package com.mojaloss.core.data

import com.mojaloss.core.model.*

/** Device observations are separate from server-confirmed progress and never contain credentials. */
internal class ObservedWatchStore(
    private val read: (String, String, String) -> CachedCatalog?,
    private val write: (CachedCatalog) -> Boolean,
) {
    constructor(storage: CatalogCacheStorage) : this(storage::load, storage::save)
    private var owner: Pair<String, String>? = null
    private var entries = linkedMapOf<String, CachedCatalogTitle>()
    @Synchronized private fun load(scope: SessionScope) {
        val key = scope.serverUrl to scope.accountId
        if (owner == key) return
        entries = read(scope.serverUrl, scope.accountId, QUERY)?.titles.orEmpty()
            .associateByTo(linkedMapOf()) { it.id }
        owner = key
    }
    @Synchronized fun record(scope: SessionScope, title: MediaTitle, observation: PlaybackObservation) {
        if (!observation.observed || observation.scope != scope || observation.mediaId != title.id ||
            observation.positionMs < 0 || !(observation.advancing || observation.paused || observation.stopped || observation.ended)) return
        load(scope)
        val alreadyEnded = entries[title.id]?.watched == true
        val updated = LinkedHashMap(entries).apply { remove(title.id) }
        updated[title.id] = CachedCatalogTitle(title.id, title.title, title.kind, title.year, title.genre,
            title.runtimeMs, title.isPlayable, title.isUpcoming, seriesId = title.seriesId,
            seasonNumber = title.seasonNumber, episodeNumber = title.episodeNumber,
            confirmedResumeMs = observation.positionMs, watched = observation.ended || observation.stopped && alreadyEnded)
        while (updated.size > 200) updated.remove(updated.keys.first())
        check(write(CachedCatalog(scope.serverUrl, scope.accountId, "Account", System.currentTimeMillis(), true,
            updated.values.toList(), QUERY, updated.size, updated.size))) { "Device progress could not be saved" }
        entries = updated
    }
    @Synchronized fun progress(scope: SessionScope, id: String): LocalPlaybackProgress? {
        load(scope)
        return entries[id]?.let { LocalPlaybackProgress(it.confirmedResumeMs, it.watched) }
    }
    @Synchronized fun titles(scope: SessionScope): List<MediaTitle> {
        load(scope)
        return entries.values.toList().asReversed().filter { !it.watched && it.confirmedResumeMs > 0 }.map {
            MediaTitle(it.id, it.title, it.kind, year = it.year, genre = it.genre, runtimeMs = it.runtimeMs,
                isPlayable = it.isPlayable, isUpcoming = it.isUpcoming, seriesId = it.seriesId,
                seasonNumber = it.seasonNumber, episodeNumber = it.episodeNumber,
                localProgress = LocalPlaybackProgress(it.confirmedResumeMs, it.watched))
        }
    }
    @Synchronized fun acknowledge(scope: SessionScope, id: String, positionMs: Long, watched: Boolean) {
        load(scope)
        val saved = entries[id] ?: return
        if (saved.watched) { if (!watched) return }
        else if (saved.confirmedResumeMs != positionMs) return
        val remaining = LinkedHashMap(entries).apply { remove(id) }
        if (write(CachedCatalog(scope.serverUrl, scope.accountId, "Account", System.currentTimeMillis(), true,
            remaining.values.toList(), QUERY, remaining.size, remaining.size))) entries = remaining
    }
    @Synchronized fun clear() { owner = null; entries.clear() }
    companion object { const val QUERY = "device-watch-observations-v1" }
}
