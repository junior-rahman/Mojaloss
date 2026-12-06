package com.mojaloss.app.update

import kotlinx.coroutines.ensureActive
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.Locale
import kotlin.coroutines.coroutineContext

internal class NoPublishedUpdate : IOException("No published update available.")
internal class UpdateHttpFailure(message: String) : IOException(message)

/** Every hop is admitted before creating its connection. Requests have no caller-supplied headers. */
internal class AppUpdateHttp(
    private val owner: String = AppUpdatePolicy.REPOSITORY_OWNER,
    private val repo: String = AppUpdatePolicy.REPOSITORY_NAME,
    private val connectionFactory: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
) {
    suspend fun open(
        initial: String,
        transfer: Boolean,
        register: (HttpURLConnection) -> Unit = {},
        release: (HttpURLConnection) -> Unit = {},
    ): HttpURLConnection {
        var target = initial
        val visited = mutableSetOf<String>()
        repeat(MAX_REDIRECTS + 1) { hop ->
            coroutineContext.ensureActive()
            require(if (transfer) AppUpdatePolicy.allowedTransferTarget(target, initial)
                else AppUpdatePolicy.allowedMetadataUrl(target, owner, repo)) {
                "The update was redirected to an unexpected source. Please check for updates again."
            }
            val uri = URI(target)
            val host = uri.host.lowercase(Locale.ROOT)
            val path = if (host in setOf("github.com", "api.github.com")) uri.rawPath.lowercase(Locale.ROOT) else uri.rawPath
            val identity = "https://$host$path" + (uri.rawQuery?.let { "?$it" } ?: "")
            require(visited.add(identity)) { "The update server repeated a redirect. Please try again later." }
            val response = connectionFactory(uri.toURL())
            try {
                response.instanceFollowRedirects = false
                response.connectTimeout = 15_000
                response.readTimeout = 20_000
                response.useCaches = false
                response.setRequestProperty("Accept", if (transfer) "application/octet-stream" else "application/vnd.github+json")
                response.setRequestProperty("Accept-Encoding", "identity")
                response.setRequestProperty("User-Agent", "MojaLoss-Android-Updater")
                if (!transfer) response.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                register(response)
                coroutineContext.ensureActive()
                when (response.responseCode) {
                    in REDIRECT_CODES -> {
                        require(hop < MAX_REDIRECTS) { "The update server redirected too many times. Please try again later." }
                        val location = response.getHeaderField("Location")?.takeIf { it.isNotBlank() }
                            ?: throw UpdateHttpFailure("The update server did not provide a download location. Please try again later.")
                        target = runCatching { uri.resolve(URI(location)).toString() }.getOrNull()
                            ?: throw UpdateHttpFailure("The update server provided an invalid download location. Please try again later.")
                    }
                    200 -> return response
                    404 -> if (!transfer) throw NoPublishedUpdate() else throw UpdateHttpFailure(
                        if (URI(initial).rawPath.endsWith("/update.json")) "This release's update information is unavailable. Please check again later."
                        else "This release's app update file is unavailable. Please check again later.")
                    403, 429 -> throw UpdateHttpFailure("The update server is busy or has limited requests. Please try again later.")
                    else -> throw UpdateHttpFailure("The update server could not finish this request. Please try again.")
                }
            } catch (failure: Exception) {
                response.disconnect()
                release(response)
                throw failure
            }
            response.disconnect()
            release(response)
        }
        error("The update server redirected too many times. Please try again later.")
    }

    private companion object {
        const val MAX_REDIRECTS = 4
        val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    }
}
