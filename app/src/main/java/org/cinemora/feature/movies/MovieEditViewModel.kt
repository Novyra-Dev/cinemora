package org.cinemora.feature.movies
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.cinemora.core.database.MediaSourceEntity
import org.cinemora.core.database.SourceMode
import org.cinemora.core.data.LibraryRepository
import org.cinemora.core.database.MediaItemEntity
import org.cinemora.core.database.MediaType
import javax.inject.Inject
import org.cinemora.core.tmdb.TmdbMerge
import org.cinemora.core.tmdb.TmdbMeta

@HiltViewModel
class MovieEditViewModel @Inject constructor(
    handle: SavedStateHandle, private val repo: LibraryRepository
) : ViewModel() {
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
    private var original: MediaItemEntity? = null
    val sources = repo.sources("MOVIE", id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    var importing by mutableStateOf(false)

    fun addVideo(uri: Uri, mode: SourceMode) {
        viewModelScope.launch {
            importing = true
            try { repo.importVideo(uri, mode, "MOVIE", id) } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { message = "Could not add the video: ${e.message ?: "unknown error"}" }
            finally { importing = false }
        }
    }
    fun removeSource(s: MediaSourceEntity) { viewModelScope.launch { repo.removeSource(s) } }
    fun relink(s: MediaSourceEntity, uri: Uri) {
        viewModelScope.launch {
            try { repo.relinkSource(s, uri); message = "File relinked" } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { message = "Could not relink: ${e.message ?: "unknown error"}" }
        }
    }

    init {
        if (!isNew) viewModelScope.launch {
            repo.refreshStatus("MOVIE", id)
            repo.get(id)?.let {
                original = it; title = it.title; year = it.releaseYear?.toString() ?: ""
                description = it.description ?: ""; genres = it.genres; poster = it.posterPath
                tmdbId = it.tmdbId; origTitle = it.originalTitle; origDesc = it.originalDescription
            }
        }
    }

    fun applyTmdb(m: TmdbMeta, refresh: Boolean) {
        viewModelScope.launch {
            val cur = MediaItemEntity(id = original?.id ?: 0, type = MediaType.MOVIE, title = title,
                description = description.ifBlank { null }, releaseYear = year.toIntOrNull(), genres = genres,
                posterPath = poster, tmdbId = tmdbId, originalTitle = origTitle, originalDescription = origDesc)
            val r = TmdbMerge.merge(cur, m, refresh)
            title = r.title; year = r.releaseYear?.toString() ?: ""; description = r.description ?: ""
            genres = r.genres; tmdbId = r.tmdbId; origTitle = r.originalTitle; origDesc = r.originalDescription
            if (m.posterUrl != null && (!refresh || poster == null)) runCatching { poster = repo.downloadPoster(m.posterUrl) }.onFailure { message = "Could not download the poster" }
        }
    }
    var message by mutableStateOf<String?>(null)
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
                message = if (items.size > 1) "Filled from the first of ${items.size} items. Tap Save to keep it." else "Filled from file. Tap Save to keep it."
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
            val base = original ?: MediaItemEntity(type = MediaType.MOVIE, title = "")
            repo.save(base.copy(
                title = title.trim(), releaseYear = year.toIntOrNull(),
                description = description.ifBlank { null }, genres = genres, posterPath = poster,
                tmdbId = tmdbId, originalTitle = origTitle, originalDescription = origDesc
            ))
            done()
        }
    }

    fun delete(done: () -> Unit) { viewModelScope.launch { original?.let { repo.delete(it) }; done() } }
}
