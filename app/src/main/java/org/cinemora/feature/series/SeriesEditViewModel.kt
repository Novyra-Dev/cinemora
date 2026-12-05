package org.cinemora.feature.series
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.cinemora.core.data.LibraryRepository
import org.cinemora.core.database.*
import javax.inject.Inject
import org.cinemora.core.tmdb.TmdbMerge
import org.cinemora.core.tmdb.TmdbMeta

@HiltViewModel
class SeriesEditViewModel @Inject constructor(handle: SavedStateHandle, private val repo: LibraryRepository) : ViewModel() {
    private val id: Long = handle["id"] ?: 0L
    val isNew = id == 0L
    var title by mutableStateOf("")
    var year by mutableStateOf("")
    var description by mutableStateOf("")
    var genres by mutableStateOf("")
    var poster by mutableStateOf<String?>(null)
    var tmdbId by mutableStateOf<Long?>(null)
    private var origTitle: String? = null
    private var origDesc: String? = null
    var importing by mutableStateOf(false)
    private var original: MediaItemEntity? = null
    private fun <T> kotlinx.coroutines.flow.Flow<List<T>>.hot() = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val seasons = repo.seasons(id).hot()
    val episodes = repo.episodes(id).hot()
    val sources = repo.episodeSources(id).hot()
    val progress = repo.episodeProgress().hot()

    init {
        if (!isNew) viewModelScope.launch {
            repo.refreshSeriesStatus(id)
            repo.get(id)?.let {
                original = it; title = it.title; year = it.releaseYear?.toString() ?: ""
                description = it.description ?: ""; genres = it.genres; poster = it.posterPath
                tmdbId = it.tmdbId; origTitle = it.originalTitle; origDesc = it.originalDescription
            }
        }
    }

    fun applyTmdb(m: TmdbMeta, refresh: Boolean) {
        viewModelScope.launch {
            val cur = MediaItemEntity(id = original?.id ?: 0, type = MediaType.SERIES, title = title,
                description = description.ifBlank { null }, releaseYear = year.toIntOrNull(), genres = genres,
                posterPath = poster, tmdbId = tmdbId, originalTitle = origTitle, originalDescription = origDesc)
            val r = TmdbMerge.merge(cur, m, refresh)
            title = r.title; year = r.releaseYear?.toString() ?: ""; description = r.description ?: ""
            genres = r.genres; tmdbId = r.tmdbId; origTitle = r.originalTitle; origDesc = r.originalDescription
            if (m.posterUrl != null && (!refresh || poster == null)) runCatching { poster = repo.downloadPoster(m.posterUrl) }.onFailure { message = "Could not download the poster" }
        }
    }
    var message by mutableStateOf<String?>(null)
    private var pendingSeasons: List<org.cinemora.core.importer.ParsedSeason> = emptyList()
    /** Fills the form from a JSON file (the first item if the file has several). Nothing is saved until the user taps Save. */
    fun applyJson(uri: Uri) {
        viewModelScope.launch {
            try {
                val items = org.cinemora.core.importer.ItemJson.parse(repo.readText(uri))
                val p = items.firstOrNull()
                if (p == null) { message = "The file has no items"; return@launch }
                p.title?.let { title = it }
                p.year?.let { year = it.toString() }
                if (p.genres.isNotEmpty()) genres = p.genres.joinToString(", ")
                p.description?.let { description = it }
                val url = p.poster
                var posterFailed = false
                if (url != null && url.startsWith("https://")) runCatching { poster = repo.downloadPoster(url) }.onFailure { posterFailed = true }
                if (p.seasons.isNotEmpty()) pendingSeasons = p.seasons
                val extra = if (p.seasons.isNotEmpty()) " ${p.seasons.size} season(s) with ${p.seasons.sumOf { it.episodes.size }} episode(s) will be added." else ""
                message = (if (items.size > 1) "Filled from the first of ${items.size} items." else "Filled from file.") + extra + " Tap Save to keep it."
                if (posterFailed) message += " The poster could not be downloaded."
            } catch (e: Exception) {
                message = e.message ?: "Could not read the file"
            }
        }
    }
    fun pickPoster(uri: Uri) { viewModelScope.launch { try { poster = repo.importPoster(uri) } catch (e: Exception) { message = "Could not load the image" } } }
    fun save(done: () -> Unit) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val base = original ?: MediaItemEntity(type = MediaType.SERIES, title = "")
            val sid = repo.save(base.copy(title = title.trim(), releaseYear = year.toIntOrNull(),
                description = description.ifBlank { null }, genres = genres, posterPath = poster,
                tmdbId = tmdbId, originalTitle = origTitle, originalDescription = origDesc))
            if (pendingSeasons.isNotEmpty()) { repo.addStructure(sid, pendingSeasons); pendingSeasons = emptyList() }
            done()
        }
    }
    fun delete(done: () -> Unit) { viewModelScope.launch { original?.let { repo.delete(it) }; done() } }

    fun addSeason() { viewModelScope.launch { repo.addSeason(id, (seasons.value.maxOfOrNull { it.number } ?: 0) + 1) } }
    fun addEpisode(seasonId: Long) {
        viewModelScope.launch {
            val n = (episodes.value.filter { it.seasonId == seasonId }.maxOfOrNull { it.number } ?: 0) + 1
            repo.addEpisode(seasonId, n)
        }
    }
    fun deleteSeason(s: SeasonEntity) { viewModelScope.launch { repo.deleteSeason(s) } }
    fun deleteEpisode(e: EpisodeEntity) { viewModelScope.launch { repo.deleteEpisode(e) } }
    fun removeSource(s: MediaSourceEntity) { viewModelScope.launch { repo.removeSource(s) } }
    fun relink(s: MediaSourceEntity, uri: Uri) {
        viewModelScope.launch {
            try { repo.relinkSource(s, uri); message = "File relinked" } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { message = "Could not relink: ${e.message ?: "unknown error"}" }
        }
    }
    fun importFolder(tree: Uri) {
        viewModelScope.launch {
            importing = true
            try { message = repo.importFolder(id, tree).summary() } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { message = "Could not import the folder: ${e.message ?: "unknown error"}" }
            finally { importing = false }
        }
    }
    fun addVideo(uri: Uri, mode: SourceMode, episodeId: Long) {
        viewModelScope.launch {
            importing = true
            try { repo.importVideo(uri, mode, "EPISODE", episodeId) } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { message = "Could not add the video: ${e.message ?: "unknown error"}" }
            finally { importing = false }
        }
    }
}
