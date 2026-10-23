package com.mojaloss.core.model

data class DownloadSeason(val number: Int?, val episodes: List<DownloadItem>) {
    val label: String get() = number?.let { "Season $it" } ?: "Episodes"
}
data class DownloadSeries(val key: String, val name: String, val seasons: List<DownloadSeason>) {
    val episodes: List<DownloadItem> get() = seasons.flatMap { it.episodes }
    val count: Int get() = episodes.size
    val totalBytes: Long get() = episodes.sumOf { it.totalBytes ?: it.bytesDownloaded }
    val readyCount: Int get() = episodes.count { it.ready }
    val activeCount: Int get() = episodes.count { it.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING) }
}
data class DownloadGroups(val series: List<DownloadSeries>, val movies: List<DownloadItem>) {
    val isEmpty: Boolean get() = series.isEmpty() && movies.isEmpty()
}

/** `S1 · E2 · Theseus`; unknown numbers are omitted rather than guessed. */
fun episodeLabel(title: MediaTitle): String = listOfNotNull(
    title.seasonNumber?.let { "S$it" }, title.episodeNumber?.let { "E$it" }, title.title.takeIf { it.isNotBlank() },
).joinToString(" · ")

/**
 * Series → season → episode grouping for the Downloads screen. Episodes group by server
 * seriesId (falling back to the stored series name); legacy rows without a series name show
 * "Unknown series" until metadata is refreshed. Episodes sort by season then episode number.
 */
fun groupDownloads(items: List<DownloadItem>): DownloadGroups {
    val (episodes, others) = items.partition { it.title.kind == MediaKind.EPISODE }
    val series = episodes.groupBy { it.title.seriesId ?: it.title.seriesTitle?.let { n -> "name:$n" } ?: "unknown" }
        .map { (key, rows) ->
            val name = rows.firstNotNullOfOrNull { it.title.seriesTitle?.takeIf(String::isNotBlank) } ?: "Unknown series"
            val seasons = rows.groupBy { it.title.seasonNumber }
                .map { (n, eps) -> DownloadSeason(n, eps.sortedWith(compareBy(nullsLast()) { it: DownloadItem -> it.title.episodeNumber }.thenBy { it.title.title })) }
                .sortedWith(compareBy(nullsLast()) { it.number })
            DownloadSeries(key, name, seasons)
        }.sortedWith(compareBy<DownloadSeries> { it.name == "Unknown series" }.thenBy { it.name.lowercase() })
    return DownloadGroups(series, others.sortedBy { it.title.title.lowercase() })
}
