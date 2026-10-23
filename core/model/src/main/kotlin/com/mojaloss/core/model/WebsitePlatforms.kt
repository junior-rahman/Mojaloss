package com.mojaloss.core.model

/** A streaming-platform category published by the mojaloss.stream website (WordPress category). */
data class StreamingPlatform(val id: Long, val name: String, val slug: String, val count: Int)

/** One page of a platform's titles that matched a unique item in the signed-in library. */
data class StreamingPlatformPage(val titles: List<MediaTitle>, val nextPage: Int?, val total: Int)

data class StreamingPlatformsState(
    val status: ContentStatus = ContentStatus.LOADING,
    val platforms: List<StreamingPlatform> = emptyList(),
)

/** Both kinds load independently so "All" can merge them; lists keep website post order (newest post first). */
data class StreamingPlatformTitlesState(
    val platformId: Long? = null,
    val status: ContentStatus = ContentStatus.LOADING,
    val movies: List<MediaTitle> = emptyList(),
    val series: List<MediaTitle> = emptyList(),
    val moviesNext: Int? = 1,
    val seriesNext: Int? = 1,
    val loadingMore: Boolean = false,
    val message: String? = null,
)

enum class PlatformSort(val label: String) {
    LATEST_RELEASE("Latest release"), RECENTLY_ADDED("Recently added"), TITLE("Title A–Z"), RATING("Rating"),
}

data class PlatformFilter(
    val kind: MediaKind? = null,
    val genre: String? = null,
    val yearFrom: Int? = null,
    val yearTo: Int? = null,
    val sort: PlatformSort = PlatformSort.LATEST_RELEASE,
) {
    val isDefault: Boolean get() = this == PlatformFilter()
}

fun MediaTitle.genreList(): List<String> = genre.split(" / ").map { it.trim() }.filter { it.isNotEmpty() }

/** Genres actually present in the loaded titles (never a fixed list). */
fun platformGenres(titles: List<MediaTitle>): List<String> = titles.flatMap { it.genreList() }.distinct().sorted()

/** True when rating sort is meaningful (any loaded title has a server rating). */
fun hasRatings(titles: List<MediaTitle>): Boolean = titles.any { it.communityRating != null }

/**
 * Filters and sorts titles. Input order = website post date, newest first, which is the
 * "Recently added" order. "Latest release" uses Jellyfin PremiereDate, then ProductionYear;
 * titles with no date go last.
 */
fun applyPlatformFilter(state: StreamingPlatformTitlesState, filter: PlatformFilter): List<MediaTitle> {
    val source = when (filter.kind) {
        MediaKind.MOVIE -> state.movies
        MediaKind.SERIES -> state.series
        else -> interleave(state.movies, state.series)
    }
    val filtered = source.distinctBy { it.id }.filter { t ->
        (filter.genre == null || filter.genre in t.genreList()) &&
            (filter.yearFrom == null || (t.year ?: Int.MIN_VALUE) >= filter.yearFrom) &&
            (filter.yearTo == null || (t.year ?: Int.MAX_VALUE) <= filter.yearTo)
    }
    return when (filter.sort) {
        PlatformSort.RECENTLY_ADDED -> filtered
        PlatformSort.TITLE -> filtered.sortedBy { it.title.lowercase() }
        PlatformSort.RATING -> filtered.sortedWith(compareByDescending<MediaTitle, Float?>(nullsFirst()) { it.communityRating })
        PlatformSort.LATEST_RELEASE -> filtered.sortedWith(compareByDescending<MediaTitle, Long?>(nullsFirst()) {
            it.releaseEpochDay ?: it.year?.let { y -> java.time.LocalDate.of(y, 1, 1).toEpochDay() }
        })
    }
}

private fun <T> interleave(a: List<T>, b: List<T>): List<T> {
    val out = ArrayList<T>(a.size + b.size)
    for (i in 0 until maxOf(a.size, b.size)) { a.getOrNull(i)?.let(out::add); b.getOrNull(i)?.let(out::add) }
    return out
}

/** A library-matched post from mojaloss.stream's public "today" feed. */
data class SiteTodayEntry(val title: MediaTitle, val episodeLabel: String?, val isNew: Boolean, val fourKAdded: Boolean)
data class SiteTodayState(val status: ContentStatus = ContentStatus.LOADING, val entries: List<SiteTodayEntry> = emptyList(), val message: String? = null) {
    /** New today: episodes and movies flagged new. */
    val newToday: List<SiteTodayEntry> get() = entries.filter { it.isNew || it.episodeLabel != null }.distinctBy { it.title.id }
    val upgradedTo4k: List<SiteTodayEntry> get() = entries.filter { it.fourKAdded }.distinctBy { it.title.id }
    fun badgeFor(titleId: String): SiteTodayEntry? = entries.firstOrNull { it.title.id == titleId }
}
