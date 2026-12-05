package org.cinemora.core.backup
import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.cinemora.core.data.copyLimited
import org.cinemora.core.data.readLimited
import org.cinemora.core.database.BackupDao
import org.cinemora.core.database.SourceMode
import org.cinemora.core.database.SourceStatus
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/** Backup = one zip: library.json + posters/. Video files are not included; external files can be re-linked by re-adding them. */
@Singleton
class BackupManager @Inject constructor(@ApplicationContext private val ctx: Context, private val dao: BackupDao) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val posterDir get() = File(ctx.filesDir, "posters").apply { mkdirs() }

    suspend fun export(uri: Uri) = withContext(Dispatchers.IO) {
        val b = dao.snapshot()
        val files = b.items.mapNotNull { it.posterPath }.map(::File).filter { it.exists() }
        val portable = b.copy(items = b.items.map { it.copy(posterPath = it.posterPath?.let { p -> File(p).name }) })
        ctx.contentResolver.openOutputStream(uri)!!.buffered().use { os ->
            ZipOutputStream(os).use { z ->
                z.putNextEntry(ZipEntry("library.json")); z.write(json.encodeToString(portable).toByteArray()); z.closeEntry()
                files.forEach { f -> z.putNextEntry(ZipEntry("posters/${f.name}")); f.inputStream().use { it.copyTo(z) }; z.closeEntry() }
            }
        }
    }

    /**
     * Everything is checked before anything is replaced: posters go to a temp folder first, the JSON is parsed,
     * and only then are posters moved in and the database replaced. Entries have size limits.
     */
    suspend fun restore(uri: Uri) = withContext(Dispatchers.IO) {
        val tmp = File(ctx.cacheDir, "restore-${System.nanoTime()}").apply { mkdirs() }
        try {
            var text: String? = null
            var total = 0L
            ZipInputStream(ctx.contentResolver.openInputStream(uri)!!.buffered()).use { z ->
                var e = z.nextEntry
                while (e != null) {
                    if (e.name == "library.json") text = readLimited(z, MAX_JSON_BYTES).toString(Charsets.UTF_8)
                    else if (e.name.startsWith("posters/") && !e.isDirectory) {
                        val name = File(e.name).name  // only the file name: no path traversal
                        if (name.isNotEmpty()) {
                            total += File(tmp, name).outputStream().use { copyLimited(z, it, MAX_POSTER_BYTES) }
                            if (total > MAX_TOTAL_BYTES) error("The backup is too large")
                        }
                    }
                    e = z.nextEntry
                }
            }
            val b = json.decodeFromString<Backup>(text ?: error("Not a Cinemora backup"))
            if (b.version > 1) error("Backup was made by a newer version")
            tmp.listFiles()?.forEach { it.copyTo(File(posterDir, it.name), overwrite = true) }
            dao.restore(b.copy(
                items = b.items.map { it.copy(posterPath = it.posterPath?.let { n -> File(posterDir, File(n).name).absolutePath }) },
                // Statuses are re-checked when an item is opened.
                sources = b.sources.map { if (it.mode == SourceMode.MANAGED) it.copy(status = SourceStatus.MISSING) else it }
            ))
            // Remove posters of the old library that the restored one does not use.
            val keep = b.items.mapNotNull { it.posterPath }.map { File(it).name }.toSet()
            posterDir.listFiles()?.filter { it.name !in keep }?.forEach { it.delete() }
        } finally { tmp.deleteRecursively() }
    }

    private companion object {
        const val MAX_JSON_BYTES = 50 * 1024 * 1024
        const val MAX_POSTER_BYTES = 20L * 1024 * 1024
        const val MAX_TOTAL_BYTES = 1024L * 1024 * 1024
    }
}
