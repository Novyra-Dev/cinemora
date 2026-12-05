package org.cinemora.core.data
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import org.cinemora.core.importer.EpisodeNameParser

data class FolderVideo(val name: String, val uri: Uri, val size: Long, val seasonHint: Int?)

data class FolderImportResult(val linked: Int, val newEpisodes: Int, val alreadyHadFile: Int, val duplicates: Int, val unmatched: Int) {
    fun summary(): String {
        val parts = mutableListOf("Linked $linked file(s)")
        if (newEpisodes > 0) parts += "$newEpisodes new episode(s) created"
        if (alreadyHadFile > 0) parts += "$alreadyHadFile already had a file"
        if (duplicates > 0) parts += "$duplicates duplicate(s) ignored"
        if (unmatched > 0) parts += "$unmatched name(s) not recognized"
        return parts.joinToString(". ") + "."
    }
}

/** Walks a folder picked with the system folder picker and lists the video files inside it. */
object FolderScanner {
    private const val MAX_DEPTH = 6
    private const val MAX_FILES = 5000

    fun scan(ctx: Context, tree: Uri): List<FolderVideo> {
        val rootId = DocumentsContract.getTreeDocumentId(tree)
        val out = mutableListOf<FolderVideo>()
        val rootName = displayName(ctx, DocumentsContract.buildDocumentUriUsingTree(tree, rootId))
        walk(ctx, tree, rootId, rootName?.let(EpisodeNameParser::seasonFromFolder), 0, out)
        return out
    }

    private fun displayName(ctx: Context, doc: Uri): String? =
        runCatching {
            ctx.contentResolver.query(doc, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull()

    private fun walk(ctx: Context, tree: Uri, docId: String, hint: Int?, depth: Int, out: MutableList<FolderVideo>) {
        if (depth > MAX_DEPTH || out.size >= MAX_FILES) return
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
        val cols = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE, DocumentsContract.Document.COLUMN_SIZE
        )
        val folders = mutableListOf<Pair<String, String>>()
        ctx.contentResolver.query(children, cols, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0) ?: continue
                val name = c.getString(1) ?: continue
                val mime = c.getString(2) ?: ""
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) { folders += id to name; continue }
                val ext = name.substringAfterLast('.', "").lowercase()
                if (ext in EpisodeNameParser.VIDEO_EXTENSIONS || mime.startsWith("video/")) {
                    if (out.size < MAX_FILES) out += FolderVideo(name, DocumentsContract.buildDocumentUriUsingTree(tree, id), c.getLong(3), hint)
                }
            }
        }
        for ((id, name) in folders) walk(ctx, tree, id, EpisodeNameParser.seasonFromFolder(name) ?: hint, depth + 1, out)
    }
}
