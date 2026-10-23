package com.mojaloss.core.data

import com.mojaloss.core.model.MediaKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.jsoup.Jsoup
import java.net.URI
import javax.net.ssl.HttpsURLConnection

/** One public `/today` post before library matching. */
internal data class SiteTodayPost(val name: String, val year: Int?, val kind: MediaKind, val isNew: Boolean, val fourKAdded: Boolean, val episode: String?)

/**
 * Public mojaloss.stream custom REST routes (`/wp-json/mojaloss/v1`). Only unauthenticated,
 * read-only routes are used; no Jellyfin token, cookies or redirects. Call from an IO dispatcher.
 */
internal object MojalossSiteApi {
    private const val BASE = "https://www.mojaloss.stream/wp-json/mojaloss/v1/"
    /** Never poll the site more often than this. */
    const val MIN_REFRESH_MILLIS = 15 * 60_000L
    const val REQUEST_URL = "https://www.mojaloss.stream/request/"
    private val json = Json { ignoreUnknownKeys = true }
    private val episodePattern = Regex("^S(\\d{1,3})E(\\d{1,4})$", RegexOption.IGNORE_CASE)

    fun todayUrl() = BASE + "today"

    /** `S2E6` -> `S2 E6`; anything else is dropped rather than shown raw. */
    fun episodeLabel(raw: String?): String? = raw?.trim()?.let { episodePattern.matchEntire(it) }?.let { "S${it.groupValues[1].toInt()} E${it.groupValues[2].toInt()}" }

    fun parseToday(body: String): List<SiteTodayPost> {
        val posts = (json.parseToJsonElement(body) as? JsonObject)?.get("posts") as? JsonArray ?: return emptyList()
        return posts.take(60).mapNotNull { element ->
            val o = element as? JsonObject ?: return@mapNotNull null
            val label = o.text("title")?.let { Jsoup.parse(it).text() } ?: return@mapNotNull null
            val post = WebsitePlatforms.post(label) ?: return@mapNotNull null
            val kind = when (o.text("type")) { "tv" -> MediaKind.SERIES; "movie" -> MediaKind.MOVIE; else -> return@mapNotNull null }
            SiteTodayPost(post.name, post.year, kind, o.bool("is_new") == true, o.bool("four_k_added") == true,
                if (kind == MediaKind.SERIES) episodeLabel(o.text("season_episode")) else null)
        }
    }

    fun fetchToday(): List<SiteTodayPost> = parseToday(get(todayUrl()))

    private fun get(url: String): String {
        val connection = URI(url).toURL().openConnection() as HttpsURLConnection
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 15_000; connection.readTimeout = 15_000
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty("User-Agent", "MojaLoss-Android")
        try {
            check(connection.responseCode == 200) { "Site feed unavailable" }
            check(connection.contentType?.contains("json", true) == true) { "Unexpected site response" }
            return connection.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(8192)
                while (true) { val n = input.read(buf); if (n < 0) break; require(out.size() + n <= 1_048_576); out.write(buf, 0, n) }
                out.toString(Charsets.UTF_8.name())
            }
        } finally { connection.disconnect() }
    }

    private fun JsonObject.text(k: String) = this[k]?.jsonPrimitive?.contentOrNull
    private fun JsonObject.bool(k: String) = this[k]?.jsonPrimitive?.booleanOrNull
}
