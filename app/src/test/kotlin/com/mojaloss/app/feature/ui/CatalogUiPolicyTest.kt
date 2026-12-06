package com.mojaloss.app.feature.ui

import com.mojaloss.core.model.*
import org.junit.Assert.*
import org.junit.Test

class CatalogUiPolicyTest {
    @Test fun catalogScrollIdentityIncludesExactPersonAndCanonicalGenreSet() {
        val base = CatalogQuery(destination = Destination.BROWSE, parentId = "platform", personId = "person-one",
            filter = BrowseFilter(genres = linkedSetOf("Drama", "Comedy")))
        assertEquals(catalogStateKey(base), catalogStateKey(base.copy(filter = base.filter.copy(genres = linkedSetOf("Comedy", "Drama")))))
        assertNotEquals(catalogStateKey(base), catalogStateKey(base.copy(personId = "person-two")))
        assertNotEquals(catalogStateKey(base), catalogStateKey(base.copy(parentId = "other-platform")))
        assertNotEquals(catalogStateKey(base), catalogStateKey(base.copy(filter = base.filter.copy(genres = setOf("Drama")))))
    }

    @Test fun anyGenreMatchesWithinTheOtherAppliedConstraints() {
        val movies = listOf(MediaTitle("drama", "Drama", year = 2025, genre = "Drama / Adventure"),
            MediaTitle("comedy", "Comedy", year = 2025, genre = "Comedy"),
            MediaTitle("old", "Old drama", year = 2024, genre = "Drama"),
            MediaTitle("series", "Comedy series", kind = MediaKind.SERIES, year = 2025, genre = "Comedy"),
            MediaTitle("horror", "Horror", year = 2025, genre = "Horror"))
        val result = filteredTitles(movies, BrowseFilter(kind = MediaKind.MOVIE, genres = setOf("Drama", "Comedy"), year = 2025))
        assertEquals(setOf("drama", "comedy"), result.map { it.id }.toSet())
        assertEquals(5, filteredTitles(movies, BrowseFilter()).size)
    }

    @Test fun facetSelectionRejectsUnrepresentableServerValuesAndBoundsRequestSize() {
        assertTrue(supportedGenreSelection(emptyList()))
        assertTrue(supportedGenreSelection(listOf("Science Fiction", "Drama")))
        assertFalse(supportedGenreSelection(listOf("Drama|Comedy")))
        assertFalse(supportedGenreSelection(listOf("Drama\nComedy")))
        assertFalse(supportedGenreSelection((0..MAX_FILTER_GENRES).map { "Genre $it" }))
        assertFalse(supportedGenreSelection(List(30) { "x".repeat(100) }))
    }

    @Test fun profileInitialsUseOnlyAvailableNameParts() {
        assertEquals("JH", profileInitials(" Juel   Hossain "))
        assertEquals("J", profileInitials("Juel"))
        assertEquals("", profileInitials(" "))
    }
}
