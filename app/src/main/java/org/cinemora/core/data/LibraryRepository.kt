package org.cinemora.core.data
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.room.withTransaction
import java.net.HttpURLConnection
import java.net.URL
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.cinemora.core.database.*
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.cinemora.core.importer.EpisodeNameParser
import org.cinemora.core.importer.ParsedItem
import org.cinemora.core.importer.ParsedSeason
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private const val MAX_POSTER_BYTES = 20L * 1024 * 1024

@Singleton
class LibraryRepository @Inject constructor(
    private val dao: MediaDao,
    private val sourceDao: MediaSourceDao,
    private val seriesDao: SeriesDao,
    private val progressDao: WatchProgressDao,
    private val watchedDao: WatchedDao,
    private val filterDao: LibraryFilterDao,
    private val db: CinemoraDatabase,
    private val playerPrefs: PlayerPrefs,
    @ApplicationContext private val ctx: Context
) {
    fun movies(query: String) = dao.observeMovies(likeEscape(query.trim()))
    suspend fun get(id: Long) = dao.getById(id)
    fun observeItem(id: Long) = dao.observeById(id)
    suspend fun save(item: MediaItemEntity): Long =
        if (item.id == 0L) (if (item.type == MediaType.SERIES) dao.insertSeriesWithItem(item) else dao.insertMovieWithItem(item)) else { dao.update(item); item.id }
    suspend fun delete(item: MediaItemEntity) {
        (if (item.type == MediaType.SERIES) seriesDao.sourcesOnce(item.id) else sourceDao.list("MOVIE", item.id)).forEach { removeSource(it) }
        if (item.type == MediaType.SERIES) { progressDao.removeForSeries(item.id); watchedDao.removeForSeries(item.id) }
        else { progressDao.remove("MOVIE", item.id); watchedDao.remove("MOVIE", item.id) }
        dao.delete(item)
        item.posterPath?.let { withContext(Dispatchers.IO) { File(it).delete() } }
    }
    suspend fun importPoster(uri: Uri): String = withContext(Dispatchers.IO) {
        val dir = File(ctx.filesDir, "posters").apply { mkdirs() }
        val out = File(dir, "${UUID.randomUUID()}.img")
        try { ctx.contentResolver.openInputStream(uri)!!.use { i -> out.outputStream().use { copyLimited(i, it, MAX_POSTER_BYTES) } } }
        catch (e: Exception) { out.delete(); throw e }
        out.absolutePath
    }

    /** Downloads a TMDB poster into app-private storage. */
    suspend fun downloadPoster(url: String): String = withContext(Dispatchers.IO) {
        require(url.startsWith("https://")) { "Only https links are allowed for posters" }
        val dir = File(ctx.filesDir, "posters").apply { mkdirs() }
        val out = File(dir, "${UUID.randomUUID()}.img")
        var c: HttpURLConnection? = null
        try {
            c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 10_000; c.readTimeout = 15_000
            if (c.responseCode != 200) error("Poster download failed (${c.responseCode})")
            if (c.contentLengthLong > MAX_POSTER_BYTES) error("The poster is too large")
            c.inputStream.use { i -> out.outputStream().use { copyLimited(i, it, MAX_POSTER_BYTES) } }
        } catch (e: Exception) { out.delete(); throw e } finally { c?.disconnect() }
        out.absolutePath
    }

    // ---- Media sources ----
    fun sources(ownerType: String, ownerId: Long) = sourceDao.observe(ownerType, ownerId)
    suspend fun source(id: Long) = sourceDao.get(id)

    /** REFERENCE keeps the original URI (persisted permission); MANAGED copies the file into app storage. */
    suspend fun importVideo(uri: Uri, mode: SourceMode, ownerType: String, ownerId: Long): Long =
        withContext(Dispatchers.IO) {
            var name = "video"; var size = 0L
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
                if (it.moveToFirst()) { name = it.getString(0) ?: name; size = it.getLong(1) }
            }
            val ext = name.substringAfterLast('.', "")
            val stored: String
            if (mode == SourceMode.REFERENCE) {
                runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                stored = uri.toString()
            } else {
                val dir = File(ctx.filesDir, "videos").apply { mkdirs() }
                if (size > 0 && dir.usableSpace < size + 64L * 1024 * 1024) error("Not enough free space to copy this file")
                val out = File(dir, "${UUID.randomUUID()}.${ext.ifEmpty { "mp4" }}")
                try {
                    ctx.contentResolver.openInputStream(uri)!!.use { i -> out.outputStream().use { i.copyTo(it, 256 * 1024) } }
                } catch (e: Exception) { out.delete(); throw e }
                stored = Uri.fromFile(out).toString(); size = out.length()
            }
            sourceDao.insert(MediaSourceEntity(ownerType = ownerType, ownerId = ownerId, mode = mode,
                uri = stored, fileName = name, sizeBytes = size, extension = ext))
        }

    /**
     * Points a MISSING / PERMISSION_LOST source at a new file. The source row keeps its id, so the watch progress,
     * the subtitle and the episode/movie it belongs to all stay. The new file is always linked (not copied).
     */
    suspend fun relinkSource(old: MediaSourceEntity, uri: Uri) = withContext(Dispatchers.IO) {
        var name = "video"; var size = 0L
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
            if (it.moveToFirst()) { name = it.getString(0) ?: name; size = it.getLong(1) }
        }
        val ext = name.substringAfterLast('.', "")
        runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        val opens = try { ctx.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } == true } catch (e: Exception) { false }
        if (!opens) error("This file could not be opened")
        if (old.mode == SourceMode.REFERENCE && old.uri != uri.toString())
            runCatching { ctx.contentResolver.releasePersistableUriPermission(Uri.parse(old.uri), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        sourceDao.update(old.copy(mode = SourceMode.REFERENCE, uri = uri.toString(), fileName = name,
            sizeBytes = size, extension = ext, status = SourceStatus.OK))
    }

    /**
     * Links every video file in [tree] (a folder picked by the user) to the episodes of a series.
     * Season and episode come from the file name (S01E02, 1x02, Episode 5 ...) or the folder name (Season 2).
     * Missing seasons and episodes are created. Episodes that already have a file are left alone.
     */
    suspend fun importFolder(seriesId: Long, tree: Uri): FolderImportResult {
        runCatching { ctx.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        val files = withContext(Dispatchers.IO) { FolderScanner.scan(ctx, tree) }
        var unmatched = 0; var duplicates = 0
        val picked = linkedMapOf<Pair<Int, Int>, FolderVideo>()
        for (f in files.sortedBy { it.name.lowercase() }) {
            val id = EpisodeNameParser.parse(f.name)
            if (id == null) { unmatched++; continue }
            val key = (id.season ?: f.seasonHint ?: 1) to id.episode
            if (key in picked) duplicates++ else picked[key] = f
        }
        var linked = 0; var created = 0; var had = 0
        val ordered = picked.entries.sortedWith(compareBy<Map.Entry<Pair<Int, Int>, FolderVideo>>({ it.key.first }, { it.key.second }))
        db.withTransaction {
            val seasons = seriesDao.seasonsOnce(seriesId).associateBy { it.number }.toMutableMap()
            val eps = mutableMapOf<Long, MutableMap<Int, EpisodeEntity>>()
            seriesDao.episodesOnce(seriesId).forEach { eps.getOrPut(it.seasonId) { mutableMapOf() }[it.number] = it }
            for ((key, f) in ordered) {
                val seasonNo = key.first; val epNo = key.second
                val seasonId: Long = seasons[seasonNo]?.id
                    ?: seriesDao.insertSeason(SeasonEntity(seriesId = seriesId, number = seasonNo)).also { seasons[seasonNo] = SeasonEntity(it, seriesId, seasonNo) }
                val map = eps.getOrPut(seasonId) { mutableMapOf() }
                var ep = map[epNo]
                if (ep == null) {
                    val newId = seriesDao.insertEpisode(EpisodeEntity(seasonId = seasonId, number = epNo))
                    ep = EpisodeEntity(newId, seasonId, epNo); map[epNo] = ep; created++
                }
                if (sourceDao.list("EPISODE", ep.id).isNotEmpty()) { had++; continue }
                sourceDao.insert(MediaSourceEntity(ownerType = "EPISODE", ownerId = ep.id, mode = SourceMode.REFERENCE,
                    uri = f.uri.toString(), fileName = f.name, sizeBytes = f.size, extension = f.name.substringAfterLast('.', "")))
                linked++
            }
        }
        return FolderImportResult(linked, created, had, duplicates, unmatched)
    }

    suspend fun removeSource(s: MediaSourceEntity) = withContext(Dispatchers.IO) {
        sourceDao.delete(s)
        removeSubtitle(s.id)
        playerPrefs.clear(s.id)
        val u = Uri.parse(s.uri)
        if (s.mode == SourceMode.MANAGED) u.path?.let { File(it).delete() }
        else runCatching { ctx.contentResolver.releasePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        Unit
    }

    /** Marks sources as MISSING / PERMISSION_LOST instead of deleting anything (records and ratings stay). */
    suspend fun refreshStatus(ownerType: String, ownerId: Long) = checkAll(sourceDao.list(ownerType, ownerId))
    suspend fun refreshSeriesStatus(sid: Long) = checkAll(seriesDao.sourcesOnce(sid))
    private suspend fun checkAll(list: List<MediaSourceEntity>) = withContext(Dispatchers.IO) {
        list.forEach { s ->
            val st = try {
                if (ctx.contentResolver.openAssetFileDescriptor(Uri.parse(s.uri), "r")?.use { true } == true) SourceStatus.OK
                else SourceStatus.MISSING
            } catch (e: SecurityException) { SourceStatus.PERMISSION_LOST } catch (e: Exception) { SourceStatus.MISSING }
            if (st != s.status) sourceDao.setStatus(s.id, st)
        }
    }

    // ---- Series ----
    fun series(q: String) = seriesDao.observeSeries(likeEscape(q.trim()))
    fun seasons(sid: Long) = seriesDao.observeSeasons(sid)
    fun episodes(sid: Long) = seriesDao.observeEpisodes(sid)
    fun episodeSources(sid: Long) = seriesDao.observeSources(sid)
    fun episodeProgress() = progressDao.observeByType("EPISODE")
    suspend fun addSeason(sid: Long, number: Int) { seriesDao.insertSeason(SeasonEntity(seriesId = sid, number = number)) }
    suspend fun addEpisode(seasonId: Long, number: Int) { seriesDao.insertEpisode(EpisodeEntity(seasonId = seasonId, number = number)) }
    suspend fun deleteSeason(s: SeasonEntity) { seriesDao.sourcesOfSeason(s.id).forEach { removeSource(it) }; progressDao.removeForSeason(s.id); watchedDao.removeForSeason(s.id); seriesDao.deleteSeason(s) }
    suspend fun deleteEpisode(e: EpisodeEntity) { sourceDao.list("EPISODE", e.id).forEach { removeSource(it) }; progressDao.remove("EPISODE", e.id); watchedDao.remove("EPISODE", e.id); seriesDao.deleteEpisode(e) }

    /** Source id of the next episode (by season/episode order) that has a playable file, or null. */
    suspend fun nextSourceId(sourceId: Long): Long? {
        val s = sourceDao.get(sourceId) ?: return null
        if (s.ownerType != "EPISODE") return null
        val sid = seriesDao.seriesOfEpisode(s.ownerId) ?: return null
        val ordered = seriesDao.sourcesOnce(sid).filter { it.status == SourceStatus.OK }.distinctBy { it.ownerId }
        val i = ordered.indexOfFirst { it.ownerId == s.ownerId }
        return if (i < 0) null else ordered.getOrNull(i + 1)?.id
    }

    /** Reads a small text file chosen by the user (used for JSON import). */
    suspend fun readText(uri: Uri): String = withContext(Dispatchers.IO) {
        val bytes = ctx.contentResolver.openInputStream(uri)!!.use { readLimited(it, 2 * 1024 * 1024) }
        bytes.toString(Charsets.UTF_8)
    }

    // ---- JSON import / export ----
    data class ImportResult(val added: Int, val duplicates: Int, val invalid: Int)

    /** Adds the seasons and episodes from a JSON file to a series. Existing ones are kept; only missing ones are added. All or nothing. */
    suspend fun addStructure(seriesId: Long, seasons: List<ParsedSeason>) = db.withTransaction {
        val haveSeasons = seriesDao.seasonsOnce(seriesId).associateBy { it.number }.toMutableMap()
        val haveEpisodes = seriesDao.episodesOnce(seriesId).groupBy { it.seasonId }
            .mapValues { (_, l) -> l.associateBy { it.number }.toMutableMap() }.toMutableMap()
        for (ps in seasons) {
            if (ps.number < 0) continue
            val seasonId: Long = haveSeasons[ps.number]?.id ?: run {
                val id = seriesDao.insertSeason(SeasonEntity(seriesId = seriesId, number = ps.number))
                haveSeasons[ps.number] = SeasonEntity(id, seriesId, ps.number); id
            }
            val existing = haveEpisodes.getOrPut(seasonId) { mutableMapOf() }
            for (pe in ps.episodes) {
                if (pe.number < 1) continue
                val ex = existing[pe.number]
                val t = pe.title
                if (ex == null) {
                    val eid = seriesDao.insertEpisode(EpisodeEntity(seasonId = seasonId, number = pe.number, title = t))
                    existing[pe.number] = EpisodeEntity(eid, seasonId, pe.number, t)
                } else if (ex.title.isNullOrBlank() && t != null) {
                    seriesDao.setEpisodeTitle(ex.id, t); existing[pe.number] = ex.copy(title = t)
                }
            }
        }
    }

    private class Prepared(val item: MediaItemEntity, val seasons: List<ParsedSeason>)

    /**
     * Adds items from a JSON file. Items already in the library (same type and title, and same year if both have one) are skipped.
     * Posters are downloaded first; then everything is written in one transaction, so a failure leaves the library unchanged.
     */
    suspend fun importParsed(items: List<ParsedItem>): ImportResult {
        val known = dao.allOnce().toMutableList()
        val prepared = mutableListOf<Prepared>()
        var dup = 0; var bad = 0
        try {
            for (p in items) {
                val title = p.title
                if (title == null) { bad++; continue }
                val type = when (p.type) {
                    "series", "tv", "show" -> MediaType.SERIES
                    "movie", "film" -> MediaType.MOVIE
                    else -> if (p.seasons.isNotEmpty()) MediaType.SERIES else MediaType.MOVIE
                }
                val isDup = known.any {
                    it.type == type && it.title.trim().equals(title, ignoreCase = true) &&
                        (it.releaseYear == null || p.year == null || it.releaseYear == p.year)
                }
                if (isDup) { dup++; continue }
                val url = p.poster
                val poster = if (url != null && url.startsWith("https://")) runCatching { downloadPoster(url) }.getOrNull() else null
                val item = MediaItemEntity(
                    type = type, title = title, description = p.description, releaseYear = p.year,
                    genres = p.genres.joinToString(", "), posterPath = poster
                )
                known.add(item)
                prepared.add(Prepared(item, p.seasons))
            }
            db.withTransaction {
                for (x in prepared) {
                    val id = save(x.item)
                    if (x.item.type == MediaType.SERIES && x.seasons.isNotEmpty()) addStructure(id, x.seasons)
                }
            }
        } catch (e: Exception) {
            withContext(Dispatchers.IO) { prepared.forEach { it.item.posterPath?.let { f -> File(f).delete() } } }
            throw e
        }
        return ImportResult(prepared.size, dup, bad)
    }

    /** Saves titles, years, genres, descriptions, seasons and episodes as an editable JSON file (same format the import reads). */
    suspend fun exportJson(uri: Uri) = withContext(Dispatchers.IO) {
        val items = dao.allOnce()
        val seasonsBySeries = seriesDao.allSeasons().groupBy { it.seriesId }
        val episodesBySeason = seriesDao.allEpisodes().groupBy { it.seasonId }
        val out = items.map { item ->
            val m = linkedMapOf<String, JsonElement>()
            m["type"] = JsonPrimitive(if (item.type == MediaType.SERIES) "series" else "movie")
            m["title"] = JsonPrimitive(item.title)
            item.releaseYear?.let { y -> m["year"] = JsonPrimitive(y) }
            val g = item.genres.split(",").map { x -> x.trim() }.filter { x -> x.isNotEmpty() }
            if (g.isNotEmpty()) m["genres"] = JsonArray(g.map { x -> JsonPrimitive(x) })
            item.description?.let { d -> m["description"] = JsonPrimitive(d) }
            if (item.type == MediaType.SERIES) {
                val ss = seasonsBySeries[item.id].orEmpty().sortedBy { s -> s.number }.map { s ->
                    val eps = episodesBySeason[s.id].orEmpty().sortedBy { e -> e.number }.map { e ->
                        val em = linkedMapOf<String, JsonElement>()
                        em["number"] = JsonPrimitive(e.number)
                        e.title?.let { t -> em["title"] = JsonPrimitive(t) }
                        JsonObject(em)
                    }
                    val sm = linkedMapOf<String, JsonElement>()
                    sm["number"] = JsonPrimitive(s.number)
                    sm["episodes"] = JsonArray(eps)
                    JsonObject(sm)
                }
                if (ss.isNotEmpty()) m["seasons"] = JsonArray(ss)
            }
            JsonObject(m)
        }
        val root = JsonObject(mapOf("items" to JsonArray(out)))
        val text = Json { prettyPrint = true }.encodeToString(JsonElement.serializer(), root)
        ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        Unit
    }

    // ---- Subtitles (one private UTF-8 copy per video source) ----
    private fun subtitlesDir() = File(ctx.filesDir, "subtitles")
    fun subtitleFor(sourceId: Long): File? = subtitlesDir().listFiles { f -> f.name.startsWith("$sourceId.") }?.firstOrNull()
    suspend fun removeSubtitle(sourceId: Long) = withContext(Dispatchers.IO) {
        subtitlesDir().listFiles { f -> f.name.startsWith("$sourceId.") }?.forEach { it.delete() }
        delayFile(sourceId).delete()
        shiftDir().listFiles { f -> f.name.startsWith("$sourceId.") }?.forEach { it.delete() }
        Unit
    }

    // Subtitle delay: the original file is never changed. The delay (ms) is saved next to it and a shifted copy is made for playback.
    private fun delayFile(sourceId: Long) = File(subtitlesDir(), "delay-$sourceId.txt")
    private fun shiftDir() = File(ctx.cacheDir, "subtitle-shift")
    fun subtitleDelayMs(sourceId: Long): Long = runCatching { delayFile(sourceId).readText().trim().toLong() }.getOrDefault(0L)

    /** The subtitle file the player should load: the original, or a shifted copy when a delay is saved. */
    suspend fun playableSubtitle(sourceId: Long): File? = withContext(Dispatchers.IO) {
        val orig = subtitleFor(sourceId) ?: return@withContext null
        val ms = subtitleDelayMs(sourceId)
        if (ms == 0L || orig.extension.lowercase() !in SubtitleShift.SUPPORTED) return@withContext orig
        val out = File(shiftDir().apply { mkdirs() }, "$sourceId.${orig.extension}")
        out.writeText(SubtitleShift.shift(orig.readText(Charsets.UTF_8), orig.extension, ms), Charsets.UTF_8)
        out
    }

    suspend fun setSubtitleDelay(sourceId: Long, ms: Long): File? {
        withContext(Dispatchers.IO) {
            if (ms == 0L) delayFile(sourceId).delete()
            else { subtitlesDir().mkdirs(); delayFile(sourceId).writeText(ms.toString()) }
        }
        return playableSubtitle(sourceId)
    }
    /** Copies a subtitle file into private storage, converting old Arabic encodings (windows-1256) to UTF-8. */
    suspend fun importSubtitle(uri: Uri, sourceId: Long): File = withContext(Dispatchers.IO) {
        var name = "subtitle.srt"
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) name = it.getString(0) ?: name
        }
        val ext = name.substringAfterLast('.', "srt").lowercase().let { if (it in setOf("srt", "vtt", "ass", "ssa", "ttml")) it else "srt" }
        val bytes = ctx.contentResolver.openInputStream(uri)!!.use { readLimited(it, 5 * 1024 * 1024) }
        val decoded = try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
        } catch (e: CharacterCodingException) {
            String(bytes, Charset.forName("windows-1256"))
        }
        val text = decoded.removePrefix("\uFEFF")
        removeSubtitle(sourceId)
        val dir = subtitlesDir().apply { mkdirs() }
        val out = File(dir, "$sourceId.$ext")
        out.writeText(text, Charsets.UTF_8)
        out
    }

    fun progressOf(type: String) = progressDao.observeByType(type)

    // ---- Movies / Series screen filters ----
    fun ratingMap() = filterDao.ratings().map { l -> l.associate { it.mediaId to it.rating } }
    fun movieViewInfo() = combine(filterDao.watchedMovieIds(), filterDao.movieIdsWithVideo(), ratingMap()) { w, v, r -> ViewInfo(w.toSet(), v.toSet(), r) }
    fun seriesViewInfo() = combine(filterDao.watchedSeriesIds(), filterDao.seriesIdsWithVideo(), ratingMap()) { w, v, r -> ViewInfo(w.toSet(), v.toSet(), r) }

    // ---- Watched marks ----
    fun watched(type: String) = watchedDao.observeByType(type)
    suspend fun isWatched(type: String, id: Long) = watchedDao.count(type, id) > 0
    suspend fun setWatched(type: String, ids: List<Long>, watched: Boolean) {
        if (ids.isEmpty()) return
        if (watched) watchedDao.mark(ids.map { WatchedEntity(type, it) }) else watchedDao.unmark(type, ids)
    }

    // ---- Watch progress ----
    suspend fun progress(t: String, id: Long) = progressDao.get(t, id)
    suspend fun saveProgress(t: String, id: Long, pos: Long, dur: Long) =
        progressDao.upsert(WatchProgressEntity(t, id, pos, dur))
}
