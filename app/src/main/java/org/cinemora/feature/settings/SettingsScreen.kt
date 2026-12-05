package org.cinemora.feature.settings
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import org.cinemora.core.backup.BackupManager
import org.cinemora.core.data.LibraryRepository
import org.cinemora.core.data.StorageCleaner
import org.cinemora.core.data.StorageScan
import org.cinemora.core.data.formatBytes
import org.cinemora.core.designsystem.ScreenHeader
import org.cinemora.core.designsystem.SectionCard
import org.cinemora.core.designsystem.StatRow
import org.cinemora.core.importer.ItemJson
import org.cinemora.core.database.HomeDao
import org.cinemora.core.tmdb.TmdbSettings
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    val tmdb: TmdbSettings, private val home: HomeDao, private val backup: BackupManager,
    private val repo: LibraryRepository, private val cleaner: StorageCleaner
) : ViewModel() {
    var stats by mutableStateOf<List<Pair<String, String>>>(emptyList())
    var busy by mutableStateOf(false)
    var message by mutableStateOf<String?>(null)
    var scan by mutableStateOf<StorageScan?>(null)
    init { refreshStats() }

    fun scanStorage() {
        viewModelScope.launch {
            busy = true; message = null
            try { scan = cleaner.scan() } catch (e: Exception) { message = "Failed: ${e.message}" } finally { busy = false }
        }
    }
    fun cleanStorage() {
        val s = scan ?: return
        scan = null
        viewModelScope.launch {
            busy = true; message = null
            try { message = "Freed ${formatBytes(cleaner.delete(s))}"; refreshStats() } catch (e: Exception) { message = "Failed: ${e.message}" } finally { busy = false }
        }
    }

    private fun refreshStats() {
        viewModelScope.launch {
            stats = listOf(
                "Movies" to "${home.countType("MOVIE")}",
                "Series" to "${home.countType("SERIES")}",
                "Episodes" to "${home.countEpisodes()}",
                "Time watched" to "${"%.1f".format(home.watchedMs() / 3_600_000.0)} h",
                "Copied video files" to "${"%.2f".format(home.storageBytes() / 1_073_741_824.0)} GB"
            )
        }
    }
    private fun work(ok: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            busy = true; message = null
            try { block(); message = ok; refreshStats() } catch (e: Exception) { message = "Failed: ${e.message}" } finally { busy = false }
        }
    }
    fun export(uri: Uri) = work("Backup saved") { backup.export(uri) }
    fun restore(uri: Uri) = work("Library restored") { backup.restore(uri) }
    fun exportJson(uri: Uri) = work("Library info saved to JSON") { repo.exportJson(uri) }
    fun importJson(uri: Uri) {
        viewModelScope.launch {
            busy = true; message = null
            try {
                val r = repo.importParsed(ItemJson.parse(repo.readText(uri)))
                message = "Imported ${r.added} item(s). Skipped ${r.duplicates} already in your library and ${r.invalid} without a title."
                refreshStats()
            } catch (e: Exception) { message = "Failed: ${e.message}" } finally { busy = false }
        }
    }
}

@Composable
fun SettingsScreen(vm: SettingsViewModel = hiltViewModel()) {
    val s = vm.tmdb
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { it?.let(vm::export) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { restoreUri = it }
    val jsonExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::exportJson) }
    val jsonImporter = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::importJson) }
    val ctx = LocalContext.current
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenHeader("Settings")
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            vm.message?.let {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Text(it, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }

            SectionCard("Library", Icons.Filled.BarChart) { vm.stats.forEach { (k, v) -> StatRow(k, v) } }

            SectionCard("Backup and restore", Icons.Filled.Backup) {
                Text("Saves your library info, posters, ratings, lists and watch progress to one zip file. Video files are not included.", style = MaterialTheme.typography.bodySmall)
                Button({ exporter.launch("cinemora-backup.zip") }, enabled = !vm.busy, modifier = Modifier.fillMaxWidth()) { Text("Export backup") }
                OutlinedButton({ importer.launch(arrayOf("application/zip", "application/octet-stream")) }, enabled = !vm.busy, modifier = Modifier.fillMaxWidth()) { Text("Restore backup") }
            }

            SectionCard("Library file (JSON)", Icons.Filled.Description) {
                Text("Saves only titles, years, genres, descriptions, seasons and episodes as a text file you can edit. Importing adds new items and skips the ones you already have.", style = MaterialTheme.typography.bodySmall)
                Button({ jsonExporter.launch("cinemora-library.json") }, enabled = !vm.busy, modifier = Modifier.fillMaxWidth()) { Text("Export to JSON") }
                OutlinedButton({ jsonImporter.launch(arrayOf("*/*")) }, enabled = !vm.busy, modifier = Modifier.fillMaxWidth()) { Text("Import from JSON") }
            }

            SectionCard("Storage cleaner", Icons.Filled.CleaningServices) {
                Text("Finds posters, copied videos and subtitle files inside Cinemora that no item uses any more, and lets you delete them to free space. Your own video files elsewhere are never touched.", style = MaterialTheme.typography.bodySmall)
                OutlinedButton({ vm.scanStorage() }, enabled = !vm.busy, modifier = Modifier.fillMaxWidth()) { Text("Scan for unused files") }
            }

            SectionCard("Online metadata (TMDB)", Icons.Filled.Language) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Enable TMDB lookups", Modifier.weight(1f))
                    Switch(s.enabled, s::updateEnabled)
                }
                OutlinedTextField(s.apiKey, s::updateKey, label = { Text("TMDB API key or read token") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(s.language, s::updateLanguage, label = { Text("Language (e.g. en-US, ar)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Create a free key at themoviedb.org. It is stored only on this device. Nothing is sent anywhere unless you search TMDB. With TMDB off, Cinemora works fully offline.",
                    style = MaterialTheme.typography.bodySmall)
            }

            SectionCard("About", Icons.Filled.Info) {
                StatRow("Version", version)
                Text("This product uses the TMDB API but is not endorsed or certified by TMDB.", style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
    vm.scan?.let { sc ->
        AlertDialog(
            onDismissRequest = { vm.scan = null }, title = { Text("Unused files") },
            text = {
                if (sc.files.isEmpty()) Text("No unused files found.")
                else Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    sc.kinds().forEach { Text("$it: ${sc.count(it)} file(s) · ${formatBytes(sc.bytes(it))}") }
                    Text("Total: ${formatBytes(sc.totalBytes)}", style = MaterialTheme.typography.titleSmall)
                }
            },
            confirmButton = {
                if (sc.files.isEmpty()) TextButton({ vm.scan = null }) { Text("OK") }
                else TextButton({ vm.cleanStorage() }) { Text("Delete") }
            },
            dismissButton = { if (sc.files.isNotEmpty()) TextButton({ vm.scan = null }) { Text("Cancel") } }
        )
    }
    restoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { restoreUri = null }, title = { Text("Restore backup?") },
            text = { Text("This replaces your current library with the backup. Your original video files are not touched.") },
            confirmButton = { TextButton({ vm.restore(uri); restoreUri = null }) { Text("Restore") } },
            dismissButton = { TextButton({ restoreUri = null }) { Text("Cancel") } }
        )
    }
}
