package org.cinemora.core.tmdb
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.cinemora.core.database.MediaItemEntity
import org.cinemora.core.database.MediaType
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

data class TmdbMeta(
    val id: Long, val title: String, val overview: String?, val year: Int?,
    val posterUrl: String?, val thumbUrl: String?, val genres: List<String>
)

@Serializable private data class Genre(val name: String)
@Serializable private data class Dto(
    val id: Long, val title: String? = null, val name: String? = null, val overview: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    val genres: List<Genre> = emptyList()
)
@Serializable private data class SearchResponse(val results: List<Dto> = emptyList())

private fun Dto.toMeta() = TmdbMeta(
    id, title ?: name ?: "", overview?.ifBlank { null },
    (releaseDate ?: firstAirDate)?.take(4)?.toIntOrNull(),
    posterPath?.let { "https://image.tmdb.org/t/p/w500$it" },
    posterPath?.let { "https://image.tmdb.org/t/p/w185$it" },
    genres.map { it.name }
)

@Singleton
class TmdbClient @Inject constructor(private val settings: TmdbSettings) {
    private val json = Json { ignoreUnknownKeys = true }
    private fun seg(t: MediaType) = if (t == MediaType.MOVIE) "movie" else "tv"

    suspend fun search(type: MediaType, query: String): List<TmdbMeta> =
        json.decodeFromString<SearchResponse>(get("/search/${seg(type)}", mapOf("query" to query, "include_adult" to "false")))
            .results.map { it.toMeta() }

    suspend fun details(type: MediaType, id: Long): TmdbMeta =
        json.decodeFromString<Dto>(get("/${seg(type)}/$id", emptyMap())).toMeta()

    private suspend fun get(path: String, params: Map<String, String>): String = withContext(Dispatchers.IO) {
        val key = settings.apiKey
        if (key.isBlank()) error("Add your TMDB API key in Settings first")
        val v4 = key.startsWith("eyJ")
        // v4 read tokens are JWTs (start with "eyJ") sent as Bearer; anything else is a v3 api_key value.
        val all = params + ("language" to settings.language) + (if (!v4) mapOf("api_key" to key) else emptyMap())
        val q = all.entries.joinToString("&") { "${it.key}=${Uri.encode(it.value)}" }
        val c = URL("https://api.themoviedb.org/3$path?$q").openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000; c.readTimeout = 15_000
            if (v4) c.setRequestProperty("Authorization", "Bearer $key")
            when (c.responseCode) {
                200 -> c.inputStream.bufferedReader().readText()
                401 -> error("Invalid TMDB API key")
                404 -> error("Not found on TMDB")
                429 -> error("Too many requests to TMDB, try again in a moment")
                else -> error("TMDB error ${c.responseCode}")
            }
        } finally { c.disconnect() }
    }
}

/** TMDB data is not user data: imported originals are stored separately, and a refresh never overwrites user edits. */
object TmdbMerge {
    fun merge(c: MediaItemEntity, m: TmdbMeta, refresh: Boolean): MediaItemEntity {
        fun edited(cur: String?, orig: String?) = refresh && !cur.isNullOrBlank() && cur != orig
        return c.copy(
            tmdbId = m.id, originalTitle = m.title, originalDescription = m.overview,
            title = if (edited(c.title, c.originalTitle)) c.title else m.title.ifBlank { c.title },
            description = if (edited(c.description, c.originalDescription)) c.description else m.overview ?: c.description,
            releaseYear = if (refresh && c.releaseYear != null) c.releaseYear else m.year ?: c.releaseYear,
            genres = if (refresh && c.genres.isNotBlank()) c.genres else m.genres.joinToString(", ").ifEmpty { c.genres }
        )
    }
}
