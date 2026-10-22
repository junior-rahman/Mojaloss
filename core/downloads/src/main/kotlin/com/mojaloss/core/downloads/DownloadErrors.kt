package com.mojaloss.core.downloads

// Reconstructed from the preserved 0.1.10 bytecode; not recovered original source.
internal object DownloadErrors {
    const val NETWORK_WAIT = "Waiting for connection"
    const val SERVICE_TIMEOUT = "Android paused background downloads after its daily time limit. Tap Resume to continue."

    fun opening(stage: DownloadOpenStage, lowSpace: Boolean = false): String = when {
        lowSpace -> "Not enough device space to open downloads. Free some space, then tap Retry."
        stage == DownloadOpenStage.METADATA -> "Your download list could not be read. Reopen Downloads and tap Retry; saved videos have not been removed."
        stage == DownloadOpenStage.INDEX -> "The download index could not open. Close and reopen the app, then tap Retry."
        else -> "Download storage could not open. Close and reopen the app, then tap Retry."
    }

    fun starting(blocked: String? = null): String = if (blocked != null) message(blocked = blocked)
        else "The download could not be queued. Reopen Downloads and tap Retry."

    /** Private metadata can be stale or malformed; never display arbitrary persisted exception text. */
    fun restored(problem: String): String = when (problem) {
        NETWORK_WAIT -> NETWORK_WAIT
        // A restart loses the retry timer; show a plain interrupted message with Retry.
        "Android paused background downloads. Tap Resume to continue.",
        SERVICE_TIMEOUT,
        "Open the app and tap Resume to continue downloading",
        "Download preparation stopped. Tap Retry to continue.",
        "This download could not be removed. Tap Remove again to retry.",
        "The download could not be queued. Reopen Downloads and tap Retry." -> problem
        else -> message(blocked = problem)
    }

    fun message(networkUsable: Boolean = true, responseCode: Int? = null, blocked: String? = null): String = when {
        !networkUsable -> NETWORK_WAIT
        responseCode == 401 -> "Sign in again to continue this download."
        responseCode == 403 -> "Your server does not allow downloading this title. You can still stream it."
        responseCode == 404 -> "This file is no longer available. Reopen the title and try again."
        responseCode != null && responseCode in 300 until 400 -> "This download was redirected by the server. Try streaming this title instead."
        responseCode == 416 -> "This original changed. Remove this copy and download it again."
        responseCode == 429 -> "The server is busy. Wait a moment, then retry this download."
        responseCode != null && responseCode >= 500 -> "The server could not provide this file. Wait a moment, then retry."
        blocked?.contains("storage", ignoreCase = true) == true -> "Not enough space. Remove a download or increase the storage limit, then retry."
        blocked?.contains("playable original", ignoreCase = true) == true -> "The server did not return a downloadable video. Try streaming this title instead."
        blocked?.contains("original", ignoreCase = true) == true || blocked?.contains("resume", ignoreCase = true) == true -> "This original changed or could not be verified. Remove this copy and download it again."
        blocked?.contains("account", ignoreCase = true) == true || blocked?.contains("Sign in", ignoreCase = true) == true -> "Sign in to this account, then tap Resume."
        else -> "Download interrupted. Retry when connected; your library is still available."
    }
}

internal enum class DownloadOpenStage { STORAGE, METADATA, INDEX }
internal class DownloadOpenFailure(val stage: DownloadOpenStage, cause: Exception) : java.io.IOException(cause)
