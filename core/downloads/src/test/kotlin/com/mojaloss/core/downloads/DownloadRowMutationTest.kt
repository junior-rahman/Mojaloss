package com.mojaloss.core.downloads

import com.mojaloss.core.model.MediaTitle
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class DownloadRowMutationTest {
    private fun row(id: String = "fixture") = StoredDownload(id, "owner", "https://fixture.invalid", "account",
        MediaTitle("movie", "Fixture movie"), "https://fixture.invalid/Items/movie/Download", "source", "video/mp4",
        64L, "fingerprint", 1L, validator = "\"known-original\"", positionMs = 12_000L, userPaused = true)

    @Test fun failedFirstMetadataWriteLeavesNoGhostQueuedItem() {
        val rows = mutableMapOf<String, StoredDownload>()
        try { replaceDownloadRow(rows, "fixture", row()) { throw IOException("fixture-write-failure") }; fail() }
        catch (_: IOException) { }
        assertTrue(rows.isEmpty())
    }

    @Test fun failedRetryMetadataWriteRestoresPauseValidatorAndResumePosition() {
        val original = row()
        val unrelated = row("unrelated")
        val rows = mutableMapOf(original.id to original, unrelated.id to unrelated)
        try { replaceDownloadRow(rows, original.id, original.copy(userPaused = false, problem = null)) {
            throw IOException("fixture-write-failure")
        }; fail() } catch (_: IOException) { }
        assertEquals(original, rows[original.id])
        assertEquals(unrelated, rows[unrelated.id])
    }

    @Test fun failedRemovalMetadataWriteKeepsTheExistingEntry() {
        val original = row()
        val rows = mutableMapOf(original.id to original)
        try { replaceDownloadRow(rows, original.id, null) { throw IOException("fixture-write-failure") }; fail() }
        catch (_: IOException) { }
        assertEquals(original, rows[original.id])
    }

    @Test fun successfulWriteCommitsTheSameDurableQueueIdentity() {
        val original = row()
        val rows = mutableMapOf(original.id to original)
        val resumed = original.copy(userPaused = false)
        var writes = 0
        replaceDownloadRow(rows, resumed.id, resumed) { writes++; assertEquals(resumed, rows[resumed.id]) }
        assertEquals(1, writes)
        assertEquals(resumed, rows[resumed.id])
    }
}
