package com.mojaloss.core.data

import com.mojaloss.core.model.MediaKind
import com.mojaloss.core.model.StreamingPlatform
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import org.jsoup.Jsoup
import java.net.URI
import javax.net.ssl.HttpsURLConnection

internal data class WebsiteCategory(val id: Long, val name: String, val slug: String, val count: Int, val parent: Long)
internal data class WebsitePost(val name: String, val year: Int?)
internal data class WebsitePostPage(val posts: List<WebsitePost>, val total: Int, val totalPages: Int)
internal data class WebsitePlatformDirectory(val platforms: List<StreamingPlatform>, val tvShowsId: Long)

/**
 * mojaloss.stream groups titles by platform with public WordPress categories
 * (`/wp-json/wp/v2/categories`, e.g. /category/netflix/). Membership always comes from the
 * site's `posts?categories=` answers; this file only recognizes which category slugs name a
 * streaming service. A platform appears only when the site reports at least one post.
 */
internal object WebsitePlatforms {
    private const val API = "https://www.mojaloss.stream/wp-json/wp/v2/"
    const val PAGE_SIZE = 20
    private val json = Json { ignoreUnknownKeys = true }

    /** Category slugs that name a streaming service on the site (identity only, not membership). */
    val PLATFORM_SLUGS = setOf(
        "netflix", "prime", "apple", "disney", "hbo", "hulu", "paramount", "peacock", "hotstar",
        "zee5", "sonyliv", "altbalaji", "mxplayer", "voot", "hoichoi", "cruncyroll", "crunchyroll", "showtime",
    )

    /** Only platforms with at least one title that matched the signed-in library are shown. */
    fun visiblePlatforms(platforms: List<StreamingPlatform>, matched: Map<Long, Int>): List<StreamingPlatform> =
        platforms.filter { (matched[it.id] ?: 0) > 0 }

    fun categoriesUrl() = API + "categories?per_page=100&_fields=id,count,name,slug,parent"

    fun postsUrl(platformId: Long, tvShowsId: Long, kind: MediaKind, page: Int): String {
        require(platformId > 0 && tvShowsId > 0 && page >= 1)
        val filter = if (kind == MediaKind.SERIES) "categories%5Bterms%5D=$platformId%2C$tvShowsId&categories%5Boperator%5D=AND"
            else "categories=$platformId&categories_exclude=$tvShowsId"
        return API + "posts?$filter&per_page=$PAGE_SIZE&page=$page&orderby=date&order=desc&_fields=id,title"
    }

    fun parseCategories(body: String): List<WebsiteCategory> =
        (json.parseToJsonElement(body) as JsonArray).mapNotNull { element ->
            val o = element as? JsonObject ?: return@mapNotNull null
            val id = o.long("id") ?: return@mapNotNull null
            val name = o.text("name")?.let { Jsoup.parse(it).text().trim() }?.takeIf { it.isNotBlank() && it.length <= 80 } ?: return@mapNotNull null
            WebsiteCategory(id, name, o.text("slug") ?: return@mapNotNull null, o.int("count") ?: 0, o.long("parent") ?: 0)
        }

    fun directory(categories: List<WebsiteCategory>): WebsitePlatformDirectory? {
        val tv = categories.firstOrNull { it.slug == "tv-shows" && it.parent == 0L } ?: return null
        val platforms = categories.filter { it.parent == 0L && it.slug in PLATFORM_SLUGS && it.count >= 1 }
            .distinctBy { it.id }.sortedByDescending { it.count }
            .map { StreamingPlatform(it.id, it.name, it.slug, it.count) }
        return WebsitePlatformDirectory(platforms, tv.id)
    }

    /** Post titles look like `Name (2024)` for movies and `Name (2024-)` for series. */
    fun parsePosts(body: String, total: Int, totalPages: Int): WebsitePostPage {
        val posts = (json.parseToJsonElement(body) as JsonArray).mapNotNull { element ->
            val rendered = (element as? JsonObject)?.get("title")?.jsonObject?.text("rendered") ?: return@mapNotNull null
            post(Jsoup.parse(rendered).text())
        }
        require(posts.size <= PAGE_SIZE) { "Unexpected platform page" }
        return WebsitePostPage(posts, total, totalPages)
    }

    fun post(label: String): WebsitePost? {
        val clean = label.trim().takeIf { it.isNotEmpty() && it.length <= 512 } ?: return null
        val year = Regex("\\s*\\((\\d{4})(?:[-–]\\d{0,4})?\\)\\s*$").find(clean)
        val name = if (year == null) clean else clean.substring(0, year.range.first).trim()
        return name.takeIf { it.isNotEmpty() }?.let { WebsitePost(it, year?.groupValues?.get(1)?.toInt()) }
    }

    fun fetchDirectory(): WebsitePlatformDirectory? = get(categoriesUrl()).let { (body, _) -> directory(parseCategories(checkNotNull(body))) }

    fun fetchPosts(platformId: Long, tvShowsId: Long, kind: MediaKind, page: Int): WebsitePostPage {
        val (body, headers) = get(postsUrl(platformId, tvShowsId, kind, page), allowBadPage = true)
        // WordPress answers 400 for a page past the end.
        if (body == null) return WebsitePostPage(emptyList(), 0, 0)
        val total = headers["X-WP-Total"]?.toIntOrNull() ?: 0
        val pages = headers["X-WP-TotalPages"]?.toIntOrNull() ?: 0
        return parsePosts(body, total, pages)
    }

    /** Public JSON only: no user token or cookies; no redirects. Call from an IO dispatcher. */
    private fun get(url: String, allowBadPage: Boolean = false): Pair<String?, Map<String, String>> {
        val connection = URI(url).toURL().openConnection() as HttpsURLConnection
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 15_000; connection.readTimeout = 15_000
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty("User-Agent", "MojaLoss-Android")
        try {
            val code = connection.responseCode
            if (allowBadPage && code == 400) return null to emptyMap()
            check(code == 200) { "Platforms unavailable" }
            check(connection.contentType?.contains("json", true) == true) { "Unexpected platform response" }
            val body = connection.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(8192)
                while (true) { val n = input.read(buf); if (n < 0) break; require(out.size() + n <= 1_048_576); out.write(buf, 0, n) }
                out.toString(Charsets.UTF_8.name())
            }
            val headers = listOf("X-WP-Total", "X-WP-TotalPages").mapNotNull { k -> connection.getHeaderField(k)?.let { k to it } }.toMap()
            return body to headers
        } finally { connection.disconnect() }
    }

    private fun JsonObject.text(k: String) = this[k]?.jsonPrimitive?.contentOrNull
    private fun JsonObject.long(k: String) = this[k]?.jsonPrimitive?.longOrNull
    private fun JsonObject.int(k: String) = this[k]?.jsonPrimitive?.intOrNull
}
