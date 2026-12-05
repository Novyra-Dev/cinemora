package org.cinemora.feature.lists
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.cinemora.core.database.*
import org.cinemora.core.designsystem.EmptyState
import org.cinemora.core.designsystem.PosterCard
import org.cinemora.core.designsystem.ScreenHeader
import androidx.compose.material.icons.filled.Bookmarks
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MyListViewModel @Inject constructor(private val dao: ListsDao) : ViewModel() {
    val selected = MutableStateFlow<Long?>(null)
    init { viewModelScope.launch { dao.ensureSystemLists() } }
    val collections = dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val current = combine(collections, selected) { cs, s -> cs.firstOrNull { it.id == s } ?: cs.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val shown = current.flatMapLatest { c -> if (c == null) flowOf(emptyList()) else dao.observeItems(c.id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun create(name: String) { if (name.isNotBlank()) viewModelScope.launch { selected.value = dao.insert(CollectionEntity(name = name.trim())) } }
    fun delete(c: CollectionEntity) { if (c.kind == "CUSTOM") viewModelScope.launch { dao.deleteCollection(c); selected.value = null } }
}

@Composable
fun MyListScreen(onOpen: (MediaItemEntity) -> Unit, vm: MyListViewModel = hiltViewModel()) {
    val cols by vm.collections.collectAsState()
    val cur by vm.current.collectAsState()
    val shown by vm.shown.collectAsState()
    var creating by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("My List") {
            if (cur?.kind == "CUSTOM") IconButton({ deleting = true }) { Icon(Icons.Filled.Delete, "Delete list") }
        }
        LazyRow(contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(cols, key = { it.id }) { c -> FilterChip(cur?.id == c.id, { vm.selected.value = c.id }, { Text(c.name) }) }
            item { AssistChip({ creating = true }, { Text("+ New list") }) }
        }
        if (shown.isEmpty()) EmptyState(Icons.Filled.Bookmarks, "Nothing here yet", Modifier.fillMaxSize(), hint = "Open a movie or series and add it to this list.")
        else LazyVerticalGrid(GridCells.Adaptive(110.dp), contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(shown, key = { it.id }) { m -> PosterCard(m, { onOpen(m) }) }
        }
    }
    if (creating) AlertDialog(
        onDismissRequest = { creating = false }, title = { Text("New list") },
        text = { OutlinedTextField(newName, { newName = it }, singleLine = true, label = { Text("Name") }) },
        confirmButton = { TextButton({ vm.create(newName); newName = ""; creating = false }, enabled = newName.isNotBlank()) { Text("Create") } },
        dismissButton = { TextButton({ creating = false }) { Text("Cancel") } }
    )
    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false }, title = { Text("Delete list?") },
        text = { Text("Only the list is removed. The movies and series stay in your library.") },
        confirmButton = { TextButton({ cur?.let(vm::delete); deleting = false }) { Text("Delete") } },
        dismissButton = { TextButton({ deleting = false }) { Text("Cancel") } }
    )
}
