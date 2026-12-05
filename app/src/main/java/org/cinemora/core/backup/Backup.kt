package org.cinemora.core.backup
import kotlinx.serialization.Serializable
import org.cinemora.core.database.*

@Serializable
data class Backup(
    val version: Int = 1,
    val items: List<MediaItemEntity> = emptyList(),
    val movies: List<MovieEntity> = emptyList(),
    val series: List<SeriesEntity> = emptyList(),
    val seasons: List<SeasonEntity> = emptyList(),
    val episodes: List<EpisodeEntity> = emptyList(),
    val sources: List<MediaSourceEntity> = emptyList(),
    val progress: List<WatchProgressEntity> = emptyList(),
    val ratings: List<UserRatingEntity> = emptyList(),
    val collections: List<CollectionEntity> = emptyList(),
    val collectionItems: List<CollectionItemEntity> = emptyList(),
    val watched: List<WatchedEntity> = emptyList()
)
