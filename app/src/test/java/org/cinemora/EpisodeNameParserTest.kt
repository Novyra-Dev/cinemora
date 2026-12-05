package org.cinemora
import org.cinemora.core.importer.EpisodeId
import org.cinemora.core.importer.EpisodeNameParser
import org.junit.Assert.*
import org.junit.Test

class EpisodeNameParserTest {
    private fun p(n: String) = EpisodeNameParser.parse(n)

    @Test fun readsSxxExx() {
        assertEquals(EpisodeId(1, 2), p("Show.Name.S01E02.1080p.mkv"))
        assertEquals(EpisodeId(2, 10), p("show s2e10 title.mp4"))
        assertEquals(EpisodeId(0, 1), p("Show S00E01.mkv"))
    }
    @Test fun readsNxNN() = assertEquals(EpisodeId(3, 7), p("Show 3x07.avi"))
    @Test fun readsLongForm() = assertEquals(EpisodeId(2, 4), p("Season 2 Episode 4.mkv"))
    @Test fun readsEpisodeOnly() {
        assertEquals(EpisodeId(null, 5), p("Episode 5.mkv"))
        assertEquals(EpisodeId(null, 7), p("E07 - Title.mkv"))
        assertEquals(EpisodeId(null, 5), p("05 - Title.mkv"))
    }
    @Test fun readsArabic() {
        assertEquals(EpisodeId(null, 12), p("الحلقة 12.mp4"))
        assertEquals(EpisodeId(2, 3), p("الموسم 2 الحلقة 3.mp4"))
    }
    @Test fun ignoresResolutionsAndYears() {
        assertNull(p("Show.Name.1920x1080.mkv"))
        assertNull(p("2012.mkv"))
    }
    @Test fun readsSeasonFromFolder() {
        assertEquals(2, EpisodeNameParser.seasonFromFolder("Season 2"))
        assertEquals(3, EpisodeNameParser.seasonFromFolder("S03"))
        assertEquals(0, EpisodeNameParser.seasonFromFolder("Specials"))
        assertEquals(4, EpisodeNameParser.seasonFromFolder("الموسم 4"))
        assertNull(EpisodeNameParser.seasonFromFolder("Extras"))
        assertNull(EpisodeNameParser.seasonFromFolder("Movies 2024"))
    }
}
