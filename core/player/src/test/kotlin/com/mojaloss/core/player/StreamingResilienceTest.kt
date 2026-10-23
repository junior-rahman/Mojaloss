package com.mojaloss.core.player

import androidx.media3.common.PlaybackException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
class StreamingResilienceTest {
    private fun http(code: Int) = HttpDataSource.InvalidResponseCodeException(code, null, null, emptyMap(), DataSpec(android.net.Uri.EMPTY), ByteArray(0))

    @Test fun bufferIsLongButMemoryBounded() {
        assertTrue(StreamingBufferPolicy.MIN_BUFFER_MS >= 50_000)
        assertTrue(StreamingBufferPolicy.MAX_BUFFER_MS in 180_000..300_000)
        assertEquals(32 * 1024 * 1024, StreamingBufferPolicy.targetBytes(64L * 1024 * 1024))
        assertEquals(128 * 1024 * 1024, StreamingBufferPolicy.targetBytes(512L * 1024 * 1024))
        assertEquals(192 * 1024 * 1024, StreamingBufferPolicy.targetBytes(4L * 1024 * 1024 * 1024))
    }

    @Test fun backoffDoublesAndCaps() {
        assertEquals(listOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L, 30_000L, 30_000L), (1..7).map(StreamingRetryPolicy::delayMs))
    }

    @Test fun networkLossIsTransientButRefusalsAreNot() {
        assertTrue(StreamingRetryPolicy.isTransient(UnknownHostException("x")))
        assertTrue(StreamingRetryPolicy.isTransient(java.io.IOException(SocketTimeoutException())))
        assertTrue(StreamingRetryPolicy.isTransient(http(503)))
        assertTrue(StreamingRetryPolicy.isTransient(http(429)))
        assertFalse(StreamingRetryPolicy.isTransient(http(401)))
        assertFalse(StreamingRetryPolicy.isTransient(http(404)))
        assertTrue(StreamingRetryPolicy.isNetworkPlaybackError(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED))
        assertFalse(StreamingRetryPolicy.isNetworkPlaybackError(PlaybackException.ERROR_CODE_DECODING_FAILED))
    }

    @Test fun slowNetworkSuggestionIsRateLimited() {
        val a = SlowNetworkAdvisor(threshold = 3, windowMs = 180_000, cooldownMs = 3_600_000)
        assertFalse(a.onRebuffer("t", 0, true)); assertFalse(a.onRebuffer("t", 10_000, true))
        assertTrue(a.onRebuffer("t", 20_000, true))
        repeat(5) { assertFalse(a.onRebuffer("t", 30_000L + it, true)) }      // same title never again
        repeat(3) { assertFalse(a.onRebuffer("u", 60_000L + it, true)) }      // global cooldown
        repeat(2) { assertFalse(a.onRebuffer("v", 4_000_000L + it * 1_000, true)) }
        assertTrue(a.onRebuffer("v", 4_002_000, true))
        val b = SlowNetworkAdvisor()
        assertFalse(b.onRebuffer("x", 0, true)); assertFalse(b.onRebuffer("x", 200_000, true)); assertFalse(b.onRebuffer("x", 400_000, true)) // outside window
        val c = SlowNetworkAdvisor(threshold = 1)
        assertFalse(c.onRebuffer("offline-copy", 0, downloadable = false))
    }
}
