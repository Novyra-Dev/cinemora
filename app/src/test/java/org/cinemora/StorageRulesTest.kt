package org.cinemora
import org.cinemora.core.data.OrphanRules
import org.cinemora.core.data.TrackPref
import org.cinemora.core.data.formatBytes
import org.junit.Assert.*
import org.junit.Test

class StorageRulesTest {
    @Test fun subtitleOwnerReadsSourceId() {
        assertEquals(12L, OrphanRules.subtitleOwner("12.srt"))
        assertEquals(12L, OrphanRules.subtitleOwner("delay-12.txt"))
        assertNull(OrphanRules.subtitleOwner("notes.txt"))
    }
    @Test fun formatsBytes() {
        assertEquals("512 B", formatBytes(512))
        assertEquals("2 KB", formatBytes(2048))
        assertEquals("5.0 MB", formatBytes(5L * 1024 * 1024))
    }
    @Test fun trackPrefPrefersLanguage() {
        val langs = listOf<String?>("eng", "ara")
        assertEquals(1, TrackPref.match(TrackPref.encode("ara", 1), langs))
        assertEquals(1, TrackPref.match("ara|0", langs))
        assertEquals(1, TrackPref.match(TrackPref.encode(null, 1), langs))
        assertNull(TrackPref.match(TrackPref.encode(null, 5), langs))
        assertEquals(0, TrackPref.match("und|0", listOf<String?>("eng")))
        assertEquals(1, TrackPref.match("eng|1", listOf<String?>("eng", "eng")))
    }
}
