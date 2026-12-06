package com.mojaloss.core.data

import com.mojaloss.core.model.*
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class CatalogQueryIdentityTest {
    @Test fun genreOrderingAndWhitespaceDoNotChangeAnEquivalentQuery() {
        val first = CatalogQuery(Destination.BROWSE, BrowseFilter(genres = linkedSetOf("Drama", "Comedy")))
        val second = first.copy(filter = first.filter.copy(genres = linkedSetOf(" Comedy ", "Drama", "")))
        assertEquals(normalizeCatalogQuery(first), normalizeCatalogQuery(second))
        assertEquals(catalogQueryKey(first), catalogQueryKey(second))
    }

    @Test fun everySetMemberAndPersonIdentityContributesToTheKey() {
        val initial = CatalogQuery(Destination.BROWSE, BrowseFilter(genres = setOf("Drama", "Comedy")), personId = id(1))
        val otherGenre = initial.copy(filter = initial.filter.copy(genres = setOf("Drama", "Thriller")))
        assertEquals(3, listOf(initial, otherGenre, initial.copy(personId = id(2))).map(::catalogQueryKey).distinct().size)
    }

    @Test fun parentYearKindDestinationAndSortNeverLeakBetweenQueries() {
        val first = CatalogQuery(Destination.BROWSE, BrowseFilter(genres = setOf("Drama")), parentId = id(1))
        val queries = listOf(first, first.copy(parentId = id(2)), first.copy(destination = Destination.MY_LIST),
            first.copy(filter = first.filter.copy(year = 2026)), first.copy(filter = first.filter.copy(kind = MediaKind.SERIES)),
            first.copy(filter = first.filter.copy(sort = "Title")))
        assertEquals(queries.size, queries.map(::catalogQueryKey).distinct().size)
    }

    @Test fun separatorCharactersCannotCreateAnIdentityCollision() {
        val first = CatalogQuery(Destination.SEARCH, search = "a|2:bc", personId = id(1))
        val second = first.copy(search = "a", filter = BrowseFilter(genres = setOf("2:bc")))
        assertNotEquals(catalogQueryKey(first), catalogQueryKey(second))
    }

    @Test fun invalidServerFilterSyntaxFailsBeforeRequestConstruction() {
        for (value in listOf("Drama|Comedy", "Drama\nComedy", "x".repeat(129))) {
            try { validatedCatalogGenres(BrowseFilter(genres = setOf(value))); fail("Unsafe genre accepted") }
            catch (_: IllegalArgumentException) { }
        }
        assertEquals(listOf("Comedy", "Drama"), validatedCatalogGenres(BrowseFilter(genres = setOf("Drama", "Comedy"))))
    }

    private fun id(value: Int) = UUID(0, value.toLong()).toString()
}
