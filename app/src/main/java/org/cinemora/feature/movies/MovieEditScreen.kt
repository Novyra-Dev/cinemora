package org.cinemora.feature.movies
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import org.cinemora.feature.lists.ItemExtras
import org.cinemora.core.database.MediaType
import org.cinemora.feature.tmdb.TmdbDialog
import android.net.Uri
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.filled.PlayArrow
import org.cinemora.core.database.MediaSourceEntity
import org.cinemora.core.database.SourceMode
import org.cinemora.core.database.SourceStatus
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovieEditScreen(onDone: () -> Unit, onPlay: (Long) -> Unit, vm: MovieEditViewModel = hiltViewModel()) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let(vm::pickPoster) }
    val ctx = LocalContext.current
    val jsonPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked -> picked?.let(vm::applyJson) }
    LaunchedEffect(vm.message) { vm.message?.let { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show(); vm.message = null } }
    var confirmDelete by remember { mutableStateOf(false) }
    var showTmdb by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Uri?>(null) }
    val sources by vm.sources.collectAsState()
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pending = it }
    var relinkTarget by remember { mutableStateOf<MediaSourceEntity?>(null) }
    val relinkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        val t = relinkTarget
        if (picked != null && t != null) vm.relink(t, picked)
        relinkTarget = null
    }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(if (vm.isNew) "Add movie" else "Edit movie") },
            navigationIcon = { IconButton(onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            actions = { if (!vm.isNew) IconButton({ confirmDelete = true }) { Icon(Icons.Filled.Delete, "Delete") } }
        )
    }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.width(140.dp).aspectRatio(2f / 3f).align(Alignment.CenterHorizontally)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                contentAlignment = Alignment.Center
            ) {
                val p = vm.poster
                if (p != null) AsyncImage(File(p), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Text("Tap to add poster")
            }
            OutlinedButton({ showTmdb = true }, modifier = Modifier.fillMaxWidth()) { Text(if (vm.tmdbId == null) "Fetch info from TMDB" else "TMDB: update or change match") }
            OutlinedButton({ jsonPicker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) { Text("Fill from JSON file") }
            OutlinedTextField(vm.title, { vm.title = it }, label = { Text("Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(vm.year, { vm.year = it.filter(Char::isDigit).take(4) }, label = { Text("Release year") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(vm.genres, { vm.genres = it }, label = { Text("Genres (comma separated)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(vm.description, { vm.description = it }, label = { Text("Description") }, minLines = 4, modifier = Modifier.fillMaxWidth())
            Button({ vm.save(onDone) }, enabled = vm.title.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Save") }
            if (!vm.isNew) {
                HorizontalDivider()
                ItemExtras()
                HorizontalDivider()
                Text("Video files", style = MaterialTheme.typography.titleMedium)
                sources.forEach { src ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(src.fileName, maxLines = 1)
                            val note = if (src.status == SourceStatus.OK) "" else " · " + (if (src.status == SourceStatus.MISSING) "Missing file" else "Access lost")
                            Text("${src.mode} · ${"%.1f".format(src.sizeBytes / 1048576.0)} MB$note", style = MaterialTheme.typography.labelSmall)
                            if (src.status != SourceStatus.OK) TextButton({ relinkTarget = src; relinkPicker.launch(arrayOf("video/*")) }) { Text("Relink file") }
                        }
                        IconButton({ onPlay(src.id) }, enabled = src.status == SourceStatus.OK) { Icon(Icons.Filled.PlayArrow, "Play") }
                        IconButton({ vm.removeSource(src) }) { Icon(Icons.Filled.Delete, "Remove file") }
                    }
                }
                if (vm.importing) LinearProgressIndicator(Modifier.fillMaxWidth())
                OutlinedButton({ videoPicker.launch(arrayOf("video/*")) }, enabled = !vm.importing, modifier = Modifier.fillMaxWidth()) { Text("Add video file") }
            } else Text("Save the movie first, then add its video file.", style = MaterialTheme.typography.labelSmall)
        }
    }
    pending?.let { uri ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Add video file") },
            text = { Text("Link keeps the file where it is (no extra space). Copy stores a private copy inside Cinemora.") },
            confirmButton = { TextButton({ vm.addVideo(uri, SourceMode.REFERENCE); pending = null }) { Text("Link") } },
            dismissButton = { Row { TextButton({ vm.addVideo(uri, SourceMode.MANAGED); pending = null }) { Text("Copy") }
                TextButton({ pending = null }) { Text("Cancel") } } }
        )
    }
    if (showTmdb) TmdbDialog(MediaType.MOVIE, vm.title, vm.tmdbId, { showTmdb = false }, onPick = { m, refresh -> vm.applyTmdb(m, refresh); showTmdb = false })
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete movie?") },
        text = { Text("This removes it from your library. Video files are not touched.") },
        confirmButton = { TextButton({ vm.delete(onDone) }) { Text("Delete") } },
        dismissButton = { TextButton({ confirmDelete = false }) { Text("Cancel") } }
    )
}
