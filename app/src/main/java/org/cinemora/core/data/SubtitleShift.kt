package org.cinemora.core.data
import java.util.Locale

/**
 * Moves every cue of a subtitle file later (positive) or earlier (negative) in time.
 * Supports .srt, .vtt and .ass/.ssa. Times never go below zero. Other formats are returned unchanged.
 */
object SubtitleShift {
    val SUPPORTED = setOf("srt", "vtt", "ass", "ssa")

    // 00:01:02,500 (srt) / 00:01:02.500 or 01:02.500 (vtt)
    private val TS = Regex("""(?:(\d+):)?(\d{2}):(\d{2})([.,])(\d{1,3})""")
    // 0:01:02.50 (ass)
    private val ASS_TS = Regex("""(\d+):(\d{2}):(\d{2})\.(\d{1,2})""")

    fun shift(text: String, ext: String, deltaMs: Long): String {
        if (deltaMs == 0L) return text
        return when (ext.lowercase()) {
            "srt", "vtt" -> text.lineSequence().joinToString("\n") { line ->
                if ("-->" in line) shiftArrowLine(line, deltaMs) else line
            }
            "ass", "ssa" -> text.lineSequence().joinToString("\n") { line -> shiftAssLine(line, deltaMs) }
            else -> text
        }
    }

    private fun shiftArrowLine(line: String, d: Long): String = TS.replace(line) { m ->
        val h = m.groupValues[1].ifEmpty { "0" }.toLong()
        val min = m.groupValues[2].toLong()
        val s = m.groupValues[3].toLong()
        val frac = m.groupValues[5].padEnd(3, '0').toLong()
        val total = maxOf(0L, ((h * 60 + min) * 60 + s) * 1000 + frac + d)
        String.format(Locale.ROOT, "%02d:%02d:%02d%s%03d", total / 3_600_000, total / 60_000 % 60, total / 1000 % 60, m.groupValues[4], total % 1000)
    }

    private fun shiftAssLine(line: String, d: Long): String {
        val head = "Dialogue:"
        if (!line.startsWith(head)) return line
        val parts = line.substring(head.length).split(",", limit = 10).toMutableList()
        if (parts.size < 10) return line
        parts[1] = shiftAssTime(parts[1], d)
        parts[2] = shiftAssTime(parts[2], d)
        return head + parts.joinToString(",")
    }

    private fun shiftAssTime(t: String, d: Long): String {
        val m = ASS_TS.matchEntire(t.trim()) ?: return t
        val cs = m.groupValues[4].padEnd(2, '0').toLong()
        val secs = (m.groupValues[1].toLong() * 60 + m.groupValues[2].toLong()) * 60 + m.groupValues[3].toLong()
        val total = maxOf(0L, secs * 100 + cs + d / 10)
        return String.format(Locale.ROOT, "%d:%02d:%02d.%02d", total / 360_000, total / 6_000 % 60, total / 100 % 60, total % 100)
    }
}
