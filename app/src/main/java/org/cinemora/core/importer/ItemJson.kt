package org.cinemora.core.importer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

data class ParsedEpisode(val number: Int, val title: String?)
data class ParsedSeason(val number: Int, val episodes: List<ParsedEpisode>)

/** One movie or series described in a JSON file. Every field is optional. */
data class ParsedItem(
    val type: String?, val title: String?, val year: Int?,
    val genres: List<String>, val description: String?, val poster: String?,
    val seasons: List<ParsedSeason> = emptyList()
)

/**
 * Reads a JSON file with one item `{...}`, a list `[{...}, {...}]`, or `{"items": [{...}]}`.
 * Accepted keys: title (or name), year (or releaseYear), genres (list or comma text), description (or overview, plot),
 * poster (an https link), type ("movie" or "series"), and for series:
 * seasons = [ {"number": 1, "episodes": 7}, {"number": 2, "episodes": [{"number": 1, "title": "..."}]} ]
 * (a plain number list like [7, 13] also works: season 1 has 7 episodes, season 2 has 13).
 */
object ItemJson {
    private const val MAX_SEASONS = 100
    private const val MAX_EPISODES = 1000

    fun parse(text: String): List<ParsedItem> {
        val root = try {
            Json.parseToJsonElement(text.removePrefix("\uFEFF"))
        } catch (e: Exception) {
            val why = e.message?.lineSequence()?.firstOrNull().orEmpty()
            throw IllegalArgumentException("Not a valid JSON file. $why".trim())
        }
        val list: List<JsonElement> = when (root) {
            is JsonArray -> root
            is JsonObject -> (root["items"] as? JsonArray) ?: listOf(root)
            else -> throw IllegalArgumentException("The file must contain an object or a list of objects")
        }
        return list.mapIndexed { i, el ->
            val o = el as? JsonObject ?: throw IllegalArgumentException("Item ${i + 1} is not an object { ... }")
            ParsedItem(
                type = o.str("type")?.lowercase(),
                title = o.str("title", "name"),
                year = o.str("year", "releaseYear")?.take(4)?.toIntOrNull(),
                genres = o.genres(),
                description = o.str("description", "overview", "plot"),
                poster = o.str("poster", "posterUrl"),
                seasons = o.seasons()
            )
        }
    }

    private fun JsonObject.str(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { k -> (this[k] as? JsonPrimitive)?.contentOrNull?.trim()?.ifEmpty { null } }

    private fun JsonObject.genres(): List<String> {
        val g = this["genres"] ?: this["genre"] ?: return emptyList()
        val raw = when (g) {
            is JsonArray -> g.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            is JsonPrimitive -> (g.contentOrNull ?: "").split(",")
            else -> emptyList()
        }
        return raw.map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun JsonObject.seasons(): List<ParsedSeason> {
        val s = this["seasons"] as? JsonArray ?: return emptyList()
        require(s.size <= MAX_SEASONS) { "Too many seasons (max $MAX_SEASONS)" }
        return s.mapIndexed { i, el ->
            when (el) {
                is JsonPrimitive -> ParsedSeason(i + 1, episodesFromCount(el.contentOrNull?.toIntOrNull() ?: 0))
                is JsonObject -> ParsedSeason(el.str("number", "season")?.toIntOrNull() ?: (i + 1), episodesOf(el["episodes"]))
                else -> throw IllegalArgumentException("Season ${i + 1} must be an object or a number")
            }
        }
    }

    private fun episodesOf(e: JsonElement?): List<ParsedEpisode> = when (e) {
        null -> emptyList()
        is JsonArray -> {
            require(e.size <= MAX_EPISODES) { "Too many episodes in one season (max $MAX_EPISODES)" }
            e.mapIndexed { i, x ->
                when (x) {
                    is JsonObject -> ParsedEpisode(x.str("number", "episode")?.toIntOrNull() ?: (i + 1), x.str("title", "name"))
                    is JsonPrimitive -> ParsedEpisode(i + 1, x.contentOrNull?.trim()?.ifEmpty { null })
                    else -> ParsedEpisode(i + 1, null)
                }
            }
        }
        is JsonPrimitive -> episodesFromCount(e.contentOrNull?.toIntOrNull() ?: 0)
        else -> emptyList()
    }

    private fun episodesFromCount(n: Int): List<ParsedEpisode> {
        require(n in 0..MAX_EPISODES) { "Episode count must be between 0 and $MAX_EPISODES" }
        return (1..n).map { ParsedEpisode(it, null) }
    }
}
