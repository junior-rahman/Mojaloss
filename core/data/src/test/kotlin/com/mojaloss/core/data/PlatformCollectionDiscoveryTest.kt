package com.mojaloss.core.data

import com.mojaloss.core.model.PlatformCollection
import com.mojaloss.core.model.recognizedPlatforms
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemDtoQueryResult
import org.jellyfin.sdk.model.api.BaseItemKind
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class PlatformCollectionDiscoveryTest {
    @Test fun exactNamedBranchesRemainSeparateAndUnknownWordsDoNotBecomePlatforms() {
        val values = platformMetadataTargets(page(listOf(item(1, "Netflix Movies"), item(2, "Netflix Series"),
            item(3, "Netflix documentaries"), item(4, "Netflix বাংলা"))), 60)
        assertEquals(listOf("Netflix Movies", "Netflix Series"), recognizedPlatforms(values).single().targets.map { it.name })
    }

    @Test fun incompleteMetadataCannotClaimToBeACompleteTargetedSearch() {
        val incomplete = page(listOf(item(1, "Prime Video")), total = 30)
        assertEquals(1, platformMetadataTargets(incomplete, 20).size)
        rejects { platformMetadataTargets(incomplete, 20, requireComplete = true) }
    }

    @Test fun metadataRejectsWrongOffsetsOversizedAndMediaResponses() {
        rejects { platformMetadataTargets(page(listOf(item(1, "Netflix")), start = 1), 60) }
        rejects { platformMetadataTargets(page((1..21).map { item(it, "Netflix") }), 20) }
        rejects { platformMetadataTargets(page(listOf(item(1, "Netflix").copy(type = BaseItemKind.MOVIE))), 60) }
        rejects { platformMetadataTargets(page(emptyList(), total = 5), 60) }
    }

    @Test fun conflictingNamesAndZeroIdsCannotBeAdmittedByMetadataOrMerge() {
        assertTrue(platformMetadataTargets(page(listOf(item(0, "Netflix"))), 60).isEmpty())
        val first = PlatformCollection(UUID(0, 1).toString(), "Netflix")
        assertTrue(mergePlatformTargets(listOf(listOf(first), listOf(first.copy(name = "Hulu")))).isEmpty())
        assertEquals(listOf(first), mergePlatformTargets(listOf(listOf(first), listOf(first.copy(name = " NETFLIX ")))))
    }

    @Test fun previewsRejectContainersDuplicatesAndForeignOffsetsButAllowCountDisabledTotal() {
        val movie = item(1, "A title").copy(type = BaseItemKind.MOVIE)
        assertEquals(listOf(movie), platformPreviewItems(page(listOf(movie), total = 0), 12))
        rejects { platformPreviewItems(page(listOf(movie, movie), total = 0), 12) }
        rejects { platformPreviewItems(page(listOf(item(1, "Netflix"))), 12) }
        rejects { platformPreviewItems(page(listOf(movie), start = 12), 12) }
    }

    private fun item(id: Int, name: String) = BaseItemDto(id = UUID(0, id.toLong()), name = name, type = BaseItemKind.FOLDER)
    private fun page(items: List<BaseItemDto>, total: Int = items.size, start: Int = 0) =
        BaseItemDtoQueryResult(items = items, totalRecordCount = total, startIndex = start)
    private fun rejects(block: () -> Unit) {
        try { block(); fail("Unexpected directory/preview was accepted") } catch (_: IllegalArgumentException) { }
    }
}
