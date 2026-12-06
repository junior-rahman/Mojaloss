package com.mojaloss.core.data

import com.mojaloss.core.model.*
import java.util.UUID

// Reconstructed from preserved 0.1.10 bytecode; not recovered original source.
internal fun normalizeCatalogQuery(query: CatalogQuery): CatalogQuery = query.copy(
    search = query.search.trim().take(512),
    parentId = query.parentId?.trim()?.takeIf { it.isNotEmpty() }?.let { UUID.fromString(it).toString() },
    personId = query.personId?.trim()?.takeIf { it.isNotEmpty() }?.let { UUID.fromString(it).toString() },
    filter = query.filter.copy(
        genres = query.filter.canonicalGenres().toSet(),
        sort = query.filter.sort.takeIf { it in setOf("Title", "Release newest", "Recently added") } ?: "Release newest"
    )
)

internal fun catalogQueryKey(query: CatalogQuery): String {
    val normalized = normalizeCatalogQuery(query)
    if (normalized == CatalogQuery()) return HOME_CATALOG_QUERY_KEY
    val genres = normalized.filter.canonicalGenres()
    val common = listOf(normalized.destination.name, normalized.filter.kind?.name.orEmpty(),
        normalized.filter.year?.toString().orEmpty(), normalized.filter.sort, normalized.search)
    if (genres.size > 1 || normalized.personId != null) {
        val identity = common + normalized.parentId.orEmpty() + normalized.personId.orEmpty() + genres.size.toString() + genres
        return "catalog-query-v4-genres-person|" + identity.lengthEncoded()
    }
    val parts = listOf(common[0], common[1], genres.singleOrNull().orEmpty()) + common.drop(2)
    val version = when {
        normalized.filter.sort == "Release newest" -> "catalog-query-v3-release-year|"
        normalized.destination == Destination.HOME || normalized.parentId != null -> "catalog-query-v2|"
        else -> "catalog-query-v1|"
    }
    val identity = if (version == "catalog-query-v1|") parts else parts + normalized.parentId.orEmpty()
    return version + identity.lengthEncoded()
}

private fun List<String>.lengthEncoded(): String = joinToString("|") { "${it.length}:$it" }

internal fun validatedCatalogGenres(filter: BrowseFilter): List<String> = filter.canonicalGenres().also { genres ->
    require(genres.size <= 60 && genres.all(::isSupportedFilterGenre) && genres.sumOf { it.length } <= 2048) {
        "The genre selection cannot be sent to this server."
    }
}
