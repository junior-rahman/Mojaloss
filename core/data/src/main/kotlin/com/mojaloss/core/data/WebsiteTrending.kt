package com.mojaloss.core.data

import com.mojaloss.core.model.MediaKind
import org.jsoup.Jsoup
import java.net.URI
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

internal data class WebsiteTrend(val rank: Int, val name: String, val year: Int?, val kind: MediaKind)

internal object WebsiteTrending {
    const val URL = "https://www.mojaloss.stream/trending/"
    fun supported(server: String): Boolean = runCatching {
        URI(server).host.equals("www.mojaloss.stream", true)
    }.getOrDefault(false)
    /** Public HTML only: no user token, cookies or authenticated client is used. */
    fun fetch(): List<WebsiteTrend> {
        val connection = URI(URL).toURL().openConnection() as HttpsURLConnection
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 15_000; connection.readTimeout = 15_000
        connection.setRequestProperty("Accept", "text/html")
        try {
            check(connection.responseCode == 200) { "Trending page unavailable" }
            check(connection.contentType?.startsWith("text/html", true) == true) { "Unexpected Trending response" }
            val bytes = connection.inputStream.use { it.readBytesBounded(1_048_576) }
            return parse(bytes.toString(Charsets.UTF_8))
        } finally { connection.disconnect() }
    }
    fun parse(html: String): List<WebsiteTrend> {
        require(html.length <= 1_048_576)
        val rows = Jsoup.parse(html, URL).select("#listView .list-item")
        require(rows.isNotEmpty() && rows.size <= 100) { "Trending page layout changed" }
        val result = rows.map { row ->
            val rank = row.selectFirst(".list-rank")?.text()?.trim()?.toIntOrNull()
                ?.takeIf { it in 1..100 } ?: error("Missing rank")
            val link = row.selectFirst(".list-title a") ?: error("Missing title")
            val target = URI(link.absUrl("href"))
            require(target.scheme == "https" && target.host.equals("www.mojaloss.stream", true))
            val label = link.text().trim().takeIf { it.isNotBlank() && it.length <= 512 } ?: error("Missing title")
            val year = Regex("\\s*\\((\\d{4})(?:[-–]\\d{0,4})?\\)\\s*$").find(label)
            val kind = when {
                row.select(".badge.movie").isNotEmpty() -> MediaKind.MOVIE
                row.select(".badge.tv").isNotEmpty() -> MediaKind.SERIES
                else -> error("Missing media type")
            }
            WebsiteTrend(rank, if (year == null) label else label.substring(0, year.range.first).trim(),
                year?.groupValues?.get(1)?.toInt(), kind)
        }
        require(result.map { it.rank }.distinct().size == result.size)
        return result.sortedBy { it.rank }
    }
    fun name(value: String): String = value.lowercase(Locale.ROOT).replace(Regex("[\\p{P}\\p{Z}\\s]+"), "").trim()
    private fun java.io.InputStream.readBytesBounded(limit: Int): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val read = read(buffer)
            if (read < 0) break
            require(output.size() + read <= limit) { "Trending response too large" }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }
}
