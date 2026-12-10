package com.mojaloss.core.data

/**
 * Auth headers built from the live session token. A sign-out or reconnect can clear the token
 * between a request starting and finishing; that must never crash the app.
 */
internal object SessionHeaders {
    // Jellyfin 10.12+ disables legacy auth (X-Emby-Token, api_key) by default and answers 401.
    // The only supported form is `Authorization: MediaBrowser Token="..."`, accepted since 10.8.
    const val AUTHORIZATION = "Authorization"
    const val SIGNED_OUT = "Sign in again to continue watching."

    /** Artwork without a token simply fails to load; the title stays visible. */
    fun artwork(token: String?): Map<String, String> = playback(token) ?: emptyMap()

    /** Playback needs a token; null tells the caller to return a sign-in failure. */
    fun playback(token: String?): Map<String, String>? = token?.takeIf { it.isNotBlank() }?.let { mapOf(AUTHORIZATION to value(it)) }

    /** Header value for a token; quotes and backslashes are escaped per the MediaBrowser scheme. */
    fun value(token: String): String = "MediaBrowser Token=\"" + token.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    /** Download worker headers; null when signed out. */
    fun download(token: String?): Map<String, String>? = playback(token)
}
