package org.cinemora.core.importer

/** Season and episode numbers read from a file name. [season] is null when the name only has an episode number. */
data class EpisodeId(val season: Int?, val episode: Int)

/** Reads season / episode numbers from file names such as Show.S01E02.mkv, 1x02, Episode 5 or "05 - Title". */
object EpisodeNameParser {
    val VIDEO_EXTENSIONS = setOf("mkv", "mp4", "avi", "webm", "mov", "m4v", "ts", "wmv", "flv", "3gp", "mpg", "mpeg")

    private val sxe = Regex("(?i)(?<![a-z0-9])s(\\d{1,2})[ ._-]*e(\\d{1,3})(?!\\d)")
    private val longForm = Regex("(?i)season[ ._-]*(\\d{1,2})[ ._-]*(?:episode|ep|e)[ ._-]*(\\d{1,3})(?!\\d)")
    private val nxnn = Regex("(?<!\\d)(\\d{1,2})x(\\d{2,3})(?!\\d)")
    private val arabicBoth = Regex("الموسم\\s*(\\d{1,2})\\D{0,10}?الحلقة\\s*(\\d{1,3})")
    private val episodeOnly = Regex("(?i)(?<![a-z0-9])(?:episode|ep|e)[ ._-]*(\\d{1,3})(?!\\d)")
    private val arabicEpisode = Regex("الحلقة\\s*(\\d{1,3})")
    private val leadingNumber = Regex("^\\s*(\\d{1,3})(?!\\d)")

    private val folderSeason = Regex("(?i)(?<![a-z0-9])(?:season|s)[ ._-]*(\\d{1,2})(?!\\d)")
    private val folderArabic = Regex("الموسم\\s*(\\d{1,2})")
    private val folderSpecials = Regex("(?i)^\\s*specials?\\s*$")

    fun parse(fileName: String): EpisodeId? {
        val base = fileName.substringBeforeLast('.', fileName)
        sxe.find(base)?.let { return EpisodeId(it.groupValues[1].toInt(), it.groupValues[2].toInt()) }
        longForm.find(base)?.let { return EpisodeId(it.groupValues[1].toInt(), it.groupValues[2].toInt()) }
        nxnn.find(base)?.let { return EpisodeId(it.groupValues[1].toInt(), it.groupValues[2].toInt()) }
        arabicBoth.find(base)?.let { return EpisodeId(it.groupValues[1].toInt(), it.groupValues[2].toInt()) }
        episodeOnly.find(base)?.let { return EpisodeId(null, it.groupValues[1].toInt()) }
        arabicEpisode.find(base)?.let { return EpisodeId(null, it.groupValues[1].toInt()) }
        leadingNumber.find(base)?.let { return EpisodeId(null, it.groupValues[1].toInt()) }
        return null
    }

    /** Season number from a folder name like "Season 2", "S03" or "Specials" (0); null if it has none. */
    fun seasonFromFolder(name: String): Int? {
        if (folderSpecials.containsMatchIn(name)) return 0
        folderSeason.find(name)?.let { return it.groupValues[1].toInt() }
        folderArabic.find(name)?.let { return it.groupValues[1].toInt() }
        return null
    }
}
