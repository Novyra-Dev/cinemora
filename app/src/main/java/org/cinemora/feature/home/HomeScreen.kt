package org.cinemora.feature.home
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import org.cinemora.core.database.HomeDao
import org.cinemora.core.database.MediaItemEntity
import org.cinemora.core.designsystem.EmptyState
import org.cinemora.core.designsystem.PosterCard
import org.cinemora.core.designsystem.ScreenHeader
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(dao: HomeDao) : ViewModel() {
    val recent = dao.recent().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val resume = combine(dao.movieProgress(), dao.episodeProgress()) { a, b ->
        (a + b).sortedByDescending { it.ts }.distinctBy { it.item.id }.take(10).map { it.item }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}

@Composable
fun HomeScreen(onOpen: (MediaItemEntity) -> Unit, vm: HomeViewModel = hiltViewModel()) {
    val resume by vm.resume.collectAsState()
    val recent by vm.recent.collectAsState()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item { ScreenHeader("Cinemora", subtitle = "Your cinema. Your library.", logo = true) }
        if (resume.isEmpty() && recent.isEmpty()) item {
            EmptyState(Icons.Filled.Movie, "Your library is empty", Modifier.padding(top = 48.dp), hint = "Add movies or series from the Movies and Series tabs to get started.")
        }
        if (resume.isNotEmpty()) item { Shelf("Continue watching", resume, onOpen) }
        if (recent.isNotEmpty()) item { Shelf("Recently added", recent, onOpen) }
    }
}

@Composable
private fun Shelf(title: String, list: List<MediaItemEntity>, onOpen: (MediaItemEntity) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleMedium)
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(list, key = { it.id }) { m -> PosterCard(m, { onOpen(m) }, Modifier.width(120.dp)) }
        }
    }
}
