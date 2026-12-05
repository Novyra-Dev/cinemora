package org.cinemora.feature.lists
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.cinemora.core.database.*
import javax.inject.Inject

@HiltViewModel
class ItemExtrasViewModel @Inject constructor(handle: SavedStateHandle, private val dao: ListsDao) : ViewModel() {
    private val id: Long = handle["id"] ?: 0L
    init { viewModelScope.launch { dao.ensureSystemLists() } }
    val collections = dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val member = dao.observeMembership(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val rating = dao.observeRating(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun toggle(cid: Long, isMember: Boolean) {
        viewModelScope.launch { if (isMember) dao.remove(cid, id) else dao.add(CollectionItemEntity(cid, id)) }
    }
    fun setRating(r: Float?) { viewModelScope.launch { if (r == null) dao.clearRating(id) else dao.setRating(UserRatingEntity(id, r)) } }
}

/** Rating (1-5 stars, tap again to clear) and list membership (Favorites, Watch Later, custom lists). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemExtras(vm: ItemExtrasViewModel = hiltViewModel()) {
    val cols by vm.collections.collectAsState()
    val member by vm.member.collectAsState()
    val rating by vm.rating.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Your rating", style = MaterialTheme.typography.titleMedium)
        Row {
            (1..5).forEach { i ->
                val on = (rating ?: 0f) >= i
                IconButton({ vm.setRating(if (rating == i.toFloat()) null else i.toFloat()) }) {
                    Icon(if (on) Icons.Filled.Star else Icons.Filled.StarBorder, "$i stars")
                }
            }
        }
        Text("Lists", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            cols.forEach { c ->
                val m = c.id in member
                FilterChip(m, { vm.toggle(c.id, m) }, { Text(c.name) })
            }
        }
    }
}
