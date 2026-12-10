package com.mojaloss.core.data

import com.mojaloss.core.model.*
import org.junit.Assert.*
import org.junit.Test

class ObservedWatchStoreTest {
    private val scope = SessionScope("https://progress.invalid/jelly/", "account-a", 1)
    private val title = MediaTitle("episode", "Episode", MediaKind.EPISODE, seriesId = "series", seasonNumber = 2, episodeNumber = 3)
    private fun event(position: Long = 25_000, ended: Boolean = false) = PlaybackObservation(scope, title.id,
        position, advancing = !ended, paused = false, ended = ended)
    private class Disk {
        val rows = mutableMapOf<Pair<String, String>, CachedCatalog>()
        var writable = true
        fun reopen() = ObservedWatchStore({ server, account, _ -> rows[server to account] }, { value ->
            if (writable) rows[value.serverUrl to value.accountId] = value
            writable
        })
    }
    @Test fun coldReopenKeepsObservedEpisodeAndNeverCreatesServerConfirmation() {
        val disk = Disk(); disk.reopen().record(scope, title, event())
        val reopened = disk.reopen()
        assertEquals(LocalPlaybackProgress(25_000), reopened.progress(scope.copy(generation = 2), title.id))
        val restored = reopened.titles(scope).single()
        assertEquals("series", restored.seriesId); assertEquals(2, restored.seasonNumber)
        assertEquals(25_000L, restored.resumePositionMs); assertEquals(0L, restored.confirmedResumeMs)
    }
    @Test fun failedSeekCleanupAndAnotherAccountDoNotWriteProgress() {
        val disk = Disk(); val store = disk.reopen()
        store.record(scope, title, event().copy(observed = false, advancing = false, stopped = true))
        store.record(scope, title, event().copy(advancing = false))
        store.record(scope, title, event().copy(scope = scope.copy(accountId = "other")))
        assertTrue(disk.rows.isEmpty())
        store.record(scope, title, event())
        assertNull(store.progress(scope.copy(accountId = "other"), title.id))
    }
    @Test fun completionSurvivesStopAndRequiresPlayedReadbackBeforeAcknowledgement() {
        val disk = Disk(); val store = disk.reopen()
        store.record(scope, title, event(100_000, ended = true))
        store.record(scope, title, event(100_000).copy(advancing = false, stopped = true))
        store.acknowledge(scope, title.id, 100_000, watched = false)
        assertEquals(LocalPlaybackProgress(100_000, true), disk.reopen().progress(scope, title.id))
        assertTrue(store.titles(scope).isEmpty())
        store.acknowledge(scope, title.id, 0, watched = true)
        assertNull(disk.reopen().progress(scope, title.id))
    }
    @Test fun onlyExactServerPositionClearsPendingObservation() {
        val disk = Disk(); val store = disk.reopen(); store.record(scope, title, event())
        store.acknowledge(scope, title.id, 0, watched = false)
        assertNotNull(store.progress(scope, title.id))
        store.acknowledge(scope, title.id, 25_000, watched = false)
        assertNull(disk.reopen().progress(scope, title.id))
    }
    @Test fun failedSaveKeepsLastDurablePositionAndFailedAcknowledgementKeepsBookmark() {
        val disk = Disk(); val store = disk.reopen(); store.record(scope, title, event())
        disk.writable = false
        assertThrows(IllegalStateException::class.java) { store.record(scope, title, event(40_000)) }
        assertEquals(25_000L, store.progress(scope, title.id)!!.positionMs)
        store.acknowledge(scope, title.id, 25_000, watched = false)
        assertNotNull(store.progress(scope, title.id))
    }
}
