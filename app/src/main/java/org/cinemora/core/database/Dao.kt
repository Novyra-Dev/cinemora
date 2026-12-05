package org.cinemora.core.database
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
abstract class MediaDao {
    @Query("SELECT * FROM media_item WHERE type = 'MOVIE' AND title LIKE '%' || :q || '%' ESCAPE '\\' ORDER BY addedAt DESC")
    abstract fun observeMovies(q: String): Flow<List<MediaItemEntity>>
    @Query("SELECT * FROM media_item WHERE id = :id")
    abstract suspend fun getById(id: Long): MediaItemEntity?
    @Query("SELECT * FROM media_item WHERE id = :id")
    abstract fun observeById(id: Long): Flow<MediaItemEntity?>
    @Query("SELECT * FROM media_item ORDER BY id")
    abstract suspend fun allOnce(): List<MediaItemEntity>
    @Insert abstract suspend fun insert(item: MediaItemEntity): Long
    @Insert abstract suspend fun insertMovie(m: MovieEntity)
    @Insert abstract suspend fun insertSeries(m: SeriesEntity)
    @Update abstract suspend fun update(item: MediaItemEntity)
    @Delete abstract suspend fun delete(item: MediaItemEntity)

    @Transaction
    open suspend fun insertSeriesWithItem(item: MediaItemEntity): Long {
        val id = insert(item); insertSeries(SeriesEntity(id)); return id
    }

    @Transaction
    open suspend fun insertMovieWithItem(item: MediaItemEntity): Long {
        val id = insert(item); insertMovie(MovieEntity(id)); return id
    }
}

@Dao
interface WatchProgressDao {
    @Query("SELECT * FROM watch_progress WHERE ownerType = :t") fun observeByType(t: String): Flow<List<WatchProgressEntity>>
    @Upsert suspend fun upsert(p: WatchProgressEntity)
    @Query("SELECT * FROM watch_progress WHERE ownerType = :t AND ownerId = :id")
    suspend fun get(t: String, id: Long): WatchProgressEntity?
    @Query("DELETE FROM watch_progress WHERE ownerType = :t AND ownerId = :id")
    suspend fun remove(t: String, id: Long)
    @Query("DELETE FROM watch_progress WHERE ownerType = 'EPISODE' AND ownerId IN (SELECT e.id FROM episode e WHERE e.seasonId = :seasonId)")
    suspend fun removeForSeason(seasonId: Long)
    @Query("DELETE FROM watch_progress WHERE ownerType = 'EPISODE' AND ownerId IN (SELECT e.id FROM episode e JOIN season s ON e.seasonId = s.id WHERE s.seriesId = :seriesId)")
    suspend fun removeForSeries(seriesId: Long)
}

@Dao
interface MediaSourceDao {
    @Insert suspend fun insert(s: MediaSourceEntity): Long
    @Delete suspend fun delete(s: MediaSourceEntity)
    @Update suspend fun update(s: MediaSourceEntity)
    @Query("SELECT * FROM media_source WHERE id = :id") suspend fun get(id: Long): MediaSourceEntity?
    @Query("SELECT * FROM media_source WHERE ownerType = :t AND ownerId = :id")
    fun observe(t: String, id: Long): Flow<List<MediaSourceEntity>>
    @Query("SELECT * FROM media_source WHERE ownerType = :t AND ownerId = :id")
    suspend fun list(t: String, id: Long): List<MediaSourceEntity>
    @Query("UPDATE media_source SET status = :s WHERE id = :id") suspend fun setStatus(id: Long, s: SourceStatus)
    @Query("SELECT * FROM media_source") suspend fun all(): List<MediaSourceEntity>
}

