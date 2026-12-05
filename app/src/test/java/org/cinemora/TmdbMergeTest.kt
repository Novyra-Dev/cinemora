package org.cinemora
import org.cinemora.core.database.MediaItemEntity
import org.cinemora.core.database.MediaType
import org.cinemora.core.tmdb.TmdbMerge
import org.cinemora.core.tmdb.TmdbMeta
import org.junit.Assert.assertEquals
import org.junit.Test

class TmdbMergeTest {
    private val meta = TmdbMeta(1, "New Title", "New overview", 2020, null, null, listOf("Drama"))

    @Test fun firstImportFillsEverything() {
        val r = TmdbMerge.merge(MediaItemEntity(type = MediaType.MOVIE, title = "mine"), meta, refresh = false)
        assertEquals("New Title", r.title); assertEquals("New overview", r.description)
        assertEquals(2020, r.releaseYear); assertEquals("Drama", r.genres); assertEquals(1L, r.tmdbId)
        assertEquals("New Title", r.originalTitle)
    }
    @Test fun refreshKeepsUserEditedTitleAndDescription() {
        val cur = MediaItemEntity(type = MediaType.MOVIE, title = "My Title", description = "My text",
            originalTitle = "Old Title", originalDescription = "Old overview")
        val r = TmdbMerge.merge(cur, meta, refresh = true)
        assertEquals("My Title", r.title); assertEquals("My text", r.description)
        assertEquals("New Title", r.originalTitle)
    }
    @Test fun refreshUpdatesUntouchedFields() {
        val cur = MediaItemEntity(type = MediaType.MOVIE, title = "Old Title", description = "Old overview",
            originalTitle = "Old Title", originalDescription = "Old overview")
        val r = TmdbMerge.merge(cur, meta, refresh = true)
        assertEquals("New Title", r.title); assertEquals("New overview", r.description)
    }
    @Test fun refreshKeepsExistingYearAndGenres() {
        val cur = MediaItemEntity(type = MediaType.MOVIE, title = "T", releaseYear = 1999, genres = "Action")
        val r = TmdbMerge.merge(cur, meta, refresh = true)
        assertEquals(1999, r.releaseYear); assertEquals("Action", r.genres)
    }
}
