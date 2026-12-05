package org.cinemora.core.data
import org.cinemora.core.database.MediaItemEntity

enum class SortOrder(val label: String) {
    ADDED("Recently added"), TITLE("Title A-Z"), YEAR_NEW("Year: newest"), YEAR_OLD("Year: oldest"), RATING("My rating")
}

/** UNWATCHED means "not finished": for a series, that includes ones you have only started. */
enum class WatchFilter(val label: String) { ALL("All"), UNWATCHED("Unwatched"), WATCHED("Watched"), HAS_VIDEO("Has video") }

/** Ids of finished items, ids that have at least one playable video file, and the user's ratings. */
data class ViewInfo(val watched: Set<Long> = emptySet(), val withVideo: Set<Long> = emptySet(), val ratings: Map<Long, Float> = emptyMap())

/** Filters by genre and watch state, then sorts. Titles are the tie-breaker for every sort. */
fun applyView(items: List<MediaItemEntity>, genre: String?, filter: WatchFilter, sort: SortOrder, info: ViewInfo): List<MediaItemEntity> {
    val filtered = items.filter { item ->
        (genre == null || item.genres.split(",").any { it.trim() == genre }) &&
            when (filter) {
                WatchFilter.ALL -> true
                WatchFilter.UNWATCHED -> item.id !in info.watched
                WatchFilter.WATCHED -> item.id in info.watched
                WatchFilter.HAS_VIDEO -> item.id in info.withVideo
            }
    }
    val byTitle = compareBy<MediaItemEntity, String>(String.CASE_INSENSITIVE_ORDER) { it.title }
    val order: Comparator<MediaItemEntity> = when (sort) {
        SortOrder.ADDED -> compareByDescending<MediaItemEntity> { it.addedAt }.thenByDescending { it.id }
        SortOrder.TITLE -> byTitle
        SortOrder.YEAR_NEW -> compareBy<MediaItemEntity> { it.releaseYear == null }.thenByDescending { it.releaseYear ?: 0 }.then(byTitle)
        SortOrder.YEAR_OLD -> compareBy<MediaItemEntity> { it.releaseYear == null }.thenBy { it.releaseYear ?: 0 }.then(byTitle)
        SortOrder.RATING -> compareBy<MediaItemEntity> { info.ratings[it.id] == null }.thenByDescending { info.ratings[it.id] ?: 0f }.then(byTitle)
    }
    return filtered.sortedWith(order)
}