@Dao
interface WatchedDao {
    @Query("SELECT * FROM watched WHERE ownerType = :t") fun observeByType(t: String): Flow<List<WatchedEntity>>
    @Query("SELECT COUNT(*) FROM watched WHERE ownerType = :t AND ownerId = :id") suspend fun count(t: String, id: Long): Int
    /** Already-watched items keep their original date. */
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun mark(l: List<WatchedEntity>)
    @Query("DELETE FROM watched WHERE ownerType = :t AND ownerId IN (:ids)") suspend fun unmark(t: String, ids: List<Long>)
    @Query("DELETE FROM watched WHERE ownerType = :t AND ownerId = :id") suspend fun remove(t: String, id: Long)
    @Query("DELETE FROM watched WHERE ownerType = 'EPISODE' AND ownerId IN (SELECT e.id FROM episode e WHERE e.seasonId = :seasonId)")
    suspend fun removeForSeason(seasonId: Long)
    @Query("DELETE FROM watched WHERE ownerType = 'EPISODE' AND ownerId IN (SELECT e.id FROM episode e JOIN season s ON e.seasonId = s.id WHERE s.seriesId = :seriesId)")
    suspend fun removeForSeries(seriesId: Long)
}

/** Small id lists that the Movies / Series screens use for their watch filters and sorting. */
@Dao
interface LibraryFilterDao {
    @Query("SELECT ownerId FROM watched WHERE ownerType = 'MOVIE'") fun watchedMovieIds(): Flow<List<Long>>
    @Query("SELECT ownerId FROM media_source WHERE ownerType = 'MOVIE' AND status = 'OK'") fun movieIdsWithVideo(): Flow<List<Long>>
    @Query("""SELECT s.seriesId FROM season s JOIN episode e ON e.seasonId = s.id
              LEFT JOIN watched w ON w.ownerType = 'EPISODE' AND w.ownerId = e.id
              GROUP BY s.seriesId HAVING COUNT(e.id) > 0 AND COUNT(w.ownerId) = COUNT(e.id)""")
    fun watchedSeriesIds(): Flow<List<Long>>
    @Query("""SELECT DISTINCT s.seriesId FROM media_source ms JOIN episode e ON ms.ownerType = 'EPISODE' AND ms.ownerId = e.id
              JOIN season s ON e.seasonId = s.id WHERE ms.status = 'OK'""")
    fun seriesIdsWithVideo(): Flow<List<Long>>
    @Query("SELECT * FROM user_rating") fun ratings(): Flow<List<UserRatingEntity>>
}

@Dao
abstract class SeriesDao {
    @Query("SELECT * FROM media_item WHERE type = 'SERIES' AND title LIKE '%' || :q || '%' ESCAPE '\\' ORDER BY addedAt DESC")
    abstract fun observeSeries(q: String): Flow<List<MediaItemEntity>>
    @Query("SELECT * FROM season WHERE seriesId = :sid ORDER BY number")
    abstract fun observeSeasons(sid: Long): Flow<List<SeasonEntity>>
    @Query("SELECT e.* FROM episode e JOIN season s ON e.seasonId = s.id WHERE s.seriesId = :sid ORDER BY s.number, e.number")
    abstract fun observeEpisodes(sid: Long): Flow<List<EpisodeEntity>>
    @Query("""SELECT ms.* FROM media_source ms JOIN episode e ON ms.ownerType = 'EPISODE' AND ms.ownerId = e.id
              JOIN season s ON e.seasonId = s.id WHERE s.seriesId = :sid ORDER BY s.number, e.number, ms.id""")
    abstract fun observeSources(sid: Long): Flow<List<MediaSourceEntity>>
    @Query("""SELECT ms.* FROM media_source ms JOIN episode e ON ms.ownerType = 'EPISODE' AND ms.ownerId = e.id
              JOIN season s ON e.seasonId = s.id WHERE s.seriesId = :sid ORDER BY s.number, e.number, ms.id""")
    abstract suspend fun sourcesOnce(sid: Long): List<MediaSourceEntity>
    @Query("""SELECT ms.* FROM media_source ms JOIN episode e ON ms.ownerType = 'EPISODE' AND ms.ownerId = e.id
              WHERE e.seasonId = :seasonId""")
    abstract suspend fun sourcesOfSeason(seasonId: Long): List<MediaSourceEntity>
    @Query("SELECT s.seriesId FROM episode e JOIN season s ON e.seasonId = s.id WHERE e.id = :eid")
    abstract suspend fun seriesOfEpisode(eid: Long): Long?
    @Query("SELECT * FROM season WHERE seriesId = :sid") abstract suspend fun seasonsOnce(sid: Long): List<SeasonEntity>
    @Query("SELECT e.* FROM episode e JOIN season s ON e.seasonId = s.id WHERE s.seriesId = :sid") abstract suspend fun episodesOnce(sid: Long): List<EpisodeEntity>
    @Query("SELECT * FROM season") abstract suspend fun allSeasons(): List<SeasonEntity>
    @Query("SELECT * FROM episode") abstract suspend fun allEpisodes(): List<EpisodeEntity>
    @Query("UPDATE episode SET title = :title WHERE id = :id") abstract suspend fun setEpisodeTitle(id: Long, title: String)
    @Insert abstract suspend fun insertSeason(s: SeasonEntity): Long
    @Insert abstract suspend fun insertEpisode(e: EpisodeEntity): Long
    @Delete abstract suspend fun deleteSeason(s: SeasonEntity)
    @Delete abstract suspend fun deleteEpisode(e: EpisodeEntity)
}

