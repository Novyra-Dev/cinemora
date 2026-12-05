package org.cinemora.feature.series
import android.net.Uri
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import org.cinemora.feature.lists.ItemExtras
import org.cinemora.core.database.MediaType
import org.cinemora.feature.tmdb.TmdbDialog
import org.cinemora.core.database.MediaSourceEntity
import org.cinemora.core.database.SourceMode
import org.cinemora.core.database.SourceStatus
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeriesEditScreen(onDone: () -> Unit, onPlay: (Long) -> Unit, vm: SeriesEditViewModel = hiltViewModel()) {
    val posterPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let(vm::pickPoster) }
    val ctx = LocalContext.current
    val jsonPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked -> picked?.let(vm::applyJson) }
    LaunchedEffect(vm.message) { vm.message?.let { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show(); vm.message = null } }
    var confirmDelete by remember { mutableStateOf(false) }
    var showTmdb by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf<Long?>(null) }
    var pending by remember { mutableStateOf<Uri?>(null) }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pending = it }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { it?.let(vm::importFolder) }
    var relinkTarget by remember { mutableStateOf<MediaSourceEntity?>(null) }
    val relinkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        val t = relinkTarget
        if (picked != null && t != null) vm.relink(t, picked)
        relinkTarget = null
    }
    val seasons by vm.seasons.collectAsState()
    val episodes by vm.episodes.collectAsState()
    val sources by vm.sources.collectAsState()
    val progress by vm.progress.collectAsState()

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(if (vm.isNew) "Add series" else "Edit series") },
            navigationIcon = { IconButton(onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            actions = { if (!vm.isNew) IconButton({ confirmDelete = true }) { Icon(Icons.Filled.Delete, "Delete") } }
        )
    }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.width(140.dp).aspectRatio(2f / 3f).align(Alignment.CenterHorizontally)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { posterPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                contentAlignment = Alignment.Center
            ) {
                val p = vm.poster
                if (p != null) AsyncImage(File(p), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Text("Tap to add poster")
            }
            OutlinedButton({ showTmdb = true }, modifier = Modifier.fillMaxWidth()) { Text(if (vm.tmdbId == null) "Fetch info from TMDB" else "TMDB: update or change match") }
            OutlinedButton({ jsonPicker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) { Text("Fill from JSON file") }
            OutlinedTextField(vm.title, { vm.title = it }, label = { Text("Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(vm.year, { vm.year = it.filter(Char::isDigit).take(4) }, label = { Text("First air year") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(vm.genres, { vm.genres = it }, label = { Text("Genres (comma separated)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(vm.description, { vm.description = it }, label = { Text("Description") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            Button({ vm.save(onDone) }, enabled = vm.title.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Save") }

            if (vm.isNew) { Text("Save the series first, then add seasons and episodes.", style = MaterialTheme.typography.labelSmall); return@Column }

            HorizontalDivider()
            ItemExtras()
            HorizontalDivider()
            val srcByEp = sources.groupBy { it.ownerId }
            val progByEp = progress.associateBy { it.ownerId }
            val playable = episodes.filter { e -> srcByEp[e.id]?.any { it.status == SourceStatus.OK } == true }
            val resume = playable.maxByOrNull { progByEp[it.id]?.updatedAt ?: 0L }
            if (resume != null) {
                val sid = srcByEp[resume.id]!!.first { it.status == SourceStatus.OK }.id
                val started = progByEp[resume.id] != null
                Button({ onPlay(sid) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.PlayArrow, null); Text(if (started) "  Continue watching" else "  Play first episode")
                }
            }
            if (vm.importing) LinearProgressIndicator(Modifier.fillMaxWidth())
            OutlinedButton({ folderPicker.launch(null) }, enabled = !vm.importing, modifier = Modifier.fillMaxWidth()) { Text("Import folder (auto-link episodes)") }
            Text("Pick the folder with the episodes. Names like S01E02, 1x02, Episode 5 or a folder called Season 2 are linked automatically.", style = MaterialTheme.typography.labelSmall)

            val epsBySeason = episodes.groupBy { it.seasonId }
            seasons.forEach { se ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Season ${se.number}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    IconButton({ vm.deleteSeason(se) }) { Icon(Icons.Filled.Delete, "Delete season") }
                }
                epsBySeason[se.id].orEmpty().forEach { ep ->
                    val src = srcByEp[ep.id]?.firstOrNull()
                    val pr = progByEp[ep.id]
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Episode ${ep.number}")
                            val note = when {
                                src == null -> "No file"
                                src.status != SourceStatus.OK -> if (src.status == SourceStatus.MISSING) "Missing file" else "Access lost"
                                pr != null -> "${pr.positionMs * 100 / maxOf(1L, pr.durationMs)}% watched"
                                else -> src.fileName
                            }
                            Text(note, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            if (src != null && src.status != SourceStatus.OK) TextButton({ relinkTarget = src; relinkPicker.launch(arrayOf("video/*")) }) { Text("Relink file") }
                        }
                        if (src == null) TextButton({ target = ep.id; videoPicker.launch(arrayOf("video/*")) }, enabled = !vm.importing) { Text("Add file") }
                        else {
                            IconButton({ onPlay(src.id) }, enabled = src.status == SourceStatus.OK) { Icon(Icons.Filled.PlayArrow, "Play") }
                            IconButton({ vm.removeSource(src) }) { Icon(Icons.Filled.Delete, "Remove file") }
                        }
                        IconButton({ vm.deleteEpisode(ep) }) { Icon(Icons.Filled.Close, "Delete episode") }
                    }
                }
                OutlinedButton({ vm.addEpisode(se.id) }, modifier = Modifier.fillMaxWidth()) { Text("Add episode") }
            }
            OutlinedButton({ vm.addSeason() }, modifier = Modifier.fillMaxWidth()) { Text("Add season") }
        }
    }
    pending?.let { uri ->
        val ep = target
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Add video file") },
            text = { Text("Link keeps the file where it is (no extra space). Copy stores a private copy inside Cinemora.") },
            confirmButton = { TextButton({ ep?.let { vm.addVideo(uri, SourceMode.REFERENCE, it) }; pending = null }) { Text("Link") } },
            dismissButton = { Row {
                TextButton({ ep?.let { vm.addVideo(uri, SourceMode.MANAGED, it) }; pending = null }) { Text("Copy") }
                TextButton({ pending = null }) { Text("Cancel") }
            } }
        )
    }
    if (showTmdb) TmdbDialog(MediaType.SERIES, vm.title, vm.tmdbId, { showTmdb = false }, onPick = { m, refresh -> vm.applyTmdb(m, refresh); showTmdb = false })
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete series?") },
        text = { Text("This removes the series, its seasons and episodes from your library. Original video files are not touched.") },
        confirmButton = { TextButton({ vm.delete(onDone) }) { Text("Delete") } },
        dismissButton = { TextButton({ confirmDelete = false }) { Text("Cancel") } }
    )
}
