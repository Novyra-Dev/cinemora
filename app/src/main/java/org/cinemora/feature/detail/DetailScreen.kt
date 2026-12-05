package org.cinemora.feature.detail
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import org.cinemora.core.database.MediaItemEntity
import org.cinemora.core.database.MediaType
import org.cinemora.core.database.SourceStatus
import org.cinemora.feature.lists.ItemExtras
import java.io.File
import java.text.DateFormat
import java.util.Date

private fun dateText(ts: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(ts))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    onBack: () -> Unit, onEdit: (MediaItemEntity) -> Unit, onPlay: (Long) -> Unit,
    vm: DetailViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsState()
    LaunchedEffect(state) { if (state is DetailState.Gone) onBack() }
    val item = (state as? DetailState.Found)?.item
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(item?.title ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            actions = { if (item != null) IconButton({ onEdit(item) }) { Icon(Icons.Filled.Edit, "Edit") } }
        )
    }) { pad ->
        if (item == null) Box(Modifier.padding(pad).fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        else Column(
            Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(
                    Modifier.width(130.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    item.posterPath?.let { AsyncImage(File(it), item.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(item.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    val kind = if (item.type == MediaType.MOVIE) "Movie" else "Series"
                    Text(listOfNotNull(item.releaseYear?.toString(), kind).joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
                }
            }
            val genres = item.genres.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            if (genres.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(genres) { g -> SuggestionChip({}, { Text(g) }) }
            }
            item.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (item.type == MediaType.MOVIE) MovieSection(item, vm, onPlay) else SeriesSection(vm, onPlay)
            HorizontalDivider()
            ItemExtras()
        }
    }
}

@Composable
private fun MovieSection(item: MediaItemEntity, vm: DetailViewModel, onPlay: (Long) -> Unit) {
    val sources by vm.movieSources.collectAsState()
    val progress by vm.movieProgress.collectAsState()
    val watchedList by vm.movieWatched.collectAsState()
    val w = watchedList.firstOrNull { it.ownerId == item.id }
    val ok = sources.firstOrNull { it.status == SourceStatus.OK }
    val pr = progress.firstOrNull { it.ownerId == item.id }
    if (ok != null) {
        val resume = w == null && pr != null && pr.durationMs > 0 && pr.positionMs > 0 && pr.positionMs < pr.durationMs * 0.95
        Button({ onPlay(ok.id) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.PlayArrow, null)
            Text(if (resume) "  Continue watching (${pr!!.positionMs * 100 / pr.durationMs}%)" else "  Play")
        }
    } else {
        Text(
            if (sources.isEmpty()) "No video file yet. Tap the pencil to add one."
            else "The video file is missing or access was lost. Tap the pencil, then Relink file.",
            style = MaterialTheme.typography.labelMedium
        )
    }
    OutlinedButton({ vm.setMovieWatched(w == null) }, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Filled.Check, null, tint = if (w != null) MaterialTheme.colorScheme.primary else LocalContentColor.current)
        Text(if (w != null) "  Watched · ${dateText(w.watchedAt)} (tap to undo)" else "  Mark as watched")
    }
}

@Composable
private fun SeriesSection(vm: DetailViewModel, onPlay: (Long) -> Unit) {
    val seasons by vm.seasons.collectAsState()
    val episodes by vm.episodes.collectAsState()
    val sources by vm.episodeSources.collectAsState()
    val progress by vm.episodeProgress.collectAsState()
    val watchedList by vm.episodeWatched.collectAsState()
    val watchedByEp = watchedList.associateBy { it.ownerId }
    val srcByEp = sources.groupBy { it.ownerId }
    val progByEp = progress.associateBy { it.ownerId }
    val playable = episodes.filter { e -> srcByEp[e.id]?.any { it.status == SourceStatus.OK } == true }
    val resume = playable.maxByOrNull { progByEp[it.id]?.updatedAt ?: 0L }
    if (resume != null) {
        val sid = srcByEp[resume.id]!!.first { it.status == SourceStatus.OK }.id
        val started = progByEp[resume.id] != null
        Button({ onPlay(sid) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.PlayArrow, null)
            Text(if (started) "  Continue watching" else "  Play first episode")
        }
    } else if (episodes.isEmpty()) {
        Text("No episodes yet. Tap the pencil to add seasons and episodes.", style = MaterialTheme.typography.labelMedium)
    } else {
        Text("No playable episode files yet. Tap the pencil to add them.", style = MaterialTheme.typography.labelMedium)
    }
    val epsBySeason = episodes.groupBy { it.seasonId }
    seasons.forEach { se ->
        val seasonEps = epsBySeason[se.id].orEmpty()
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Season ${se.number}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (seasonEps.isNotEmpty()) {
                val allWatched = seasonEps.all { watchedByEp.containsKey(it.id) }
                TextButton({ vm.setEpisodesWatched(seasonEps.map { it.id }, !allWatched) }) {
                    Text(if (allWatched) "Mark all unwatched" else "Mark all watched")
                }
            }
        }
        seasonEps.forEach { ep ->
            val src = srcByEp[ep.id]?.firstOrNull()
            val ok = srcByEp[ep.id]?.firstOrNull { it.status == SourceStatus.OK }
            val pr = progByEp[ep.id]
            val w = watchedByEp[ep.id]
            val note = when {
                w != null -> "Watched · ${dateText(w.watchedAt)}"
                src == null -> "No file"
                src.status != SourceStatus.OK -> if (src.status == SourceStatus.MISSING) "Missing file" else "Access lost"
                pr != null && pr.durationMs > 0 -> "${pr.positionMs * 100 / pr.durationMs}% watched"
                else -> "Not watched yet"
            }
            Row(
                Modifier.fillMaxWidth().then(if (ok != null) Modifier.clickable { onPlay(ok.id) } else Modifier),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(if (ep.title.isNullOrBlank()) "Episode ${ep.number}" else "Episode ${ep.number} · ${ep.title}")
                    Text(note, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                IconButton({ vm.setEpisodesWatched(listOf(ep.id), w == null) }) {
                    Icon(
                        Icons.Filled.Check, if (w != null) "Mark as unwatched" else "Mark as watched",
                        tint = if (w != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                }
                if (ok != null) IconButton({ onPlay(ok.id) }) { Icon(Icons.Filled.PlayArrow, "Play") }
            }
        }
        }
        }
    }
}