@Dao
abstract class ListsDao {
    @Query("SELECT * FROM media_collection ORDER BY CASE kind WHEN 'FAVORITES' THEN 0 WHEN 'WATCH_LATER' THEN 1 ELSE 2 END, name")
    abstract fun observeAll(): Flow<List<CollectionEntity>>
    @Query("SELECT mi.* FROM media_item mi JOIN collection_item ci ON ci.mediaId = mi.id WHERE ci.collectionId = :cid ORDER BY ci.addedAt DESC")
    abstract fun observeItems(cid: Long): Flow<List<MediaItemEntity>>
    @Query("SELECT collectionId FROM collection_item WHERE mediaId = :mid") abstract fun observeMembership(mid: Long): Flow<List<Long>>
    @Query("SELECT rating FROM user_rating WHERE mediaId = :mid") abstract fun observeRating(mid: Long): Flow<Float?>
    @Query("SELECT COUNT(*) FROM media_collection WHERE kind = :k") abstract suspend fun countKind(k: String): Int
    @Insert abstract suspend fun insert(c: CollectionEntity): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) abstract suspend fun add(ci: CollectionItemEntity)
    @Query("DELETE FROM collection_item WHERE collectionId = :cid AND mediaId = :mid") abstract suspend fun remove(cid: Long, mid: Long)
    @Delete abstract suspend fun deleteCollection(c: CollectionEntity)
    @Upsert abstract suspend fun setRating(r: UserRatingEntity)
    @Query("DELETE FROM user_rating WHERE mediaId = :mid") abstract suspend fun clearRating(mid: Long)

    @Transaction
    open suspend fun ensureSystemLists() {
        if (countKind("FAVORITES") == 0) insert(CollectionEntity(name = "Favorites", kind = "FAVORITES"))
        if (countKind("WATCH_LATER") == 0) insert(CollectionEntity(name = "Watch Later", kind = "WATCH_LATER"))
    }
}

data class ProgressItem(@Embedded val item: MediaItemEntity, val ts: Long)

