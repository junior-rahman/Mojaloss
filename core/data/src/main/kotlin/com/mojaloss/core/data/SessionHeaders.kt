package com.mojaloss.core.data

/**
 * Auth headers built from the live session token. A sign-out or reconnect can clear the token
 * between a request starting and finishing; that must never crash the app.
 */
internal object SessionHeaders {
    private const val TOKEN_HEADER = "X-Emby-Token"
    const val SIGNED_OUT = "Sign in again to continue watching."

    /** Artwork without a token simply fails to load; the title stays visible. */
    fun artwork(token: String?): Map<String, String> = playback(token) ?: emptyMap()

    /** Playback needs a token; null tells the caller to return a sign-in failure. */
    fun playback(token: String?): Map<String, String>? = token?.takeIf { it.isNotBlank() }?.let { mapOf(TOKEN_HEADER to it) }
}
