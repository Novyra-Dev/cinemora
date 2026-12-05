package org.cinemora.feature.tmdb
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import org.cinemora.core.database.MediaType
import org.cinemora.core.tmdb.*
import javax.inject.Inject

@HiltViewModel
class TmdbViewModel @Inject constructor(val settings: TmdbSettings, private val client: TmdbClient) : ViewModel() {
    var results by mutableStateOf<List<TmdbMeta>>(emptyList())
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    private fun run(block: suspend () -> Unit) {
        viewModelScope.launch {
            loading = true; error = null
            try { block() } catch (e: Exception) { error = e.message ?: "Network error" } finally { loading = false }
        }
    }
    fun search(type: MediaType, q: String) = run {
        results = client.search(type, q.trim()); if (results.isEmpty()) error = "No results"
    }
    fun fetch(type: MediaType, id: Long, done: (TmdbMeta) -> Unit) = run { done(client.details(type, id)) }
}

/** onPick(meta, refresh): refresh=true means "update existing info, keep my edits". */
@Composable
fun TmdbDialog(
    type: MediaType, initialQuery: String, tmdbId: Long?,
    onDismiss: () -> Unit, onPick: (TmdbMeta, Boolean) -> Unit, vm: TmdbViewModel = hiltViewModel()
) {
    var q by remember { mutableStateOf(initialQuery) }
    var idText by remember { mutableStateOf("") }
    val ready = vm.settings.enabled && vm.settings.apiKey.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text("TMDB") },
        confirmButton = { TextButton(onDismiss) { Text("Close") } },
        text = {
            if (!ready) Text("TMDB is off. Turn it on and add your own API key in Settings. Manual entry always works offline.")
            else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(q, { q = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button({ vm.search(type, q) }, enabled = q.isNotBlank() && !vm.loading) { Text("Search") }
                if (vm.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                LazyColumn(Modifier.heightIn(max = 260.dp)) {
                    items(vm.results, key = { it.id }) { r ->
                        Row(Modifier.fillMaxWidth().clickable { vm.fetch(type, r.id) { m -> onPick(m, false) } }.padding(4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(r.thumbUrl, null, Modifier.size(46.dp, 69.dp), contentScale = ContentScale.Crop)
                            Spacer(Modifier.width(8.dp))
                            Column { Text(r.title, maxLines = 2); r.year?.let { Text("$it", style = MaterialTheme.typography.labelSmall) } }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(idText, { idText = it.filter(Char::isDigit) }, label = { Text("TMDB ID") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    TextButton({ idText.toLongOrNull()?.let { id -> vm.fetch(type, id) { m -> onPick(m, false) } } }) { Text("Import") }
                }
                if (tmdbId != null) OutlinedButton({ vm.fetch(type, tmdbId) { m -> onPick(m, true) } }, modifier = Modifier.fillMaxWidth()) {
                    Text("Update info (keeps your edits)")
                }
                Text("Data from TMDB. Not endorsed or certified by TMDB.", style = MaterialTheme.typography.labelSmall)
            }
        }
    )
}
