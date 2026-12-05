package org.cinemora.feature.detail
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.cinemora.core.data.LibraryRepository
import org.cinemora.core.database.MediaItemEntity
import javax.inject.Inject

sealed interface DetailState {
    data object Loading : DetailState
    data object Gone : DetailState
    data class Found(val item: MediaItemEntity) : DetailState
}

@HiltViewModel
class DetailViewModel @Inject constructor(handle: SavedStateHandle, private val repo: LibraryRepository) : ViewModel() {
    private val id: Long = handle["id"] ?: 0L
    private fun <T> Flow<List<T>>.hot() = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val state = repo.observeItem(id)
        .map<MediaItemEntity?, DetailState> { if (it == null) DetailState.Gone else DetailState.Found(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DetailState.Loading)

    val movieSources = repo.sources("MOVIE", id).hot()
    val movieProgress = repo.progressOf("MOVIE").hot()
    val seasons = repo.seasons(id).hot()
    val episodes = repo.episodes(id).hot()
    val episodeSources = repo.episodeSources(id).hot()
    val episodeProgress = repo.episodeProgress().hot()
    val movieWatched = repo.watched("MOVIE").hot()
    val episodeWatched = repo.watched("EPISODE").hot()

    fun setMovieWatched(watched: Boolean) { viewModelScope.launch { repo.setWatched("MOVIE", listOf(id), watched) } }
    fun setEpisodesWatched(episodeIds: List<Long>, watched: Boolean) { viewModelScope.launch { repo.setWatched("EPISODE", episodeIds, watched) } }

    init {
        // Marks files as missing / access lost instead of deleting anything (same check the edit screens do).
        viewModelScope.launch {
            repo.refreshStatus("MOVIE", id)
            repo.refreshSeriesStatus(id)
        }
    }
}
