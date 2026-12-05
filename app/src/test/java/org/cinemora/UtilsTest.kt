package org.cinemora
import org.cinemora.core.data.copyLimited
import org.cinemora.core.data.likeEscape
import org.cinemora.core.data.readLimited
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException

class UtilsTest {
    @Test fun likeEscapeEscapesWildcards() = assertEquals("100\\% a\\_b \\\\", likeEscape("100% a_b \\"))
    @Test fun likeEscapeLeavesPlainText() = assertEquals("Heat", likeEscape("Heat"))
    @Test fun copyLimitedCopiesWithinLimit() {
        val out = ByteArrayOutputStream()
        assertEquals(5L, copyLimited(ByteArrayInputStream(ByteArray(5)), out, 5))
        assertEquals(5, out.size())
    }
    @Test fun copyLimitedThrowsOverLimit() {
        assertThrows(IOException::class.java) { copyLimited(ByteArrayInputStream(ByteArray(6)), ByteArrayOutputStream(), 5) }
    }
    @Test fun readLimitedThrowsOverLimit() {
        assertThrows(IOException::class.java) { readLimited(ByteArrayInputStream(ByteArray(11)), 10) }
        assertEquals(10, readLimited(ByteArrayInputStream(ByteArray(10)), 10).size)
    }
}
