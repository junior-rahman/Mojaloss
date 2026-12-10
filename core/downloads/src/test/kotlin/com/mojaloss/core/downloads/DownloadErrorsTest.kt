package com.mojaloss.core.downloads

import org.junit.Assert.*
import org.junit.Test

class DownloadErrorsTest {
    @Test fun openingErrorsIdentifyStorageIndexAndMetadataWithoutInventingSpaceFailure() {
        val index = DownloadErrors.opening(DownloadOpenStage.INDEX)
        val metadata = DownloadErrors.opening(DownloadOpenStage.METADATA)
        val storage = DownloadErrors.opening(DownloadOpenStage.STORAGE)
        assertTrue(index.contains("index"))
        assertTrue(metadata.contains("list"))
        for (message in listOf(index, metadata, storage)) assertFalse(message.contains("Free some space"))
        assertTrue(DownloadErrors.opening(DownloadOpenStage.STORAGE, lowSpace = true).contains("Free some space"))
    }

    @Test fun transferProblemsAreActionableAndNeverEchoServerOrExceptionDetails() {
        val secret = "https://private.example.test/?api_key=SECRET local-path/account"
        for (code in listOf(401, 403, 404, 302, 416, 429, 500)) {
            val message = DownloadErrors.message(responseCode = code, blocked = secret)
            assertFalse(message.contains("SECRET"))
            assertFalse(message.contains("private.example.test"))
            assertTrue(message.isNotBlank())
        }
        assertEquals(DownloadErrors.NETWORK_WAIT, DownloadErrors.message(networkUsable = false))
        assertTrue(DownloadErrors.message(blocked = "Not enough download storage").contains("storage limit"))
        assertTrue(DownloadErrors.message(blocked = "The server did not return a playable original file").contains("streaming"))
        assertFalse(DownloadErrors.restored(secret).contains("SECRET"))
        assertEquals(DownloadErrors.NETWORK_WAIT, DownloadErrors.restored(DownloadErrors.NETWORK_WAIT))
    }
}
