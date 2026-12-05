package org.cinemora.feature.series
import org.cinemora.feature.movies.genreList
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import org.cinemora.core.data.LibraryRepository
import org.cinemora.core.data.SortOrder
import org.cinemora.core.data.WatchFilter
import org.cinemora.core.data.applyView
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SeriesViewModel @Inject constructor(repo: LibraryRepository) : ViewModel() {
    val query = MutableStateFlow("")
    val genre = MutableStateFlow<String?>(null)
    val filter = MutableStateFlow(WatchFilter.ALL)
    val sort = MutableStateFlow(SortOrder.ADDED)
    private val all = query.flatMapLatest { repo.series(it) }
    val genres = all.map { l -> l.flatMap { it.genreList() }.distinct().sorted() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val movies = combine(all, genre, filter, sort, repo.seriesViewInfo()) { l, g, f, s, info -> applyView(l, g, f, s, info) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}
