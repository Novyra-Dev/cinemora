package org.cinemora
import org.cinemora.core.data.SortOrder
import org.cinemora.core.data.ViewInfo
import org.cinemora.core.data.WatchFilter
import org.cinemora.core.data.applyView
import org.cinemora.core.database.MediaItemEntity
import org.cinemora.core.database.MediaType
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryViewTest {
    private val a = MediaItemEntity(1, MediaType.MOVIE, "b movie", releaseYear = 2001, genres = "Drama, Crime", addedAt = 10)
    private val b = MediaItemEntity(2, MediaType.MOVIE, "A movie", releaseYear = 1999, genres = "Drama", addedAt = 30)
    private val c = MediaItemEntity(3, MediaType.MOVIE, "C movie", releaseYear = null, genres = "", addedAt = 20)
    private val all = listOf(a, b, c)
    private val info = ViewInfo(watched = setOf(2L), withVideo = setOf(1L, 2L), ratings = mapOf(1L to 3f, 3L to 4.5f))
    private fun ids(sort: SortOrder, filter: WatchFilter = WatchFilter.ALL, genre: String? = null) =
        applyView(all, genre, filter, sort, info).map { it.id }

    @Test fun sorts() {
        assertEquals(listOf(2L, 3L, 1L), ids(SortOrder.ADDED))
        assertEquals(listOf(2L, 1L, 3L), ids(SortOrder.TITLE))
        assertEquals(listOf(1L, 2L, 3L), ids(SortOrder.YEAR_NEW))
        assertEquals(listOf(2L, 1L, 3L), ids(SortOrder.YEAR_OLD))
        assertEquals(listOf(3L, 1L, 2L), ids(SortOrder.RATING))
    }
    @Test fun watchFilters() {
        assertEquals(listOf(2L), ids(SortOrder.ADDED, WatchFilter.WATCHED))
        assertEquals(listOf(3L, 1L), ids(SortOrder.ADDED, WatchFilter.UNWATCHED))
        assertEquals(listOf(2L, 1L), ids(SortOrder.ADDED, WatchFilter.HAS_VIDEO))
    }
    @Test fun genreAndFilterCombine() {
        assertEquals(listOf(1L), ids(SortOrder.ADDED, WatchFilter.UNWATCHED, "Crime"))
    }
}
