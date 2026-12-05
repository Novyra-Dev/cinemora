package org.cinemora.core.database
import androidx.room.*

enum class MediaType { MOVIE, SERIES }
enum class SourceMode { REFERENCE, MANAGED }
enum class SourceStatus { OK, MISSING, PERMISSION_LOST }

/** User-editable data. Original TMDB values are kept in the original* columns so a refresh never overwrites edits. */
@kotlinx.serialization.Serializable
@Entity(tableName = "media_item")
data class MediaItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: MediaType,
    val title: String,
    val description: String? = null,
    val releaseYear: Int? = null,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val tmdbId: Long? = null,
    val genres: String = "", // comma-separated
    val originalTitle: String? = null,
    val originalDescription: String? = null,
    val addedAt: Long = System.currentTimeMillis()
)

@kotlinx.serialization.Serializable
@Entity(tableName = "movie", foreignKeys = [ForeignKey(MediaItemEntity::class, ["id"], ["mediaId"], onDelete = ForeignKey.CASCADE)])
data class MovieEntity(@PrimaryKey val mediaId: Long, val durationMs: Long? = null)

@kotlinx.serialization.Serializable
@Entity(tableName = "series", foreignKeys = [ForeignKey(MediaItemEntity::class, ["id"], ["mediaId"], onDelete = ForeignKey.CASCADE)])
data class SeriesEntity(@PrimaryKey val mediaId: Long, val status: String? = null)

@kotlinx.serialization.Serializable
@Entity(tableName = "season", foreignKeys = [ForeignKey(SeriesEntity::class, ["mediaId"], ["seriesId"], onDelete = ForeignKey.CASCADE)], indices = [Index("seriesId")])
data class SeasonEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val seriesId: Long, val number: Int)

@kotlinx.serialization.Serializable
@Entity(tableName = "episode", foreignKeys = [ForeignKey(SeasonEntity::class, ["id"], ["seasonId"], onDelete = ForeignKey.CASCADE)], indices = [Index("seasonId")])
data class EpisodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val seasonId: Long, val number: Int, val title: String? = null, val durationMs: Long? = null
)

/** Video file for a movie (ownerType=MOVIE, ownerId=mediaId) or an episode (ownerType=EPISODE). */
@kotlinx.serialization.Serializable
@Entity(tableName = "media_source", indices = [Index("ownerType", "ownerId")])
data class MediaSourceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerType: String, val ownerId: Long,
    val mode: SourceMode, val uri: String,
    val fileName: String, val sizeBytes: Long, val extension: String,
    val status: SourceStatus = SourceStatus.OK
)

@kotlinx.serialization.Serializable
@Entity(tableName = "watch_progress", primaryKeys = ["ownerType", "ownerId"])
data class WatchProgressEntity(
    val ownerType: String, val ownerId: Long,
    val positionMs: Long, val durationMs: Long, val updatedAt: Long = System.currentTimeMillis()
)

@kotlinx.serialization.Serializable
@Entity(tableName = "user_rating", foreignKeys = [ForeignKey(MediaItemEntity::class, ["id"], ["mediaId"], onDelete = ForeignKey.CASCADE)])
data class UserRatingEntity(@PrimaryKey val mediaId: Long, val rating: Float, val updatedAt: Long = System.currentTimeMillis())

/** Manual "watched" mark for a movie (ownerType=MOVIE) or an episode (ownerType=EPISODE), with the date it was marked. */
@kotlinx.serialization.Serializable
@Entity(tableName = "watched", primaryKeys = ["ownerType", "ownerId"])
data class WatchedEntity(val ownerType: String, val ownerId: Long, val watchedAt: Long = System.currentTimeMillis())

/** kind: FAVORITES, WATCH_LATER (system lists) or CUSTOM. */
@kotlinx.serialization.Serializable
@Entity(tableName = "media_collection")
data class CollectionEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val kind: String = "CUSTOM")

@kotlinx.serialization.Serializable
@Entity(
    tableName = "collection_item", primaryKeys = ["collectionId", "mediaId"], indices = [Index("mediaId")],
    foreignKeys = [
        ForeignKey(CollectionEntity::class, ["id"], ["collectionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(MediaItemEntity::class, ["id"], ["mediaId"], onDelete = ForeignKey.CASCADE)
    ]
)
data class CollectionItemEntity(val collectionId: Long, val mediaId: Long, val addedAt: Long = System.currentTimeMillis())
