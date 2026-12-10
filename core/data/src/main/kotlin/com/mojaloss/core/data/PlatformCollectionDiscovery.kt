package com.mojaloss.core.data

import com.mojaloss.core.model.PlatformCollection
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemDtoQueryResult
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID

internal val PLATFORM_METADATA_TERMS = listOf("Netflix", "HBO", "Max", "Apple", "Prime", "Disney", "Hulu", "Paramount", "Peacock")

internal fun platformMetadataTargets(result: BaseItemDtoQueryResult, limit: Int, requireComplete: Boolean = false): List<PlatformCollection> {
    require(result.startIndex == 0 && result.items.size <= limit && result.totalRecordCount >= result.items.size &&
        (result.items.isNotEmpty() || result.totalRecordCount == 0) &&
        (!requireComplete || result.totalRecordCount == result.items.size)) {
        "The service returned an unexpected platform directory."
    }
    require(result.items.all { it.type in setOf(BaseItemKind.BOX_SET, BaseItemKind.COLLECTION_FOLDER, BaseItemKind.FOLDER) }) {
        "The service returned media instead of a platform directory."
    }
    return validCollectionTargets(result.items, includeFolders = true).filter { it.id != UUID(0, 0).toString() }
}

internal fun mergePlatformTargets(groups: List<List<PlatformCollection>>): List<PlatformCollection> =
    groups.flatten().groupBy { it.id }.values.mapNotNull { versions ->
        if (versions.any { it.id.isBlank() || it.name.isBlank() } ||
            versions.map { normalizedCollectionName(it.name) }.distinct().size != 1) null else versions.first()
    }.sortedWith(compareBy<PlatformCollection> { normalizedCollectionName(it.name) }.thenBy { it.id })

internal fun platformPreviewItems(result: BaseItemDtoQueryResult, limit: Int): List<BaseItemDto> {
    require(result.startIndex == 0 && result.items.size <= limit &&
        result.items.all { it.type in setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES) } &&
        result.items.map { it.id }.distinct().size == result.items.size) {
        "The service returned an unexpected platform preview."
    }
    return releaseOrderedItems(result.items)
}
