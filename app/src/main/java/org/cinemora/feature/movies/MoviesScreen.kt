package org.cinemora.feature.movies
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import org.cinemora.core.data.WatchFilter
import org.cinemora.core.designsystem.EmptyState
import org.cinemora.core.designsystem.LibraryControls
import org.cinemora.core.designsystem.PosterCard
import org.cinemora.core.designsystem.ScreenHeader
import org.cinemora.core.designsystem.SearchField
import androidx.compose.material.icons.filled.Movie
import java.io.File

@Composable
fun MoviesScreen(onOpen: (Long) -> Unit, vm: MoviesViewModel = hiltViewModel()) {
    val shown by vm.movies.collectAsState()
    val genres by vm.genres.collectAsState()
    val q by vm.query.collectAsState()
    val g by vm.genre.collectAsState()
    val filter by vm.filter.collectAsState()
    val sort by vm.sort.collectAsState()
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = { FloatingActionButton(onClick = { onOpen(0) }) { Icon(Icons.Filled.Add, "Add movie") } }
    ) { pad ->
        Column(Modifier.padding(pad)) {
            ScreenHeader("Movies")
            SearchField(q, { vm.query.value = it }, "Search movies", Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            if (genres.isNotEmpty()) LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(genres) { name ->
                    FilterChip(selected = g == name, onClick = { vm.genre.value = if (g == name) null else name }, label = { Text(name) })
                }
            }
            LibraryControls(filter, { vm.filter.value = it }, sort, { vm.sort.value = it }, shown.size)
            if (shown.isEmpty()) {
                val filtered = filter != WatchFilter.ALL || g != null || q.isNotBlank()
                EmptyState(
                    Icons.Filled.Movie, if (filtered) "Nothing matches these filters" else "No movies yet", Modifier.fillMaxSize(),
                    hint = if (filtered) "Try a different search or clear the filters." else "Tap + to add your first movie."
                )
            }
            else LazyVerticalGrid(
                GridCells.Adaptive(110.dp), contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(shown, key = { it.id }) { m -> PosterCard(m, { onOpen(m.id) }) }
            }
        }
    }
}