@Dao
interface HomeDao {
    @Query("SELECT * FROM media_item ORDER BY addedAt DESC LIMIT 12") fun recent(): Flow<List<MediaItemEntity>>
    @Query("""SELECT mi.*, wp.updatedAt AS ts FROM watch_progress wp
              JOIN media_item mi ON wp.ownerType = 'MOVIE' AND wp.ownerId = mi.id
              WHERE wp.positionMs * 100 < wp.durationMs * 95
              AND NOT EXISTS (SELECT 1 FROM watched w WHERE w.ownerType = 'MOVIE' AND w.ownerId = wp.ownerId)""")
    fun movieProgress(): Flow<List<ProgressItem>>
    @Query("""SELECT mi.*, wp.updatedAt AS ts FROM watch_progress wp
              JOIN episode e ON wp.ownerType = 'EPISODE' AND wp.ownerId = e.id
              JOIN season s ON e.seasonId = s.id JOIN media_item mi ON mi.id = s.seriesId
              WHERE wp.positionMs * 100 < wp.durationMs * 95
              AND NOT EXISTS (SELECT 1 FROM watched w WHERE w.ownerType = 'EPISODE' AND w.ownerId = wp.ownerId)""")
    fun episodeProgress(): Flow<List<ProgressItem>>
    @Query("SELECT COUNT(*) FROM media_item WHERE type = :t") suspend fun countType(t: String): Int
    @Query("SELECT COUNT(*) FROM episode") suspend fun countEpisodes(): Int
    @Query("SELECT COALESCE(SUM(positionMs), 0) FROM watch_progress") suspend fun watchedMs(): Long
    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM media_source") suspend fun storageBytes(): Long
}

@Dao
abstract class BackupDao {
    @Query("SELECT * FROM media_item") abstract suspend fun items(): List<MediaItemEntity>
    @Query("SELECT * FROM movie") abstract suspend fun movies(): List<MovieEntity>
    @Query("SELECT * FROM series") abstract suspend fun series(): List<SeriesEntity>
    @Query("SELECT * FROM season") abstract suspend fun seasons(): List<SeasonEntity>
    @Query("SELECT * FROM episode") abstract suspend fun episodes(): List<EpisodeEntity>
    @Query("SELECT * FROM media_source") abstract suspend fun sources(): List<MediaSourceEntity>
    @Query("SELECT * FROM watch_progress") abstract suspend fun progress(): List<WatchProgressEntity>
    @Query("SELECT * FROM user_rating") abstract suspend fun ratings(): List<UserRatingEntity>
    @Query("SELECT * FROM media_collection") abstract suspend fun collections(): List<CollectionEntity>
    @Query("SELECT * FROM collection_item") abstract suspend fun collectionItems(): List<CollectionItemEntity>
    @Query("SELECT * FROM watched") abstract suspend fun watched(): List<WatchedEntity>

    @Query("DELETE FROM media_item") abstract suspend fun clearItems()
    @Query("DELETE FROM media_source") abstract suspend fun clearSources()
    @Query("DELETE FROM watch_progress") abstract suspend fun clearProgress()
    @Query("DELETE FROM media_collection") abstract suspend fun clearCollections()
    @Query("DELETE FROM watched") abstract suspend fun clearWatched()
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun putItems(l: List<MediaItemEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun putMovies(l: List<MovieEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun putSeries(l: List<SeriesEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun putSeasons(l: List<SeasonEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun putEpisodes(l: List<EpisodeEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun putSources(l: List<MediaSourceEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun putProgress(l: List<WatchProgressEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun putRatings(l: List<UserRatingEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun putCollections(l: List<CollectionEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun putCollectionItems(l: List<CollectionItemEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun putWatched(l: List<WatchedEntity>)

    @Transaction
    open suspend fun snapshot() = org.cinemora.core.backup.Backup(
        items = items(), movies = movies(), series = series(), seasons = seasons(), episodes = episodes(),
        sources = sources(), progress = progress(), ratings = ratings(), collections = collections(), collectionItems = collectionItems(), watched = watched()
    )

    /** Replaces the whole library with the backup (parents are inserted before children). */
    @Transaction
    open suspend fun restore(b: org.cinemora.core.backup.Backup) {
        clearItems(); clearSources(); clearProgress(); clearCollections(); clearWatched()
        putItems(b.items); putMovies(b.movies); putSeries(b.series); putSeasons(b.seasons); putEpisodes(b.episodes)
        putSources(b.sources); putProgress(b.progress); putRatings(b.ratings)
        putCollections(b.collections); putCollectionItems(b.collectionItems); putWatched(b.watched)
    }
}
