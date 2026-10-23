@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.mojaloss.core.player

import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Buffering sized for flaky links (subway): long forward buffer, bounded by bytes and memory. */
internal object StreamingBufferPolicy {
    const val MIN_BUFFER_MS = 50_000
    const val MAX_BUFFER_MS = 240_000
    const val PLAYBACK_START_MS = 2_500
    const val AFTER_REBUFFER_MS = 6_000
    const val BACK_BUFFER_MS = 30_000
    private const val MIB = 1024 * 1024

    /** A quarter of the heap, clamped to 32..192 MiB, so a 4-minute 1080p buffer can never OOM. */
    fun targetBytes(maxHeapBytes: Long): Int = (maxHeapBytes / 4).coerceIn(32L * MIB, 192L * MIB).toInt()

    @UnstableApi
    fun loadControl(maxHeapBytes: Long = Runtime.getRuntime().maxMemory()): DefaultLoadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(MIN_BUFFER_MS, MAX_BUFFER_MS, PLAYBACK_START_MS, AFTER_REBUFFER_MS)
        .setTargetBufferBytes(targetBytes(maxHeapBytes))
        .setPrioritizeTimeOverSizeThresholds(false)
        .setBackBuffer(BACK_BUFFER_MS, true)
        .build()
}

/** Network failures retry indefinitely with capped backoff; real server refusals fail fast. */
internal object StreamingRetryPolicy {
    const val MAX_DELAY_MS = 30_000L

    fun isTransient(error: Throwable): Boolean {
        val causes = generateSequence(error) { it.cause }.take(10).toList()
        val status = causes.filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()?.responseCode
        if (status != null) return status == 408 || status == 429 || status >= 500
        return causes.any { it is UnknownHostException || it is SocketTimeoutException || it is java.net.ConnectException ||
            it is java.net.SocketException || it is HttpDataSource.HttpDataSourceException } || causes.firstOrNull() is IOException &&
            causes.none { it is androidx.media3.common.ParserException }
    }

    /** 1s, 2s, 4s … capped at 30s. */
    fun delayMs(attempt: Int): Long = (1_000L shl (attempt - 1).coerceIn(0, 5)).coerceAtMost(MAX_DELAY_MS)

    fun isNetworkPlaybackError(code: Int) = code in setOf(
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_IO_UNSPECIFIED, PlaybackException.ERROR_CODE_TIMEOUT)
}

@UnstableApi
internal class ResilientLoadErrorPolicy : DefaultLoadErrorHandlingPolicy() {
    override fun getRetryDelayMsFor(info: LoadErrorHandlingPolicy.LoadErrorInfo): Long =
        if (StreamingRetryPolicy.isTransient(info.exception)) StreamingRetryPolicy.delayMs(info.errorCount) else C.TIME_UNSET
    override fun getMinimumLoadableRetryCount(dataType: Int): Int = Int.MAX_VALUE
}

/**
 * Suggests downloading after repeated rebuffering. Non-nagging: at most once per title per
 * session and once per [cooldownMs] overall; only after [threshold] stalls within [windowMs].
 */
class SlowNetworkAdvisor(
    private val threshold: Int = 3, private val windowMs: Long = 180_000, private val cooldownMs: Long = 6 * 60 * 60_000L,
) {
    private val stalls = ArrayDeque<Long>()
    private val suggestedTitles = mutableSetOf<String>()
    var lastSuggestionAt: Long? = null

    /** Record a mid-playback rebuffer; returns true when the suggestion should be shown now. */
    fun onRebuffer(titleId: String, now: Long, downloadable: Boolean): Boolean {
        stalls.addLast(now)
        while (stalls.isNotEmpty() && now - stalls.first() > windowMs) stalls.removeFirst()
        if (!downloadable || stalls.size < threshold || titleId in suggestedTitles) return false
        if (lastSuggestionAt?.let { now - it < cooldownMs } == true) return false
        suggestedTitles += titleId; lastSuggestionAt = now; stalls.clear()
        return true
    }
    fun reset() = stalls.clear()
}
