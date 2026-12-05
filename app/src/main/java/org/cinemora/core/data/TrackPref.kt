package org.cinemora.core.data

/** How the chosen audio / subtitle track of a video is remembered: language plus position, or OFF. */
object TrackPref {
    const val OFF = "off"

    fun encode(language: String?, index: Int) = "${language.orEmpty()}|$index"

    /** Index of the track that best matches [saved]: the same language first, otherwise the same position. */
    fun match(saved: String, languages: List<String?>): Int? {
        val lang = saved.substringBefore('|')
        val idx = saved.substringAfter('|', "").toIntOrNull()
        if (lang.isNotEmpty() && lang != "und") {
            val same = languages.indices.filter { languages[it] == lang }
            if (same.isNotEmpty()) return if (idx != null && idx in same) idx else same.first()
        }
        return if (idx != null && idx in languages.indices) idx else null
    }
}
