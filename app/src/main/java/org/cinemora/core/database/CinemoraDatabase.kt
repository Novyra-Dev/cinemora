package org.cinemora.core.database
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [MediaItemEntity::class, MovieEntity::class, SeriesEntity::class, SeasonEntity::class,
        EpisodeEntity::class, MediaSourceEntity::class, WatchProgressEntity::class, UserRatingEntity::class,
        CollectionEntity::class, CollectionItemEntity::class, WatchedEntity::class],
    version = 2, exportSchema = true
)
abstract class CinemoraDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
    abstract fun watchProgressDao(): WatchProgressDao
    abstract fun mediaSourceDao(): MediaSourceDao
    abstract fun seriesDao(): SeriesDao
    abstract fun listsDao(): ListsDao
    abstract fun homeDao(): HomeDao
    abstract fun backupDao(): BackupDao
    abstract fun watchedDao(): WatchedDao
    abstract fun filterDao(): LibraryFilterDao
}
