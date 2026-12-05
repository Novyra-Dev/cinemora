package org.cinemora.core.data
import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.cinemora.core.database.MediaDao
import org.cinemora.core.database.MediaSourceDao
import org.cinemora.core.database.SourceMode
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class OrphanFile(val file: File, val kind: String, val bytes: Long)

data class StorageScan(val files: List<OrphanFile>) {
    val totalBytes get() = files.sumOf { it.bytes }
    fun kinds() = files.map { it.kind }.distinct()
    fun count(kind: String) = files.count { it.kind == kind }
    fun bytes(kind: String) = files.filter { it.kind == kind }.sumOf { it.bytes }
}

object OrphanRules {
    /** Subtitle files are "<sourceId>.<ext>" and "delay-<sourceId>.txt". Returns the source id, or null if the name is unknown. */
    fun subtitleOwner(name: String): Long? = name.removePrefix("delay-").substringBefore('.').toLongOrNull()
}

fun formatBytes(b: Long): String = when {
    b >= (1L shl 30) -> String.format(Locale.ROOT, "%.2f GB", b / 1_073_741_824.0)
    b >= (1L shl 20) -> String.format(Locale.ROOT, "%.1f MB", b / 1_048_576.0)
    b >= (1L shl 10) -> String.format(Locale.ROOT, "%.0f KB", b / 1024.0)
    else -> "$b B"
}

/** Finds files inside Cinemora's private storage that nothing in the library uses any more. */
@Singleton
class StorageCleaner @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val dao: MediaDao,
    private val sourceDao: MediaSourceDao,
    private val prefs: PlayerPrefs
) {
    // Files younger than this are skipped: they may belong to an edit screen that is not saved yet.
    private val graceMs = 60L * 60 * 1000

    suspend fun scan(): StorageScan = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - graceMs
        val sources = sourceDao.all()
        val out = mutableListOf<OrphanFile>()
        fun add(dir: File, kind: String, keep: (File) -> Boolean) {
            dir.listFiles()?.forEach { f -> if (f.isFile && f.lastModified() < cutoff && !keep(f)) out += OrphanFile(f, kind, f.length()) }
        }
        val posters = dao.allOnce().mapNotNull { it.posterPath?.let { p -> File(p).name } }.toSet()
        add(File(ctx.filesDir, "posters"), "Posters") { it.name in posters }
        val videos = sources.filter { it.mode == SourceMode.MANAGED }.mapNotNull { Uri.parse(it.uri).path?.let { p -> File(p).name } }.toSet()
        add(File(ctx.filesDir, "videos"), "Copied videos") { it.name in videos }
        val ids = sources.map { it.id }.toSet()
        val ownedBySource = { f: File -> OrphanRules.subtitleOwner(f.name)?.let { it in ids } == true }
        add(File(ctx.filesDir, "subtitles"), "Subtitles", ownedBySource)
        add(File(ctx.cacheDir, "subtitle-shift"), "Subtitle cache", ownedBySource)
        StorageScan(out)
    }

    /** Deletes the scanned files and returns the bytes freed. */
    suspend fun delete(scan: StorageScan): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        scan.files.forEach { if (it.file.delete()) freed += it.bytes }
        prefs.prune(sourceDao.all().map { it.id }.toSet())
        freed
    }
}
