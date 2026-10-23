package com.mojaloss.core.model

/** A streaming-platform category published by the mojaloss.stream website (WordPress category). */
data class StreamingPlatform(val id: Long, val name: String, val slug: String, val count: Int)

/** One page of a platform's titles that matched a unique item in the signed-in library. */
data class StreamingPlatformPage(val titles: List<MediaTitle>, val nextPage: Int?, val total: Int)

data class StreamingPlatformsState(
    val status: ContentStatus = ContentStatus.LOADING,
    val platforms: List<StreamingPlatform> = emptyList(),
)

data class StreamingPlatformTitlesState(
    val platformId: Long? = null,
    val kind: MediaKind = MediaKind.MOVIE,
    val status: ContentStatus = ContentStatus.LOADING,
    val titles: List<MediaTitle> = emptyList(),
    val nextPage: Int? = null,
    val total: Int = 0,
    val loadingMore: Boolean = false,
    val message: String? = null,
)
