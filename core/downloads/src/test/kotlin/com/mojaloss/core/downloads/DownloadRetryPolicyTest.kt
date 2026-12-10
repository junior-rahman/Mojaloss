package com.mojaloss.core.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadRetryPolicyTest {
    @Test fun ioFailureWithNetworkIsTransient() = assertTrue(DownloadRetryPolicy.isTransient(null, null, true))
    @Test fun serverErrorsAndThrottlingRetry() {
        listOf(408, 429, 500, 502, 503).forEach { assertTrue("$it", DownloadRetryPolicy.isTransient(it, null, true)) }
    }
    @Test fun permanentFailuresDoNotRetry() {
        listOf(401, 403, 404, 416, 302).forEach { assertFalse("$it", DownloadRetryPolicy.isTransient(it, null, true)) }
    }
    @Test fun blockedTransfersDoNotRetry() = assertFalse(DownloadRetryPolicy.isTransient(null, "Not enough download storage", true))
    @Test fun offlineWaitsForConnectivityInstead() = assertFalse(DownloadRetryPolicy.isTransient(503, null, false))
    @Test fun backoffDoublesAndCaps() {
        assertEquals(listOf(30_000L, 60_000L, 120_000L, 240_000L, 480_000L), (1..5).map(DownloadRetryPolicy::delayMs))
        assertEquals(15 * 60_000L, DownloadRetryPolicy.delayMs(40))
    }
    @Test fun attemptsAreBounded() {
        assertTrue(DownloadRetryPolicy.shouldRetry(5)); assertFalse(DownloadRetryPolicy.shouldRetry(6)); assertFalse(DownloadRetryPolicy.shouldRetry(0))
    }
    @Test fun timeoutMessageSurvivesRestore() =
        assertEquals(DownloadErrors.SERVICE_TIMEOUT, DownloadErrors.restored(DownloadErrors.SERVICE_TIMEOUT))
}
