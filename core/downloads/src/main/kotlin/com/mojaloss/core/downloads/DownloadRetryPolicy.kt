package com.mojaloss.core.downloads

/**
 * Automatic retry after a transfer failure (the download-retry behaviour missing since the
 * 0.1.10 recovery). Only transient failures retry; account, permission, missing-file,
 * changed-original and storage problems stay visible and wait for the user.
 */
internal object DownloadRetryPolicy {
    const val MAX_ATTEMPTS = 5
    private const val BASE_DELAY_MS = 30_000L
    private const val MAX_DELAY_MS = 15 * 60_000L

    fun isTransient(responseCode: Int?, blocked: String?, networkUsable: Boolean): Boolean = when {
        !networkUsable -> false // Network loss is resumed by the connectivity callback instead.
        blocked != null -> false
        responseCode == null -> true // Timeouts, resets and other I/O failures.
        responseCode == 408 || responseCode == 429 -> true
        responseCode >= 500 -> true
        else -> false
    }

    /** attempt is 1-based: 30s, 60s, 120s, 240s, 480s; capped at 15 minutes. */
    fun delayMs(attempt: Int): Long {
        require(attempt >= 1)
        val shift = (attempt - 1).coerceAtMost(20)
        return (BASE_DELAY_MS shl shift).coerceAtMost(MAX_DELAY_MS)
    }

    fun shouldRetry(attempt: Int): Boolean = attempt in 1..MAX_ATTEMPTS

    fun message(attempt: Int): String =
        "Download interrupted. Retrying automatically (${attempt} of $MAX_ATTEMPTS)…"
}
