package org.cinemora.core.data
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** Escapes % _ and \\ so a user's search text is matched literally by LIKE ... ESCAPE '\\'. */
fun likeEscape(q: String): String = q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

/** Copies at most [max] bytes; throws if the stream is longer. Returns the number of bytes copied. */
fun copyLimited(input: InputStream, output: OutputStream, max: Long): Long {
    val buf = ByteArray(16 * 1024); var total = 0L
    while (true) {
        val n = input.read(buf); if (n < 0) break
        total += n
        if (total > max) throw IOException("The file is too large")
        output.write(buf, 0, n)
    }
    return total
}

/** Reads a whole stream but refuses more than [max] bytes (checked while reading, not after). */
fun readLimited(input: InputStream, max: Int): ByteArray {
    val out = ByteArrayOutputStream()
    copyLimited(input, out, max.toLong())
    return out.toByteArray()
}
