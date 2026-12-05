package org.cinemora
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.cinemora.core.backup.Backup
import org.cinemora.core.database.*
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupModelTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test fun roundTrip() {
        val b = Backup(
            items = listOf(MediaItemEntity(1, MediaType.SERIES, "S", genres = "Drama", addedAt = 5)),
            series = listOf(SeriesEntity(1)), seasons = listOf(SeasonEntity(1, 1, 1)),
            episodes = listOf(EpisodeEntity(1, 1, 1, "Pilot")),
            sources = listOf(MediaSourceEntity(1, "EPISODE", 1, SourceMode.MANAGED, "file:///x.mp4", "x.mp4", 10, "mp4")),
            progress = listOf(WatchProgressEntity("EPISODE", 1, 100, 1000, 7)),
            ratings = listOf(UserRatingEntity(1, 4.5f, 9)),
            collections = listOf(CollectionEntity(1, "Favorites", "FAVORITES")),
            collectionItems = listOf(CollectionItemEntity(1, 1, 3)),
            watched = listOf(WatchedEntity("EPISODE", 1, 11))
        )
        assertEquals(b, json.decodeFromString<Backup>(json.encodeToString(b)))
    }
    @Test fun oldBackupWithoutWatchedStillLoads() {
        assertEquals(emptyList<WatchedEntity>(), json.decodeFromString<Backup>("""{"version":1}""").watched)
    }
    @Test fun unknownKeysAreIgnored() {
        assertEquals(1, json.decodeFromString<Backup>("""{"version":1,"future":true}""").version)
    }
}
